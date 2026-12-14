package dev.hudedit.gui;

import static dev.hudedit.gui.UiColor.alpha;
import static dev.hudedit.gui.UiColor.lerp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import com.mojang.blaze3d.platform.InputConstants;

import dev.hudedit.core.Draw;
import dev.hudedit.core.Module;
import dev.hudedit.core.MenuUndo;
import dev.hudedit.core.Modules;
import dev.hudedit.core.Presets;
import dev.hudedit.core.Setting;
import dev.hudedit.core.SettingsBundle;
import dev.hudedit.core.Theme;
import dev.hudedit.core.Tr;
import dev.hudedit.gui.SettingsRows.Row;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Sidebar (tabs) + module list + settings pane. Click a module name to open its settings, click its switch to toggle it. */
public final class ClickGuiScreen extends Screen {
	private static final int HEAD = 38, FOOT = 52, PAD = 10, SWP = 15, SWS = 11; // header height, footer height, pane padding, accent swatch pitch / size


	private static Module.Category tab = Module.Category.HUD;
	private static Module selected;
	private static int listScroll, setScroll, profile = 1;
	private static String query = "";
	private static final Map<Module, Float> ANIM = new HashMap<>();

	private EditBox search;
	private String status = "";
	private long resetArmedAt;
	private int px, py, pw, ph, cy0, cy1, setX, setW;
	// layout, picked in init() from the window size: roomy windows get bigger text and taller rows
	private int side, listW, rowH, srowH, crowH, tabH, tabStep, tsz, swX0;
	private final MenuText ui = new MenuText();
	private final SettingsRows settingsRows = new SettingsRows(ui);
	private Setting.Num dragNum;
	private int dragNumX, dragNumW;
	private Module listening;
	private Module tipModule;

	private final Screen parent;

	public ClickGuiScreen() {
		this(null);
	}

	/** @param parent the screen to go back to when this one closes (Mod Menu passes its list), or null to return to the game */
	public ClickGuiScreen(Screen parent) {
		super(Component.literal("Nexo Mod"));
		this.parent = parent;
	}

	@Override
	public void onClose() {
		if (parent != null && minecraft != null) minecraft.setScreen(parent);
		else super.onClose();
	}

