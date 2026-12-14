package dev.hudedit.core;

/** One-click looks for every HUD widget. "Classic" restores each widget's original look. */
public final class Presets {
	public static final String[] NAMES = {"Classic", "Minimal", "Glass", "Neon"};
	public static int current;

	public static void apply(int i) {
		for (HudModule m : Modules.HUD) {
			m.resetAppearance();
			switch (i) {
				case 1 -> {
					m.background.value = false;
					m.shadow.value = true;
					m.textStyle.index = 0;
				}
				case 2 -> {
					m.background.value = true;
					m.bgColor.rgb = 0x101820;
					m.bgOpacity.value = 40;
					m.radius.value = 3;
					m.textColor.rgb = 0xFFFFFF;
					m.shadow.value = true;
					m.textStyle.index = 0;
				}
				case 3 -> {
					m.background.value = true;
					m.bgColor.rgb = 0x05050F;
					m.bgOpacity.value = 75;
					m.radius.value = 2;
					m.textColor.rgb = 0x55FFFF;
					m.textColor2.rgb = 0xFF55FF;
					m.textStyle.index = 3;
					m.shadow.value = false;
				}
				default -> {}
			}
		}
	}

	public static String next() {
		current = (current + 1) % NAMES.length;
		apply(current);
		return NAMES[current];
	}

	private Presets() {}
}
