package dev.hudedit.gui;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonObject;

import com.mojang.blaze3d.platform.InputConstants;

import dev.hudedit.core.Draw;
import dev.hudedit.core.HudModule;
import dev.hudedit.core.HudModule.Rect;
import dev.hudedit.core.Module;
import dev.hudedit.core.Modes;
import dev.hudedit.core.Modules;
import dev.hudedit.core.Presets;
import dev.hudedit.core.Theme;
import dev.hudedit.core.VanillaHud;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Drag widgets around with edge/center/widget snapping and an optional 8px grid. The live HUD shows underneath. */
public final class HudEditorScreen extends Screen {
	private static final int SNAP = 5, GRID = 8;

	private final List<Module> targets = new ArrayList<>();
	private Module dragging;
	private int grabX, grabY;
	private boolean grid, showHidden;
	private int guideX = -1, guideY = -1;
	private List<EditorGuides.Seg> spaceHints = new ArrayList<>(); // equal-spacing gaps shown while snapped
	private double lastMx, lastMy;
	private final Set<Module> selected = new LinkedHashSet<>();
	private Map<String, JsonObject> pressSnap;
	private static JsonObject styleClip;
	private static boolean helpOpen = true;
	private String status = "";
	private static final String[] FILTERS = {"All", "Enabled", "Hidden", "Custom HUD", "Vanilla", "This mode"};
	private EditBox search;
	private Button modeBtn;
	private String query = "";
	private int filter;

	public HudEditorScreen() {
		super(Component.literal("Nexo Layout"));
		targets.addAll(Modules.VANILLA);
		targets.addAll(Modules.HUD);
	}

	@Override
	protected void init() {
		search = new EditBox(font, width / 2 - 100, 6, 140, 16, Component.literal("Search"));
		search.setHint(Component.literal("Search widgets..."));
		search.setValue(query);
		search.setResponder(s -> query = s.toLowerCase(Locale.ROOT).trim());
		addRenderableWidget(search);
		modeBtn = Button.builder(Component.literal("Mode: " + Modes.name()), b -> {
			Modes.cycle(minecraft);
			b.setMessage(Component.literal("Mode: " + Modes.name()));
			status = "Now editing " + Modes.name() + " mode: orange boxes are widgets hidden in this mode (M toggles)";
		}).bounds(width / 2 - 100 - 94, 5, 90, 18).build();
		addRenderableWidget(modeBtn);
		addRenderableWidget(Button.builder(Component.literal("Show: " + FILTERS[filter]), b -> {
			filter = (filter + 1) % FILTERS.length;
			b.setMessage(Component.literal("Show: " + FILTERS[filter]));
		}).bounds(width / 2 + 44, 5, 90, 18).build());
		addRenderableWidget(Button.builder(Component.literal("Tools (B)"), b -> toggleBar())
			.bounds(width / 2 + 138, 5, 66, 18).build());
		bar.clear();
		int bpw = Math.min(width - 16, 560);
		int gap = 2, bw = (bpw - 16 - gap * 7) / 8;
		int bx = (width - bpw) / 2 + 8, y1 = height - 56 + 4, y2 = y1 + 24;
		tool("Menu", bx, y1, bw, () -> minecraft.setScreen(new ClickGuiScreen()));
		tool("Done", bx + (bw + gap), y1, bw, this::onClose);
		tool("Style", bx + (bw + gap) * 2, y1, bw, Presets::next);
		tool("Copy style", bx + (bw + gap) * 3, y1, bw, this::copyStyle);
		tool("Paste style", bx + (bw + gap) * 4, y1, bw, this::pasteStyle);
		tool("Undo", bx + (bw + gap) * 5, y1, bw, this::undo);
		tool("Redo", bx + (bw + gap) * 6, y1, bw, this::redo);
		tool("Lock", bx + (bw + gap) * 7, y1, bw, this::toggleLock);
		String[] names = {"Left", "Right", "Top", "Bottom", "Mid X", "Mid Y", "Space H", "Space V"};
		for (int i = 0; i < names.length; i++) {
			final int k = i;
			tool(names[i], bx + (bw + gap) * i, y2, bw, () -> align(k));
		}
		applyBar();
	}

	private final List<Button> bar = new ArrayList<>();
	private static boolean barOpen;

	private void tool(String label, int x, int y, int w, Runnable r) {
		Button b = Button.builder(Component.literal(label), btn -> r.run()).bounds(x, y, w, 20).build();
		bar.add(b);
		addRenderableWidget(b);
	}

