package dev.hudedit.modules;

import dev.hudedit.core.AtomicIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import dev.hudedit.core.Theme;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Chat tabs: All, Chat, System, Mentions plus your own keyword tabs (/nexo tabs add Trade buy sell). A tab bar shows above
 * the chat while it is open; click a tab (or use the Next chat tab key) and the chat shows only that tab's messages, with
 * an unread counter on the other tabs. Messages are kept per server session and replayed when you switch tabs.
 */
public final class ChatTabs extends Module {
	public static final String[] BASE = {"All", "Chat", "System", "Mentions"};
	private static final int MAX_CUSTOM = 4;

	private record Msg(Component c, int mask) {}

	private static final List<Msg> LOG = new ArrayList<>();
	/** Each entry: name, then lowercase keywords. */
	private static final List<String[]> CUSTOM = new ArrayList<>();
	private static final int[] UNREAD = new int[BASE.length + MAX_CUSTOM];
	private static final Pattern CHATLIKE = Pattern.compile(
		"^(?:\\[[^\\]]{1,24}\\]\\s*)*(?:<[^>]{1,40}>|[A-Za-z0-9_]{2,16}\\s?(?:\\u00BB|:|>|\\u27A4|\\u279C))");

	private static ChatTabs INSTANCE;
	private static int current;
	private static boolean wasDown;

	private final Setting.Num keep = add(new Setting.Num("keep", "Messages replayed per tab", 150, 50, 400, 50));
	private KeyMapping nextKey;

	public ChatTabs() {
		super("chat_tabs", "Chat tabs", "Tabs above the chat: All, Chat, System, Mentions and your own keyword tabs.", Category.UTILITY, true);
		INSTANCE = this;
	}

