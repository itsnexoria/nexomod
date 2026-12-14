package dev.hudedit.modules;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import dev.hudedit.core.Module;
import dev.hudedit.core.Modules;
import dev.hudedit.core.Setting;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.sounds.SoundEvents;

/** Timestamps, mention highlights, word filters, join/leave hiding and click-to-copy coordinates. */
public final class ChatTools extends Module {
	private static final Pattern COORDS = Pattern.compile("(-?\\d{1,7})[ ,]+(-?\\d{1,3})[ ,]+(-?\\d{1,7})");
	private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");
	private static final DateTimeFormatter HMS = DateTimeFormatter.ofPattern("HH:mm:ss");

	private final Setting.Bool timestamps = add(new Setting.Bool("timestamps", "Timestamps", true));
	private final Setting.Bool seconds = add(new Setting.Bool("seconds", "Timestamp seconds", false));
	private final Setting.Bool mentions = add(new Setting.Bool("mentions", "Highlight mentions", true));
	private final Setting.Bool sound = add(new Setting.Bool("sound", "Mention sound", true));
	private final Setting.Bool hideJoin = add(new Setting.Bool("hidejoin", "Hide join/leave", false));
	private final Setting.Bool copy = add(new Setting.Bool("copy", "Click-to-copy coords", true));

	private static final java.util.concurrent.ConcurrentLinkedQueue<String> PENDING = new java.util.concurrent.ConcurrentLinkedQueue<>();
	private static java.util.concurrent.ScheduledExecutorService logWriter;

	/** Vanilla /msg plus the usual server formats. Only a heuristic: other formats cannot be told apart from normal chat. */
	private static boolean isWhisper(Component msg) {
		if (msg.getContents() instanceof TranslatableContents tc && tc.getKey().startsWith("commands.message.display.")) return true;
		String s = msg.getString();
		return s.contains(" whispers to you") || s.startsWith("You whisper to ") || s.contains("-> me]") || s.contains("[me ->") || s.contains("-> you]");
	}