	private boolean barVisible() {
		return barOpen && dragging == null;
	}

	/** The toolbar hides while you drag and when toggled off, so it never blocks grabbing a widget. */
	private void applyBar() {
		boolean vis = barVisible();
		for (Button b : bar) {
			b.visible = vis;
			b.active = vis;
		}
	}

	private void toggleBar() {
		barOpen = !barOpen;
		applyBar();
	}

	private boolean inPanel(double x, double y) {
		int bpw = Math.min(width - 16, 560);
		return x >= (width - bpw) / 2.0 && x < (width + bpw) / 2.0 && y >= height - 56 && y < height;
	}

	private final EditorHistory history = new EditorHistory();

	private Map<String, JsonObject> snapshot() {
		return EditorHistory.snapshot(targets);
	}

	private void remember() {
		history.remember(targets);
	}

	private void undo() {
		status = history.undo(targets);
	}

	private void redo() {
		status = history.redo(targets);
	}

	/** Selected widgets, or the hovered one when nothing is selected. */
	private List<Module> subjects() {
		if (!selected.isEmpty()) return new ArrayList<>(selected);
		Module h = hit(lastMx, lastMy);
		return h == null ? new ArrayList<>() : new ArrayList<>(List.of(h));
	}

	private boolean locked(Module m) {
		return Modules.LOCKED.contains(m.id);
	}

	private void toggleLock() {
		List<Module> l = subjects();
		if (l.isEmpty()) {
			status = "Select or hover a widget first";
			return;
		}
		boolean lock = !locked(l.get(0));
		for (Module m : l) {
			if (lock) Modules.LOCKED.add(m.id); else Modules.LOCKED.remove(m.id);
		}
		status = (lock ? "Locked " : "Unlocked ") + l.size();
	}

	/** Shows or hides the selected (or hovered) widgets in the mode you are editing. */
	private void toggleModeFlag() {
		List<HudModule> l = new ArrayList<>();
		for (Module m : subjects()) if (m instanceof HudModule h && !locked(m)) l.add(h);
		if (l.isEmpty()) {
			status = "Select or hover a custom HUD widget first";
			return;
		}
		remember();
		boolean show = !l.get(0).inMode(Modes.current);
		for (HudModule h : l) h.setMode(Modes.current, show);
		status = (show ? "Shown" : "Hidden") + " in " + Modes.name() + " mode: " + l.size() + " widget(s)";
	}

	private void copyStyle() {
		for (Module m : subjects()) {
			if (m instanceof HudModule h) {
				styleClip = h.copyStyle();
				status = "Copied style from " + m.name;
				return;
			}
		}
		status = "Select a widget to copy from";
	}

	private void pasteStyle() {
		if (styleClip == null) {
			status = "Copy a style first";
			return;
		}
		remember();
		int n = 0;
		for (Module m : subjects()) {
			if (m instanceof HudModule h && !locked(m)) {
				h.pasteStyle(styleClip);
				n++;
			}
		}
		status = "Pasted style to " + n;
	}

	/** 0 left, 1 right, 2 top, 3 bottom, 4 mid X, 5 mid Y, 6 space H, 7 space V. */
	private void align(int mode) {
		List<Module> l = new ArrayList<>();
		for (Module m : subjects()) if (!locked(m)) l.add(m);
		if (l.isEmpty()) {
			status = "Select widgets first (shift-click)";
			return;
		}
		if (AlignTool.needsThree(mode) && l.size() < 3) {
			status = "Spacing needs 3+ widgets";
			return;
		}
		remember();
		status = AlignTool.apply(mode, l, this::rect, this::moveTo, width, height);
	}

	@Override
	public void removed() {
		Modules.save();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
		g.fill(0, 0, width, height, 0x55000000);
		if (barVisible()) {
			int bpw = Math.min(width - 16, 560);
			if (Theme.frosted()) {
				Draw.glass(g, (width - bpw) / 2, height - 56, (width + bpw) / 2, height + 6, 5, Theme.body());
			} else {
				g.fill((width - bpw) / 2, height - 56, (width + bpw) / 2, height, 0xE0131011);
				g.fill((width - bpw) / 2, height - 56, (width + bpw) / 2, height - 54, Theme.accent());
			}
		}
		if (grid) {
			for (int x = 0; x < width; x += GRID) g.fill(x, 0, x + 1, height, 0x14FFFFFF);
			for (int y = 0; y < height; y += GRID) g.fill(0, y, width, y + 1, 0x14FFFFFF);
		}
	}

