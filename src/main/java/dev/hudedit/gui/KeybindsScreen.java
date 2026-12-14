package dev.hudedit.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.mojang.blaze3d.platform.InputConstants;

import dev.hudedit.HudEditClient;
import dev.hudedit.core.KeyProfiles;
import dev.hudedit.core.Draw;
import dev.hudedit.core.Theme;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Keybinds + keybind profiles. Profiles cover every key (vanilla and other mods too). Click a row, then press a key
 * or mouse button; right-click clears. Changes are saved into the active profile automatically.
 */
public final class KeybindsScreen extends Screen {
	private static final int ROW = 16, HEAD = 26, PBAR = 26, FOOT = 40;
	private static boolean allKeys;

	private final Screen parent;
	private final List<KeyMapping> all = new ArrayList<>();
	private EditBox search, nameBox;
	private String query = "";
	private KeyMapping listening;
	private int scroll;
	private String status = "";
	private int px, py, pw, ph;

	public KeybindsScreen(Screen parent) {
		super(Component.literal("Nexo Keybinds"));
		this.parent = parent;
	}

	private static String label(KeyMapping km) {
		return Component.translatable(km.getName()).getString();
	}

	private static String keyName(KeyMapping km) {
		return km.isUnbound() ? "None" : km.getTranslatedKeyMessage().getString();
	}

	private void collect() {
		all.clear();
		for (KeyMapping km : minecraft.options.keyMappings) {
			if (allKeys || km.getCategory() == HudEditClient.CATEGORY) all.add(km);
		}
		all.sort((a, b) -> label(a).compareToIgnoreCase(label(b)));
		scroll = 0;
	}

	private void changed(String msg) {
		KeyMapping.resetMapping();
		minecraft.options.save();
		KeyProfiles.saveActive(minecraft);
		status = msg;
	}

