package dev.hudedit.modules;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Auto tool for grinding: while you hold attack, switches to the fastest hotbar tool for the block you are mining
 * (only tools that actually drop the block), or the best sword / axe for the mob you are hitting, then switches back.
 * Slot switching on mining is flagged by some servers' anti-cheat.
 */
public final class AutoTool extends Module {
	private final Setting.Bool blocks = add(new Setting.Bool("blocks", "Best tool for the block I mine", true));
	private final Setting.Bool weapons = add(new Setting.Bool("weapons", "Best sword / axe for mobs I hit", true));
	private final Setting.Bool back = add(new Setting.Bool("back", "Switch back to my slot afterwards", true));
	private final Setting.Num backDelay = add(new Setting.Num("backdelay", "Switch back after (ticks)", 6, 2, 40, 1));
	private final Setting.Bool aim = add(new Setting.Bool("aim", "Pre-select while I aim at a block (before I attack)", true));
	private final Setting.Num aimDelay = add(new Setting.Num("aimdelay", "Aim time before pre-selecting (ticks)", 2, 1, 10, 1));
	private final Setting.Bool saveTools = add(new Setting.Bool("save", "Skip tools with 5 or less durability left", true));

	private int origSlot = -1, idle, aimTicks;
	private BlockPos aimPos;

	public AutoTool() {
		super("auto_tool", "Auto tool", "While mining or hitting, switches to the best hotbar tool or weapon, then back.",
			Category.UTILITY, false);
	}

	@Override
	public void onDisable() {
		Minecraft mc = Minecraft.getInstance();
		if (origSlot >= 0 && mc.player != null && back.value) mc.player.getInventory().setSelectedSlot(origSlot);
		origSlot = -1;
		idle = 0;
	}

	private boolean skip(ItemStack st) {
		return saveTools.value && st.isDamageableItem() && st.getMaxDamage() - st.getDamageValue() <= 5;
	}

	private static boolean toolLike(ItemStack st) {
		return !st.isEmpty() && (st.is(ItemTags.PICKAXES) || st.is(ItemTags.AXES) || st.is(ItemTags.SHOVELS) || st.is(ItemTags.HOES)
			|| st.is(ItemTags.SWORDS) || st.getItem() == Items.SHEARS);
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null) {
			origSlot = -1;
			return;
		}
		Inventory inv = p.getInventory();
		boolean free = mc.screen == null && !p.isUsingItem() && !p.isCreative();
		boolean attacking = mc.options.keyAttack.isDown() && free;
		HitResult hr = mc.hitResult;
		BlockHitResult bhr = hr instanceof BlockHitResult b && hr.getType() == HitResult.Type.BLOCK ? b : null;
		boolean aiming = false;
		// pre-select only from a tool, so it never swaps away from blocks you are placing, food, etc.
		if (aim.value && !attacking && free && bhr != null && toolLike(inv.getItem(inv.getSelectedSlot()))) {
			if (bhr.getBlockPos().equals(aimPos)) {
				aimTicks++;
			} else {
				aimPos = bhr.getBlockPos().immutable();
				aimTicks = 0;
			}
			aiming = aimTicks >= aimDelay.i();
		} else {
			aimTicks = 0;
			aimPos = null;
		}
		if (attacking || aiming) {
			idle = 0;
			int best = -1;
			if (blocks.value && bhr != null) {
				best = bestForBlock(mc, inv, mc.level.getBlockState(bhr.getBlockPos()));
			} else if (attacking && weapons.value && hr instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity) {
				best = bestWeapon(inv);
			}
			if (best >= 0 && best != inv.getSelectedSlot()) {
				if (origSlot < 0) origSlot = inv.getSelectedSlot();
				inv.setSelectedSlot(best);
			}
		} else if (origSlot >= 0 && ++idle >= backDelay.i()) {
			if (back.value) inv.setSelectedSlot(origSlot);
			origSlot = -1;
			idle = 0;
		}
	}

	private int bestForBlock(Minecraft mc, Inventory inv, BlockState bs) {
		if (bs.isAir()) return -1;
		boolean need = bs.requiresCorrectToolForDrops();
		int cur = inv.getSelectedSlot();
		ItemStack held = inv.getItem(cur);
		float bestSpeed = need && !held.isCorrectToolForDrops(bs) ? -1f : held.getDestroySpeed(bs);
		int best = -1;
		for (int i = 0; i < 9; i++) {
			if (i == cur) continue;
			ItemStack st = inv.getItem(i);
			if (st.isEmpty() || skip(st)) continue;
			if (need && !st.isCorrectToolForDrops(bs)) continue;
			float sp = st.getDestroySpeed(bs);
			if (sp > bestSpeed * 1.05f + 0.01f) {
				bestSpeed = sp;
				best = i;
			}
		}
		return best;
	}

	private int score(ItemStack st) {
		if (st.isEmpty() || skip(st)) return 0;
		if (st.is(ItemTags.SWORDS)) return 2000 + st.getMaxDamage();
		if (st.is(ItemTags.AXES)) return 1000 + st.getMaxDamage();
		return 0;
	}

	private int bestWeapon(Inventory inv) {
		int cur = inv.getSelectedSlot();
		int bestScore = score(inv.getItem(cur)), best = -1;
		for (int i = 0; i < 9; i++) {
			if (i == cur) continue;
			int s = score(inv.getItem(i));
			if (s > bestScore) {
				bestScore = s;
				best = i;
			}
		}
		return best;
	}
}