	@Override
	protected void init() {
		pw = Math.min(width - 16, 780);
		ph = Math.min(height - 12, 460);
		boolean roomy = pw >= 620 && ph >= 330;
		ui.font = font;
		ui.scale = roomy ? 1.25f : 1f;
		side = roomy ? 136 : 104;
		listW = roomy ? 204 : 150;
		rowH = roomy ? 26 : 19;
		srowH = roomy ? 23 : 16;
		crowH = roomy ? 42 : 30;
		tsz = roomy ? 20 : 18;
		px = (width - pw) / 2;
		py = (height - ph) / 2;
		cy0 = py + HEAD;
		cy1 = py + ph - FOOT;
		setX = px + side + listW;
		setW = pw - side - listW;
		int count = TABS.length + 4;
		int avail = (cy1 - cy0) - 6 - 6 - tsz - 12;
		tabH = Math.max(15, Math.min(roomy ? 24 : 18, avail / count - 3));
		tabStep = tabH + 3;
		swX0 = px + 14 + ui.tw("NEXO MOD") + 18;
		int searchLeft = swX0 + Theme.ACCENTS.length * SWP + 6;
		int sw = Math.max(70, Math.min(210, px + pw - 8 - searchLeft));

		search = new EditBox(font, px + pw - 8 - sw, py + (HEAD - 2 - 18) / 2, sw, 18, Component.literal("Search"));
		search.setHint(Component.literal(Tr.t("hudedit.menu.search", "Search modules...")));
		search.setValue(query);
		search.setResponder(s -> {
			query = s.toLowerCase(Locale.ROOT).trim();
			listScroll = 0;
		});
		addRenderableWidget(search);
		setInitialFocus(search);

		bar.clear();
		int ty = cy1 - tsz - 6;
		ibtn(px + 8, ty, tsz, tsz, Items.LIGHT_BLUE_DYE, () -> "Theme: " + Theme.NAMES[Theme.style] + " (click to change)", () -> "", () -> true,
			() -> Theme.style = (Theme.style + 1) % Theme.NAMES.length);
		ibtn(px + 8 + (tsz + 4), ty, tsz, tsz, Items.FIREWORK_ROCKET, () -> "Menu animations: " + (Theme.animations ? "ON" : "OFF"), () -> "", () -> Theme.animations,
			() -> Theme.animations = !Theme.animations);
		ibtn(px + 8 + (tsz + 4) * 2, ty, tsz, tsz, Items.NOTE_BLOCK, () -> "Menu sounds: " + (Theme.sounds ? "ON" : "OFF"), () -> "", () -> Theme.sounds,
			() -> Theme.sounds = !Theme.sounds);

		int gap = roomy ? 6 : 4, sz = roomy ? 26 : 20, bx = px + 10, fy = py + ph - sz - 6, i = 0;
		ibtn(bx + (sz + gap) * i++, fy, sz, sz, Items.NAME_TAG, () -> "Profile slot " + profile + " (click to switch slot 1-3)", () -> String.valueOf(profile), () -> true,
			() -> profile = profile % 3 + 1);
		ibtn(bx + (sz + gap) * i++, fy, sz, sz, Items.WRITABLE_BOOK, () -> "Save layout and settings to profile " + profile, () -> "", () -> true, () -> {
			Modules.saveProfile(profile);
			status = "Saved profile " + profile;
		});
		ibtn(bx + (sz + gap) * i++, fy, sz, sz, Items.ENCHANTED_BOOK, () -> "Load profile " + profile, () -> "", () -> true,
			() -> status = Modules.loadProfile(profile) ? "Loaded profile " + profile : "Profile " + profile + " is empty");
		ibtn(bx + (sz + gap) * i++, fy, sz, sz, Items.PAINTING, () -> "Cycle HUD style preset", () -> "", () -> true,
			() -> status = "HUD style: " + Presets.next());
		ibtn(bx + (sz + gap) * i++, fy, sz, sz, Items.REPEATER, () -> autoLabel() + " (use a different layout on this server)",
			() -> {
				if (minecraft.level == null) return "";
				int n = Modules.AUTO.getOrDefault(Modules.serverKey(minecraft), 0);
				return n == 0 ? "" : "P" + n;
			}, () -> minecraft.level != null, () -> {
				if (minecraft.level == null) {
					status = "Join a world first";
					return;
				}
				String key = Modules.serverKey(minecraft);
				int cur = (Modules.AUTO.getOrDefault(key, 0) + 1) % 4;
				if (cur == 0) Modules.AUTO.remove(key); else Modules.AUTO.put(key, cur);
			});
		ibtn(bx + (sz + gap) * i++, fy, sz, sz, Items.BARRIER, () -> "Reset all HUD positions and scales (click twice)", () -> "", () -> true, () -> {
			long now = System.currentTimeMillis();
			if (now - resetArmedAt > 5000L) {
				resetArmedAt = now;
				status = "Click again within 5 seconds to reset ALL positions and scales";
				return;
			}
			resetArmedAt = 0;
			try {
				SettingsBundle.exportFile(minecraft, "before-last-reset");
			} catch (Exception e) {
				status = "Reset cancelled: backup failed (" + e.getMessage() + ")";
				return;
			}
			Modules.resetAll();
			status = "Positions and scales reset (backup: before-last-reset)";
		});
		ibtn(bx + (sz + gap) * i++, fy, sz, sz, Items.CHEST, () -> "Export ALL settings to a file (config/nexo-exports/nexo-settings.nexo.json)", () -> "", () -> true, () -> {
			try {
				SettingsBundle.exportFile(minecraft, "nexo-settings");
				status = "Exported to " + SettingsBundle.shortPath("nexo-settings");
			} catch (Exception e) {
				status = "Export failed: " + e.getMessage();
			}
		});
		ibtn(bx + (sz + gap) * i++, fy, sz, sz, Items.PAPER, () -> "Copy ALL settings as a code to the clipboard (without your server list)", () -> "", () -> true, () -> {
			String code = SettingsBundle.exportCode(minecraft, true);
			if (code == null) {
				status = "Could not build the settings code";
			} else {
				minecraft.keyboardHandler.setClipboard(code);
				status = "Settings code copied (" + code.length() + " chars)";
			}
		});
		ibtn(bx + (sz + gap) * i++, fy, sz, sz, Items.HOPPER, () -> "Import settings from the clipboard code (you pick what to import)", () -> "", () -> true, () -> {
			SettingsBundle.Result r = SettingsBundle.fromCode(minecraft.keyboardHandler.getClipboard());
			if (r.bundle() == null) status = r.error();
			else minecraft.setScreen(new ImportScreen(this, r.bundle()));
		});
		ibtn(bx + (sz + gap) * i, fy, sz, sz, Items.EMERALD, () -> Tr.t("hudedit.menu.done", "Done"), () -> "", () -> true, this::onClose);
	}

