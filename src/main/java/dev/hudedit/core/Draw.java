package dev.hudedit.core;

import net.minecraft.client.gui.GuiGraphics;

public final class Draw {
	/** Filled rect with corners cut by radius r (0-4). */
	public static void rounded(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int color) {
		if (r <= 0 || x2 - x1 < 2 * r + 1 || y2 - y1 < 2 * r + 1) {
			g.fill(x1, y1, x2, y2, color);
			return;
		}
		g.fill(x1, y1 + r, x2, y2 - r, color);
		for (int i = 0; i < r; i++) {
			int inset = r - i;
			g.fill(x1 + inset, y1 + i, x2 - inset, y1 + i + 1, color);
			g.fill(x1 + inset, y2 - i - 1, x2 - inset, y2 - i, color);
		}
	}

	private static int a(int argb, float k) {
		int al = Math.min(255, Math.max(0, Math.round((argb >>> 24) * k)));
		return (al << 24) | (argb & 0xFFFFFF);
	}

	/**
	 * Frosted-glass finish drawn on top of a plate of size w x h (origin 0,0): a light veil fading down from the top edge,
	 * a bright rim on the top and left, a faint one on the bottom and right, and a soft shadow line at the very bottom.
	 */
	public static void glassFinish(GuiGraphics g, int x1, int y1, int x2, int y2, int r, float k) {
		int w = x2 - x1, h = y2 - y1;
		if (w < 6 || h < 6) return;
		int veil = Math.min(h / 2, 44);
		for (int i = 0; i < veil; i += 2) { // 2 px strips, fading out
			float f = 1f - i / (float) veil;
			g.fill(x1 + 1, y1 + 1 + i, x2 - 1, y1 + 3 + i, a(0xFFFFFFFF, 0.16f * f * f * k));
		}
		int rr = Math.max(1, r);
		int ac = Theme.accent() & 0xFFFFFF, rim = 0xFF000000 | (((ac >> 16 & 0xFF) + 3 * 255) / 4 << 16) | (((ac >> 8 & 0xFF) + 3 * 255) / 4 << 8) | ((ac & 0xFF) + 3 * 255) / 4; // white with a touch of accent
		g.fill(x1 + rr, y1, x2 - rr, y1 + 1, a(rim, 0.60f * k));             // top rim
		g.fill(x1, y1 + rr, x1 + 1, y2 - rr, a(rim, 0.42f * k));             // left rim
		g.fill(x2 - 1, y1 + rr, x2, y2 - rr, a(0xFFFFFFFF, 0.18f * k));      // right rim
		g.fill(x1 + rr, y2 - 1, x2 - rr, y2, a(0xFFFFFFFF, 0.14f * k));      // bottom rim
		g.fill(x1 + rr, y2 - 2, x2 - rr, y2 - 1, a(0xFF000000, 0.18f * k));  // shadow under the glass edge
	}

	/** Soft coloured halo around a box: stacked, slightly larger translucent plates, strongest next to the box. */
	public static void glow(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int rgb, float k) {
		int al = Math.round(10 * k * dev.hudedit.modules.ThemeTuning.glow());
		if (al <= 0) return;
		int col = (al << 24) | (rgb & 0xFFFFFF);
		for (int i = 7; i >= 1; i--) rounded(g, x1 - i, y1 - i, x2 + i, y2 + i, Math.min(r + i, 6), col);
	}

	/** A frosted panel: shadow, an accent-coloured glow, the tinted rounded plate and the glass finish. */
	public static void glass(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int tintArgb) {
		rounded(g, x1 - 2, y1 - 1, x2 + 2, y2 + 3, r + 2, 0x16000000);
		rounded(g, x1 - 1, y1, x2 + 1, y2 + 2, r + 1, 0x22000000);
		glow(g, x1, y1, x2, y2, r, Theme.accent(), 1f);
		rounded(g, x1, y1, x2, y2, r, tintArgb);
		glassFinish(g, x1, y1, x2, y2, r, 1f);
	}

	/** Full-screen backdrop of the panel-less screens (frosted: a dark wash over the blurred game). */
	public static void screenBack(GuiGraphics g, int w, int h) {
		g.fill(0, 0, w, h, Theme.frosted() ? 0x70101824 : 0xF0101014);
	}

	/** The 24 px title bar at the top of a full-screen menu, with the accent line (and in the frosted style glass + glow) under it. */
	public static void headerBar(GuiGraphics g, int w) {
		g.fill(0, 0, w, 24, Theme.head());
		if (Theme.frosted()) {
			glassFinish(g, 0, 0, w, 24, 0, 0.9f);
			g.fill(0, 24, w, 25, 0xCC000000 | (Theme.accent() & 0xFFFFFF));
			for (int i = 0; i < 6; i++) g.fill(0, 25 + i, w, 26 + i, ((0x1E - i * 5) << 24) | (Theme.accent() & 0xFFFFFF));
		} else {
			g.fill(0, 24, w, 25, Theme.accent());
		}
	}

	/** Panel for the menu screens: frosted in the Frosted style, a plain fill otherwise. */
	public static void panel(GuiGraphics g, int x1, int y1, int x2, int y2) {
		if (Theme.frosted()) glass(g, x1, y1, x2, y2, 4, Theme.body());
		else g.fill(x1, y1, x2, y2, Theme.body());
	}

	public static void outline(GuiGraphics g, int x, int y, int w, int h, int c) {
		g.fill(x, y, x + w, y + 1, c);
		g.fill(x, y + h - 1, x + w, y + h, c);
		g.fill(x, y, x + 1, y + h, c);
		g.fill(x + w - 1, y, x + w, y + h, c);
	}

	public static String time(int ticks) {
		int s = Math.max(0, ticks / 20);
		return Fmt.mmss(s);
	}

	private Draw() {}
}
