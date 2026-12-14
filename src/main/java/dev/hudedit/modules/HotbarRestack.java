package dev.hudedit.modules;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Auto restack: when the last item of a hotbar slot is used up (or a tool breaks), the same item is pulled from your
 * inventory into that slot. Uses normal inventory clicks, so servers' anti-cheat may notice fast inventory clicks.
 */
public final class HotbarRestack extends Module {
	private final Setting.Num delay = add(new Setting.Num("delay", "Delay before refill (ticks)", 2, 1, 10, 1));
	private final Setting.Bool similar = add(new Setting.Bool("similar", "Refill a broken tool with a similar tool", true));
	private final Setting.Bool skipDrop = add(new Setting.Bool("skipdrop", "Don't refill while the drop key is held", true));
	private final Setting.Bool notify = add(new Setting.Bool("notify", "Toast when a slot is refilled", false));

	private static final TagKey<Item>[] TOOL_TAGS = toolTags();

	@SuppressWarnings("unchecked")
	private static TagKey<Item>[] toolTags() {
		return new TagKey[] {ItemTags.SWORDS, ItemTags.AXES, ItemTags.PICKAXES, ItemTags.SHOVELS, ItemTags.HOES};
	}

	private final Item[] prev = new Item[9];
	private final Item[] want = new Item[9];
	private final int[] wait = new int[9];

	public HotbarRestack() {
		super("restack", "Hotbar restack", "Refills a hotbar slot from your inventory when its stack runs out or a tool breaks.",
			Category.UTILITY, true);
	}

	@Override
	public void onDisable() {
		for (int i = 0; i < 9; i++) {
			prev[i] = null;
			want[i] = null;
		}
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.gameMode == null) {
			onDisable();
			return;
		}
		Inventory inv = p.getInventory();
		boolean canAct = mc.screen == null && p.containerMenu == p.inventoryMenu && p.containerMenu.getCarried().isEmpty()
			&& !p.isDeadOrDying() && !p.isCreative();
		boolean refilled = false;
		for (int k = 0; k < 9; k++) {
			ItemStack now = inv.getItem(k);
			if (!now.isEmpty()) {
				prev[k] = now.getItem();
				want[k] = null;
				continue;
			}
			if (prev[k] != null) {
				// the slot just became empty
				if (canAct && !mc.options.keySwapOffhand.isDown() && !(skipDrop.value && mc.options.keyDrop.isDown())) {
					want[k] = prev[k];
					wait[k] = delay.i();
				}
				prev[k] = null;
			}
			if (want[k] == null) continue;
			if (!canAct) {
				want[k] = null; // a screen opened, you are managing the inventory yourself
				continue;
			}
			if (--wait[k] > 0 || refilled) continue;
			int src = findSource(inv, want[k]);
			want[k] = null;
			if (src < 0) continue;
			mc.gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId, src, k, ClickType.SWAP, p);
			refilled = true;
			if (notify.value) Toasts.push(mc, "Hotbar slot " + (k + 1) + " refilled");
		}
	}

	/** Inventory slot (9..35) to pull from, or -1. Same item first, then (optionally) a similar tool. */
	private int findSource(Inventory inv, Item item) {
		int best = -1;
		for (int s = 9; s < 36; s++) {
			ItemStack st = inv.getItem(s);
			if (!st.isEmpty() && st.getItem() == item) {
				best = s;
				break;
			}
		}
		if (best >= 0 || !similar.value) return best;
		ItemStack sample = item.getDefaultInstance();
		for (TagKey<Item> tag : TOOL_TAGS) {
			if (!sample.is(tag)) continue;
			int left = -1;
			for (int s = 9; s < 36; s++) {
				ItemStack st = inv.getItem(s);
				if (st.isEmpty() || !st.is(tag)) continue;
				int remaining = st.getMaxDamage() - st.getDamageValue();
				if (remaining > left) {
					left = remaining;
					best = s;
				}
			}
			break;
		}
		return best;
	}
}