	private final IconBar bar = new IconBar();

	private void ibtn(int x, int y, int w, int h, Item icon, Supplier<String> tip, Supplier<String> badge, BooleanSupplier on, Runnable act) {
		bar.add(x, y, w, h, icon, tip, badge, on, act);
	}

	




	private int tabY(int index) {
		return cy0 + 6 + index * tabStep + (index >= TABS.length ? 6 : 0);
	}

	private int bx() {
		return setX + PAD;
	}

	private int bw() {
		return setW - 2 * PAD - 6;
	}

	private int swatchPitch() {
		return SettingsRows.swatchPitch(bw());
	}

	private String autoLabel() {
		if (minecraft.level == null) return "Auto: join world";
		int n = Modules.AUTO.getOrDefault(Modules.serverKey(minecraft), 0);
		return "Auto: " + (n == 0 ? "off" : "P" + n);
	}



	private float anim(Module m) {
		float target = m.enabled ? 1f : 0f;
		float cur = ANIM.getOrDefault(m, target);
		cur = Theme.animations ? cur + Math.max(-0.15f, Math.min(0.15f, target - cur)) : target;
		ANIM.put(m, cur);
		return cur;
	}

	@Override
	public void removed() {
		Modules.save();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ---- data

	private List<Module> modules() {
		List<Module> l = new ArrayList<>();
		if (query.isEmpty()) { // pinned modules first (from every tab), then this tab's own
			for (Module m : Modules.ALL) if (Modules.FAVORITES.contains(m.id)) l.add(m);
			for (Module m : Modules.ALL) if (m.category == tab && !Modules.FAVORITES.contains(m.id)) l.add(m);
			return l;
		}
		for (Module m : Modules.ALL) {
			boolean match = query.isEmpty() ? m.category == tab
				: Tr.name(m).toLowerCase(Locale.ROOT).contains(query) || Tr.desc(m).toLowerCase(Locale.ROOT).contains(query) || m.name.toLowerCase(Locale.ROOT).contains(query)
				|| m.id.contains(query);
			if (match) l.add(m);
		}
		return l;
	}

	private void ensureSelected(List<Module> list) {
		if (selected == null || !list.contains(selected)) selected = list.isEmpty() ? null : list.get(0);
	}

	private int infoH() {
		return 30 + 3 * (ui.th() + 2) + 8;
	}

	// ---- drawing

	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
		if (Theme.frosted()) {
			super.renderBackground(g, mx, my, pt); // the game's own menu blur (Options > Video > Menu Background Blur)
			g.fill(0, 0, width, height, Theme.dim());
			Draw.glass(g, px, py, px + pw, py + ph, 5, Theme.body());
			Draw.rounded(g, px, py, px + pw, py + HEAD, 5, Theme.head());
			Draw.glassFinish(g, px, py, px + pw, py + HEAD, 5, 0.8f);
			g.fill(px + 1, py + HEAD - 1, px + pw - 1, py + HEAD, alpha(Theme.accent(), 0xB0)); // thin accent line under the header
			g.fill(px + 1, py + HEAD, px + pw - 1, py + HEAD + 3, alpha(Theme.accent(), 0x1A));
		} else {
			g.fill(0, 0, width, height, Theme.dim());
			g.fill(px - 3, py - 3, px + pw + 3, py + ph + 3, 0x55000000);
			g.fill(px, py, px + pw, py + ph, Theme.body());
			Draw.outline(g, px, py, pw, ph, alpha(Theme.accent(), 0x99));
			g.fill(px, py, px + pw, py + HEAD, Theme.head());
			g.fill(px, py + HEAD - 2, px + pw, py + HEAD, Theme.accent());
			g.fill(px, py + HEAD, px + pw, py + HEAD + 3, alpha(Theme.accent(), 0x26)); // soft glow under the header
		}
		ui.text(g, "NEXO", px + 14, ui.ty(py, HEAD - 2), Theme.accent(), true);
		ui.text(g, " MOD", px + 14 + ui.tw("NEXO"), ui.ty(py, HEAD - 2), Theme.headText(), true);
		int swy = py + (HEAD - 2 - SWS) / 2;
		for (int i = 0; i < Theme.ACCENTS.length; i++) {
			int sx = swX0 + i * SWP;
			g.fill(sx - 1, swy - 1, sx + SWS + 1, swy + SWS + 1, i == Theme.accentIndex ? 0xFFFFFFFF : 0xFF000000);
			g.fill(sx, swy, sx + SWS, swy + SWS, Theme.ACCENTS[i]);
		}
		g.fill(px, cy0, px + side, cy1, Theme.frosted() ? 0x1A000000 : 0x30000000);
		g.fill(px + side, cy0, px + side + 1, cy1, 0x28FFFFFF);
		g.fill(setX, cy0, setX + 1, cy1, 0x28FFFFFF);
		g.fill(px, cy1, px + pw, py + ph, 0x30000000);
		g.fill(px, cy1, px + pw, cy1 + 1, 0x28FFFFFF);
	}