	private Rect rect(Module m) {
		return m instanceof HudModule h ? h.bounds(width, height) : ((VanillaHud) m).bounds(width, height);
	}

	private float scale(Module m) {
		return m instanceof HudModule h ? h.scaleSetting.value : ((VanillaHud) m).scaleSetting.value;
	}

	private void moveTo(Module m, int x, int y) {
		if (m instanceof HudModule h) {
			h.place(x, y, width, height);
		} else {
			VanillaHud v = (VanillaHud) m;
			Rect d = v.defaultBounds(width, height);
			v.dx = x - d.x();
			v.dy = y - d.y();
		}
	}

	private boolean shown(Module m) {
		if (!m.enabled && !showHidden && filter != 2) return false;
		if (filter == 1 && !m.enabled) return false;
		if (filter == 2 && m.enabled) return false;
		if (filter == 3 && !(m instanceof HudModule)) return false;
		if (filter == 4 && !(m instanceof VanillaHud)) return false;
		if (filter == 5 && !(m instanceof HudModule hm && hm.inMode(Modes.current))) return false;
		return query.isEmpty() || m.name.toLowerCase(Locale.ROOT).contains(query) || m.id.contains(query);
	}

	private void selectMatches() {
		selected.clear();
		for (Module m : targets) if (shown(m)) selected.add(m);
		status = selected.isEmpty() ? "No widgets match" : "Selected " + selected.size() + " matching widget(s)";
	}

