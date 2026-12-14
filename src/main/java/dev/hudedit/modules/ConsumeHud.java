package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.List;

import dev.hudedit.core.HudModule;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Remembers the last things you ate/drank (gapples, potions, chorus...) and shows how long ago. */
public final class ConsumeHud extends HudModule {
	private record Entry(ItemStack stack, long at) {}

	private static final List<Entry> LOG = new ArrayList<>();
	private static final int ROW = 14;

	private final Setting.Num rows = add(new Setting.Num("rows", "Max rows", 4, 1, 8, 1));
	private final Setting.Num keep = add(new Setting.Num("keep", "Keep for (seconds)", 60, 10, 300, 10));
	private final Setting.Bool onlyKey = add(new Setting.Bool("onlykey", "Only gapples, potions, totem-like items", false));
	private boolean armed;

	public ConsumeHud() {
		super("consume", "Consume timers", "Time since you last ate a gapple, drank a potion, etc.", Anchor.BL, 6, -110, false);
	}

	private static boolean key(ItemStack s) {
		return s.is(Items.GOLDEN_APPLE) || s.is(Items.ENCHANTED_GOLDEN_APPLE) || s.is(Items.POTION)
			|| s.is(Items.CHORUS_FRUIT) || s.is(Items.MILK_BUCKET);
	}

	@Override
	public void tick() {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null) return;
		if (p.isUsingItem()) {
			ItemStack st = p.getUseItem();
			if (!armed && p.getUseItemRemainingTicks() <= 1 && (key(st) || (!onlyKey.value && st.has(DataComponents.FOOD)))) {
				armed = true;
				LOG.add(0, new Entry(st.copyWithCount(1), System.currentTimeMillis()));
				while (LOG.size() > 12) LOG.remove(LOG.size() - 1);
			}
		} else {
			armed = false;
		}
	}

	private List<Entry> live() {
		List<Entry> out = new ArrayList<>();
		long now = System.currentTimeMillis();
		for (Entry e : LOG) {
			if (out.size() < rows.i() && now - e.at() < keep.i() * 1000L) out.add(e);
		}
		return out;
	}

	private List<Entry> liveOrSample() {
		List<Entry> l = live();
		if (l.isEmpty()) l.add(new Entry(new ItemStack(Items.GOLDEN_APPLE), System.currentTimeMillis() - 12000));
		return l;
	}

	@Override
	public void render(GuiGraphics g) {
		if (Minecraft.getInstance().player == null || idle() || live().isEmpty()) return;
		super.render(g);
	}

	private static String ago(long at) {
		long s = (System.currentTimeMillis() - at) / 1000;
		return dev.hudedit.core.Fmt.mmss(s);
	}

	@Override
	protected int contentW(Minecraft mc) {
		int w = 0;
		for (Entry e : liveOrSample()) w = Math.max(w, mc.font.width(ago(e.at())));
		return 20 + w;
	}

	@Override
	protected int contentH(Minecraft mc) {
		return liveOrSample().size() * ROW - 2;
	}

	@Override
	protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
		int i = 0;
		for (Entry e : liveOrSample()) {
			int ry = y + i++ * ROW;
			g.renderItem(e.stack(), x, ry);
			text(g, mc, ago(e.at()), x + 19, ry + 4);
		}
	}
}
