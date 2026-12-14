package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ExperienceOrb;

/** Skips rendering of far-away entities (hooked by a mixin into the entity render check). */
public final class EntityCull extends Module {
	private final Setting.Num dist = add(new Setting.Num("dist", "Hide beyond (blocks)", 48, 8, 128, 8));
	private final Setting.Bool items = add(new Setting.Bool("items", "Dropped items + XP orbs", true));
	private final Setting.Bool mobs = add(new Setting.Bool("mobs", "Mobs / animals", true));
	private final Setting.Bool decor = add(new Setting.Bool("decor", "Armor stands + item frames", true));
	private final Setting.Bool players = add(new Setting.Bool("players", "Other players", false));
	private final Setting.Num itemDist = add(new Setting.Num("itemDist", "Items hide beyond", 24, 8, 128, 8));

	private final Setting.Num maxShown = add(new Setting.Num("maxshown", "Max mobs drawn (0 = no cap)", 0, 0, 200, 10));
	private final Set<Integer> allowed = new HashSet<>();
	private boolean capOn;
	private int ticks;

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || maxShown.i() <= 0) {
			capOn = false;
			return;
		}
		if (ticks++ % 5 != 0) return;
		List<Entity> list = new ArrayList<>(mc.level.getEntities((Entity) mc.player,
			mc.player.getBoundingBox().inflate(160), e -> e instanceof LivingEntity && !(e instanceof Player)));
		list.sort(Comparator.comparingDouble(e -> e.distanceToSqr(mc.player)));
		allowed.clear();
		for (int i = 0; i < Math.min(list.size(), maxShown.i()); i++) allowed.add(list.get(i).getId());
		capOn = true;
	}

	public EntityCull() {
		super("entity_cull", "Entity culling", "Stops drawing far entities for more FPS.", Category.UTILITY, false);
	}

	/** True when the entity should not be rendered. Never throws. */
	public static long calls;

	public boolean hide(Entity e) {
		calls++;
		try {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null || e == mc.player || e == mc.getCameraEntity()) return false;
			if (e == Combat.lastTarget || e == mc.player.getVehicle()) return false;
			if (e.getBbWidth() > 3f || e.getBbHeight() > 4f) return false; // bosses / huge mobs (dragon, wither, ...) must never vanish
			if (capOn && e instanceof LivingEntity && !(e instanceof Player) && !(e instanceof ArmorStand)
				&& !allowed.contains(e.getId())) return true;
			double d2 = e.distanceToSqr(mc.player);
			if (e instanceof ItemEntity || e instanceof ExperienceOrb) {
				return items.value && d2 > sq(itemDist.i());
			}
			if (d2 <= sq(dist.i())) return false;
			if (e instanceof Player) return players.value;
			if (e instanceof ArmorStand || e instanceof ItemFrame) return decor.value;
			return e instanceof LivingEntity && mobs.value;
		} catch (Throwable t) {
			dev.hudedit.core.Log.debug("EntityCull.hide", t);
			return false;
		}
	}

	private static double sq(double v) {
		return v * v;
	}
}
