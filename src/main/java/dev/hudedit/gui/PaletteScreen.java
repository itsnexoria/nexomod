package dev.hudedit.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import com.mojang.blaze3d.platform.InputConstants;

import dev.hudedit.core.KeyProfiles;
import dev.hudedit.core.Modes;
import dev.hudedit.core.Module;
import dev.hudedit.core.Modules;
import dev.hudedit.core.Draw;
import dev.hudedit.core.Theme;
import dev.hudedit.modules.ChestMemory;
import dev.hudedit.modules.Navigator;
import dev.hudedit.modules.Toasts;
import dev.hudedit.modules.PlayerTags;
import dev.hudedit.modules.WaypointStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Command palette: type a few letters, arrow keys + Enter. Toggle modules, switch keybind profiles and layouts,
 * open screens, go to waypoints / tagged players, search remembered chests, track coordinates, run commands.
 */
public final class PaletteScreen extends Screen {
	private record Entry(String label, String hint, Runnable run) {}

	private static final int ROW = 16, ROWS = 9;
	private static final Pattern NUMS = Pattern.compile("-?\\d+(?:\\.\\d+)?\\D+-?\\d+(?:\\.\\d+)?");
	private static final String[][] COMMANDS = {
		{"/nexo doctor", "health report"}, {"/nexo whatsnew", "what changed"}, {"/nexo portal", "where to build the matching portal"},
		{"/nexo death", "death recap"}, {"/nexo coords", "send your coordinates"}, {"/nexo sort", "sort inventory"},
		{"/nexo gallery", "screenshot gallery"}, {"/nexo tabs", "chat tabs and keyword tabs"}, {"/nexo lag", "why did my FPS drop?"}, {"/nexo lag export", "save a lag report file"}, {"/nexo mods", "optimization mod check"}, {"/nexo jvm", "Java memory advice"}, {"/nexo seen", "last seen of tagged players"}, {"/nexo chests", "remembered containers near you"}, {"/nexo gc", "free memory"},
	};

	private final List<Entry> all = new ArrayList<>();
	private final List<Entry> shown = new ArrayList<>();
	private EditBox box;
	private String query = "";
	private int sel, scroll, px, py, pw, ph;

	public PaletteScreen() {
		super(Component.literal("Command palette"));
	}

	@Override
	protected void init() {
		pw = Math.min(width - 20, 400);
		ph = 36 + ROWS * ROW + 16;
		px = (width - pw) / 2;
		py = Math.max(16, height / 6);
		box = new EditBox(font, px + 8, py + 8, pw - 16, 18, Component.literal("Command palette"));
		box.setHint(Component.literal("Type to search: modules, profiles, waypoints, /commands, coordinates..."));
		box.setResponder(s -> {
			query = s.trim();
			filter();
		});
		addRenderableWidget(box);
		setInitialFocus(box);
		build();
		filter();
	}