	private static final Module.Category[] TABS = Module.Category.values();

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		tipModule = null;
		List<Module> list = modules();
		ensureSelected(list);

		// sidebar
		int idx = 0;
		for (Module.Category c : TABS) {
			int on = 0, tot = 0;
			for (Module m : Modules.ALL) {
				if (m.category != c) continue;
				tot++;
				if (m.enabled) on++;
			}
			int sy = tabY(idx++);
			boolean act = query.isEmpty() && c == tab, hov = mx >= px && mx < px + side && my >= sy && my < sy + tabH;
			Draw.rounded(g, px + 5, sy, px + side - 5, sy + tabH, 2, act ? alpha(Theme.accent(), 0x40) : hov ? Theme.rowHover() : Theme.row());
			if (act) g.fill(px + 5, sy, px + 8, sy + tabH, Theme.accent());
			Icons.draw(g, Icons.ofCategory(c), px + 12, sy + (tabH - 13) / 2, 0.8f);
			String cnt = on + "/" + tot;
			ui.text(g, cnt, px + side - 10 - ui.tw(cnt), ui.ty(sy, tabH), Theme.textOff(), false);
			ui.text(g, ui.fit(Tr.category(c), side - 36 - ui.tw(cnt) - 6), px + 32, ui.ty(sy, tabH), act ? Theme.textOn() : Theme.text(), false);
		}
		String[] extra = {Tr.t("hudedit.menu.keybinds", "Keybinds & profiles"), Tr.t("hudedit.menu.editor", "Edit HUD layout"), Tr.t("hudedit.menu.autoswitch", "Auto-switch rules"), Tr.t("hudedit.menu.info", "Info & commands")};
		g.fill(px + 10, tabY(TABS.length) - 4, px + side - 10, tabY(TABS.length) - 3, 0x28FFFFFF);
		for (int i = 0; i < extra.length; i++) {
			int sy = tabY(TABS.length + i);
			boolean hov = mx >= px && mx < px + side && my >= sy && my < sy + tabH;
			Draw.rounded(g, px + 5, sy, px + side - 5, sy + tabH, 2, hov ? Theme.rowHover() : Theme.row());
			Icons.draw(g, Icons.ofLabel(extra[i]), px + 12, sy + (tabH - 13) / 2, 0.8f);
			ui.text(g, ui.fit(extra[i], side - 40), px + 32, ui.ty(sy, tabH), Theme.text(), false);
		}

