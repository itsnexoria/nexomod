package dev.hudedit.gui;

import static dev.hudedit.gui.UiColor.alpha;

import java.util.ArrayList;
import java.util.List;

import dev.hudedit.core.Draw;
import dev.hudedit.core.HudModule;
import dev.hudedit.core.Module;
import dev.hudedit.core.Modules;
import dev.hudedit.core.Setting;
import dev.hudedit.core.Theme;
import dev.hudedit.core.Tr;
import dev.hudedit.core.VanillaHud;
import net.minecraft.client.gui.GuiGraphics;

/** The rows of a module's settings pane in the menu: which rows a module has, and how each kind is drawn. */
final class SettingsRows {
	/** kind: 1 setting, 2 reset position, 3 keybind, 4 reset settings */
	record Row(int kind, Setting s, int y, int h) {}

	private final MenuText ui;

	SettingsRows(MenuText ui) {
		this.ui = ui;
	}

	static List<Row> rows(Module m, int srowH, int crowH) {
		List<Row> out = new ArrayList<>();
		int y = 0;
		for (Setting s : m.settings) {
			int h = s instanceof Setting.Color ? crowH : srowH;
			out.add(new Row(1, s, y, h));
			y += h;
		}
		if (Modules.KEYS.get(m.id) != null) {
			out.add(new Row(3, null, y, srowH));
			y += srowH;
		}
		if (m instanceof HudModule || m instanceof VanillaHud) {
			out.add(new Row(2, null, y, srowH));
			y += srowH;
		}
		if (!m.settings.isEmpty()) {
			out.add(new Row(4, null, y, srowH));
		}
		return out;
	}

	static int contentH(List<Row> rows) {
		return rows.isEmpty() ? 0 : rows.get(rows.size() - 1).y() + rows.get(rows.size() - 1).h();
	}

	/** Width of one colour swatch cell for a pane of this width. */
	static int swatchPitch(int bw) {
		return Math.max(10, Math.min(17, bw / Setting.Color.PALETTE.length));
	}

	void draw(GuiGraphics g, Module m, Row r, int y, boolean hov, int bx, int bw, boolean listeningThis) {
		int h = r.h();
		if (r.kind() == 3) {
			var km = Modules.KEYS.get(m.id);
			String k = listeningThis ? "press a key..." : km.isUnbound() ? "None" : km.getTranslatedKeyMessage().getString();
			Draw.rounded(g, bx, y + 1, bx + bw, y + h - 1, 2, hov ? 0x80336699 : 0x50224466);
			ui.text(g, ui.fit("Toggle key: " + k + "  (click, then press a key)", bw - 12), bx + 6, ui.ty(y, h), 0xFFFFFFFF, false);
			return;
		}
		if (r.kind() == 4 || r.kind() == 2) {
			Draw.rounded(g, bx, y + 1, bx + bw, y + h - 1, 2, hov ? 0xA0AA4444 : 0x70662222);
			ui.text(g, ui.fit(r.kind() == 4 ? "Reset settings to defaults" : "Reset position & scale", bw - 12), bx + 6, ui.ty(y, h), 0xFFFFFFFF, false);
			return;
		}
		Setting s = r.s();
		if (s instanceof Setting.Bool b) {
			g.fill(bx, y, bx + bw, y + h - 1, hov ? Theme.rowHover() : 0x00000000);
			ui.text(g, ui.fit(Tr.label(m, b), bw - 40), bx + 4, ui.ty(y, h - 1), Theme.text(), false);
			int cx = bx + bw - 30, cyy = y + (h - 1 - 14) / 2;
			Draw.rounded(g, cx, cyy, cx + 26, cyy + 14, 3, 0xFF000000);
			Draw.rounded(g, cx + 1, cyy + 1, cx + 25, cyy + 13, 3, b.value ? Theme.accent() : 0xFF3A3638);
			int kx = cx + 2 + (b.value ? 12 : 0);
			Draw.rounded(g, kx, cyy + 2, kx + 10, cyy + 12, 2, 0xFFFFFFFF);
		} else if (s instanceof Setting.Num n) {
			float t = (n.value - n.min) / (n.max - n.min);
			Draw.rounded(g, bx, y + 1, bx + bw, y + h - 1, 2, 0xFF1C1A1B);
			Draw.rounded(g, bx, y + 1, bx + Math.max(4, Math.round(bw * t)), y + h - 1, 2, alpha(Theme.accent(), 0xE0));
			String txt = Tr.label(m, n) + ": " + (n.step < 1 ? dev.hudedit.core.Fmt.f1(n.value) : String.valueOf(n.i()));
			ui.text(g, ui.fit(txt, bw - 10), bx + 6, ui.ty(y, h), 0xFFFFFFFF, true);
		} else if (s instanceof Setting.Choice c) {
			String cv = c.get();
			int vw = Math.min(ui.tw(cv), bw / 2);
			Draw.rounded(g, bx, y + 1, bx + bw, y + h - 1, 2, hov ? Theme.rowHover() : 0x30000000);
			ui.text(g, ui.fit(Tr.label(m, c), bw - vw - 18), bx + 6, ui.ty(y, h), Theme.text(), false);
			ui.text(g, ui.fit(cv, vw), bx + bw - 6 - vw, ui.ty(y, h), Theme.accent(), false);
		} else if (s instanceof Setting.Color c) {
			ui.text(g, ui.fit(Tr.label(m, c), bw - 6), bx + 4, y + 2, Theme.text(), false);
			int pitch = swatchPitch(bw), size = pitch - 2, sy = y + h - size - 4;
			for (int i = 0; i < Setting.Color.PALETTE.length; i++) {
				int sx = bx + i * pitch;
				boolean sel = (Setting.Color.PALETTE[i] & 0xFFFFFF) == c.rgb;
				g.fill(sx, sy, sx + size, sy + size, sel ? 0xFFFFFFFF : 0xFF000000);
				g.fill(sx + 1, sy + 1, sx + size - 1, sy + size - 1, Setting.Color.PALETTE[i]);
			}
		}
		// a reset arrow in the right margin, only while the value is not the default
		if (s != null && !s.isDefault()) ui.text(g, "\u21BA", bx + bw + 4, s instanceof Setting.Color ? y + 2 : ui.ty(y, h - 1), Theme.accent(), false);
	}
}
