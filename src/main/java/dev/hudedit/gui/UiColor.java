package dev.hudedit.gui;

/** Small colour helpers shared by the menu screens. */
final class UiColor {
	private UiColor() {
	}

	/** The rgb part of a colour with a new alpha. */
	static int alpha(int rgb, int a) {
		return (a << 24) | (rgb & 0xFFFFFF);
	}

	/** Linear blend of two ARGB colours (t = 0 gives a, t = 1 gives b). */
	static int lerp(int a, int b, float t) {
		int r = 0;
		for (int s = 24; s >= 0; s -= 8) {
			int ca = (a >> s) & 255, cb = (b >> s) & 255;
			r |= (Math.round(ca + (cb - ca) * t) & 255) << s;
		}
		return r;
	}
}
