package dev.hudedit.modules;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Safety alarms that work any time (not only in AFK mode): low health, sudden big health loss, a totem used up,
 * armor about to break, and low food. Each one plays the alarm sound and shows a notification; the same alert
 * will not repeat for a few seconds.
 */
public final class SafetyAlerts extends Module {
	private final Setting.Num lowHp = add(new Setting.Num("lowhp", "Alert when health is at or below (0 = off)", 6f, 0f, 20f, 1f));
	private final Setting.Num drop = add(new Setting.Num("drop", "Alert when you lose this much health in 2 s (0 = off)", 8f, 0f, 20f, 1f));
	private final Setting.Num armor = add(new Setting.Num("armor", "Alert when an armor piece is under % durability (0 = off)", 10f, 0f, 50f, 5f));
	private final Setting.Num food = add(new Setting.Num("food", "Alert when food is at or below (0 = off)", 4f, 0f, 20f, 1f));
	private final Setting.Bool totem = add(new Setting.Bool("totem", "Alert when a totem is used up", true));
	private final Setting.Bool sound = add(new Setting.Bool("sound", "Alarm sound", true));

	private final float[] hist = new float[40]; // health over the last 2 seconds
	private int idx, filled;
	private int lastTotems = -1, lastHurtTick = -1000;
	private final long[] cool = new long[5];

	public SafetyAlerts() {
		super("safety_alerts", "Safety alerts", "Alarm and notification on low health, big damage, used totems, breaking armor or low food.",
			Category.UTILITY, false);
	}

	private void fire(Minecraft mc, int kind, String msg) {
		long now = System.currentTimeMillis();
		if (now - cool[kind] < 6000) return;
		cool[kind] = now;
		Toasts.push(mc, "ALERT: " + msg);
		if (sound.value) AfkMode.ring();
	}

	private static int totems(Minecraft mc) {
		int n = 0;
		Inventory inv = mc.player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack st = inv.getItem(i);
			if (st.is(Items.TOTEM_OF_UNDYING)) n += st.getCount();
		}
		if (mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) n += mc.player.getOffhandItem().getCount();
		return n;
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || mc.player.isCreative() || mc.player.isSpectator()) {
			filled = 0;
			lastTotems = -1;
			return;
		}
		float hp = mc.player.getHealth();
		hist[idx] = hp;
		idx = (idx + 1) % hist.length;
		filled = Math.min(hist.length, filled + 1);

		float oldest = hist[filled < hist.length ? 0 : idx];
		if (hp < oldest - 0.01f) lastHurtTick = mc.player.tickCount;
		if (lowHp.i() > 0 && hp <= lowHp.i() && hp > 0f) fire(mc, 0, "health is " + Math.round(hp));
		if (drop.i() > 0 && filled >= 5 && oldest - hp >= drop.i()) fire(mc, 1, "lost " + Math.round(oldest - hp) + " health in 2 seconds");

		if (armor.i() > 0 && mc.player.tickCount % 20 == 0) {
			for (EquipmentSlot s : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
				ItemStack st = mc.player.getItemBySlot(s);
				if (st.isEmpty() || !st.isDamageableItem()) continue;
				float left = 100f * (1f - st.getDamageValue() / (float) st.getMaxDamage());
				if (left < armor.i()) fire(mc, 2, "armor is at " + Math.round(left) + "%");
			}
		}
		if (food.i() > 0 && mc.player.getFoodData().getFoodLevel() <= food.i()) fire(mc, 3, "food is " + mc.player.getFoodData().getFoodLevel());

		int t = totems(mc);
		if (totem.value && lastTotems >= 0 && t < lastTotems && mc.screen == null && mc.player.tickCount - lastHurtTick < 40) {
			fire(mc, 4, "totem used (" + t + " left)");
		}
		lastTotems = t;
	}
}
