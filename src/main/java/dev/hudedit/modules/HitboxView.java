package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Hitbox customizer: draws a customizable outline around your target (or players/mobs you can actually see),
 * colored by whether they are inside your reach. It is a screen-space outline (not the F3+B 3D box), and it
 * never draws entities you have no line of sight to.
 */
public final class HitboxView extends Module {
	private final Setting.Choice show = add(new Setting.Choice("show", "Show for", 0, "Crosshair target", "Players in sight", "All living in sight"));
	private final Setting.Choice style = add(new Setting.Choice("style", "Style", 0, "Box", "Corners", "Box + fill"));
	private final Setting.Num thick = add(new Setting.Num("thick", "Thickness", 1, 1, 4, 1));
	private final Setting.Num opacity = add(new Setting.Num("opacity", "Opacity %", 100, 20, 100, 10));
	private final Setting.Bool byReach = add(new Setting.Bool("byreach", "Color by reach", true));
	private final Setting.Num reach = add(new Setting.Num("reach", "Reach (blocks)", 3f, 2f, 6f, 0.5f));
	private final Setting.Color inColor = add(new Setting.Color("incolor", "Color (in reach)", 0x55FF55));
	private final Setting.Color outColor = add(new Setting.Color("outcolor", "Color (out of reach)", 0xFF5555));
	private final Setting.Num range = add(new Setting.Num("range", "Max distance", 32, 8, 64, 8));
	private final Setting.Num fovTune = add(new Setting.Num("fovtune", "FOV fine-tune %", 100, 80, 120, 1));

	public HitboxView() {
		super("hitbox_view", "Hitbox customizer", "Custom colored outline on your target, colored by reach.", Category.UTILITY, false);
	}

	public void render(GuiGraphics g, float pt) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.screen != null || mc.options.hideGui) return;
		if (!mc.options.getCameraType().isFirstPerson() || Freelook.active) return;

		List<Entity> list;
		if (show.index == 0) {
			Entity t = mc.crosshairPickEntity;
			list = t == null ? List.of() : List.of(t);
		} else {
			boolean all = show.index == 2;
			AABB area = p.getBoundingBox().inflate(range.value);
			list = new ArrayList<>(mc.level.getEntities((Entity) p, area, e -> e instanceof LivingEntity le && le.isAlive() && !e.isInvisible()
				&& (all || e instanceof Player)));
			list.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p))); // nearest first, so the line-of-sight cap below keeps the useful ones
		}
		if (list.isEmpty()) return;

		double yr = Math.toRadians(p.getViewYRot(pt)), pr = Math.toRadians(p.getViewXRot(pt));
		double cp = Math.cos(pr), sp = Math.sin(pr), cy = Math.cos(yr), sy = Math.sin(yr);
		double fx = -sy * cp, fy = -sp, fz = cy * cp;
		double rx = -cy, ry = 0, rz = -sy;
		double ux = ry * fz - rz * fy, uy = rz * fx - rx * fz, uz = rx * fy - ry * fx;
		Vec3 eye = p.getEyePosition(pt);
		double h = g.guiHeight(), cxs = g.guiWidth() / 2.0, cys = h / 2.0;
		double fov = Math.toRadians(mc.options.fov().get() * fovTune.value / 100.0);
		double k = (h / 2.0) / Math.tan(fov / 2.0);

		int drawn = 0, checks = 0;
		for (Entity e : list) {
			if (drawn >= 12 || checks >= 24) break;
			if (e == p || e.distanceToSqr(p) > sq(range.value)) continue;
			if (show.index != 0) {
				checks++; // each line-of-sight test is a ray cast, so only the 24 nearest are tested per frame
				if (!p.hasLineOfSight(e)) continue;
			}
			double ex = Mth.lerp(pt, e.xo, e.getX()) - e.getX();
			double ey = Mth.lerp(pt, e.yo, e.getY()) - e.getY();
			double ez = Mth.lerp(pt, e.zo, e.getZ()) - e.getZ();
			AABB bb = e.getBoundingBox().move(ex, ey, ez);
			double minX = 1e9, minY = 1e9, maxX = -1e9, maxY = -1e9;
			boolean behind = false;
			for (int i = 0; i < 8 && !behind; i++) {
				double wx = (i & 1) == 0 ? bb.minX : bb.maxX;
				double wy = (i & 2) == 0 ? bb.minY : bb.maxY;
				double wz = (i & 4) == 0 ? bb.minZ : bb.maxZ;
				double dx = wx - eye.x, dy = wy - eye.y, dz = wz - eye.z;
				double depth = dx * fx + dy * fy + dz * fz;
				if (depth < 0.1) {
					behind = true;
					break;
				}
				double sx = cxs + (dx * rx + dy * ry + dz * rz) / depth * k;
				double sy2 = cys - (dx * ux + dy * uy + dz * uz) / depth * k;
				minX = Math.min(minX, sx);
				maxX = Math.max(maxX, sx);
				minY = Math.min(minY, sy2);
				maxY = Math.max(maxY, sy2);
			}
			if (behind || maxX - minX > g.guiWidth() * 3 || maxY - minY > g.guiHeight() * 3) continue;
			double dist = Math.sqrt(bb.distanceToSqr(eye));
			int rgb = !byReach.value || dist <= reach.value ? inColor.rgb : outColor.rgb;
			if (e instanceof Player pl) {
				int tc = PlayerTags.colorFor(pl.getName().getString());
				if (tc != 0) rgb = tc;
			}
			int a = Math.round(opacity.value * 2.55f);
			box(g, (int) Math.floor(minX), (int) Math.floor(minY), (int) Math.ceil(maxX), (int) Math.ceil(maxY), (a << 24) | rgb);
			drawn++;
		}
	}

	private void box(GuiGraphics g, int x0, int y0, int x1, int y1, int col) {
		int t = thick.i();
		if (style.index == 2) g.fill(x0, y0, x1, y1, (Math.max(20, (col >>> 24) / 5) << 24) | (col & 0xFFFFFF));
		if (style.index == 1) {
			int len = Math.max(4, Math.min(x1 - x0, y1 - y0) / 4);
			g.fill(x0, y0, x0 + len, y0 + t, col);
			g.fill(x0, y0, x0 + t, y0 + len, col);
			g.fill(x1 - len, y0, x1, y0 + t, col);
			g.fill(x1 - t, y0, x1, y0 + len, col);
			g.fill(x0, y1 - t, x0 + len, y1, col);
			g.fill(x0, y1 - len, x0 + t, y1, col);
			g.fill(x1 - len, y1 - t, x1, y1, col);
			g.fill(x1 - t, y1 - len, x1, y1, col);
			return;
		}
		g.fill(x0, y0, x1, y0 + t, col);
		g.fill(x0, y1 - t, x1, y1, col);
		g.fill(x0, y0, x0 + t, y1, col);
		g.fill(x1 - t, y0, x1, y1, col);
	}

	private static double sq(double v) {
		return v * v;
	}
}
