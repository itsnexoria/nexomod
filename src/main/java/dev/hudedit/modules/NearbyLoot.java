package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.hudedit.core.HudModule;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;

/** Dropped items around you, grouped by type, with the count, the distance to the nearest one and which way it is. */
public final class NearbyLoot extends HudModule {
	private record Row(ItemStack stack, String text) {}

	private static final class Agg {
		final ItemStack sample;
		int count;
		double dist = 1e9;
		ItemEntity nearest;

		Agg(ItemStack s) {
			sample = s;
		}
	}

	private static final int ROW = 18;
	private static final Set<Item> VALUABLE = Set.of(Items.DIAMOND, Items.EMERALD, Items.NETHERITE_INGOT, Items.NETHERITE_SCRAP,
		Items.ANCIENT_DEBRIS, Items.TOTEM_OF_UNDYING, Items.ELYTRA, Items.GOLDEN_APPLE, Items.ENDER_PEARL, Items.NETHER_STAR,
		Items.DIAMOND_BLOCK, Items.GOLD_INGOT);
	private static final String[] ARROWS = {"^", "^>", ">", "v>", "v", "<v", "<", "<^"};

	private final Setting.Num radius = add(new Setting.Num("radius", "Radius (blocks)", 24, 8, 48, 4));
	private final Setting.Num maxRows = add(new Setting.Num("rows", "Max rows", 6, 3, 10, 1));
	private final Setting.Choice filter = add(new Setting.Choice("filter", "Show", 0, "All items", "Valuable only"));
	private final Setting.Bool dir = add(new Setting.Bool("dir", "Show direction", true));

	private List<Row> rows = new ArrayList<>();
	private int ticks;

	public NearbyLoot() {
		super("nearby_loot", "Nearby loot", "Dropped items around you with count, distance and direction.", Anchor.L, 4, 30, true);
	}

	private boolean valuable(ItemStack st) {
		return st.getRarity() != Rarity.COMMON || st.isEnchanted() || VALUABLE.contains(st.getItem());
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null) {
			rows = new ArrayList<>();
			return;
		}
		if (++ticks % 5 != 0) return;
		Map<Item, Agg> map = new LinkedHashMap<>();
		for (ItemEntity e : mc.level.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(radius.value))) {
			ItemStack st = e.getItem();
			if (st.isEmpty()) continue;
			double d = p.distanceTo(e);
			if (d > radius.value) continue;
			if (filter.index == 1 && !valuable(st)) continue;
			Agg a = map.computeIfAbsent(st.getItem(), k -> new Agg(st.copy()));
			a.count += st.getCount();
			if (d < a.dist) {
				a.dist = d;
				a.nearest = e;
			}
		}
		List<Agg> list = new ArrayList<>(map.values());
		list.sort(Comparator.comparingDouble(a -> a.dist));
		List<Row> out = new ArrayList<>();
		for (int i = 0; i < list.size() && i < maxRows.i(); i++) {
			Agg a = list.get(i);
			ItemStack shown = a.sample.copy();
			shown.setCount(Math.min(a.count, 9999));
			String t = Math.round(a.dist) + "m" + (dir.value && a.nearest != null ? " " + arrow(p, a.nearest) : "");
			out.add(new Row(shown, t));
		}
		rows = out;
	}

	/** Where the item is relative to where you are looking: ^ ahead, > right, v behind, < left. */
	private static String arrow(LocalPlayer p, ItemEntity e) {
		double dx = e.getX() - p.getX(), dz = e.getZ() - p.getZ();
		float toTarget = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;
		float rel = Mth.wrapDegrees(toTarget - p.getYRot());
		return ARROWS[Math.floorMod(Math.round(rel / 45f), 8)];
	}

	private List<Row> rowsOrSample() {
		if (!rows.isEmpty()) return rows;
		List<Row> s = new ArrayList<>();
		s.add(new Row(new ItemStack(Items.DIAMOND, 3), "8m ^>"));
		s.add(new Row(new ItemStack(Items.IRON_INGOT, 12), "14m <"));
		return s;
	}

	@Override
	public void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || idle() || rows.isEmpty()) return;
		super.render(g);
	}

	@Override
	protected int contentW(Minecraft mc) {
		int w = 0;
		for (Row r : rowsOrSample()) w = Math.max(w, mc.font.width(r.text()));
		return 20 + w;
	}

	@Override
	protected int contentH(Minecraft mc) {
		return rowsOrSample().size() * ROW - 2;
	}

	@Override
	protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
		int i = 0;
		for (Row r : rowsOrSample()) {
			int ry = y + i++ * ROW;
			g.renderItem(r.stack(), x, ry);
			g.renderItemDecorations(mc.font, r.stack(), x, ry);
			text(g, mc, r.text(), x + 20, ry + 4);
		}
	}
}