	@Override
	protected void init() {
		KeyProfiles.ensureLoaded(minecraft);
		pw = Math.min(width - 20, 480);
		ph = Math.min(height - 16, 330);
		px = (width - pw) / 2;
		py = (height - ph) / 2;
		collect();

		search = new EditBox(font, px + pw - 156, py + 5, 150, 16, Component.literal("Search"));
		search.setHint(Component.literal("Search keybinds..."));
		search.setValue(query);
		search.setResponder(s -> {
			query = s.toLowerCase(Locale.ROOT).trim();
			scroll = 0;
		});
		addRenderableWidget(search);

		int by = py + HEAD + 4;
		addRenderableWidget(Button.builder(Component.literal("<"), b -> switchProfile(-1)).bounds(px + 8, by, 18, 18).build());
		nameBox = new EditBox(font, px + 28, by + 1, 112, 16, Component.literal("Profile name"));
		nameBox.setValue(KeyProfiles.active);
		addRenderableWidget(nameBox);
		addRenderableWidget(Button.builder(Component.literal(">"), b -> switchProfile(1)).bounds(px + 142, by, 18, 18).build());
		addRenderableWidget(Button.builder(Component.literal("Rename"), b -> {
			status = KeyProfiles.rename(minecraft, KeyProfiles.active, nameBox.getValue())
				? "Renamed to " + KeyProfiles.active : "Could not rename (name empty or already used)";
			nameBox.setValue(KeyProfiles.active);
		}).bounds(px + 164, by, 52, 18).build());
		addRenderableWidget(Button.builder(Component.literal("New"), b -> {
			String n = KeyProfiles.create(minecraft, nameBox.getValue().equals(KeyProfiles.active) ? "Profile" : nameBox.getValue());
			nameBox.setValue(n);
			status = "Created profile " + n + " from your current keys";
		}).bounds(px + 218, by, 38, 18).build());
		addRenderableWidget(Button.builder(Component.literal("Delete"), b -> {
			String old = KeyProfiles.active;
			if (KeyProfiles.delete(minecraft, old)) {
				nameBox.setValue(KeyProfiles.active);
				status = "Deleted " + old + ", now using " + KeyProfiles.active;
			} else {
				status = "You need at least one profile";
			}
		}).bounds(px + 258, by, 46, 18).build());
		addRenderableWidget(Button.builder(Component.literal(allKeys ? "Showing: ALL keys" : "Showing: Nexo keys"), b -> {
			allKeys = !allKeys;
			b.setMessage(Component.literal(allKeys ? "Showing: ALL keys" : "Showing: Nexo keys"));
			collect();
		}).bounds(px + 308, by, Math.max(80, pw - 316), 18).build());

		int fy = py + ph - 24;
		addRenderableWidget(Button.builder(Component.literal("Reset shown to default"), b -> {
			for (KeyMapping km : all) km.setKey(km.getDefaultKey());
			changed("Shown keys reset to their defaults");
		}).bounds(px + 8, fy, 136, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Clear shown"), b -> {
			for (KeyMapping km : all) km.setKey(InputConstants.UNKNOWN);
			changed("Shown keys cleared");
		}).bounds(px + 148, fy, 84, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose())
			.bounds(px + pw - 108, fy, 100, 20).build());
	}

	private void switchProfile(int dir) {
		List<String> n = KeyProfiles.names();
		int i = Math.floorMod(n.indexOf(KeyProfiles.active) + dir, n.size());
		if (KeyProfiles.apply(minecraft, n.get(i))) {
			nameBox.setValue(KeyProfiles.active);
			status = "Switched to profile " + KeyProfiles.active + " (every key was replaced)";
		}
	}

	private List<KeyMapping> shown() {
		List<KeyMapping> l = new ArrayList<>();
		for (KeyMapping km : all) {
			if (query.isEmpty() || label(km).toLowerCase(Locale.ROOT).contains(query)
				|| keyName(km).toLowerCase(Locale.ROOT).contains(query)) l.add(km);
		}
		return l;
	}

	private Map<String, Integer> usage() {
		Map<String, Integer> m = new HashMap<>();
		for (KeyMapping km : minecraft.options.keyMappings) {
			if (!km.isUnbound()) m.merge(km.getTranslatedKeyMessage().getString(), 1, Integer::sum);
		}
		return m;
	}

	private int top() {
		return py + HEAD + PBAR;
	}

	private int viewH() {
		return ph - HEAD - PBAR - FOOT;
	}

	private int maxScroll(int count) {
		return Math.max(0, count * ROW - viewH());
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		minecraft.options.save();
		KeyProfiles.saveActive(minecraft);
		minecraft.setScreen(parent);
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
		g.fill(px, py, px + pw, py + HEAD, Theme.head());
		g.fill(px, py + HEAD - 1, px + pw, py + HEAD, Theme.accent());
		g.drawString(font, "Keybinds & profiles", px + 8, py + 9, Theme.headText(), true);
		g.fill(px, py + HEAD + PBAR - 1, px + pw, py + HEAD + PBAR, 0x40FFFFFF);
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		List<KeyMapping> list = shown();
		Map<String, Integer> use = usage();
		scroll = Math.max(0, Math.min(maxScroll(list.size()), scroll));
		int vy = top(), vh = viewH();
		g.enableScissor(px, vy, px + pw, vy + vh);
		for (int i = 0; i < list.size(); i++) {
			KeyMapping km = list.get(i);
			int ry = vy + i * ROW - scroll;
			if (ry + ROW < vy || ry > vy + vh) continue;
			boolean hov = mx >= px && mx < px + pw && my >= ry && my < ry + ROW && my >= vy && my < vy + vh;
			g.fill(px + 4, ry, px + pw - 4, ry + ROW - 1, listening == km ? 0x80336699 : hov ? Theme.rowHover() : Theme.row());
			g.drawString(font, label(km), px + 10, ry + 4, Theme.text(), false);
			String k = listening == km ? "press a key..." : keyName(km);
			boolean clash = !km.isUnbound() && use.getOrDefault(km.getTranslatedKeyMessage().getString(), 0) > 1;
			int col = listening == km ? 0xFFFFFFFF : clash ? 0xFFFFAA00 : km.isUnbound() ? Theme.textOff() : Theme.accent();
			g.drawString(font, k, px + pw - 12 - font.width(k), ry + 4, col, false);
			if (clash && listening != km) g.drawString(font, "!", px + pw - 18 - font.width(k), ry + 4, 0xFFFFAA00, false);
		}
		g.disableScissor();
		if (list.isEmpty()) g.drawString(font, "No keybinds match", px + 10, vy + 6, Theme.textOff(), false);
		String hint = status.isEmpty()
			? "Profile: " + KeyProfiles.active + "  |  click row = rebind, right-click = clear, ! = key used twice"
			: status;
		g.drawString(font, font.plainSubstrByWidth(hint, pw - 16), px + 8, py + ph - 36, 0xFFBBBBBB, true);
	}

	private KeyMapping rowAt(double mx, double my) {
		if (mx < px || mx >= px + pw || my < top() || my >= top() + viewH()) return null;
		int i = (int) ((my - top() + scroll) / ROW);
		List<KeyMapping> list = shown();
		return i >= 0 && i < list.size() ? list.get(i) : null;
	}

	private void bind(KeyMapping km, InputConstants.Key key) {
		km.setKey(key);
		listening = null;
		changed(label(km) + ": " + keyName(km) + "  (saved to profile " + KeyProfiles.active + ")");
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
		if (listening != null) {
			bind(listening, InputConstants.Type.MOUSE.getOrCreate(e.button()));
			return true;
		}
		if (super.mouseClicked(e, dbl)) return true;
		KeyMapping km = rowAt(e.x(), e.y());
		if (km == null) return false;
		if (e.button() == 1) {
			bind(km, InputConstants.UNKNOWN);
		} else if (e.button() == 0) {
			listening = km;
			status = "";
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (listening != null) {
			int k = e.key();
			if (k == InputConstants.KEY_ESCAPE) {
				listening = null;
			} else if (k == InputConstants.KEY_BACKSPACE || k == InputConstants.KEY_DELETE) {
				bind(listening, InputConstants.UNKNOWN);
			} else {
				bind(listening, InputConstants.Type.KEYSYM.getOrCreate(k));
			}
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		scroll = Math.max(0, Math.min(maxScroll(shown().size()), scroll - (int) (sy * ROW * 2)));
		return true;
	}
}