	private Module hit(double mx, double my) {
		for (int i = targets.size() - 1; i >= 0; i--) {
			if (shown(targets.get(i)) && rect(targets.get(i)).contains(mx, my)) return targets.get(i);
		}
		return null;
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		applyBar();
		super.render(g, mx, my, pt);
		lastMx = mx;
		lastMy = my;
		Module hov = dragging != null ? dragging : hit(mx, my);
		for (Module m : targets) {
			if (!shown(m)) continue;
			Rect r = rect(m);
			boolean off = m instanceof HudModule hm && !hm.inMode(Modes.current);
			boolean sel = selected.contains(m);
			int c = !m.enabled ? 0x99FF5555 : m == dragging ? Theme.accent() : m == hov ? 0xFFFFFFFF : off ? 0xBBFFAA00 : sel ? Theme.accent() : !query.isEmpty() ? 0xFF55FFFF : 0x66FFFFFF;
			if (sel || m == dragging) g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), (0x30 << 24) | (Theme.accent() & 0xFFFFFF));
			else if (m == hov) g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), 0x18FFFFFF);
			Draw.outline(g, r.x(), r.y(), r.w(), r.h(), c);
			if (sel || m == dragging) Draw.outline(g, r.x() - 1, r.y() - 1, r.w() + 2, r.h() + 2, (0x66 << 24) | (Theme.accent() & 0xFFFFFF));
			Icons.draw(g, Icons.of(m), r.x(), Math.max(0, r.y() - 9), 0.5f);
			if (m == hov) {
				String s = m.name + (m.enabled ? "" : " (hidden)") + (off ? " (not shown in " + Modes.name() + " mode)" : "") + "  x" + dev.hudedit.core.Fmt.f1(scale(m));
				int ty = r.y() >= 12 ? r.y() - 11 : r.y() + r.h() + 3;
				g.drawString(font, s, r.x() + 10, ty, c, true);
			}
		}
		if (dragging != null) {
			int gc = (0xCC << 24) | (Theme.accent() & 0xFFFFFF);
			if (guideX >= 0) g.fill(guideX, 0, guideX + 1, height, gc);
			if (guideY >= 0) g.fill(0, guideY, width, guideY + 1, gc);
			Rect dr = rect(dragging);
			drawDistances(g, dr);
			String pos = "x " + dr.x() + "  y " + dr.y() + "   " + dr.w() + "x" + dr.h() + (guideX >= 0 || guideY >= 0 ? "   snapped" : !spaceHints.isEmpty() ? "   even spacing" : "");
			int lw = font.width(pos) + 8, lx = Math.max(2, Math.min(width - lw - 2, dr.x())), ly = dr.y() >= 16 ? dr.y() - 15 : dr.y() + dr.h() + 4;
			Draw.rounded(g, lx, ly, lx + lw, ly + 12, 2, 0xE0131011);
			g.drawString(font, pos, lx + 4, ly + 2, 0xFFFFFFFF, false);
		}
		if (dragging == null) {
			int hy = 30;
			if (!status.isEmpty()) {
				int sw = font.width(status) + 16, sx = (width - sw) / 2;
				Draw.rounded(g, sx, hy, sx + sw, hy + 15, 3, 0xE0131011);
				g.fill(sx, hy + 13, sx + sw, hy + 15, Theme.accent());
				g.drawString(font, status, sx + 8, hy + 4, 0xFFEDE6E7, false);
				hy += 21;
			}
			if (helpOpen) {
				String[] help = {
					"Drag: move   Scroll: scale   Right-click: hide   R: reset   B: toolbar   H: hide this help",
					"G: grid " + (grid ? "ON" : "off") + "   V: hidden widgets " + (showHidden ? "SHOWN" : "off") + "   L: lock   Ctrl+A: all   Shift-click: multi-select   Alt-drag: no snapping",
					"Arrows: nudge (Shift = grid step)   Ctrl+Z/Y: undo/redo   Ctrl+C/V: copy/paste style   Search: Enter selects matches",
					"Modes: Tab = next mode (" + Modes.name() + ")   M = show/hide selected widget in this mode   P = preset PvP / Grind widgets"
				};
				int cw = 0;
				for (String h : help) cw = Math.max(cw, font.width(h));
				cw += 20;
				int cx = (width - cw) / 2, ch = help.length * 13 + 10;
				g.fill(cx - 1, hy - 1, cx + cw + 1, hy + ch + 1, 0x66000000);
				g.fill(cx, hy, cx + cw, hy + ch, 0xD0131011);
				g.fill(cx, hy, cx + 2, hy + ch, Theme.accent());
				for (int i = 0; i < help.length; i++) {
					g.drawString(font, help[i], (width - font.width(help[i])) / 2, hy + 6 + i * 13, i == 0 ? 0xFFEDE6E7 : 0xFFA89EA2, false);
				}
			}
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
		applyBar();
		if (super.mouseClicked(e, dbl)) return true;
		if (barVisible() && inPanel(e.x(), e.y())) return true;
		if (search != null) search.setFocused(false);
		Module m = hit(e.x(), e.y());
		boolean shift = (e.modifiers() & 1) != 0;
		if (m == null) {
			if (!shift) selected.clear();
			return false;
		}
		if (e.button() == 0) {
			if (shift) {
				if (!selected.remove(m)) selected.add(m);
				return true;
			}
			if (!selected.contains(m)) {
				selected.clear();
				selected.add(m);
			}
			if (m instanceof HudModule gm && Math.round(gm.group.value) >= 1) { // a group moves as one
				for (Module o : Modules.ALL) {
					if (o instanceof HudModule oh && oh != gm && oh.enabled && shown(o) && Math.round(oh.group.value) == Math.round(gm.group.value)) selected.add(o);
				}
			}
			if (locked(m)) {
				status = m.name + " is locked (L to unlock)";
				return true;
			}
			pressSnap = snapshot();
			dragging = m;
			Rect r = rect(m);
			grabX = (int) e.x() - r.x();
			grabY = (int) e.y() - r.y();
			return true;
		}
		if (e.button() == 1) {
			remember();
			m.toggle();
			if (!m.enabled) status = m.name + " hidden (V shows hidden widgets)";
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (dragging == null || e.button() != 0) return super.mouseDragged(e, dx, dy);
		Rect r = rect(dragging);
		int nx = (int) e.x() - grabX, ny = (int) e.y() - grabY;
		guideX = -1;
		guideY = -1;
		spaceHints = new ArrayList<>();
		boolean noSnap = (e.modifiers() & 4) != 0; // Alt held: place it freely
		int sx = noSnap ? nx : snapAxis(nx, r.w(), width, true, ny, r.h());
		int sy = noSnap ? ny : snapAxis(ny, r.h(), height, false, nx, r.w());
		nx = sx;
		ny = sy;
		nx = Math.max(0, Math.min(Math.max(0, width - r.w()), nx));
		ny = Math.max(0, Math.min(Math.max(0, height - r.h()), ny));
		int ddx = nx - r.x(), ddy = ny - r.y();
		moveTo(dragging, nx, ny);
		for (Module o : selected) {
			if (o == dragging || locked(o)) continue;
			Rect orr = rect(o);
			moveTo(o, orr.x() + ddx, orr.y() + ddy);
		}
		return true;
	}

	/**
	 * Snaps one axis to screen edges / center and to the edges and centers of other widgets; falls back to the grid when enabled.
	 * Every candidate carries the line that is really aligned (an edge or a center), so the guide is drawn there.
	 */
	private int snapAxis(int v, int size, int screen, boolean horizontal, int cross, int crossSize) {
		List<int[]> cands = new ArrayList<>(); // {position of the dragged widget, guide line}
		cands.add(new int[] {0, 0});
		cands.add(new int[] {(screen - size) / 2, screen / 2});
		cands.add(new int[] {screen - size, screen - 1});
		for (Module t : targets) {
			if (t == dragging || selected.contains(t) || !t.enabled) continue;
			Rect o = rect(t);
			int p = horizontal ? o.x() : o.y(), s = horizontal ? o.w() : o.h();
			cands.add(new int[] {p, p});                       // my start on its start
			cands.add(new int[] {p + s, p + s});               // my start on its end
			cands.add(new int[] {p - size, p});                // my end on its start
			cands.add(new int[] {p + s - size, p + s});        // my end on its end
			cands.add(new int[] {p + (s - size) / 2, p + s / 2}); // centers together
		}
		int best = v, line = -1, bestD = SNAP + 1;
		for (int[] c : cands) {
			int d = Math.abs(c[0] - v);
			if (d < bestD) {
				bestD = d;
				best = c[0];
				line = c[1];
			}
		}
		// equal spacing wins only when it is closer than any edge / center alignment
		EditorGuides.Cand even = null;
		for (EditorGuides.Cand c : EditorGuides.spacing(horizontal, v, size, cross, crossSize, others())) {
			int d = Math.abs(c.pos() - v);
			if (d < bestD) {
				bestD = d;
				best = c.pos();
				line = -1;
				even = c;
			}
		}
		if (bestD <= SNAP) {
			if (even != null) spaceHints.addAll(even.segs());
			else if (horizontal) guideX = line; else guideY = line;
			return best;
		}
		return grid ? Math.round(v / (float) GRID) * GRID : v;
	}

	/** The widgets the dragged one can line up with: shown, enabled and not part of the selection being moved. */
	private List<EditorGuides.R> others() {
		List<EditorGuides.R> out = new ArrayList<>();
		for (Module t : targets) {
			if (t == dragging || selected.contains(t) || !t.enabled || !shown(t)) continue;
			Rect o = rect(t);
			out.add(new EditorGuides.R(o.x(), o.y(), o.w(), o.h()));
		}
		return out;
	}

	/** Distance lines to the nearest neighbour on every side, plus the equal-gap marks when the widget is snapped to even spacing. */
	private void drawDistances(GuiGraphics g, Rect dr) {
		List<EditorGuides.R> others = others();
		for (EditorGuides.Seg s : EditorGuides.distances(new EditorGuides.R(dr.x(), dr.y(), dr.w(), dr.h()), others, width, height)) {
			GuideLines.draw(g, font, s, 0x99FFFFFF, 0xFFFFFFFF);
		}
		for (EditorGuides.Seg s : spaceHints) GuideLines.draw(g, font, s, 0xFF55FF55, 0xFF55FF55);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		if (pressSnap != null) {
			if (!pressSnap.equals(snapshot())) {
				history.commit(pressSnap);
			}
			pressSnap = null;
		}
		dragging = null;
		guideX = -1;
		guideY = -1;
		spaceHints = new ArrayList<>();
		return super.mouseReleased(e);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		Module m = hit(mx, my);
		if (m == null || sy == 0) return super.mouseScrolled(mx, my, sx, sy);
		if (locked(m)) return true;
		remember();
		if (m instanceof HudModule gm && Math.round(gm.group.value) >= 1) {
			scaleGroup(gm, sy > 0 ? 0.1f : -0.1f);
			return true;
		}
		var s = m instanceof HudModule h ? h.scaleSetting : ((VanillaHud) m).scaleSetting;
		s.set(s.value + (sy > 0 ? 0.1f : -0.1f));
		return true;
	}

	/** Scales every widget of a group by the same factor, keeping their layout relative to the group's top-left corner. */
	private void scaleGroup(HudModule lead, float delta) {
		int gid = Math.round(lead.group.value);
		java.util.List<HudModule> mem = new java.util.ArrayList<>();
		java.util.List<Rect> old = new java.util.ArrayList<>();
		int px = Integer.MAX_VALUE, py = Integer.MAX_VALUE;
		for (Module o : Modules.ALL) {
			if (o instanceof HudModule h && h.enabled && Math.round(h.group.value) == gid) {
				Rect r = h.bounds(width, height);
				mem.add(h);
				old.add(r);
				px = Math.min(px, r.x());
				py = Math.min(py, r.y());
			}
		}
		float before = lead.scaleSetting.value;
		lead.scaleSetting.set(before + delta);
		float f = lead.scaleSetting.value / before;
		if (f == 1f) return;
		for (int i = 0; i < mem.size(); i++) {
			HudModule h = mem.get(i);
			Rect r = old.get(i);
			if (h != lead) h.scaleSetting.set(h.scaleSetting.value * f);
			h.place(Math.round(px + (r.x() - px) * f), Math.round(py + (r.y() - py) * f), width, height);
		}
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		int k = e.key();
		if (search != null && search.isFocused()) {
			if (k == InputConstants.KEY_ESCAPE) {
				search.setFocused(false);
				return true;
			}
			if (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER) {
				selectMatches();
				search.setFocused(false);
				return true;
			}
			return super.keyPressed(e);
		}
		boolean ctrl = (e.modifiers() & 2) != 0, shift = (e.modifiers() & 1) != 0;
		if (ctrl && k == InputConstants.KEY_Z) {
			if (shift) redo(); else undo();
			return true;
		}
		if (ctrl && k == InputConstants.KEY_Y) {
			redo();
			return true;
		}
		if (ctrl && k == InputConstants.KEY_C) {
			copyStyle();
			return true;
		}
		if (ctrl && k == InputConstants.KEY_V) {
			pasteStyle();
			return true;
		}
		if (ctrl && k == InputConstants.KEY_A) {
			selected.clear();
			for (Module m : targets) if (shown(m)) selected.add(m);
			return true;
		}
		if (k == InputConstants.KEY_B) {
			toggleBar();
			return true;
		}
		if (k == InputConstants.KEY_H) {
			helpOpen = !helpOpen;
			return true;
		}
		if (k == InputConstants.KEY_TAB) {
			Modes.cycle(minecraft);
			if (modeBtn != null) modeBtn.setMessage(Component.literal("Mode: " + Modes.name()));
			status = "Now editing " + Modes.name() + " mode: orange boxes are widgets hidden in this mode (M toggles)";
			return true;
		}
		if (k == InputConstants.KEY_M) {
			toggleModeFlag();
			return true;
		}
		if (k == InputConstants.KEY_P) {
			remember();
			int n = Modes.applyPresets();
			status = "Preset applied to " + n + " widgets (PvP-only and Grind-only). Ctrl+Z undoes it.";
			return true;
		}
		if (k == InputConstants.KEY_V) {
			showHidden = !showHidden;
			status = showHidden ? "Showing hidden widgets" : "Hidden widgets are not shown";
			return true;
		}
		if (k == InputConstants.KEY_G) {
			grid = !grid;
			return true;
		}
		if (k == InputConstants.KEY_L) {
			toggleLock();
			return true;
		}
		if (k == InputConstants.KEY_ESCAPE && !selected.isEmpty()) {
			selected.clear();
			return true;
		}
		int dx = k == InputConstants.KEY_LEFT ? -1 : k == InputConstants.KEY_RIGHT ? 1 : 0;
		int dy = k == InputConstants.KEY_UP ? -1 : k == InputConstants.KEY_DOWN ? 1 : 0;
		if (dx != 0 || dy != 0) {
			int step = shift ? GRID : 1;
			List<Module> l = subjects();
			boolean any = false;
			for (Module m : l) if (!locked(m)) any = true;
			if (any) remember();
			for (Module m : l) {
				if (locked(m)) continue;
				Rect r = rect(m);
				moveTo(m, Math.max(0, Math.min(Math.max(0, width - r.w()), r.x() + dx * step)),
					Math.max(0, Math.min(Math.max(0, height - r.h()), r.y() + dy * step)));
			}
			return true;
		}
		if (k == InputConstants.KEY_R) {
			Module m = hit(lastMx, lastMy);
			if (m != null && !locked(m)) {
				remember();
				m.resetToDefaults();
				return true;
			}
		}
		return super.keyPressed(e);
	}
}
