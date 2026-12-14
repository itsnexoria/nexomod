package dev.hudedit.modules;

import dev.hudedit.core.Module;
import dev.hudedit.core.Modes;
import dev.hudedit.core.Setting;

/**
 * Global switch for the animated HUD engine. Every HUD widget has its own entrance animation, easing, delay, opacity and
 * effect settings; this module holds the global controls: turn it off and all widgets appear instantly, change the global
 * speed, stagger widgets when you switch HUD mode, or reduce motion to plain fades.
 */
public final class HudAnim extends Module {
	private static HudAnim INSTANCE;

	private final Setting.Num speed = add(new Setting.Num("speed", "Global animation speed %", 100, 50, 200, 10));
	private final Setting.Bool stagger = add(new Setting.Bool("stagger", "Stagger widgets when the HUD mode changes", true));
	private final Setting.Bool reduce = add(new Setting.Bool("reduce", "Reduce motion (fade only, no slide / pop / float)", false));

	public HudAnim() {
		super("hud_anim", "HUD animations", "Global controls for widget animations. Off = widgets appear instantly.", Category.UTILITY, true);
		INSTANCE = this;
	}

	public static boolean on() {
		return INSTANCE == null || INSTANCE.enabled;
	}

	public static float speed() {
		return INSTANCE == null ? 1f : INSTANCE.speed.value / 100f;
	}

	public static boolean reduce() {
		return INSTANCE != null && INSTANCE.reduce.value;
	}

	/** Extra entrance delay in ms for a widget right after a HUD mode change, so widgets appear one after another. */
	public static float staggerMs(String id) {
		if (INSTANCE == null || !INSTANCE.stagger.value) return 0f;
		if (System.currentTimeMillis() - Modes.changedAt > 800) return 0f;
		return Math.floorMod(id.hashCode(), 8) * 45f;
	}
}
