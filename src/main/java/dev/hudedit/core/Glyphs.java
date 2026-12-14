package dev.hudedit.core;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Tiny 9x9 pixel icons for HUD widgets (drawn with plain fills, so they stay crisp at any text scale). */
public final class Glyphs {
	private static final int DIM = 0x55FFFFFF;
	/** RGB that replaces every glyph colour while drawing (-1 = keep the glyph's own colours). */
	private static int ov = -1;

	private Glyphs() {
	}

	public static boolean has(String id) {
		return switch (id) {
			case "ping", "fps", "coords", "clock", "memory", "cps", "speed", "light", "biome", "health_text", "armor_dur" -> true;
			default -> false;
		};
	}

	private static void r(GuiGraphics g, int x, int y, int x1, int y1, int x2, int y2, int c) {
		if (ov >= 0 && c != DIM) c = 0xFF000000 | ov;
		g.fill(x + x1, y + y1, x + x2, y + y2, c);
	}

	/** Draws the glyph for a widget id at (x, y); returns false when that widget has no glyph. */
	public static boolean draw(GuiGraphics g, String id, int x, int y, Minecraft mc) {
		return draw(g, id, x, y, mc, -1, false);
	}

	/**
	 * @param tintRgb RGB to paint the whole glyph in, or -1 to keep its own colours
	 * @param outline draw a thin black outline around it
	 */
	public static boolean draw(GuiGraphics g, String id, int x, int y, Minecraft mc, int tintRgb, boolean outline) {
		if (!has(id)) return false;
		if (outline) {
			ov = 0x000000;
			g.pose().pushMatrix();
			for (int[] d : new int[][] {{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) shape(g, id, x + d[0], y + d[1], mc);
			g.pose().popMatrix();
		}
		ov = tintRgb;
		shape(g, id, x, y, mc);
		ov = -1;
		return true;
	}

	private static boolean shape(GuiGraphics g, String id, int x, int y, Minecraft mc) {
		switch (id) {
			case "ping" -> {
				int ms = latency(mc);
				int lit = ms < 0 ? 0 : ms <= 80 ? 3 : ms <= 150 ? 2 : 1;
				int col = ms < 0 ? DIM : ms <= 80 ? 0xFF55FF55 : ms <= 150 ? 0xFFFFD84D : 0xFFFF5555;
				r(g, x, y, 0, 6, 2, 9, lit >= 1 ? col : DIM);
				r(g, x, y, 3, 3, 5, 9, lit >= 2 ? col : DIM);
				r(g, x, y, 6, 0, 8, 9, lit >= 3 ? col : DIM);
			}
			case "fps" -> {
				r(g, x, y, 0, 5, 2, 9, 0xFF6FD3FF);
				r(g, x, y, 3, 1, 5, 9, 0xFF6FD3FF);
				r(g, x, y, 6, 3, 8, 9, 0xFF6FD3FF);
			}
			case "coords" -> {
				int c = 0xFFFF6B6B;
				r(g, x, y, 3, 0, 6, 1, c);
				r(g, x, y, 2, 1, 7, 4, c);
				r(g, x, y, 3, 4, 6, 6, c);
				r(g, x, y, 4, 6, 5, 8, c);
				r(g, x, y, 4, 2, 5, 3, 0xFF7A1F1F);
			}
			case "clock" -> {
				int c = 0xFFE8E8E8;
				r(g, x, y, 2, 0, 7, 1, c);
				r(g, x, y, 2, 8, 7, 9, c);
				r(g, x, y, 0, 2, 1, 7, c);
				r(g, x, y, 8, 2, 9, 7, c);
				r(g, x, y, 1, 1, 2, 2, c);
				r(g, x, y, 7, 1, 8, 2, c);
				r(g, x, y, 1, 7, 2, 8, c);
				r(g, x, y, 7, 7, 8, 8, c);
				r(g, x, y, 4, 2, 5, 5, c);
				r(g, x, y, 4, 4, 7, 5, c);
			}
			case "memory" -> {
				int c = 0xFF7DE08A;
				r(g, x, y, 2, 1, 7, 8, c);
				r(g, x, y, 3, 2, 6, 7, 0xFF1F4D26);
				r(g, x, y, 0, 2, 2, 3, c);
				r(g, x, y, 0, 4, 2, 5, c);
				r(g, x, y, 0, 6, 2, 7, c);
				r(g, x, y, 7, 2, 9, 3, c);
				r(g, x, y, 7, 4, 9, 5, c);
				r(g, x, y, 7, 6, 9, 7, c);
			}
			case "cps" -> {
				int c = 0xFFE8E8E8;
				r(g, x, y, 2, 0, 7, 9, c);
				r(g, x, y, 4, 0, 5, 4, 0xFF555555);
				r(g, x, y, 2, 4, 7, 5, 0xFF555555);
			}
			case "speed" -> {
				int c = 0xFFFFC857;
				int[] off = {0, 1, 2, 1, 0};
				for (int i = 0; i < 5; i++) {
					r(g, x, y, off[i], 2 + i, off[i] + 2, 3 + i, c);
					r(g, x, y, off[i] + 4, 2 + i, off[i] + 6, 3 + i, c);
				}
			}
			case "light" -> {
				int c = 0xFFFFD84D;
				r(g, x, y, 3, 3, 6, 6, c);
				r(g, x, y, 4, 0, 5, 2, c);
				r(g, x, y, 4, 7, 5, 9, c);
				r(g, x, y, 0, 4, 2, 5, c);
				r(g, x, y, 7, 4, 9, 5, c);
				r(g, x, y, 1, 1, 2, 2, c);
				r(g, x, y, 7, 1, 8, 2, c);
				r(g, x, y, 1, 7, 2, 8, c);
				r(g, x, y, 7, 7, 8, 8, c);
			}
			case "biome" -> {
				int leaf = 0xFF55CC55;
				r(g, x, y, 2, 0, 7, 1, leaf);
				r(g, x, y, 1, 1, 8, 4, leaf);
				r(g, x, y, 2, 4, 7, 5, leaf);
				r(g, x, y, 4, 5, 5, 9, 0xFF8B5A2B);
			}
			case "health_text" -> {
				int c = 0xFFFF4D4D;
				r(g, x, y, 1, 1, 4, 2, c);
				r(g, x, y, 5, 1, 8, 2, c);
				r(g, x, y, 0, 2, 9, 5, c);
				r(g, x, y, 1, 5, 8, 6, c);
				r(g, x, y, 2, 6, 7, 7, c);
				r(g, x, y, 3, 7, 6, 8, c);
				r(g, x, y, 4, 8, 5, 9, c);
			}
			case "armor_dur" -> {
				int c = 0xFFB8C4D6;
				r(g, x, y, 0, 1, 3, 4, c);
				r(g, x, y, 6, 1, 9, 4, c);
				r(g, x, y, 2, 2, 7, 9, c);
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	private static int latency(Minecraft mc) {
		try {
			if (mc.player == null || mc.getConnection() == null) return -1;
			var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
			return info == null ? -1 : info.getLatency();
		} catch (Throwable t) {
			dev.hudedit.core.Log.debug("Glyphs.latency", t);
			return -1;
		}
	}
}
