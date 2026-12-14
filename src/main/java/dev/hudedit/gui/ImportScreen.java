package dev.hudedit.gui;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.google.gson.JsonObject;

import dev.hudedit.core.BundleFilter.Section;
import dev.hudedit.core.SettingsBundle;
import dev.hudedit.core.Draw;
import dev.hudedit.core.Theme;
import dev.hudedit.modules.Toasts;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Pick which parts of a settings export to import (theme only, keybinds only, ...). Your current setup is saved first. */
public final class ImportScreen extends Screen {
	private final Screen parent;
	private final JsonObject bundle;
	private final List<Section> offered = new ArrayList<>();
	private final Set<Section> chosen = EnumSet.noneOf(Section.class);
	private final int changes;
	private int moduleChanges, themeChanges;

	public ImportScreen(Screen parent, JsonObject bundle) {
		super(Component.literal("Import settings"));
		this.parent = parent;
		this.bundle = bundle;
		int n;
		try {
			java.util.List<String> d = SettingsBundle.diff(bundle);
			n = d.size();
			for (String line : d) {
				if (line.startsWith("theme.")) themeChanges++;
				else moduleChanges++;
			}
		} catch (Exception e) {
			dev.hudedit.core.Log.debug("ImportScreen.init", e);
			n = -1;
		}
		this.changes = n;
		Set<Section> available = SettingsBundle.available(bundle);
		for (Section s : Section.values()) {
			if (!available.contains(s)) continue;
			offered.add(s);
			if (s != Section.MACROS) chosen.add(s); // macros send chat / commands, so they are opt-in
		}
	}

	private Component label(Section s) {
		String extra = s == Section.MACROS ? "  (off by default)"
			: changes < 0 ? ""
			: s == Section.MODULES ? "  (" + moduleChanges + " changes)"
			: s == Section.THEME ? "  (" + themeChanges + " changes)" : "";
		return Component.literal((chosen.contains(s) ? "[x] " : "[ ] ") + s.label + extra);
	}

	@Override
	protected void init() {
		int w = 300, x = (width - w) / 2, y = 56;
		for (int i = 0; i < offered.size(); i++) {
			final Section s = offered.get(i);
			addRenderableWidget(Button.builder(label(s), b -> {
				if (!chosen.remove(s)) chosen.add(s);
				b.setMessage(label(s));
			}).bounds(x, y + i * 24, w, 20).build());
		}
		int by = y + offered.size() * 24 + 12;
		if (!offered.isEmpty()) {
			addRenderableWidget(Button.builder(Component.literal("Import selected"), b -> {
				Toasts.push(minecraft, SettingsBundle.apply(minecraft, bundle, chosen));
				onClose();
			}).bounds(x, by, 145, 20).build());
		}
		addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose()).bounds(x + w - 145, by, 145, 20).build());
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}

	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
		if (Theme.frosted()) super.renderBackground(g, mx, my, pt); // the game's menu blur
		Draw.screenBack(g, width, height);
		Draw.headerBar(g, width);
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		g.drawString(font, "Import settings: choose what to import", 8, 8, Theme.headText(), true);
		int x = (width - 300) / 2;
		g.drawString(font, SettingsBundle.describe(bundle) + (changes >= 0 ? "  |  " + changes + " module/theme values differ from now" : ""), x, 38, 0xFFBBBBBB, false);
		if (offered.isEmpty()) g.drawString(font, "This export contains nothing to import.", x, 60, 0xFFFF8888, false);
		else g.drawString(font, "Your current setup is saved first, undo with /nexo settings import before-last-import", x, height - 20, 0xFF888888, false);
	}
}
