package dev.hudedit.gui;

import dev.hudedit.core.Modules;
import dev.hudedit.core.Draw;
import dev.hudedit.core.Theme;
import dev.hudedit.modules.WeaponSwap;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Swap profile editor: one row per weapon type with its own swap slot, swap-back delay and an on/off switch, and a live
 * hotbar preview. Hover a row to see which slot it swaps to (gold) and which hotbar slots hold that weapon type (green).
 */
public final class SwapProfileScreen extends Screen {
	private static final int ROW_Y = 96, ROW_H = 24, SLOT = 22;
	private final Screen parent;

	public SwapProfileScreen(Screen parent) {
		super(Component.literal("Swap profile editor"));
		this.parent = parent;
	}

	private WeaponSwap ws() {
		return WeaponSwap.INSTANCE;
	}

	private void changed() {
		Modules.save();
		rebuildWidgets();
	}

	@Override
	protected void init() {
		WeaponSwap w = ws();
		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(width - 70, 5, 60, 18).build());
		if (w == null) return;
		addRenderableWidget(Button.builder(Component.literal(w.enabled ? "Module: ON" : "Module: OFF"), b -> {
			w.setEnabled(!w.enabled);
			changed();
		}).bounds(width - 160, 5, 84, 18).build());
		int x = Math.max(8, (width - 420) / 2);
		for (int c = 0; c < WeaponSwap.CLASSES.length; c++) {
			final int ci = c;
			int y = ROW_Y + c * ROW_H;
			int sx = x + 112;
			addRenderableWidget(Button.builder(Component.literal("-"), b -> {
				w.ruleSlot[ci] = (w.ruleSlot[ci] + 9) % 10;
				changed();
			}).bounds(sx, y, 16, 18).build());
			addRenderableWidget(Button.builder(Component.literal(slotLabel(w, ci)), b -> {
				w.ruleSlot[ci] = 0;
				changed();
			}).bounds(sx + 18, y, 84, 18).build());
			addRenderableWidget(Button.builder(Component.literal("+"), b -> {
				w.ruleSlot[ci] = (w.ruleSlot[ci] + 1) % 10;
				changed();
			}).bounds(sx + 104, y, 16, 18).build());
			int dx = sx + 130;
			addRenderableWidget(Button.builder(Component.literal("-"), b -> {
				w.ruleDelay[ci] = (w.ruleDelay[ci] + 8) % 9;
				changed();
			}).bounds(dx, y, 16, 18).build());
			addRenderableWidget(Button.builder(Component.literal(w.ruleDelay[ci] == 0 ? "default (" + w.defaultDelay() + "t)" : w.ruleDelay[ci] + " ticks"), b -> {
				w.ruleDelay[ci] = 0;
				changed();
			}).bounds(dx + 18, y, 78, 18).build());
			addRenderableWidget(Button.builder(Component.literal("+"), b -> {
				w.ruleDelay[ci] = (w.ruleDelay[ci] + 1) % 9;
				changed();
			}).bounds(dx + 98, y, 16, 18).build());
			addRenderableWidget(Button.builder(Component.literal(w.ruleOff[ci] ? "No swap" : "Swaps"), b -> {
				w.ruleOff[ci] = !w.ruleOff[ci];
				changed();
			}).bounds(dx + 122, y, 58, 18).build());
		}
	}

	private static String slotLabel(WeaponSwap w, int c) {
		return w.ruleSlot[c] == 0 ? "default (slot " + w.defaultSlot() + ")" : "slot " + w.ruleSlot[c];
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
		g.drawString(font, "Swap profile editor - what you hold decides where the swap goes", 8, 8, Theme.headText(), true);
		WeaponSwap w = ws();
		if (w == null) return;
		int x = Math.max(8, (width - 420) / 2);

		// hovered row -> its swap slot and the hotbar slots holding that weapon type
		int hover = my >= ROW_Y && my < ROW_Y + ROW_H * WeaponSwap.CLASSES.length && mx >= x && mx < x + 430 ? (my - ROW_Y) / ROW_H : -1;
		int hx = (width - SLOT * 9) / 2, hy = 44;
		g.drawString(font, "Your hotbar", hx, hy - 12, 0xFFAAAAAA, false);
		for (int i = 0; i < 9; i++) {
			int sx = hx + i * SLOT;
			ItemStack st = minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getInventory().getItem(i);
			g.fill(sx, hy, sx + SLOT - 2, hy + SLOT - 2, 0xFF22262E);
			int border = 0;
			if (hover >= 0) {
				int target = (w.ruleSlot[hover] > 0 ? w.ruleSlot[hover] : w.defaultSlot()) - 1;
				if (i == target && !w.ruleOff[hover]) border = 0xFFFFC857;
				else if (WeaponSwap.classOf(st) == hover && !st.isEmpty()) border = 0xFF55FF55;
			}
			if (minecraft.player != null && minecraft.player.getInventory().getSelectedSlot() == i && border == 0) border = 0x88FFFFFF;
			if (border != 0) {
				g.fill(sx, hy, sx + SLOT - 2, hy + 1, border);
				g.fill(sx, hy + SLOT - 3, sx + SLOT - 2, hy + SLOT - 2, border);
				g.fill(sx, hy, sx + 1, hy + SLOT - 2, border);
				g.fill(sx + SLOT - 3, hy, sx + SLOT - 2, hy + SLOT - 2, border);
			}
			if (!st.isEmpty()) Icons.draw(g, st, sx + 2, hy + 2, 1f);
			g.drawString(font, String.valueOf(i + 1), sx + 2, hy + SLOT, 0xFF888888, false);
		}
		g.drawString(font, "gold = swaps to this slot   green = holds this weapon type   white = selected", hx, hy + SLOT + 12, 0xFF888888, false);

		g.drawString(font, "Weapon you hold", x, ROW_Y - 12, 0xFFAAAAAA, false);
		g.drawString(font, "Swap to", x + 112, ROW_Y - 12, 0xFFAAAAAA, false);
		g.drawString(font, "Swap back after", x + 242, ROW_Y - 12, 0xFFAAAAAA, false);
		for (int c = 0; c < WeaponSwap.CLASSES.length; c++) {
			int y = ROW_Y + c * ROW_H;
			if (c == hover) g.fill(x - 4, y - 2, x + 430, y + 20, 0x22FFFFFF);
			g.drawString(font, WeaponSwap.CLASSES[c], x, y + 5, w.ruleOff[c] ? 0xFF777777 : 0xFFFFFFFF, true);
		}
		g.drawString(font, "Click the middle button of a row to reset it to the default. 'No swap' keeps that weapon from swapping automatically;"
			, x, ROW_Y + ROW_H * WeaponSwap.CLASSES.length + 8, 0xFF888888, false);
		g.drawString(font, "the swap key still works. Servers with anti-cheat may flag fast slot changes.", x, ROW_Y + ROW_H * WeaponSwap.CLASSES.length + 20, 0xFF888888, false);
	}
}