		// module list
		int lx = px + side + 1, lw = listW - 1;
		int lh = cy1 - cy0;
		int maxScroll = Math.max(0, list.size() * rowH - lh);
		listScroll = Math.max(0, Math.min(maxScroll, listScroll));
		g.enableScissor(lx, cy0, lx + lw, cy1);
		for (int i = 0; i < list.size(); i++) {
			Module m = list.get(i);
			int ry = cy0 + i * rowH - listScroll;
			if (ry + rowH < cy0 || ry > cy1) continue;
			int rh = rowH - 2;
			boolean hov = mx >= lx && mx < lx + lw && my >= ry && my < ry + rowH && my >= cy0 && my < cy1;
			boolean sel = m == selected;
			float a = anim(m);
			if (Theme.frosted()) {
				if (sel) Draw.glow(g, lx + 2, ry, lx + lw - 2, ry + rh, 3, Theme.accent(), 0.7f);
				Draw.rounded(g, lx + 2, ry, lx + lw - 2, ry + rh, 3, sel ? alpha(Theme.accent(), 0x40) : hov ? Theme.rowHover() : Theme.row());
				if (sel || hov) Draw.glassFinish(g, lx + 2, ry, lx + lw - 2, ry + rh, 3, sel ? 0.8f : 0.5f);
				Draw.rounded(g, lx + 3, ry + 3, lx + 5, ry + rh - 3, 1, lerp(0xFF553333, Theme.accent(), a));
			} else {
				g.fill(lx, ry, lx + lw, ry + rh, sel ? alpha(Theme.accent(), 0x30) : hov ? Theme.rowHover() : Theme.row());
				g.fill(lx, ry, lx + 3, ry + rh, lerp(0xFF553333, Theme.accent(), a));
			}
			Icons.draw(g, Icons.of(m), lx + 9, ry + (rh - 13) / 2, 0.8f);
			boolean pinned = Modules.FAVORITES.contains(m.id);
			boolean risky = dev.hudedit.core.Risky.is(m);
			ui.text(g, ui.fit(Tr.name(m), lw - 30 - 46 - 14 - (risky ? 10 : 0)), lx + 27, ui.ty(ry, rh), lerp(Theme.textOff(), Theme.textOn(), a), true);
			if (risky) ui.text(g, "!", lx + lw - 70, ui.ty(ry, rh), 0xFFFFAA33, false);
			ui.text(g, pinned ? "\u2605" : "\u2606", lx + lw - 58, ui.ty(ry, rh), pinned ? 0xFFFFD24A : hov ? Theme.textOff() : 0x55FFFFFF, false);
			int swx = lx + lw - 40, swy = ry + (rh - 14) / 2;
			Draw.rounded(g, swx, swy, swx + 32, swy + 14, 3, 0xFF000000);
			Draw.rounded(g, swx + 1, swy + 1, swx + 31, swy + 13, 3, lerp(0xFF3A3638, Theme.accent(), a));
			int kx = swx + 2 + Math.round(16 * a);
			Draw.rounded(g, kx, swy + 2, kx + 12, swy + 12, 2, 0xFFFFFFFF);
			if (hov) tipModule = m;
		}
		g.disableScissor();
		if (list.isEmpty()) ui.text(g, "No modules match", lx + 8, cy0 + 8, Theme.textOff(), false);

