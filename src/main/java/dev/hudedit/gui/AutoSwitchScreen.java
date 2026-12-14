package dev.hudedit.gui;

import java.util.List;

import dev.hudedit.core.AutoSwitch;
import dev.hudedit.core.KeyProfiles;
import dev.hudedit.core.Modules;
import dev.hudedit.core.Draw;
import dev.hudedit.core.Theme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Per-server and per-mod-state rules for keybind profiles and layouts. Click a button to cycle its value. */
public final class AutoSwitchScreen extends Screen {
	private final Screen parent;
	private int px, py, pw, ph;
	private Button serverKeys, serverLayout, pvpKeys;

	public AutoSwitchScreen(Screen parent) {
		super(Component.literal("Auto-switch"));
		this.parent = parent;
	}

	private String server() {
		return minecraft.level == null ? null : Modules.serverKey(minecraft);
	}

	private static String next(String cur, List<String> names) {
		if (cur == null) return names.isEmpty() ? null : names.get(0);
		int i = names.indexOf(cur);
		return i < 0 || i + 1 >= names.size() ? null : names.get(i + 1);
	}

	private void refresh() {
		String s = server();
		serverKeys.setMessage(Component.literal("Keys on this server: " + (s == null ? "join a world" : nz(AutoSwitch.SERVER_KEYS.get(s)))));
		int l = s == null ? 0 : Modules.AUTO.getOrDefault(s, 0);
		serverLayout.setMessage(Component.literal("Layout on this server: " + (s == null ? "join a world" : l == 0 ? "off" : "Layout " + l)));
		pvpKeys.setMessage(Component.literal("When PvP mode is on, keys: " + nz(AutoSwitch.STATES.get("pvp_mode"))));
		serverKeys.active = s != null;
		serverLayout.active = s != null;
	}

	private static String nz(String s) {
		return s == null ? "off" : s;
	}

	@Override
	protected void init() {
		AutoSwitch.ensureLoaded();
		KeyProfiles.ensureLoaded(minecraft);
		pw = Math.min(width - 20, 420);
		ph = Math.min(height - 16, 300);
		px = (width - pw) / 2;
		py = (height - ph) / 2;
		int bx = px + 12, bw = pw - 24, y = py + 62;
		serverKeys = Button.builder(Component.literal(""), b -> {
			String s = server();
			if (s == null) return;
			AutoSwitch.setServer(s, next(AutoSwitch.SERVER_KEYS.get(s), KeyProfiles.names()));
			refresh();
		}).bounds(bx, y, bw, 20).build();
		serverLayout = Button.builder(Component.literal(""), b -> {
			String s = server();
			if (s == null) return;
			int cur = (Modules.AUTO.getOrDefault(s, 0) + 1) % 4;
			if (cur == 0) Modules.AUTO.remove(s); else Modules.AUTO.put(s, cur);
			Modules.save();
			refresh();
		}).bounds(bx, y + 24, bw, 20).build();
		pvpKeys = Button.builder(Component.literal(""), b -> {
			AutoSwitch.setState("pvp_mode", next(AutoSwitch.STATES.get("pvp_mode"), KeyProfiles.names()));
			refresh();
		}).bounds(bx, y + 56, bw, 20).build();
		addRenderableWidget(serverKeys);
		addRenderableWidget(serverLayout);
		addRenderableWidget(pvpKeys);
		addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose())
			.bounds(px + pw - 108, py + ph - 24, 100, 20).build());
		refresh();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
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
		g.fill(px, py, px + pw, py + 26, Theme.head());
		g.fill(px, py + 25, px + pw, py + 26, Theme.accent());
		g.drawString(font, "Auto-switch", px + 8, py + 9, Theme.headText(), true);
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		int x = px + 12, w = pw - 24;
		String s = server();
		g.drawString(font, "Current server: " + (s == null ? "(not in a world)" : s), x, py + 34, Theme.text(), false);
		g.drawString(font, "Click a button to cycle: off > each profile / layout.", x, py + 46, Theme.textOff(), false);
		int y = py + 62 + 56 + 26;
		g.drawString(font, font.plainSubstrByWidth("Your previous keys come back when the rule ends (leave server / PvP mode off).", w), x, y, Theme.textOff(), false);
		y += 14;
		g.drawString(font, "Server rules (keys / layout):", x, y, Theme.accent(), false);
		y += 12;
		java.util.Set<String> servers = new java.util.LinkedHashSet<>(AutoSwitch.SERVER_KEYS.keySet());
		servers.addAll(Modules.AUTO.keySet());
		int shown = 0;
		for (String sv : servers) {
			if (y > py + ph - 40 || shown++ > 8) break;
			int l = Modules.AUTO.getOrDefault(sv, 0);
			String line = sv + ":  keys " + nz(AutoSwitch.SERVER_KEYS.get(sv)) + ", layout " + (l == 0 ? "off" : l);
			g.drawString(font, font.plainSubstrByWidth(line, w), x, y, Theme.text(), false);
			y += 10;
		}
		if (servers.isEmpty()) g.drawString(font, "none yet", x, y, Theme.textOff(), false);
		y += 14;
		for (var e : AutoSwitch.STATES.entrySet()) {
			if (e.getKey().equals("pvp_mode") || y > py + ph - 32) continue;
			g.drawString(font, font.plainSubstrByWidth("State rule: " + e.getKey() + " -> " + e.getValue(), w), x, y, Theme.text(), false);
			y += 10;
		}
	}
}
