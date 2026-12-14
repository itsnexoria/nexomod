package dev.hudedit.modules;

import dev.hudedit.core.HudModule;
import dev.hudedit.core.Setting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public final class Keystrokes extends HudModule {
	private static final int K = 18, GAP = 2;

	private final Setting.Bool mouse = add(new Setting.Bool("mouse", "Show mouse buttons", true));
	private final Setting.Bool cps = add(new Setting.Bool("cps", "Show CPS on mouse", true));
	private final Setting.Bool space = add(new Setting.Bool("space", "Show space bar", true));
	private final Setting.Color pressed = add(new Setting.Color("pressed", "Pressed color", 0xFFFFFF));

	public Keystrokes() {
		super("keystrokes", "Keystrokes", "WASD, jump and mouse overlay.", Anchor.BL, 6, -6, false);
		background.value = false;
	}

	@Override
	protected int contentW(Minecraft mc) {
		return 3 * K + 2 * GAP;
	}

	@Override
	protected int contentH(Minecraft mc) {
		int h = 2 * K + GAP;
		if (space.value) h += GAP + 10;
		if (mouse.value) h += GAP + K;
		return h;
	}

	@Override
	protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
		Cps.poll(mc);
		var o = mc.options;
		int step = K + GAP;
		key(g, mc, x + step, y, K, K, "W", o.keyUp);
		key(g, mc, x, y + step, K, K, "A", o.keyLeft);
		key(g, mc, x + step, y + step, K, K, "S", o.keyDown);
		key(g, mc, x + 2 * step, y + step, K, K, "D", o.keyRight);
		int cy = y + 2 * step;
		if (space.value) {
			key(g, mc, x, cy, 3 * K + 2 * GAP, 10, "-----", o.keyJump);
			cy += 10 + GAP;
		}
		if (mouse.value) {
			int w = (3 * K + 2 * GAP - GAP) / 2;
			key(g, mc, x, cy, w, K, cps.value ? "LMB " + Cps.left() : "LMB", o.keyAttack);
			key(g, mc, x + w + GAP, cy, w, K, cps.value ? "RMB " + Cps.right() : "RMB", o.keyUse);
		}
	}

	private void key(GuiGraphics g, Minecraft mc, int x, int y, int w, int h, String label, KeyMapping k) {
		boolean down = k.isDown();
		int fill = down ? pressed.argb(0xA0) : 0x60000000;
		Draw2.box(g, x, y, w, h, fill, radius.i());
		int color = down ? 0xFF000000 : textColor.argb(255);
		g.drawString(mc.font, label, x + (w - mc.font.width(label)) / 2, y + (h - 8) / 2 + (h < 12 ? -1 : 0), color, false);
	}

	/** Small local helper to avoid exposing Draw.rounded semantics here. */
	private static final class Draw2 {
		static void box(GuiGraphics g, int x, int y, int w, int h, int color, int r) {
			dev.hudedit.core.Draw.rounded(g, x, y, x + w, y + h, r, color);
		}
	}
}