	public static void init() {
		load();
		ClientReceiveMessageEvents.ALLOW_GAME.register((msg, overlay) -> overlay || handle(msg, false));
		ClientReceiveMessageEvents.ALLOW_CHAT.register((msg, signed, sender, params, ts) -> handle(msg, true));
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (screen instanceof ChatScreen) {
				ScreenEvents.afterRender(screen).register((s, g, mx, my, dt) -> draw(s, g, mx, my));
			}
		});
	}

	@Override
	public void registerKeys(KeyMapping.Category c) {
		nextKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.hudedit.chat_tab_next", InputConstants.Type.KEYSYM, -1, c));
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		while (nextKey != null && nextKey.consumeClick()) select(mc, current + 1);
	}

	private static boolean active() {
		return INSTANCE != null && INSTANCE.enabled;
	}

	public static int tabCount() {
		return BASE.length + CUSTOM.size();
	}

	public static String tabName(int t) {
		return t < BASE.length ? BASE[t] : CUSTOM.get(t - BASE.length)[0];
	}

	private static boolean belongs(int mask, int tab) {
		return tab == 0 || ((mask >> (tab - 1)) & 1) == 1;
	}

	private static int classify(Component msg, boolean fromChat) {
		String t = msg.getString();
		String low = t.toLowerCase(Locale.ROOT);
		int mask = fromChat || CHATLIKE.matcher(t).find() ? 1 : 2;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			String n = mc.player.getName().getString().toLowerCase(Locale.ROOT);
			if (!n.isEmpty() && low.contains(n) && !low.startsWith("<" + n + ">")) mask |= 4;
		}
		for (int i = 0; i < CUSTOM.size(); i++) {
			String[] c = CUSTOM.get(i);
			for (int j = 1; j < c.length; j++) {
				if (low.contains(c[j])) {
					mask |= 1 << (3 + i);
					break;
				}
			}
		}
		return mask;
	}

	private static boolean handle(Component msg, boolean fromChat) {
		if (!active()) return true;
		int mask = classify(msg, fromChat);
		LOG.add(new Msg(msg, mask));
		if (LOG.size() > 700) LOG.remove(0);
		for (int t = 1; t < tabCount(); t++) {
			if (current != 0 && t != current && belongs(mask, t)) UNREAD[t]++;
		}
		if (current == 0 || belongs(mask, current)) return true;
		AfkMode.onChat(msg.getString()); // swallowed here, so the normal chat event will not reach AFK mode
		return false;
	}

	public static void select(Minecraft mc, int tab) {
		int t = Math.floorMod(tab, tabCount());
		if (t == current) return;
		current = t;
		UNREAD[t] = 0;
		if (mc.gui == null) return;
		var chat = mc.gui.getChat();
		chat.clearMessages(false);
		int max = INSTANCE == null ? 150 : INSTANCE.keep.i();
		List<Component> out = new ArrayList<>();
		for (int i = LOG.size() - 1; i >= 0 && out.size() < max; i--) {
			if (belongs(LOG.get(i).mask(), t)) out.add(LOG.get(i).c());
		}
		for (int i = out.size() - 1; i >= 0; i--) chat.addMessage(ChatEditor.apply(out.get(i)));
	}

	public static void next(Minecraft mc) {
		select(mc, current + 1);
	}

	public static void reset() {
		LOG.clear();
		current = 0;
		java.util.Arrays.fill(UNREAD, 0);
	}

	// ---- tab bar

	private static void draw(Screen s, GuiGraphics g, int mx, int my) {
		ChatTabs m = INSTANCE;
		if (m == null || !m.enabled) return;
		try {
			Minecraft mc = Minecraft.getInstance();
			// the chat window's own getHeight() / getScale() are private, so work it out from the options like vanilla does
			double chatScale = mc.options.chatScale().get();
			int chatPx = (int) Math.round(Math.floor(mc.options.chatHeightFocused().get() * 160.0 + 20.0) * chatScale);
			int y = Math.max(2, s.height - 40 - chatPx - 13);
			boolean down = mc.mouseHandler.isLeftPressed();
			boolean click = down && !wasDown;
			wasDown = down;
			int x = 3;
			for (int t = 0; t < tabCount(); t++) {
				String label = tabName(t);
				String badge = t != current && UNREAD[t] > 0 ? " " + Math.min(99, UNREAD[t]) : "";
				int w = mc.font.width(label) + mc.font.width(badge) + 10;
				boolean sel = t == current, hov = mx >= x && mx < x + w && my >= y && my < y + 12;
				g.fill(x, y, x + w, y + 12, sel ? Theme.accent() : hov ? 0xB0303030 : 0x90000000);
				g.fill(x, y + 11, x + w, y + 12, sel ? 0xFFFFFFFF : 0x60FFFFFF);
				g.drawString(mc.font, label, x + 5, y + 2, sel ? 0xFFFFFFFF : 0xFFCCCCCC, true);
				if (!badge.isEmpty()) g.drawString(mc.font, badge, x + 5 + mc.font.width(label), y + 2, 0xFFFF6666, true);
				if (click && hov) select(mc, t);
				x += w + 2;
			}
		} catch (Throwable t) {
			dev.hudedit.core.Log.warn("chat tabs failed, turning it off: " + t);
			m.setEnabled(false);
		}
	}

	// ---- custom tabs (/nexo tabs ...)

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("nexo_chattabs.json");
	}

	private static void load() {
		try {
			if (!Files.exists(file())) return;
			JsonObject o = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
			for (var e : o.getAsJsonArray("tabs")) {
				JsonObject t = e.getAsJsonObject();
				List<String> parts = new ArrayList<>();
				parts.add(t.get("name").getAsString());
				for (var w : t.getAsJsonArray("words")) parts.add(w.getAsString().toLowerCase(Locale.ROOT));
				if (CUSTOM.size() < MAX_CUSTOM) CUSTOM.add(parts.toArray(new String[0]));
			}
		} catch (Throwable t) {
			dev.hudedit.core.Log.warn("chat tabs load: " + t);
		}
	}

	/** Re-reads the custom tabs file (after an import). */
	public static void reloadFromDisk() {
		CUSTOM.clear();
		load();
	}

	private static void save() {
		try {
			JsonArray arr = new JsonArray();
			for (String[] c : CUSTOM) {
				JsonObject t = new JsonObject();
				t.addProperty("name", c[0]);
				JsonArray w = new JsonArray();
				for (int i = 1; i < c.length; i++) w.add(c[i]);
				t.add("words", w);
				arr.add(t);
			}
			JsonObject o = new JsonObject();
			o.add("tabs", arr);
			AtomicIO.writeString(file(), o.toString());
		} catch (Throwable t) {
			dev.hudedit.core.Log.warn("chat tabs save: " + t);
		}
	}

	public static String addTab(String name, String words) {
		if (CUSTOM.size() >= MAX_CUSTOM) return "Maximum of " + MAX_CUSTOM + " custom tabs. Remove one first.";
		String[] kw = words.toLowerCase(Locale.ROOT).trim().split("\\s+");
		if (name.isBlank() || kw.length == 0 || kw[0].isEmpty()) return "Usage: /nexo tabs add <name> <keywords...>";
		for (String b : BASE) if (b.equalsIgnoreCase(name)) return "That name is already used.";
		String[] entry = new String[kw.length + 1];
		entry[0] = name;
		System.arraycopy(kw, 0, entry, 1, kw.length);
		CUSTOM.add(entry);
		save();
		return "Added tab " + name + " (messages containing: " + String.join(", ", kw) + ")";
	}

	public static String removeTab(String name) {
		for (int i = 0; i < CUSTOM.size(); i++) {
			if (CUSTOM.get(i)[0].equalsIgnoreCase(name)) {
				if (current == BASE.length + i) select(Minecraft.getInstance(), 0);
				else if (current > BASE.length + i) current--;
				CUSTOM.remove(i);
				save();
				return "Removed tab " + name;
			}
		}
		return "No custom tab named " + name;
	}

	public static List<String> list() {
		List<String> out = new ArrayList<>();
		out.add("Tabs: " + String.join(", ", BASE));
		if (CUSTOM.isEmpty()) out.add("No custom tabs. /nexo tabs add <name> <keywords...>");
		for (String[] c : CUSTOM) out.add("  " + c[0] + ": " + String.join(", ", java.util.Arrays.copyOfRange(c, 1, c.length)));
		return out;
	}
}
