package dev.hudedit.modules;

import dev.hudedit.core.HudModule;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/** Shows your inventory contents on the HUD. */
public final class InventoryHud extends HudModule {
	private final Setting.Bool hotbar = add(new Setting.Bool("hotbar", "Include hotbar", false));

	public InventoryHud() {
		super("inventory_hud", "Inventory", "Your inventory contents on the HUD.", Anchor.BR, -4, -60, false);
	}

	private int rows() {
		return hotbar.value ? 4 : 3;
	}

	@Override
	protected int contentW(Minecraft mc) {
		return 9 * 18;
	}

	@Override
	protected int contentH(Minecraft mc) {
		return rows() * 18;
	}

	@Override
	protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
		if (mc.player == null) return;
		var inv = mc.player.getInventory();
		for (int r = 0; r < rows(); r++) {
			for (int c = 0; c < 9; c++) {
				int idx = r == 3 ? c : 9 + r * 9 + c;
				int sx = x + c * 18, sy = y + r * 18;
				g.fill(sx, sy, sx + 17, sy + 17, 0x30FFFFFF);
				ItemStack s = inv.getItem(idx);
				if (s.isEmpty()) continue;
				g.renderItem(s, sx + 1, sy + 1);
				g.renderItemDecorations(mc.font, s, sx + 1, sy + 1);
			}
		}
	}
}
