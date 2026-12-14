package dev.hudedit.modules;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Shows where damage came from: a red arrow on a ring around the crosshair, fading out. The attacker is the
 * nearest player or mob that could have hit you (the client is not told who did it), so it is approximate;
 * damage with no one nearby (fall, fire, drowning) shows nothing.
 */
public final class DamageDirection extends Module {
	private final Setting.Num radius = add(new Setting.Num("radius", "Ring radius", 36f, 20f, 100f, 2f));
	private final Setting.Num size = add(new Setting.Num("size", "Arrow size", 6f, 3f, 14f, 1f));
	private final Setting.Num seconds = add(new Setting.Num("seconds", "Visible for (s)", 1.5f, 0.5f, 4f, 0.5f));
	private final Setting.Num reach = add(new Setting.Num("reach", "Look for attackers within (blocks)", 8f, 3f, 20f, 1f));
	private final Setting.Color color = add(new Setting.Color("color", "Color", 0xFF3030));

	private float lastHp = -1f;
	private double srcX, srcZ;
	private long shownAt;

	public DamageDirection() {
		super("damage_dir", "Damage direction", "Red arrow around the crosshair pointing at what hurt you.", Category.HUD, false);
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) {
			lastHp = -1f;
			return;
		}
		float hp = mc.player.getHealth();
		if (lastHp >= 0f && hp < lastHp - 0.05f) {
			Entity best = null;
			double bd = reach.value * reach.value;
			for (Entity e : mc.level.entitiesForRendering()) {
				if (e == mc.player || !(e instanceof LivingEntity) || !e.isAlive()) continue;
				if (!(e instanceof Player) && !(e instanceof net.minecraft.world.entity.monster.Monster)
					&& !(e instanceof net.minecraft.world.entity.projectile.Projectile)) continue;
				double d = e.distanceToSqr(mc.player);
				if (d < bd) {
					bd = d;
					best = e;
				}
			}
			if (best == null) { // arrows, tridents and other projectiles
				for (Entity e : mc.level.entitiesForRendering()) {
					if (!(e instanceof net.minecraft.world.entity.projectile.Projectile)) continue;
					double d = e.distanceToSqr(mc.player);
					if (d < bd) {
						bd = d;
						best = e;
					}
				}
			}
			if (best != null) {
				srcX = best.getX();
				srcZ = best.getZ();
				shownAt = System.currentTimeMillis();
			}
		}
		lastHp = hp;
	}

	public void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (!enabled || mc.player == null || mc.options.hideGui) return;
		long age = System.currentTimeMillis() - shownAt;
		long life = (long) (seconds.value * 1000);
		if (shownAt == 0 || age > life) return;
		double dx = srcX - mc.player.getX(), dz = srcZ - mc.player.getZ();
		double want = Math.toDegrees(Math.atan2(-dx, dz));
		double rel = Math.toRadians(want - mc.player.getYRot()); // 0 = straight ahead, positive = to your right
		int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
		int a = Math.round(255 * (1f - age / (float) life));
		int col = (Math.max(20, a) << 24) | (color.rgb & 0xFFFFFF);
		int r = radius.i(), sz = size.i();
		double ux = Math.sin(rel), uy = -Math.cos(rel); // direction on screen
		double px = -uy, py = ux; // perpendicular
		for (int i = 0; i < sz; i++) { // filled triangle pointing outward, drawn as a stack of short bars
			double t = i / (double) Math.max(1, sz - 1);
			double half = (1.0 - t) * sz * 0.5;
			int steps = Math.max(1, (int) Math.round(half * 2));
			for (int k = -steps / 2; k <= steps / 2; k++) {
				int x = (int) Math.round(cx + ux * (r + i) + px * k), y = (int) Math.round(cy + uy * (r + i) + py * k);
				g.fill(x, y, x + 2, y + 2, col);
			}
		}
	}
}
