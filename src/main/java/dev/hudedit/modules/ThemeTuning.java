package dev.hudedit.modules;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;

/** Sliders for the Frosted style: how see-through the glass is and how strong the accent glow is. Only the Frosted style uses them. */
public final class ThemeTuning extends Module {
	private static ThemeTuning inst;

	private final Setting.Num glass = add(new Setting.Num("glass", "Glass opacity (%)", 100f, 30f, 150f, 5f));
	private final Setting.Num glow = add(new Setting.Num("glow", "Accent glow (%)", 100f, 0f, 200f, 5f));

	public ThemeTuning() {
		super("theme_tuning", "Frosted style tuning", "Sliders for the Frosted menu style: glass opacity and accent glow. Switch off for the defaults.", Category.UTILITY, true);
		inst = this;
	}

	/** 1 = default tint. */
	public static float glass() {
		return inst == null || !inst.enabled ? 1f : inst.glass.value / 100f;
	}

	/** 1 = default glow. */
	public static float glow() {
		return inst == null || !inst.enabled ? 1f : inst.glow.value / 100f;
	}

	public static void set(Float glassPercent, Float glowPercent) {
		if (inst == null) return;
		if (glassPercent != null) inst.glass.value = glassPercent;
		if (glowPercent != null) inst.glow.value = glowPercent;
	}
}
