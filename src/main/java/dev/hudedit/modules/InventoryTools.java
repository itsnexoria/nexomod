package dev.hudedit.modules;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;

/**
 * Inventory sorting and 3 hotbar loadouts via normal inventory clicks, spread over several ticks.
 * Some servers' anti-cheat may flag fast inventory clicks; raise the delay if you get kicked.
 */
public final class InventoryTools extends Module {
	private final Setting.Num delay = add(new Setting.Num("delay", "Click delay (ticks)", 1, 1, 5, 1));
	public final String[][] loadouts = new String[3][9];

	private final ArrayDeque<Runnable> queue = new ArrayDeque<>();
	private final KeyMapping[] loadKeys = new KeyMapping[3];
	private KeyMapping sortKey;
	private int cd;

	public InventoryTools() {
		super("invtools", "Inventory tools", "Sort inventory and swap hotbar loadouts (/nexo sort, /nexo loadout).",
			Category.UTILITY, true);
		for (String[] l : loadouts) Arrays.fill(l, "");
	}

	@Override
	public void registerKeys(KeyMapping.Category c) {
		sortKey = KeyBindingHelper.registerKeyBinding(
			new KeyMapping("key.hudedit.inv_sort", InputConstants.Type.KEYSYM, -1, c));
		for (int i = 0; i < 3; i++) {
			loadKeys[i] = KeyBindingHelper.registerKeyBinding(
				new KeyMapping("key.hudedit.loadout." + (i + 1), InputConstants.Type.KEYSYM, -1, c));
		}
	}

	private static String key(ItemStack s) {
		return s.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
	}

	private static boolean same(ItemStack a, ItemStack b) {
		if (a.isEmpty() || b.isEmpty()) return a.isEmpty() && b.isEmpty();
		return ItemStack.isSameItemSameComponents(a, b) && a.getCount() == b.getCount();
	}

	private boolean ready(Minecraft mc) {
		return mc.player != null && mc.gameMode != null && mc.player.containerMenu == mc.player.inventoryMenu
			&& mc.player.containerMenu.getCarried().isEmpty();
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		while (sortKey != null && sortKey.consumeClick()) sort(mc);
		for (int i = 0; i < 3; i++) {
			while (loadKeys[i] != null && loadKeys[i].consumeClick()) applyLoadout(mc, i + 1);
		}
		if (queue.isEmpty()) return;
		if (!ready(mc)) {
			queue.clear();
			return;
		}
		if (cd-- > 0) return;
		cd = delay.i() - 1;
		queue.poll().run();
	}

	private void swap(Minecraft mc, int a, int b) {
		int id = mc.player.inventoryMenu.containerId;
		mc.gameMode.handleInventoryMouseClick(id, a, 0, ClickType.PICKUP, mc.player);
		mc.gameMode.handleInventoryMouseClick(id, b, 0, ClickType.PICKUP, mc.player);
		mc.gameMode.handleInventoryMouseClick(id, a, 0, ClickType.PICKUP, mc.player);
	}

	public void sort(Minecraft mc) {
		if (!ready(mc)) return;
		queue.clear();
		var menu = mc.player.inventoryMenu;
		List<ItemStack> cur = new ArrayList<>();
		for (int s = 9; s < 36; s++) cur.add(menu.getSlot(s).getItem().copy());
		List<ItemStack> tgt = new ArrayList<>(cur);
		tgt.sort(Comparator.comparingInt((ItemStack s) -> s.isEmpty() ? 1 : 0)
			.thenComparing(InventoryTools::key)
			.thenComparingInt(s -> -s.getCount()));
		for (int i = 0; i < 27; i++) {
			if (same(cur.get(i), tgt.get(i))) continue;
			int j = -1;
			for (int k = i + 1; k < 27; k++) {
				if (same(cur.get(k), tgt.get(i))) {
					j = k;
					break;
				}
			}
			if (j < 0) continue;
			ItemStack t = cur.get(i);
			cur.set(i, cur.get(j));
			cur.set(j, t);
			final int a = 9 + i, b = 9 + j;
			queue.add(() -> swap(mc, a, b));
		}
		Toasts.push(mc, queue.isEmpty() ? "Inventory already sorted" : "Sorting inventory...");
	}

	public void saveLoadout(Minecraft mc, int n) {
		if (mc.player == null) return;
		for (int k = 0; k < 9; k++) loadouts[n - 1][k] = key(mc.player.getInventory().getItem(k));
		Toasts.push(mc, "Saved hotbar loadout " + n);
	}

	public void applyLoadout(Minecraft mc, int n) {
		if (!ready(mc)) return;
		queue.clear();
		var menu = mc.player.inventoryMenu;
		// simulate the inventory (menu slots 9..44: main inventory then hotbar) so several swaps can be planned in one go
		String[] cur = new String[45];
		for (int s = 9; s < 45; s++) cur[s] = key(menu.getSlot(s).getItem());
		boolean[] done = new boolean[9];
		String[] want = loadouts[n - 1];
		for (int k = 0; k < 9; k++) {
			String w = want[k];
			if (w.isEmpty() || cur[36 + k].equals(w)) {
				done[k] = true;
				continue;
			}
			int src = -1;
			for (int s = 9; s < 45; s++) {
				if (s == 36 + k) continue;
				if (s >= 36 && done[s - 36]) continue; // that hotbar slot is already how you want it
				if (cur[s].equals(w)) {
					src = s;
					break;
				}
			}
			if (src < 0) continue;
			done[k] = true;
			final int slot = src, hotbar = k;
			if (src < 36) {
				queue.add(() -> mc.gameMode.handleInventoryMouseClick(menu.containerId, slot, hotbar, ClickType.SWAP, mc.player));
			} else {
				queue.add(() -> swap(mc, slot, 36 + hotbar)); // hotbar to hotbar needs a three-click swap
			}
			String t = cur[src];
			cur[src] = cur[36 + k];
			cur[36 + k] = t;
		}
		Toasts.push(mc, queue.isEmpty() ? "Loadout " + n + ": nothing to swap" : "Applying loadout " + n);
	}

	@Override
	public void load(JsonObject o) {
		super.load(o);
		for (int i = 0; i < 3; i++) {
			if (!o.has("loadout" + (i + 1))) continue;
			JsonArray a = o.getAsJsonArray("loadout" + (i + 1));
			for (int k = 0; k < 9 && k < a.size(); k++) loadouts[i][k] = a.get(k).getAsString();
		}
	}

	@Override
	public void save(JsonObject o) {
		super.save(o);
		for (int i = 0; i < 3; i++) {
			JsonArray a = new JsonArray();
			for (String s : loadouts[i]) a.add(s);
			o.add("loadout" + (i + 1), a);
		}
	}
}
