package dev.hudedit.modules;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Warns when armor is about to break, when you are running out of totems and when no totem is in your offhand. */
public final class GearAlerts extends Module {
	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final String[] NAMES = {"Helmet", "Chestplate", "Leggings", "Boots"};

	private final Setting.Bool armor = add(new Setting.Bool("armor", "Armor durability alert", true));
	private final Setting.Num armorPct = add(new Setting.Num("armorpct", "Alert below (% durability)", 20, 5, 50, 5));
	private final Setting.Bool totems = add(new Setting.Bool("totems", "Low totem alert", true));
	private final Setting.Num totemMin = add(new Setting.Num("totemmin", "Alert at totems left", 1, 0, 5, 1));
	private final Setting.Bool offhand = add(new Setting.Bool("offhand", "Totem not in offhand (in combat)", true));
	private final Setting.Bool sound = add(new Setting.Bool("sound", "Alert sound", true));

	private final boolean[] warned = new boolean[4];
	private int ticks, lastTotems = -1;
	private long offhandAt;

	public GearAlerts() {
		super("gear_alerts", "Gear alerts", "Armor breaking, low totems and empty offhand warnings.", Category.UTILITY, false);
	}

	private static int countTotems(LocalPlayer p) {
		int n = 0;
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.is(Items.TOTEM_OF_UNDYING)) n += s.getCount();
		}
		return n;
	}

	private void alert(Minecraft mc, String msg) {
		Toasts.push(mc, msg);
		if (sound.value) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 0.6f));
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null) return;
		if (ticks++ % 10 != 0) return;
		if (armor.value) {
			for (int i = 0; i < ARMOR.length; i++) {
				ItemStack st = p.getItemBySlot(ARMOR[i]);
				if (st.isEmpty() || !st.isDamageableItem() || st.getMaxDamage() <= 0) {
					warned[i] = false;
					continue;
				}
				int max = st.getMaxDamage();
				float pct = (max - st.getDamageValue()) * 100f / max;
				if (pct <= armorPct.value) {
					if (!warned[i]) {
						warned[i] = true;
						alert(mc, NAMES[i] + " at " + Math.round(pct) + "%");
					}
				} else if (pct > armorPct.value + 5) {
					warned[i] = false;
				}
			}
		}
		int n = countTotems(p);
		if (totems.value && lastTotems > n && n <= totemMin.i()) {
			alert(mc, n == 0 ? "Out of totems!" : "Totems left: " + n);
		}
		lastTotems = n;
		if (offhand.value && n > 0 && Combat.inCombat() && !p.getOffhandItem().is(Items.TOTEM_OF_UNDYING)
			&& System.currentTimeMillis() - offhandAt > 15000) {
			offhandAt = System.currentTimeMillis();
			alert(mc, "Totem not in offhand");
		}
	}

	@Override
	public void onDisable() {
		for (int i = 0; i < warned.length; i++) warned[i] = false;
		lastTotems = -1;
	}
}
