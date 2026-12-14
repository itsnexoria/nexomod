package dev.hudedit.modules;

import com.mojang.blaze3d.platform.InputConstants;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;

/**
 * Attribute / weapon swap helper. Press the key to jump to another hotbar slot, hit whatever your crosshair is on,
 * then jump back. Can also swap automatically on every hit. Servers with anti-cheat may flag fast slot changes.
 */
public final class WeaponSwap extends Module {
	public static WeaponSwap INSTANCE;

	private final Setting.Num slot = add(new Setting.Num("slot", "Swap to hotbar slot", 2, 1, 9, 1));
	private final Setting.Choice mode = add(new Setting.Choice("mode", "Key mode", 0, "Swap, hit, swap back", "Toggle slots"));
	private final Setting.Bool hit = add(new Setting.Bool("hit", "Hit target on swap", true));
	private final Setting.Num back = add(new Setting.Num("back", "Swap back after (ticks)", 2, 1, 8, 1));
	private final Setting.Bool auto = add(new Setting.Bool("auto", "Auto swap on every hit", false));

	/** What you are holding decides the swap: one row per weapon type (edited in the swap profile editor). */
	public static final String[] CLASSES = {"Sword", "Axe", "Mace", "Trident", "Spear", "Anything else"};
	public final int[] ruleSlot = new int[CLASSES.length]; // 0 = use the default slot
	public final int[] ruleDelay = new int[CLASSES.length]; // 0 = use the default delay
	public final boolean[] ruleOff = new boolean[CLASSES.length]; // true = never swap when holding this type

	private KeyMapping key;
	private int returnTo = -1, wait, prev = -1, swapTo = -1;

	public static int classOf(ItemStack st) {
		if (st == null || st.isEmpty()) return CLASSES.length - 1;
		String p = BuiltInRegistries.ITEM.getKey(st.getItem()).getPath();
		if (p.endsWith("_sword")) return 0;
		if (p.endsWith("_axe")) return 1;
		if (p.equals("mace")) return 2;
		if (p.equals("trident")) return 3;
		if (p.endsWith("_spear")) return 4;
		return CLASSES.length - 1;
	}

	public int defaultSlot() {
		return slot.i();
	}

	public int defaultDelay() {
		return back.i();
	}

	/** Hotbar slot (0-8) to swap to while holding {@code held}, or -1 when swapping is switched off for that type. */
	private int targetFor(ItemStack held) {
		int c = classOf(held);
		if (ruleOff[c]) return -1;
		return (ruleSlot[c] > 0 ? ruleSlot[c] : slot.i()) - 1;
	}

	private int delayFor(ItemStack held) {
		int d = ruleDelay[classOf(held)];
		return d > 0 ? d : back.i();
	}

	@Override
	public void save(JsonObject o) {
		super.save(o);
		JsonArray a = new JsonArray(), b = new JsonArray(), c = new JsonArray();
		for (int i = 0; i < CLASSES.length; i++) {
			a.add(ruleSlot[i]);
			b.add(ruleDelay[i]);
			c.add(ruleOff[i]);
		}
		o.add("ruleSlot", a);
		o.add("ruleDelay", b);
		o.add("ruleOff", c);
	}

	@Override
	public void load(JsonObject o) {
		super.load(o);
		try {
			for (int i = 0; i < CLASSES.length; i++) {
				if (o.has("ruleSlot")) ruleSlot[i] = Math.max(0, Math.min(9, o.getAsJsonArray("ruleSlot").get(i).getAsInt()));
				if (o.has("ruleDelay")) ruleDelay[i] = Math.max(0, Math.min(8, o.getAsJsonArray("ruleDelay").get(i).getAsInt()));
				if (o.has("ruleOff")) ruleOff[i] = o.getAsJsonArray("ruleOff").get(i).getAsBoolean();
			}
		} catch (RuntimeException quiet) {
			// a hand-edited or older config simply keeps the defaults
			dev.hudedit.core.Log.debug("WeaponSwap.load", quiet);
		}
	}

	@Override
	public void resetSettings() {
		super.resetSettings();
		java.util.Arrays.fill(ruleSlot, 0);
		java.util.Arrays.fill(ruleDelay, 0);
		java.util.Arrays.fill(ruleOff, false);
	}

	public WeaponSwap() {
		super("weapon_swap", "Weapon / attribute swap", "Key: swap to another slot, hit, swap back. Optional auto swap on hits.",
			Category.UTILITY, false);
		INSTANCE = this;
	}

	public static void init() {
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
			WeaponSwap w = INSTANCE;
			Minecraft mc = Minecraft.getInstance();
			if (w != null && w.enabled && w.auto.value && player == mc.player) w.autoSwap(mc);
			return InteractionResult.PASS;
		});
	}

	@Override
	public void registerKeys(KeyMapping.Category c) {
		key = KeyBindingHelper.registerKeyBinding(
			new KeyMapping("key.hudedit.weapon_swap", InputConstants.Type.KEYSYM, InputConstants.KEY_R, c));
	}

	private void autoSwap(Minecraft mc) {
		if (mc.player == null) return;
		Inventory inv = mc.player.getInventory();
		int cur = inv.getSelectedSlot();
		ItemStack held = inv.getItem(cur);
		int target = targetFor(held);
		if (target < 0 || cur == target) return;
		returnTo = cur;
		swapTo = target;
		inv.setSelectedSlot(target);
		wait = delayFor(held);
	}

	private void press(Minecraft mc) {
		Inventory inv = mc.player.getInventory();
		int cur = inv.getSelectedSlot();
		ItemStack held = inv.getItem(cur);
		int target = targetFor(held);
		if (target < 0) target = slot.i() - 1; // pressing the key on purpose still swaps, whatever the type rule says
		if (mode.index == 1) {
			if (cur != target) {
				prev = cur;
				inv.setSelectedSlot(target);
			} else if (prev >= 0 && prev != target) {
				inv.setSelectedSlot(prev);
			}
			return;
		}
		if (cur != target) {
			returnTo = cur;
			swapTo = target;
			inv.setSelectedSlot(target);
			wait = delayFor(held);
		}
		if (hit.value) hitNow(mc);
	}

	private void hitNow(Minecraft mc) {
		Entity e = mc.crosshairPickEntity;
		if (e == null || !e.isAlive() || mc.gameMode == null) return;
		mc.gameMode.attack(mc.player, e);
		mc.player.swing(InteractionHand.MAIN_HAND);
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gameMode == null) return;
		Inventory inv = mc.player.getInventory();
		if (returnTo >= 0 && --wait <= 0) {
			if (inv.getSelectedSlot() == swapTo) inv.setSelectedSlot(returnTo);
			returnTo = -1;
		}
		while (key != null && key.consumeClick()) {
			if (mc.screen == null) press(mc);
		}
	}

	@Override
	public void onEnable() {
		while (key != null && key.consumeClick()) { /* drop presses made while the module was off */ }
	}

	@Override
	public void onDisable() {
		Minecraft mcd = Minecraft.getInstance();
		if (returnTo >= 0 && mcd.player != null) mcd.player.getInventory().setSelectedSlot(returnTo);
		returnTo = -1;
		prev = -1;
	}
}
