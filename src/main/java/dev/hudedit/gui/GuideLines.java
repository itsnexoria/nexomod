package dev.hudedit.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Draws one measured line of the layout editor (end ticks and a pixel label). */
final class GuideLines {
	private GuideLines() {
	}

	static void draw(GuiGraphics g, Font font, EditorGuides.Seg s, int line, int text) {
		int x1 = Math.min(s.x1(), s.x2()), x2 = Math.max(s.x1(), s.x2()), y1 = Math.min(s.y1(), s.y2()), y2 = Math.max(s.y1(), s.y2());
		g.fill(x1, y1, x2 + 1, y2 + 1, line);
		boolean horiz = s.y1() == s.y2();
		if (horiz) { // end ticks
			g.fill(x1, y1 - 2, x1 + 1, y1 + 3, line);
			g.fill(x2, y1 - 2, x2 + 1, y1 + 3, line);
		} else {
			g.fill(x1 - 2, y1, x1 + 3, y1 + 1, line);
			g.fill(x1 - 2, y2, x1 + 3, y2 + 1, line);
		}
		String label = Integer.toString(s.len());
		int lw = font.width(label);
		int lx = horiz ? (x1 + x2 - lw) / 2 : x1 + 4, ly = horiz ? y1 - 11 : (y1 + y2 - 8) / 2;
		if (s.len() < lw + 4 && horiz) return; // too short for a label
		g.fill(lx - 1, ly - 1, lx + lw + 1, ly + 9, 0xB0000000);
		g.drawString(font, label, lx, ly, text, false);
	}
}
