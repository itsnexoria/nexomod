package dev.hudedit.modules;

import com.mojang.blaze3d.platform.InputConstants;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Armor helper using normal inventory clicks: key to swap chestplate and elytra, refill a totem into your offhand after
 * one pops, equip armor into an empty slot (a piece broke) and optionally swap in better armor from your inventory.
 */
public final class ArmorSwap extends Module {
	private final Setting.Bool fill = add(new Setting.Bool("fill", "Equip armor into an empty slot (a piece broke)", true));
	private final Setting.Bool upgrade = add(new Setting.Bool("upgrade", "Swap in better armor from my inventory", false));
	private final Setting.Bool totem = add(new Setting.Bool("totem", "Refill a totem in my offhand after one pops", true));
	private final Setting.Num delay = add(new Setting.Num("delay", "Delay between swaps (ticks)", 2, 1, 10, 1));
	private final Setting.Bool notify = add(new Setting.Bool("notify", "Toast when something is swapped", true));

	private KeyMapping elytraKey;
	private int cool, scan, totemWait;
	private boolean hadTotem;
	private final int[] retryAt = new int[9];

	public ArmorSwap() {
		super("armor_swap", "Armor swap", "Elytra / chestplate key, totem refill, broken-armor refill and best-armor swap.", Category.UTILITY, false);
	}

	@Override
	public void registerKeys(KeyMapping.Category c) {
		elytraKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.hudedit.elytra_swap", InputConstants.Type.KEYSYM, -1, c));
	}

	@Override
	public void onEnable() {
		while (elytraKey != null && elytraKey.consumeClick()) { /* drop presses made while off */ }
		hadTotem = false;
		totemWait = 0;
	}

	private static ItemStack at(LocalPlayer p, int slot) {
		return p.inventoryMenu.getSlot(slot).getItem();
	}

	private static String path(ItemStack st) {
		return st.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(st.getItem()).getPath();
	}

	/** Armor menu slot (5 head, 6 chest, 7 legs, 8 feet) this item goes into, or -1. */
	private static int pieceOf(String path) {
		if (path.endsWith("_helmet")) return 5;
		if (path.endsWith("_chestplate")) return 6;
		if (path.endsWith("_leggings")) return 7;
		if (path.endsWith("_boots")) return 8;
		return -1;
	}

	private static int tier(String p) {
		if (p.startsWith("netherite_")) return 6;
		if (p.startsWith("diamond_")) return 5;
		if (p.startsWith("iron_")) return 4;
		if (p.startsWith("chainmail_")) return 3;
		if (p.startsWith("copper_")) return 3;
		if (p.startsWith("golden_") || p.startsWith("turtle_")) return 2;
		if (p.startsWith("leather_")) return 1;
		return 0;
	}

	private static int score(ItemStack st) {
		int t = tier(path(st));
		if (t == 0) return 0;
		int s = t * 100;
		if (st.isEnchanted()) s += 30;
		if (st.isDamageableItem()) s += 20 * (st.getMaxDamage() - st.getDamageValue()) / Math.max(1, st.getMaxDamage());
		return s;
	}

	private boolean ready(Minecraft mc, LocalPlayer p) {
		return mc.screen == null && p.containerMenu == p.inventoryMenu && p.inventoryMenu.getCarried().isEmpty()
			&& !p.isDeadOrDying() && !p.isCreative();
	}

