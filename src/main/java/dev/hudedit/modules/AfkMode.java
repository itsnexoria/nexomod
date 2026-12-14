package dev.hudedit.modules;

import dev.hudedit.core.AtomicIO;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * AFK mode: caps FPS and mutes the game while you are away, and wakes you (restores everything and sounds an
 * alarm) when a player comes near, you are hurt, or someone says your name. Never saved as "on", and your
 * original FPS cap / volume are backed up on disk so a crash can't leave them changed.
 */
public final class AfkMode extends Module {
	public static AfkMode INSTANCE;
	private static final Path BACKUP = FabricLoader.getInstance().getConfigDir().resolve("nexo_afk_backup.json");
	private static boolean checked;
	private static int alarmLeft;

	private final Setting.Num fps = add(new Setting.Num("fps", "FPS cap while AFK", 10, 10, 60, 10));
	private final Setting.Bool mute = add(new Setting.Bool("mute", "Mute the game", true));
	private final Setting.Num range = add(new Setting.Num("range", "Wake when a player is within (blocks)", 24, 8, 64, 8));
	private final Setting.Bool wakeNear = add(new Setting.Bool("wakenear", "Wake on nearby players", true));
	private final Setting.Bool wakeHurt = add(new Setting.Bool("wakehurt", "Wake when hurt", true));
	private final Setting.Num wakeLow = add(new Setting.Num("wakelow", "Wake when health is at or below (0 = off)", 10f, 0f, 20f, 1f));
	private final Setting.Bool wakeMob = add(new Setting.Bool("wakemob", "Wake when a hostile mob gets close", true));
	private final Setting.Bool wakeChat = add(new Setting.Bool("wakechat", "Wake when someone says your name", true));
	private final Setting.Bool alarm = add(new Setting.Bool("alarm", "Alarm sound on wake", true));

	private float lastHealth;

	public AfkMode() {
		super("afk_mode", "AFK mode", "Low FPS + muted while away. Wakes you when a player comes near, you get hurt or someone says your name.",
			Category.UTILITY, false);
		INSTANCE = this;
	}

	/** Plays the wake alarm sound (also used by Safety alerts, so it works with AFK mode off). */
	public static void ring() {
		alarmLeft = 4;
	}

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
			if (!overlay) onChat(msg.getString());
		});
		ClientReceiveMessageEvents.CHAT.register((msg, signed, sender, params, ts) -> onChat(msg.getString()));
	}

	/** Also called by Chat tools, which swallows player chat and re-adds it (so the CHAT event never fires). */
	public static void onChat(String text) {
		AfkMode m = INSTANCE;
		Minecraft mc = Minecraft.getInstance();
		if (m == null || !m.enabled || !m.wakeChat.value || mc.player == null) return;
		String name = mc.player.getName().getString().toLowerCase(java.util.Locale.ROOT);
		String low = text.toLowerCase(java.util.Locale.ROOT);
		boolean own = low.startsWith("<" + name + ">") || low.startsWith(name + ":") || low.startsWith(name + " >");
		boolean whole = java.util.regex.Pattern.compile("(?<![a-z0-9_])" + java.util.regex.Pattern.quote(name) + "(?![a-z0-9_])").matcher(low).find();
		if (whole && !own) {
			mc.execute(() -> m.wake(mc, "Someone mentioned you in chat"));
		}
	}

	/** Never saved as on: starting the game must not mute it or cap FPS. */
	@Override
	public void save(JsonObject o) {
		super.save(o);
		o.addProperty("enabled", false);
	}

	@Override
	public void onEnable() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) {
			enabled = false;
			return;
		}
		if (dev.hudedit.core.Modules.byId("fps_boost") instanceof FpsBoost fb) fb.releaseIdle(mc);
		int savedFps = mc.options.framerateLimit().get();
		double savedVol = mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).get();
		try (Writer w = AtomicIO.writer(BACKUP)) {
			JsonObject o = new JsonObject();
			o.addProperty("fps", savedFps);
			o.addProperty("vol", savedVol);
			new Gson().toJson(o, w);
		} catch (Exception e) {
			dev.hudedit.core.Log.warn("afk backup failed: " + e);
		}
		mc.options.framerateLimit().set(Math.max(10, (fps.i() / 10) * 10));
		if (mute.value) mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
		lastHealth = mc.player.getHealth();
		Toasts.push(mc, "AFK mode on: " + fps.i() + " FPS" + (mute.value ? ", muted" : ""));
	}

	@Override
	public void onDisable() {
		restore(Minecraft.getInstance());
	}

	private static void restore(Minecraft mc) {
		if (!Files.exists(BACKUP)) return;
		try (Reader r = Files.newBufferedReader(BACKUP)) {
			JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
			mc.options.framerateLimit().set(o.get("fps").getAsInt());
			mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(o.get("vol").getAsDouble());
		} catch (Exception e) {
			dev.hudedit.core.Log.warn("afk restore failed: " + e);
		}
		try {
			Files.deleteIfExists(BACKUP);
		} catch (Exception quiet) {
			dev.hudedit.core.Log.debug("AfkMode.restore", quiet);
		}
	}

	private void wake(Minecraft mc, String why) {
		if (!enabled) return;
		setEnabled(false);
		Toasts.push(mc, "AFK ALERT: " + why);
		if (alarm.value) alarmLeft = 4;
	}

	/** Runs every tick even when the module is off: crash recovery on first tick, and the alarm sound. */
	public static void alarmTick(Minecraft mc) {
		if (!checked) {
			checked = true;
			restore(mc);
		}
		if (alarmLeft > 0 && mc.player != null && mc.player.tickCount % 6 == 0) {
			alarmLeft--;
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 1.8f));
		}
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) {
			setEnabled(false);
			return;
		}
		if (wakeLow.i() > 0 && mc.player.getHealth() <= wakeLow.i()) {
			wake(mc, "Health is low (" + Math.round(mc.player.getHealth()) + ")");
			return;
		}
		if (wakeMob.value && mc.player.tickCount % 10 == 0) {
			for (var e : mc.level.entitiesForRendering()) {
				if (e instanceof net.minecraft.world.entity.monster.Monster mob && mob.isAlive() && mob.distanceTo(mc.player) < 8f) {
					wake(mc, "A hostile mob is close (" + mob.getName().getString() + ")");
					return;
				}
			}
		}
		if (wakeHurt.value && mc.player.getHealth() < lastHealth - 0.01f) {
			wake(mc, "You took damage");
			return;
		}
		lastHealth = mc.player.getHealth();
		if (wakeNear.value) {
			for (AbstractClientPlayer o : mc.level.players()) {
				if (o == mc.player) continue;
				PlayerTags.Tag tg = PlayerTags.tag(o.getName().getString());
				if (tg != null && "friend".equals(tg.type)) continue;
				float d = o.distanceTo(mc.player);
				if (d <= range.value) {
					wake(mc, o.getName().getString() + " is " + Math.round(d) + " blocks away");
					return;
				}
			}
		}
	}
}
