package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.List;

import dev.hudedit.core.HudModule.Anchor;
import dev.hudedit.core.HudModule;
import dev.hudedit.core.Setting;
import dev.hudedit.core.TextHud;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Widget that shows when the inventory is full (or nearly), and names the item lying next to you that you cannot pick up
 * because every slot is taken and no stack of it has room.
 */
public final class InventoryAlert {
	private InventoryAlert() {
	}

	private static final int SLOTS = 36;
	private static long lastRing;

	static int freeSlots(Inventory inv) {
		int free = 0;
		for (int i = 0; i < SLOTS; i++) if (inv.getItem(i).isEmpty()) free++;
		return free;
	}

	/** True when this stack could not be picked up at all: no empty slot and no matching stack with room left. */
	static boolean cannotTake(Inventory inv, ItemStack s) {
		for (int i = 0; i < SLOTS; i++) {
			ItemStack have = inv.getItem(i);
			if (have.isEmpty()) return false;
			if (have.getCount() < have.getMaxStackSize() && ItemStack.isSameItemSameComponents(have, s)) return false;
		}
		return true;
	}

	private static String cache;
	private static int scanTick = -1;

	public static HudModule widget() {
		Setting.Num warnAt = new Setting.Num("freeWarn", "Warn when this many slots or fewer are free (0 = only when full)", 2f, 0f, 20f, 1f);
		Setting.Bool pickup = new Setting.Bool("pickup", "Name items you cannot pick up", true);
		Setting.Bool sound = new Setting.Bool("sound", "Sound when the inventory becomes full", true);
		TextHud w = new TextHud("inventory_alert", "Inventory full alert", "Shows when the inventory is full or nearly full, and what you cannot pick up.",
			Anchor.T, 0, 60, false, "INVENTORY FULL", mc -> {
				if (mc.player == null || mc.level == null || mc.player.isCreative() || mc.player.isSpectator()) return List.of();
				Inventory inv = mc.player.getInventory();
				int free = freeSlots(inv);
				List<String> out = new ArrayList<>(2);
				if (free > 0) {
					cache = null;
					if (free <= warnAt.i()) out.add("Inventory: " + free + " free");
					return out;
				}
				out.add("INVENTORY FULL");
				long now = System.currentTimeMillis();
				if (sound.value && now - lastRing > 30_000) {
					lastRing = now;
					AfkMode.ring();
				}
				if (pickup.value) {
					int t = mc.player.tickCount;
					if (t != scanTick && t % 5 == 0) { // look at the floor a few times a second, not every frame
						scanTick = t;
						cache = nearestBlocked(mc, inv);
					}
					if (cache != null) out.add("Can't pick up: " + cache);
				}
				return out;
			});
		w.settings.add(warnAt);
		w.settings.add(pickup);
		w.settings.add(sound);
		return w;
	}

	private static String nearestBlocked(Minecraft mc, Inventory inv) {
		ItemEntity best = null;
		double bd = 2.25; // 1.5 blocks: the pickup range
		for (ItemEntity e : mc.level.getEntitiesOfClass(ItemEntity.class, mc.player.getBoundingBox().inflate(1.5))) {
			double d = e.distanceToSqr(mc.player);
			if (d < bd && cannotTake(inv, e.getItem())) {
				bd = d;
				best = e;
			}
		}
		return best == null ? null : best.getItem().getHoverName().getString();
	}
}