		drawSettings(g, mx, my);
		bar.draw(g, font, mx, my);
		String line = bar.hoverTip != null ? bar.hoverTip : status.isEmpty() ? null : status;
		if (line == null && tipModule != null) line = Tr.desc(tipModule);
		if (line != null) ui.text(g, ui.fit(line, pw - 20), px + 10, cy1 + 7, 0xFFEDE6E7, true);
	}

	private void drawSettings(GuiGraphics g, int mx, int my) {
		Module m = selected;
		if (m == null) return;
		int x = bx(), w = setW - 2 * PAD;
		Icons.draw(g, Icons.of(m), x, cy0 + 5, 1.0f);
		ui.text(g, ui.fit(Tr.name(m), w - 22 - pillW(m) - 6), x + 22, ui.ty(cy0, 26), Theme.headText(), true);
		String st = m.enabled ? "ON" : "OFF";
		int pw2 = pillW(m), ph2 = ui.th() + 6, pyy = cy0 + (26 - ph2) / 2;
		Draw.rounded(g, x + w - pw2, pyy, x + w, pyy + ph2, 3, m.enabled ? 0xFF2E8B2E : 0xFF7A2E2E);
		ui.text(g, st, x + w - pw2 + (pw2 - ui.tw(st)) / 2, pyy + 3, 0xFFFFFFFF, false);
		StringBuilder cur = new StringBuilder();
		int ly = cy0 + 30, lines = 0, step = ui.th() + 2;
		for (String word : Tr.desc(m).split(" ")) {
			if (ui.tw(cur + " " + word) > w && cur.length() > 0) {
				if (lines++ < 3) ui.text(g, cur.toString(), x, ly, Theme.textOff(), false);
				ly += step;
				cur.setLength(0);
			}
			if (cur.length() > 0) cur.append(' ');
			cur.append(word);
		}
		if (cur.length() > 0 && lines < 3) ui.text(g, cur.toString(), x, ly, Theme.textOff(), false);
		String err = dev.hudedit.core.Safe.ERRORS.get(m.id);
		if (err != null) ui.text(g, ui.fit("Crashed: " + err, w), x, cy0 + infoH() - ui.th() - 4, 0xFFFF5555, false);
		else if (dev.hudedit.core.Risky.is(m)) ui.text(g, ui.fit("! Some servers ban this: " + dev.hudedit.core.Risky.WHY.get(m.id), w), x, cy0 + infoH() - ui.th() - 4, 0xFFFFAA33, false);

		List<Row> rows = SettingsRows.rows(m, srowH, crowH);
		int top = cy0 + infoH(), vh = cy1 - top;
		int maxScroll = Math.max(0, SettingsRows.contentH(rows) - vh);
		setScroll = Math.max(0, Math.min(maxScroll, setScroll));
		g.fill(setX + 8, top - 3, setX + setW - 8, top - 2, 0x28FFFFFF);
		g.enableScissor(setX, top, setX + setW, cy1);
		for (Row r : rows) {
			int ry = top + r.y() - setScroll;
			if (ry + r.h() < top || ry > cy1) continue;
			boolean hov = mx >= setX && mx < setX + setW && my >= ry && my < ry + r.h() && my >= top && my < cy1;
			settingsRows.draw(g, m, r, ry, hov, bx(), bw(), listening == m);
		}
		g.disableScissor();
		if (rows.isEmpty()) ui.text(g, "No settings", x, top + 6, Theme.textOff(), false);
	}

	private int pillW(Module m) {
		return ui.tw(m.enabled ? "ON" : "OFF") + 16;
	}

	// ---- input

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (listening == null && search != null && !search.isFocused()) {
			int key = e.key();
			if ((e.modifiers() & 2) != 0 && (key == InputConstants.KEY_Z || key == InputConstants.KEY_Y)) { // Ctrl+Z undo, Ctrl+Y / Ctrl+Shift+Z redo
				boolean redo = key == InputConstants.KEY_Y || (e.modifiers() & 1) != 0;
				boolean did = redo ? MenuUndo.redo() : MenuUndo.undo();
				status = did ? Tr.t(redo ? "hudedit.menu.redone" : "hudedit.menu.undone", redo ? "Redone" : "Undone") : Tr.t(redo ? "hudedit.menu.noredo" : "hudedit.menu.noundo", redo ? "Nothing to redo" : "Nothing to undo");
				return true;
			}
			if (key == InputConstants.KEY_DOWN || key == InputConstants.KEY_UP) {
				List<Module> l = modules();
				if (!l.isEmpty()) {
					int i = Math.max(0, Math.min(l.size() - 1, l.indexOf(selected) + (key == InputConstants.KEY_DOWN ? 1 : -1)));
					selected = l.get(i);
					setScroll = 0;
					int top = i * rowH, lh = cy1 - cy0;
					if (top < listScroll) listScroll = top;
					else if (top + rowH > listScroll + lh) listScroll = top + rowH - lh;
				}
				return true;
			}
			if (key == InputConstants.KEY_RETURN && selected != null) {
				MenuUndo.begin();
				selected.toggle();
				MenuUndo.end();
				Theme.play(selected.enabled ? 1.2f : 0.8f);
				return true;
			}
		}
		if (listening != null) {
			var km = Modules.KEYS.get(listening.id);
			int k = e.key();
			if (km != null && k != InputConstants.KEY_ESCAPE) {
				km.setKey(k == InputConstants.KEY_BACKSPACE || k == InputConstants.KEY_DELETE
					? InputConstants.UNKNOWN : InputConstants.Type.KEYSYM.getOrCreate(k));
				KeyMapping.resetMapping();
				minecraft.options.save();
				status = listening.name + " key: " + (km.isUnbound() ? "None" : km.getTranslatedKeyMessage().getString());
			}
			listening = null;
			return true;
		}
		return super.keyPressed(e);
	}

	private Row hitRow(double mx, double my) {
		Module m = selected;
		if (m == null) return null;
		int top = cy0 + infoH();
		if (mx < setX || mx >= setX + setW || my < top || my >= cy1) return null;
		for (Row r : SettingsRows.rows(m, srowH, crowH)) {
			int ry = top + r.y() - setScroll;
			if (my >= ry && my < ry + r.h()) return r;
		}
		return null;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
		MenuUndo.begin(); // closed again in mouseReleased; only kept when the click changed something
		if (listening != null) {
			var km = Modules.KEYS.get(listening.id);
			if (km != null) {
				km.setKey(InputConstants.Type.MOUSE.getOrCreate(e.button()));
				KeyMapping.resetMapping();
				minecraft.options.save();
				status = listening.name + " key: " + km.getTranslatedKeyMessage().getString();
			}
			listening = null;
			return true;
		}
		if (super.mouseClicked(e, dbl)) return true;
		double mx = e.x(), my = e.y();
		int button = e.button();
		if (button == 0) {
			if (bar.click(mx, my)) return true;
		}
		int swyTop = py + (HEAD - 2 - SWS) / 2;
		if (button == 0 && my >= swyTop - 1 && my < swyTop + SWS + 1) {
			for (int i = 0; i < Theme.ACCENTS.length; i++) {
				int sx = swX0 + i * SWP;
				if (mx >= sx && mx < sx + SWS) {
					Theme.accentIndex = i;
					Theme.play(1.0f);
					return true;
				}
			}
		}
		// sidebar
		if (mx >= px && mx < px + side && my >= cy0 && my < cy1) {
			for (int idx = 0; idx < TABS.length + 4; idx++) {
				int sy = tabY(idx);
				if (my < sy || my >= sy + tabH) continue;
				if (idx < TABS.length) {
					tab = TABS[idx];
					query = "";
					search.setValue("");
					listScroll = 0;
					setScroll = 0;
					Theme.play(1.0f);
				} else if (idx == TABS.length) {
					minecraft.setScreen(new KeybindsScreen(this));
				} else if (idx == TABS.length + 1) {
					if (minecraft.level != null) minecraft.setScreen(new HudEditorScreen());
					else status = Tr.t("hudedit.menu.joinfirst", "Join a world to edit the HUD layout");
				} else if (idx == TABS.length + 2) {
					minecraft.setScreen(new AutoSwitchScreen(this));
				} else {
					minecraft.setScreen(new InfoScreen(this));
				}
				return true;
			}
			return true;
		}
		// module list
		int lx = px + side + 1, lw = listW - 1;
		if (mx >= lx && mx < lx + lw && my >= cy0 && my < cy1) {
			List<Module> list = modules();
			int i = (int) ((my - cy0 + listScroll) / rowH);
			if (i >= 0 && i < list.size()) {
				Module m = list.get(i);
				if (button == 0 && mx >= lx + lw - 62 && mx < lx + lw - 46) { // the star: pin / unpin
					if (!Modules.FAVORITES.remove(m.id)) Modules.FAVORITES.add(m.id);
					Modules.save();
					Theme.play(1.1f);
					return true;
				}
				boolean onSwitch = mx >= lx + lw - 44;
				if (button == 0 && onSwitch || button == 1) {
					m.toggle();
					Theme.play(m.enabled ? 1.2f : 0.8f);
				}
				if (!(button == 0 && onSwitch)) {
					selected = m;
					setScroll = 0;
				}
			}
			return true;
		}
		// settings pane
		Module m = selected;
		if (m != null && mx >= setX && mx < setX + setW) {
			int x = bx(), w = setW - 2 * PAD;
			if (button == 0 && my >= cy0 + 2 && my < cy0 + 24 && mx >= x + w - pillW(m)) {
				m.toggle();
				Theme.play(m.enabled ? 1.2f : 0.8f);
				return true;
			}
			Row r = hitRow(mx, my);
			if (r == null) return false;
			switch (r.kind()) {
				case 2 -> m.resetToDefaults();
				case 3 -> listening = m;
				case 4 -> {
					m.resetSettings();
					status = m.name + ": settings reset to defaults";
				}
				default -> {
					Setting s = r.s();
					if (s != null && !s.isDefault() && mx >= bx() + bw() && button == 0) {
						s.reset();
						status = m.name + ": " + s.label + " reset to default";
					} else if (s instanceof Setting.Bool b) {
						b.value = !b.value;
					} else if (s instanceof Setting.Choice ch) {
						ch.next();
					} else if (s instanceof Setting.Num n && button == 0) {
						dragNum = n;
						dragNumX = bx();
						dragNumW = bw();
						setNum(mx);
					} else if (s instanceof Setting.Color col) {
						int i = (int) ((mx - bx()) / swatchPitch());
						if (i >= 0 && i < Setting.Color.PALETTE.length) col.rgb = Setting.Color.PALETTE[i] & 0xFFFFFF;
					}
				}
			}
			return true;
		}
		return false;
	}

	private void setNum(double mx) {
		float t = (float) Math.max(0, Math.min(1, (mx - dragNumX) / dragNumW));
		dragNum.set(dragNum.min + t * (dragNum.max - dragNum.min));
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (dragNum != null) {
			setNum(e.x());
			return true;
		}
		return super.mouseDragged(e, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		dragNum = null;
		MenuUndo.end();
		return super.mouseReleased(e);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (mx >= setX) setScroll = Math.max(0, setScroll - (int) (sy * srowH * 2));
		else if (mx >= px + side) listScroll = Math.max(0, listScroll - (int) (sy * rowH * 2));
		return true;
	}
}
