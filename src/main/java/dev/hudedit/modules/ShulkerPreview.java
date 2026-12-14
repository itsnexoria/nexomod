package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.List;

import dev.hudedit.core.Module;
import dev.hudedit.core.Modules;
import dev.hudedit.core.Setting;
import dev.hudedit.core.Draw;
import dev.hudedit.core.Theme;
import dev.hudedit.mixin.AbstractContainerScreenAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;

/** Hover a shulker box in any inventory or container screen to see what is inside, without opening it. */
public final class ShulkerPreview extends Module {
	private static ShulkerPreview INSTANCE;

	private final Setting.Bool summary = add(new Setting.Bool("summary", "Show item totals under the grid", true));

	public ShulkerPreview() {
		super("shulker_preview", "Shulker preview", "Hover a shulker box in any inventory to see its contents.", Category.UTILITY, true);
		INSTANCE = this;
	}

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (screen instanceof AbstractContainerScreen<?>) {
				ScreenEvents.afterRender(screen).register((s, g, mx, my, dt) -> draw(s, g, mx, my));
			}
		});
	}

	private static void draw(Screen s, GuiGraphics g, int mx, int my) {
		ShulkerPreview m = INSTANCE;
		if (m == null || !m.enabled || Modules.panic) return;
		try {
			Slot slot = ((AbstractContainerScreenAccessor) s).hudedit$hoveredSlot();
			if (slot == null || !slot.hasItem()) return;
			ItemStack st = slot.getItem();
			if (!(st.getItem() instanceof BlockItem bi) || !(bi.getBlock() instanceof ShulkerBoxBlock)) return;
			ItemContainerContents c = st.get(DataComponents.CONTAINER);
			List<ItemStack> items = new ArrayList<>();
			if (c != null) for (ItemStack it : c.nonEmptyItems()) items.add(it);
			m.render(s, g, mx, my, st, items);
		} catch (Throwable t) {
			dev.hudedit.core.Log.warn("shulker preview failed, turning it off: " + t);
			m.setEnabled(false);
		}
	}

	private void render(Screen s, GuiGraphics g, int mx, int my, ItemStack shulker, List<ItemStack> items) {
		Minecraft mc = Minecraft.getInstance();
		int pw = 9 * 18 + 8;
		boolean empty = items.isEmpty();
		int rows = empty ? 0 : 3;
		int ph = 14 + (empty ? 14 : rows * 18 + 4) + (summary.value && !empty ? 12 : 0);
		int x = Math.max(2, Math.min(mx - pw / 2, s.width - pw - 2));
		int y = my - ph - 30; // above the vanilla tooltip, which hangs below the cursor
		if (y < 2) y = Math.min(my + 90, s.height - ph - 2);
		if (Theme.frosted()) {
			Draw.glass(g, x, y, x + pw, y + ph, 3, Theme.body());
		} else {
			g.fill(x - 1, y - 1, x + pw + 1, y + ph + 1, Theme.accent());
			g.fill(x, y, x + pw, y + ph, Theme.body());
		}
		g.fill(x, y, x + pw, y + 12, Theme.head());
		g.drawString(mc.font, shulker.getHoverName().getString(), x + 4, y + 2, Theme.headText(), true);
		if (empty) {
			g.drawString(mc.font, "Empty", x + 4, y + 18, 0xFFAAAAAA, true);
			return;
		}
		int total = 0;
		for (int i = 0; i < items.size() && i < 27; i++) {
			ItemStack it = items.get(i);
			int sx = x + 4 + (i % 9) * 18, sy = y + 15 + (i / 9) * 18;
			g.fill(sx, sy, sx + 17, sy + 17, 0x33FFFFFF);
			g.renderItem(it, sx + 1, sy + 1);
			g.renderItemDecorations(mc.font, it, sx + 1, sy + 1);
			if (ItemSearch.active()) {
				if (ItemSearch.matches(it)) {
					int c = 0xFFFFC857;
					g.fill(sx, sy, sx + 17, sy + 1, c);
					g.fill(sx, sy + 16, sx + 17, sy + 17, c);
					g.fill(sx, sy, sx + 1, sy + 17, c);
					g.fill(sx + 16, sy, sx + 17, sy + 17, c);
				} else {
					g.fill(sx, sy, sx + 17, sy + 17, 0xB0101014);
				}
			}
		}
		for (ItemStack it : items) total += it.getCount();
		if (summary.value) {
			int hits = 0;
			if (ItemSearch.active()) for (ItemStack it : items) if (ItemSearch.matches(it)) hits += it.getCount();
			g.drawString(mc.font, ItemSearch.active() ? hits + " match \"" + ItemSearch.get() + "\"" : items.size() + " stacks, " + total + " items",
				x + 4, y + ph - 11, ItemSearch.active() ? 0xFFFFC857 : 0xFFBBBBBB, true);
		}
	}
}
