package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.List;

import dev.hudedit.core.Module;
import dev.hudedit.core.OptionBackup;
import dev.hudedit.core.Setting;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.server.level.ParticleStatus;

/** One-switch FPS optimizer. Lowers costly vanilla options and restores your originals when turned off. */
public final class FpsBoost extends Module {
	private final Setting.Choice level = add(new Setting.Choice("level", "Level", 1, "Balanced", "Max FPS"));
	private final Setting.Bool unlimited = add(new Setting.Bool("unlimited", "Uncap frame rate + no VSync", true));
	private final Setting.Bool idle = add(new Setting.Bool("idle", "30 FPS when window unfocused", true));
	private final Setting.Bool auto = add(new Setting.Bool("auto", "Auto level by FPS (Max when slow)", false));
	private final Setting.Num cap = add(new Setting.Num("cap", "Frame cap when uncapping (260 = unlimited)", 120, 30, 260, 10));
	private final Setting.Bool menuCap = add(new Setting.Bool("menucap", "60 FPS cap while a menu / inventory is open", true));
	private final Setting.Bool autoGc = add(new Setting.Bool("autogc2", "Force a full memory cleanup when >92% used (can freeze the game, leave off)", false));

	private final List<Runnable> restore = new ArrayList<>();
	private int applied = -1, ticks;
	private boolean idleOn;
	private float ema = -1f;
	private int autoTicks, highTicks;
	private int idleSaved;

	public FpsBoost() {
		super("fps_boost", "FPS boost", "Lowers costly options for max FPS. Your settings return when off.", Category.UTILITY, false);
	}

	private <T> void set(String key, OptionInstance<T> o, T v) {
		T old = o.get();
		if (old.equals(v)) return;
		OptionBackup.put("fps:" + key, old);
		restore.add(() -> o.set(old));
		o.set(v);
	}

	private void revert() {
		for (int i = restore.size() - 1; i >= 0; i--) {
			try {
				restore.get(i).run();
			} catch (Throwable quiet) {
				dev.hudedit.core.Log.debug("FpsBoost.revert", quiet);
			}
		}
		restore.clear();
		OptionBackup.dropAll("fps:");
		applied = -1;
	}

	private void apply(Minecraft mc) {
		revert();
		var o = mc.options;
		boolean max = level.index == 1;
		set("renderDistance", o.renderDistance(), Math.min(o.renderDistance().get(), max ? 8 : 12));
		set("simulationDistance", o.simulationDistance(), Math.min(o.simulationDistance().get(), max ? 5 : 8));
		set("particles", o.particles(), max ? ParticleStatus.MINIMAL : ParticleStatus.DECREASED);
		set("cloudStatus", o.cloudStatus(), CloudStatus.OFF);
		set("entityShadows", o.entityShadows(), false);
		set("biomeBlendRadius", o.biomeBlendRadius(), max ? 0 : 1);
		set("entityDistanceScaling", o.entityDistanceScaling(), max ? 0.5 : 0.75);
		if (max) set("ambientOcclusion", o.ambientOcclusion(), false);
		if (unlimited.value) {
			set("framerateLimit", o.framerateLimit(), cap.i());
			set("enableVsync", o.enableVsync(), false);
		}
		applied = wantKey();
	}

	private int wantKey() {
		return (level.index * 2 + (unlimited.value ? 1 : 0)) * 1000 + cap.i();
	}

	@Override
	public void onEnable() {
		applied = -1;
	}

	@Override
	public void onDisable() {
		Minecraft mc = Minecraft.getInstance();
		if (idleOn) {
			mc.options.framerateLimit().set(idleSaved);
			OptionBackup.drop("fpsidle:framerateLimit");
			idleOn = false;
		}
		revert();
	}

	/** Hands the FPS cap back so AFK mode never records a temporary menu/idle cap as the original. */
	public void releaseIdle(Minecraft mc) {
		if (!idleOn) return;
		mc.options.framerateLimit().set(idleSaved);
		OptionBackup.drop("fpsidle:framerateLimit");
		idleOn = false;
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (auto.value && !idleOn && mc.isWindowActive()) {
			float fps = mc.getFps();
			ema = ema < 0 ? fps : ema + (fps - ema) * 0.02f;
			if (++autoTicks % 20 == 0) {
				if (ema < 35f && level.index == 0) {
					level.index = 1;
					highTicks = 0;
					Toasts.push(mc, "FPS boost: Max FPS (avg " + Math.round(ema) + " FPS)");
				} else if (ema > 110f && level.index == 1) {
					if (++highTicks >= 15) {
						level.index = 0;
						highTicks = 0;
						Toasts.push(mc, "FPS boost: Balanced (avg " + Math.round(ema) + " FPS)");
					}
				} else {
					highTicks = 0;
				}
			}
		}
		int want = wantKey();
		if (applied != want && !idleOn) apply(mc);
		if (AfkMode.INSTANCE != null && AfkMode.INSTANCE.enabled) { // AFK mode owns the FPS cap while it is on
			if (idleOn) {
				idleOn = false;
				OptionBackup.drop("fpsidle:framerateLimit");
			}
			return;
		}
		int base = idleOn ? idleSaved : mc.options.framerateLimit().get();
		int lowTarget = 0;
		if (idle.value && !mc.isWindowActive()) lowTarget = 30;
		else if (menuCap.value && mc.screen != null && mc.level != null && base > 60) lowTarget = 60;
		if (lowTarget > 0) {
			if (!idleOn) {
				idleSaved = mc.options.framerateLimit().get();
				OptionBackup.put("fpsidle:framerateLimit", idleSaved);
				idleOn = true;
			}
			if (mc.options.framerateLimit().get() != lowTarget) mc.options.framerateLimit().set(lowTarget);
		} else if (idleOn) {
			mc.options.framerateLimit().set(idleSaved);
			OptionBackup.drop("fpsidle:framerateLimit");
			idleOn = false;
		}
		if (autoGc.value && ++ticks % 1200 == 0) {
			Runtime r = Runtime.getRuntime();
			if ((r.totalMemory() - r.freeMemory()) > r.maxMemory() * 0.92) System.gc();
		}
	}

	public static String gc() {
		Runtime r = Runtime.getRuntime();
		long before = r.totalMemory() - r.freeMemory();
		System.gc();
		long after = r.totalMemory() - r.freeMemory();
		return "Freed " + Math.max(0, (before - after) >> 20) + " MB";
	}
}
