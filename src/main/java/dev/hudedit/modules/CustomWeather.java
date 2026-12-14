package dev.hudedit.modules;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;

/** Change how rain, snow and thunder look for you only: always clear, always raining, or weaker / stronger weather. */
public final class CustomWeather extends Module {
	private static CustomWeather INSTANCE;

	private final Setting.Choice mode = add(new Setting.Choice("mode", "Weather", 0, "Server weather", "Always clear", "Always rain", "Always thunder"));
	private final Setting.Num rain = add(new Setting.Num("rain", "Rain / snow strength %", 100, 0, 100, 5));
	private final Setting.Num thunder = add(new Setting.Num("thunder", "Thunder / dark sky strength %", 100, 0, 100, 5));

	public CustomWeather() {
		super("custom_weather", "Custom weather", "Change how rain, snow and thunder look for you only.", Category.UTILITY, false);
		INSTANCE = this;
	}

	/** New rain level (0..1), or null to leave it alone. Called from the weather mixin. */
	public static Float rain(float orig) {
		CustomWeather m = INSTANCE;
		if (m == null || !m.enabled) return null;
		float k = m.rain.value / 100f;
		return switch (m.mode.index) {
			case 1 -> 0f;
			case 2, 3 -> k;
			default -> Math.max(0f, Math.min(1f, orig * k));
		};
	}

	public static Float thunder(float orig) {
		CustomWeather m = INSTANCE;
		if (m == null || !m.enabled) return null;
		float k = m.thunder.value / 100f;
		return switch (m.mode.index) {
			case 1, 2 -> 0f;
			case 3 -> k;
			default -> Math.max(0f, Math.min(1f, orig * k));
		};
	}
}