	/** Chat arrives on the game thread, so the file is written by a background thread every 2 seconds. */
	private static synchronized void queueLog(String line) {
		if (PENDING.size() > 5000) PENDING.poll();
		PENDING.add(line);
		if (logWriter == null) {
			logWriter = java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
				Thread t = new Thread(r, "hudedit-chatlog");
				t.setDaemon(true);
				return t;
			});
			logWriter.scheduleWithFixedDelay(ChatTools::flushLog, 2, 2, java.util.concurrent.TimeUnit.SECONDS);
		}
	}

	/** Writes everything queued so far (also called when the game closes). One file per day in config/nexo-chatlogs. */
	public static synchronized void flushLog() {
		if (PENDING.isEmpty()) return;
		StringBuilder sb = new StringBuilder();
		String l;
		while ((l = PENDING.poll()) != null) sb.append(l).append(System.lineSeparator());
		try {
			java.nio.file.Path dir = logDir();
			Files.createDirectories(dir);
			java.nio.file.Path day = dir.resolve(java.time.LocalDate.now() + ".txt");
			Files.writeString(day, sb, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		} catch (Exception e) {
			dev.hudedit.core.Log.warn("chat auto-log write failed: " + e);
		}
	}

	static java.nio.file.Path logDir() {
		return FabricLoader.getInstance().getConfigDir().resolve("nexo-chatlogs");
	}

	/** Deletes daily chat logs older than the retention (0 = keep forever). Only touches files named like a date. */
	static void pruneLogs(int days) {
		if (days <= 0) return;
		java.time.LocalDate cutoff = java.time.LocalDate.now().minusDays(days);
		try (var s = Files.list(logDir())) {
			for (java.nio.file.Path p : (Iterable<java.nio.file.Path>) s::iterator) {
				String n = p.getFileName().toString();
				if (!n.matches("\\d{4}-\\d{2}-\\d{2}\\.txt")) continue;
				try {
					if (java.time.LocalDate.parse(n.substring(0, 10)).isBefore(cutoff)) Files.deleteIfExists(p);
				} catch (Exception e) {
					dev.hudedit.core.Log.debug("ChatTools.pruneLogs", e);
				}
			}
		} catch (Exception e) {
			dev.hudedit.core.Log.debug("ChatTools.pruneLogs", e); // folder not there yet
		}
	}

	/** Searchable in-memory chat log, newest last. A ring buffer: adding past the cap drops the oldest line in O(1). */
	public static final int LOG_CAP = 1000;
	public static final java.util.ArrayDeque<String> LOG = new java.util.ArrayDeque<>(LOG_CAP);
	/** Toggled by the "Pause chat logging" key; stops both the in-memory log and the file log. */
	public static boolean paused;
	private net.minecraft.client.KeyMapping pauseKey;
	private int pruneTicks;
	private static String lastPlain = "";
	private static long lastAt;
	private final Setting.Bool antiSpam = add(new Setting.Bool("antispam", "Hide repeated messages (5s)", false));
	private final Setting.Bool logChat = add(new Setting.Bool("log", "Keep searchable chat log", true));

	private static final ChatFormatting[] HI = {ChatFormatting.YELLOW, ChatFormatting.GREEN, ChatFormatting.AQUA,
		ChatFormatting.RED, ChatFormatting.GOLD, ChatFormatting.LIGHT_PURPLE};
	private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
	private final Setting.Choice hiColor = add(new Setting.Choice("hicolor", "Mention color", 0,
		"Yellow", "Green", "Aqua", "Red", "Gold", "Pink"));
	private final Setting.Bool copyBtn = add(new Setting.Bool("copybtn", "[c] copy button on every message", false));
	private final Setting.Bool hideDeath = add(new Setting.Bool("hidedeath", "Hide death messages", false));
	private final Setting.Bool hideAdv = add(new Setting.Bool("hideadv", "Hide advancement messages", false));
	private final Setting.Bool autoLog = add(new Setting.Bool("autolog", "Save ALL chat to a file (plain text!)", false));
	private final Setting.Bool autoLogSkipPm = add(new Setting.Bool("autolog_skip_pm", "...but skip private messages", true));
	private final Setting.Num retention = add(new Setting.Num("autolog_days", "Delete chat log files after (days, 0 = never)", 30, 0, 365, 1));
	private final Setting.Bool logSkipPm = add(new Setting.Bool("log_skip_pm", "Keep private messages out of the searchable log", false));

	public final List<String> ignored = new ArrayList<>();
	public final List<String> highlights = new ArrayList<>();
	public final List<String> filters = new ArrayList<>();

	public ChatTools() {
		super("chattools", "Chat tools", "Timestamps, highlights, filters (/nexo chattools).", Category.UTILITY, false);
	}

	public static void init() {
		ClientReceiveMessageEvents.ALLOW_GAME.register((msg, overlay) -> overlay || !active() || !Modules.CHAT.hide(msg));
		ClientReceiveMessageEvents.ALLOW_CHAT.register((msg, signed, sender, params, ts) -> {
			if (!active()) return true;
			if (Modules.CHAT.hide(msg)) return false;
			Component out = Modules.CHAT.modify(msg);
			if (out == msg) return true;
			AfkMode.onChat(msg.getString()); // we swallow this message, so the normal CHAT event will not fire for AFK mode
			Minecraft mc = Minecraft.getInstance();
			mc.execute(() -> mc.gui.getChat().addMessage(out));
			return false;
		});
		ClientReceiveMessageEvents.MODIFY_GAME.register((msg, overlay) -> overlay || !active() ? msg : Modules.CHAT.modify(msg));
	}

	private static boolean active() {
		return Modules.CHAT != null && Modules.CHAT.enabled;
	}

	private void record(Component msg) {
		if (paused) return;
		boolean pm = isWhisper(msg);
		if (autoLog.value && !(autoLogSkipPm.value && pm)) {
			queueLog("[" + LocalDateTime.now().format(FULL) + "] " + msg.getString());
		}
		if (!logChat.value || (logSkipPm.value && pm)) return;
		if (LOG.size() >= LOG_CAP) LOG.pollFirst();
		LOG.addLast(LocalTime.now().format(HMS) + " " + msg.getString());
	}

	@Override
	public void registerKeys(net.minecraft.client.KeyMapping.Category c) {
		pauseKey = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(new net.minecraft.client.KeyMapping(
			"key.hudedit.chatlog_pause", com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM, -1, c));
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		while (pauseKey != null && pauseKey.consumeClick()) {
			paused = !paused;
			Toasts.push(mc, paused ? "Chat logging paused" : "Chat logging resumed");
		}
		if (autoLog.value && ++pruneTicks >= 20 * 60 * 10) { // every 10 minutes, off the game thread
			pruneTicks = 0;
			int days = retention.i();
			java.util.concurrent.CompletableFuture.runAsync(() -> pruneLogs(days));
		}
	}

	@Override
	public void onEnable() {
		pruneTicks = 20 * 60 * 10 - 200; // first prune ten seconds after enabling
	}

	private boolean hide(Component msg) {
		record(msg);
		String now = msg.getString();
		if (antiSpam.value) {
			boolean dup = now.equals(lastPlain) && System.currentTimeMillis() - lastAt < 5000;
			lastPlain = now;
			lastAt = System.currentTimeMillis();
			if (dup) return true;
		}
		if (msg.getContents() instanceof TranslatableContents tc) {
			String k = tc.getKey();
			if (hideJoin.value && k.startsWith("multiplayer.player.")) return true;
			if (hideDeath.value && k.startsWith("death.")) return true;
			if (hideAdv.value && k.startsWith("chat.type.advancement.")) return true;
		}
		String plain = msg.getString().toLowerCase(Locale.ROOT);
		for (String n : ignored) {
			if (fromPlayer(plain, n.toLowerCase(Locale.ROOT))) return true;
		}
		for (String f : filters) {
			if (!f.isEmpty() && plain.contains(f.toLowerCase(Locale.ROOT))) return true;
		}
		return false;
	}

	private static boolean nameChar(char c) {
		return Character.isLetterOrDigit(c) || c == '_';
	}

	/** True when the text before the first ": " or "> " contains this player name as a whole word. */
	private static boolean fromPlayer(String low, String name) {
		if (name.isEmpty()) return false;
		int a = low.indexOf("> "), b = low.indexOf(": ");
		int idx = a < 0 ? b : b < 0 ? a : Math.min(a, b);
		if (idx <= 0) return false;
		String prefix = low.substring(0, idx);
		int i = prefix.indexOf(name);
		while (i >= 0) {
			int e = i + name.length();
			boolean startOk = i == 0 || !nameChar(prefix.charAt(i - 1));
			boolean endOk = e >= prefix.length() || !nameChar(prefix.charAt(e));
			if (startOk && endOk) return true;
			i = prefix.indexOf(name, i + 1);
		}
		return false;
	}

	private boolean mentioned(Minecraft mc, String plain) {
		if (mc.player == null) return false;
		String low = plain.toLowerCase(Locale.ROOT), me = mc.player.getName().getString().toLowerCase(Locale.ROOT);
		int a = low.indexOf("> "), b = low.indexOf(": ");
		int idx = a < 0 ? b : b < 0 ? a : Math.min(a, b);
		String sender = idx > 0 ? low.substring(0, idx) : "";
		String body = idx > 0 ? low.substring(idx + 2) : low;
		if (sender.contains(me)) return false;
		if (body.contains(me)) return true;
		for (String h : highlights) {
			if (!h.isEmpty() && body.contains(h.toLowerCase(Locale.ROOT))) return true;
		}
		return false;
	}

	private Component modify(Component msg) {
		Minecraft mc = Minecraft.getInstance();
		Component out = msg;
		String plain = msg.getString();
		if (mentions.value && mentioned(mc, plain)) {
			out = out.copy().withStyle(HI[hiColor.index]);
			if (sound.value) {
				mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 1.5f));
			}
		}
		if (copy.value) {
			Matcher m = COORDS.matcher(plain);
			while (m.find()) {
				int y = Integer.parseInt(m.group(2));
				if (y < -64 || y > 400) continue;
				String c = m.group(1) + " " + m.group(2) + " " + m.group(3);
				out = out.copy().append(Component.literal(" [copy]").withStyle(s -> s
					.withColor(ChatFormatting.AQUA).withClickEvent(new ClickEvent.CopyToClipboard(c))));
				break;
			}
		}
		if (copyBtn.value) {
			final String full = plain;
			out = out.copy().append(Component.literal(" [c]").withStyle(s -> s
				.withColor(ChatFormatting.DARK_GRAY)
				.withClickEvent(new ClickEvent.CopyToClipboard(full))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("Copy message")))));
		}
		if (timestamps.value) {
			String t = LocalTime.now().format(seconds.value ? HMS : HM);
			out = Component.literal("[" + t + "] ").withStyle(ChatFormatting.GRAY).append(out);
		}
		return out;
	}

	private static void loadList(JsonObject o, String key, List<String> list) {
		if (!o.has(key)) return;
		list.clear();
		for (var e : o.getAsJsonArray(key)) list.add(e.getAsString());
	}

	@Override
	public void load(JsonObject o) {
		super.load(o);
		loadList(o, "highlights", highlights);
		loadList(o, "filters", filters);
		loadList(o, "ignored", ignored);
	}

	@Override
	public void save(JsonObject o) {
		super.save(o);
		JsonArray h = new JsonArray(), f = new JsonArray(), ig = new JsonArray();
		for (String s : ignored) ig.add(s);
		o.add("ignored", ig);
		for (String s : highlights) h.add(s);
		for (String s : filters) f.add(s);
		o.add("highlights", h);
		o.add("filters", f);
	}
}
