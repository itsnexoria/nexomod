package dev.hudedit.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Text drawn at the menu's own scale (1x in small windows, 1.25x when there is room), with the sizing helpers the layout needs. */
final class MenuText {
	Font font;
	float scale = 1f;

	/** Height of one line of text. */
	int th() {
		return Math.round(8 * scale);
	}

	int tw(String s) {
		return Math.round(font.width(s) * scale);
	}

	void text(GuiGraphics g, String s, int x, int y, int color, boolean shadow) {
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(x, y);
		pose.scale(scale, scale);
		g.drawString(font, s, 0, 0, color, shadow);
		pose.popMatrix();
	}

	/** Top y of a line of text that is vertically centred in a band. */
	int ty(int top, int h) {
		return top + (h - th() + 1) / 2;
	}

	/** Shortens the text with "..." so it is at most max pixels wide. */
	String fit(String s, int max) {
		if (tw(s) <= max) return s;
		return font.plainSubstrByWidth(s, Math.max(0, Math.round((max - tw("...")) / scale))) + "...";
	}
}