	private void build() {
		all.clear();
		Minecraft mc = minecraft;
		boolean inGame = mc.level != null && mc.player != null;
		all.add(new Entry("Open Nexo menu", "screen", () -> mc.setScreen(new ClickGuiScreen())));
		all.add(new Entry("Keybinds & profiles", "screen", () -> mc.setScreen(new KeybindsScreen(null))));
		all.add(new Entry("Auto-switch rules", "screen", () -> mc.setScreen(new AutoSwitchScreen(null))));
		all.add(new Entry("Info & commands", "screen", () -> mc.setScreen(new InfoScreen(null))));
		if (inGame) all.add(new Entry("Edit HUD layout", "screen", () -> mc.setScreen(new HudEditorScreen())));
		for (Module m : Modules.ALL) {
			final Module mod = m;
			all.add(new Entry("Toggle " + m.name, m.enabled ? "ON" : "OFF", mod::toggle));
		}
		KeyProfiles.ensureLoaded(mc);
		for (String n : KeyProfiles.names()) {
			all.add(new Entry("Keybinds: " + n, n.equals(KeyProfiles.active) ? "active" : "profile", () -> KeyProfiles.apply(mc, n)));
		}
		for (int i = 1; i <= 3; i++) {
			final int n = i;
			if (Modules.hasProfile(n)) all.add(new Entry("Layout: load " + n, "layout", () -> Modules.loadProfile(n)));
			all.add(new Entry("Layout: save to " + n, "layout", () -> Modules.saveProfile(n)));
		}
		for (int i = 0; i < Modes.NAMES.length; i++) {
			final int mi = i;
			all.add(new Entry("HUD mode: " + Modes.NAMES[i], i == Modes.current ? "active" : "mode", () -> Modes.set(mc, mi)));
		}
		for (String pn : dev.hudedit.core.LayoutPresets.NAMES) {
			all.add(new Entry("HUD preset: " + pn, "layout", () -> {
				dev.hudedit.core.LayoutPresets.apply(pn);
				Modules.save();
			}));
		}
		all.add(new Entry("Undo HUD preset", "layout", () -> {
			dev.hudedit.core.LayoutPresets.undo();
			Modules.save();
		}));
		all.add(new Entry("Music: play / pause", "music", () -> dev.hudedit.modules.MusicHud.control("play-pause")));
		all.add(new Entry("Music: next song", "music", () -> dev.hudedit.modules.MusicHud.control("next")));
		all.add(new Entry("Music: previous song", "music", () -> dev.hudedit.modules.MusicHud.control("previous")));
		if (inGame) all.add(new Entry("Screenshot camera: start / stop", "photo", () -> dev.hudedit.modules.PhotoCamera.toggleNow(mc)));
		all.add(new Entry("Chat editor (rules for chat appearance)", "screen", () -> mc.setScreen(new ChatEditorScreen(mc.screen))));
		all.add(new Entry("Setup presets (PvP / Survival / Builder / Low-end)", "screen", () -> mc.setScreen(new SetupScreen(mc.screen))));
		all.add(new Entry("Swap profile editor (per-weapon swap slot and delay)", "screen", () -> mc.setScreen(new SwapProfileScreen(mc.screen))));
		all.add(new Entry("Screenshot gallery", "screen", () -> dev.hudedit.gui.GalleryScreen.open(mc)));
		all.add(new Entry("Chat tab: next", "chat", () -> dev.hudedit.modules.ChatTabs.next(mc)));
		all.add(new Entry("Safe mode (all modules off / restore)", "action", () ->
			Toasts.push(mc, Modules.toggleSafeMode() ? "Safe mode ON" : "Safe mode OFF")));
		all.add(new Entry("Panic: hide / show all widgets", "action", () -> Modules.panic = !Modules.panic));
		all.add(new Entry("Reset widget positions and scales (backup first)", "action", () -> {
			try {
				dev.hudedit.core.SettingsBundle.exportFile(mc, "before-last-reset");
			} catch (Exception e) {
				dev.hudedit.core.Log.debug("PaletteScreen.build", e);
				Toasts.push(mc, "Reset cancelled: backup failed");
				return;
			}
			Modules.resetAll();
			Toasts.push(mc, "Positions reset. Undo: /nexo settings import before-last-reset");
		}));
		all.add(new Entry("Settings: export everything to a file", "settings", () -> {
			try {
				dev.hudedit.core.SettingsBundle.exportFile(mc, "nexo-settings");
				Toasts.push(mc, "Exported to " + dev.hudedit.core.SettingsBundle.shortPath("nexo-settings"));
			} catch (Exception e) {
				Toasts.push(mc, "Export failed: " + e.getMessage());
			}
		}));
		all.add(new Entry("Settings: copy everything as a code", "settings", () -> {
			String code = dev.hudedit.core.SettingsBundle.exportCode(mc, true);
			if (code == null) {
				Toasts.push(mc, "Could not build the settings code");
				return;
			}
			mc.keyboardHandler.setClipboard(code);
			Toasts.push(mc, "Settings code copied (" + code.length() + " characters)");
		}));
		all.add(new Entry("Settings: import from clipboard (pick what)", "settings", () -> {
			dev.hudedit.core.SettingsBundle.Result r = dev.hudedit.core.SettingsBundle.fromCode(mc.keyboardHandler.getClipboard());
			if (r.bundle() == null) Toasts.push(mc, r.error());
			else mc.setScreen(new ImportScreen(mc.screen, r.bundle()));
		}));
		all.add(new Entry("Clear coords tracker", "action", Navigator::clear));
		all.add(new Entry("Free memory now", "action", () -> {
			System.gc();
			Toasts.push(mc, "Memory freed");
		}));
		if (inGame) {
			for (WaypointStore.Waypoint w : WaypointStore.here(mc)) {
				all.add(new Entry("Go to waypoint: " + w.name, "tracker", () ->
					Navigator.set(mc, w.x, w.y, w.z, Navigator.dimOf(mc), w.name)));
			}
			for (PlayerTags.Tag t : PlayerTags.tags()) {
				all.add(new Entry("Where is " + t.name + "?", t.type, () -> Toasts.push(mc, PlayerTags.where(mc, t.name))));
			}
		}
		for (String[] c : COMMANDS) {
			all.add(new Entry(c[0], c[1], () -> run(mc, c[0])));
		}
	}

	private static void run(Minecraft mc, String cmd) {
		if (mc.getConnection() == null) return;
		mc.getConnection().sendCommand(cmd.startsWith("/") ? cmd.substring(1) : cmd);
	}

	private static int score(String label, String q) {
		String l = label.toLowerCase(Locale.ROOT);
		if (q.isEmpty()) return 0;
		if (l.startsWith(q)) return 300;
		int idx = l.indexOf(q);
		if (idx >= 0) return 200 - Math.min(idx, 100);
		int li = 0, gaps = 0;
		for (int i = 0; i < q.length(); i++) {
			int f = l.indexOf(q.charAt(i), li);
			if (f < 0) return -1;
			gaps += f - li;
			li = f + 1;
		}
		return 100 - Math.min(gaps, 90);
	}