	private void swapInto(Minecraft mc, LocalPlayer p, int src, int dst) {
		int id = p.inventoryMenu.containerId;
		mc.gameMode.handleInventoryMouseClick(id, src, 0, ClickType.PICKUP, p);
		mc.gameMode.handleInventoryMouseClick(id, dst, 0, ClickType.PICKUP, p);
		if (!p.inventoryMenu.getCarried().isEmpty()) mc.gameMode.handleInventoryMouseClick(id, src, 0, ClickType.PICKUP, p);
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.gameMode == null) return;
		boolean pressed = false;
		while (elytraKey != null && elytraKey.consumeClick()) pressed = true;
		if (!ready(mc, p)) return;
		if (cool > 0) cool--;
		if (pressed) {
			elytraSwap(mc, p);
			cool = delay.i();
			return;
		}
		if (cool > 0) return;
		if (totem.value && totemRefill(mc, p)) return;
		if ((fill.value || upgrade.value) && ++scan % 10 == 0 && armorPass(mc, p)) cool = delay.i();
	}

	private void elytraSwap(Minecraft mc, LocalPlayer p) {
		ItemStack chest = at(p, 6);
		int src = -1, best = 0;
		if (path(chest).equals("elytra")) {
			for (int s = 9; s <= 44; s++) {
				ItemStack st = at(p, s);
				if (pieceOf(path(st)) == 6 && score(st) > best) {
					best = score(st);
					src = s;
				}
			}
			if (src < 0) {
				Toasts.push(mc, "Armor swap: no chestplate in your inventory");
				return;
			}
			swapInto(mc, p, src, 6);
			Toasts.push(mc, "Armor swap: chestplate on");
		} else {
			for (int s = 9; s <= 44; s++) {
				ItemStack st = at(p, s);
				if (path(st).equals("elytra") && st.getDamageValue() < st.getMaxDamage() - 1) {
					src = s;
					break;
				}
			}
			if (src < 0) {
				Toasts.push(mc, "Armor swap: no usable elytra in your inventory");
				return;
			}
			swapInto(mc, p, src, 6);
			Toasts.push(mc, "Armor swap: elytra on");
		}
	}

	private boolean totemRefill(Minecraft mc, LocalPlayer p) {
		ItemStack off = p.getOffhandItem();
		if (off.getItem() == Items.TOTEM_OF_UNDYING) {
			hadTotem = true;
			totemWait = 0;
			return false;
		}
		if (!off.isEmpty()) {
			hadTotem = false;
			return false;
		}
		if (!hadTotem) return false; // only refill after a totem was actually there and popped
		if (++totemWait < delay.i()) return false;
		totemWait = 0;
		for (int s = 9; s <= 44; s++) {
			if (at(p, s).getItem() == Items.TOTEM_OF_UNDYING) {
				mc.gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId, s, 40, ClickType.SWAP, p);
				cool = delay.i();
				hadTotem = false;
				if (notify.value) Toasts.push(mc, "Armor swap: totem refilled");
				return true;
			}
		}
		return false;
	}

	private boolean armorPass(Minecraft mc, LocalPlayer p) {
		for (int dst = 5; dst <= 8; dst++) {
			if (p.tickCount < retryAt[dst]) continue;
			ItemStack cur = at(p, dst);
			if (dst == 6 && path(cur).equals("elytra")) continue; // never replace a worn elytra by itself
			boolean empty = cur.isEmpty();
			if (empty && !fill.value) continue;
			if (!empty && !upgrade.value) continue;
			int curScore = empty ? 0 : score(cur);
			int src = -1, best = empty ? 0 : curScore + 50;
			for (int s = 9; s <= 44; s++) {
				ItemStack st = at(p, s);
				if (st.isEmpty() || pieceOf(path(st)) != dst) continue;
				int sc = score(st);
				if (sc > best) {
					best = sc;
					src = s;
				}
			}
			if (src < 0) continue;
			retryAt[dst] = p.tickCount + 200; // if the server refuses (cursed piece, ...) do not retry every tick
			ItemStack before = at(p, dst).copy();
			swapInto(mc, p, src, dst);
			if (!ItemStack.matches(before, at(p, dst))) retryAt[dst] = 0; // it worked, so a later break can be refilled right away
			if (notify.value) Toasts.push(mc, "Armor swap: " + (empty ? "equipped" : "upgraded") + " " + path(at(p, dst)).replace('_', ' '));
			return true;
		}
		return false;
	}
}
