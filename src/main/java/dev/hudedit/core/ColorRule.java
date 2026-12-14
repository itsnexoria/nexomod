package dev.hudedit.core;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Value-based colouring for widgets: orange when a value gets bad, red when it gets worse. */
public final class ColorRule {
	public static final int WARN = 0xFFAA00;
	public static final int BAD = 0xFF5555;
	private static final Pattern NUM = Pattern.compile("-?\\d+(?:\\.\\d+)?");

	private ColorRule() {
	}

	/**
	 * @param mode 0 off, 1 higher is better (FPS, health), 2 lower is better (ping)
	 * @return an RGB tint, or 0 for "keep the normal colour"
	 */
	public static int tint(int mode, float warn, float bad, float v) {
		if (mode == 1) return v <= bad ? BAD : v <= warn ? WARN : 0;
		if (mode == 2) return v >= bad ? BAD : v >= warn ? WARN : 0;
		return 0;
	}

	/** First number found in the text, or NaN. */
	public static float firstNumber(String s) {
		if (s == null) return Float.NaN;
		Matcher m = NUM.matcher(s);
		if (!m.find()) return Float.NaN;
		try {
			return Float.parseFloat(m.group());
		} catch (NumberFormatException e) {
			return Float.NaN;
		}
	}
}