	private void filter() {
		Minecraft mc = minecraft;
		shown.clear();
		String q = query.toLowerCase(Locale.ROOT);
		// dynamic entries first
		if (query.startsWith("/")) {
			shown.add(new Entry("Run command: " + query, "enter", () -> run(mc, query)));
		} else if (query.toLowerCase(Locale.ROOT).startsWith("tag ")) {
			String name = query.substring(4).trim();
			if (!name.isEmpty()) {
				shown.add(new Entry("Tag " + name + " as enemy", "tag", () -> PlayerTags.setTag(name, "enemy")));
				shown.add(new Entry("Tag " + name + " as friend", "tag", () -> PlayerTags.setTag(name, "friend")));
				shown.add(new Entry("Remove tag from " + name, "tag", () -> PlayerTags.setTag(name, null)));
			}
		} else if (!query.isEmpty()) {
			if (NUMS.matcher(query).find()) {
				shown.add(new Entry("Track coordinates: " + query, "tracker", () -> {
					if (!Navigator.setFromText(mc, query)) Toasts.push(mc, "Could not read coordinates");
				}));
			}
			if (query.length() >= 2) {
				shown.add(new Entry("Find \"" + query + "\" in remembered chests", "chests", () -> ChestMemory.findAndTrack(mc, query)));
			}
		}
		List<Entry> scored = new ArrayList<>();
		List<Integer> scores = new ArrayList<>();
		for (Entry e : all) {
			int s = score(e.label(), q);
			if (s < 0) continue;
			int pos = 0;
			while (pos < scores.size() && scores.get(pos) >= s) pos++;
			scored.add(pos, e);
			scores.add(pos, s);
		}
		shown.addAll(scored);
		sel = 0;
		scroll = 0;
	}

	private void ensureVisible() {
		if (sel < scroll) scroll = sel;
		if (sel >= scroll + ROWS) scroll = sel - ROWS + 1;
		scroll = Math.max(0, Math.min(Math.max(0, shown.size() - ROWS), scroll));
	}

	private void runSelected() {
		if (sel < 0 || sel >= shown.size()) return;
		Entry e = shown.get(sel);
		minecraft.setScreen(null);
		try {
			e.run().run();
		} catch (Exception ex) {
			dev.hudedit.core.Log.warn("palette action failed: " + ex);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
		if (Theme.frosted()) {
			super.renderBackground(g, mx, my, pt);
			g.fill(0, 0, width, height, Theme.dim());
		} else {
			g.fill(0, 0, width, height, Theme.dim());
		}
		Draw.panel(g, px, py, px + pw, py + ph);
		g.fill(px, py, px + pw, py + 1, Theme.accent());
		g.fill(px, py + ph - 1, px + pw, py + ph, Theme.accent());
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		int top = py + 34;
		for (int i = 0; i < ROWS; i++) {
			int idx = scroll + i;
			if (idx >= shown.size()) break;
			Entry e = shown.get(idx);
			int ry = top + i * ROW;
			boolean hov = mx >= px + 4 && mx < px + pw - 4 && my >= ry && my < ry + ROW;
			g.fill(px + 4, ry, px + pw - 4, ry + ROW - 1, idx == sel ? 0x60FFFFFF : hov ? Theme.rowHover() : Theme.row());
			if (idx == sel) g.fill(px + 4, ry, px + 6, ry + ROW - 1, Theme.accent());
			String hint = e.hint();
			int hw = font.width(hint);
			Icons.draw(g, Icons.ofEntry(e.label(), e.hint()), px + 7, ry + 1, 0.75f);
			g.drawString(font, font.plainSubstrByWidth(e.label(), pw - hw - 46), px + 22, ry + 4, Theme.text(), false);
			g.drawString(font, hint, px + pw - 10 - hw, ry + 4, "ON".equals(hint) ? 0xFF55FF55 : "OFF".equals(hint) ? 0xFFFF5555 : Theme.textOff(), false);
		}
		if (shown.isEmpty()) g.drawString(font, "Nothing matches. Start with / to run a command.", px + 10, top + 4, Theme.textOff(), false);
		String foot = shown.size() + " results   Up/Down: select   Enter: run   Esc: close";
		g.drawString(font, foot, px + 8, py + ph - 12, Theme.textOff(), false);
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		int k = e.key();
		if (k == InputConstants.KEY_DOWN) {
			sel = Math.min(Math.max(0, shown.size() - 1), sel + 1);
			ensureVisible();
			return true;
		}
		if (k == InputConstants.KEY_UP) {
			sel = Math.max(0, sel - 1);
			ensureVisible();
			return true;
		}
		if (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER) {
			runSelected();
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
		if (super.mouseClicked(e, dbl)) return true;
		int top = py + 34;
		if (e.button() == 0 && e.x() >= px + 4 && e.x() < px + pw - 4 && e.y() >= top && e.y() < top + ROWS * ROW) {
			int idx = scroll + (int) ((e.y() - top) / ROW);
			if (idx >= 0 && idx < shown.size()) {
				sel = idx;
				runSelected();
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		scroll = Math.max(0, Math.min(Math.max(0, shown.size() - ROWS), scroll - (int) Math.signum(sy) * 2));
		return true;
	}
}
