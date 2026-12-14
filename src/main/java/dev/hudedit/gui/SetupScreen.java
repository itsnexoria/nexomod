package dev.hudedit.gui;

import dev.hudedit.core.SetupPresets;
import dev.hudedit.core.Draw;
import dev.hudedit.core.Theme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Pick a starting setup. Opens with /nexo setup (and from the command palette); nothing you changed is lost. */
public final class SetupScreen extends Screen {
	private final Screen parent;

	public SetupScreen(Screen parent) {
		super(Component.literal("Nexo setup"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int w = 300, x = (width - w) / 2, y = 56;
		for (int i = 0; i < SetupPresets.NAMES.length; i++) {
			final int idx = i;
			addRenderableWidget(Button.builder(Component.literal(SetupPresets.NAMES[i]), b -> {
				int n = SetupPresets.apply(idx);
				SetupPresets.announce(minecraft, idx, n);
				onClose();
			}).bounds(x, y + i * 44, 90, 20).build());
		}
		addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose()).bounds(x, y + SetupPresets.NAMES.length * 44 + 4, 90, 20).build());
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
		g.drawString(font, "Choose a starting setup", 8, 8, Theme.headText(), true);
		int x = (width - 300) / 2;
		for (int i = 0; i < SetupPresets.NAMES.length; i++) {
			g.drawString(font, SetupPresets.INFO[i], x + 98, 56 + i * 44 + 6, 0xFFBBBBBB, false);
		}
	}
}
