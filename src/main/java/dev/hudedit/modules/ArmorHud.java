package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.List;

import dev.hudedit.core.HudModule;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ArmorHud extends HudModule {
	private record Row(ItemStack stack, String text) {}

	private static final int ROW = 18;

	private final Setting.Bool held = add(new Setting.Bool("held", "Show held item", true));
	private final Setting.Bool counts = add(new Setting.Bool("counts", "Show item counts", true));
	private final Setting.Choice mode = add(new Setting.Choice("mode", "Durability", 0, "Value", "Percent", "None"));

	public ArmorHud() {
		super("armor_hud", "Armor & Durability", "Armor, held item durability and key item counts.",
			Anchor.R, -4, 0, true);
	}

	private List<Row> rows(Minecraft mc) {
		List<Row> out = new ArrayList<>();
		if (mc.player == null) return out;
		EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
		for (EquipmentSlot s : slots) addRow(out, mc.player.getItemBySlot(s));
		if (held.value) addRow(out, mc.player.getItemBySlot(EquipmentSlot.MAINHAND));
		if (counts.value) {
			count(out, mc, Items.TOTEM_OF_UNDYING);
			count(out, mc, Items.GOLDEN_APPLE);
			count(out, mc, Items.ENDER_PEARL);
			count(out, mc, Items.ARROW);
		}
		return out;
	}

	private List<Row> rowsOrSample(Minecraft mc) {
		List<Row> r = rows(mc);
		if (r.isEmpty()) r.add(new Row(new ItemStack(Items.IRON_CHESTPLATE), "Armor"));
		return r;
	}

	@Override
	public void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || idle() || rows(mc).isEmpty()) return;
		super.render(g);
	}

	private void addRow(List<Row> out, ItemStack st) {
		if (st.isEmpty()) return;
		String t = "";
		if (st.isDamageableItem() && !mode.get().equals("None")) {
			int left = st.getMaxDamage() - st.getDamageValue();
			t = mode.get().equals("Percent") ? Math.round(left * 100f / st.getMaxDamage()) + "%" : String.valueOf(left);
		}
		out.add(new Row(st, t));
	}

	private void count(List<Row> out, Minecraft mc, Item item) {
		int n = 0;
		var inv = mc.player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.is(item)) n += s.getCount();
		}
		if (n > 0) out.add(new Row(new ItemStack(item, n), ""));
	}

	@Override
	protected int contentW(Minecraft mc) {
		int w = 0;
		for (Row r : rowsOrSample(mc)) w = Math.max(w, mc.font.width(r.text()));
		return 18 + w;
	}

	@Override
	protected int contentH(Minecraft mc) {
		return rowsOrSample(mc).size() * ROW - 2;
	}

	@Override
	protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
		int i = 0;
		for (Row r : rowsOrSample(mc)) {
			int ry = y + i++ * ROW;
			g.renderItem(r.stack(), x, ry);
			g.renderItemDecorations(mc.font, r.stack(), x, ry);
			if (!r.text().isEmpty()) text(g, mc, r.text(), x + 19, ry + 4);
		}
	}
}
