package dev.hudedit.modules;

import dev.hudedit.core.Draw;
import dev.hudedit.core.HudModule;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Top-down minimap with slope shading, optional circle shape, entity dots, facing indicator and coordinates. North is up. */
public final class Minimap extends HudModule {
	private static final int CELL = 2;

	private final Setting.Num size = add(new Setting.Num("size", "Size (px)", 80, 48, 160, 16));
	private final Setting.Num zoom = add(new Setting.Num("zoom", "Blocks per cell", 1, 1, 4, 1));
	private final Setting.Bool wps = add(new Setting.Bool("wps", "Show waypoints", true));
	private final Setting.Bool circle = add(new Setting.Bool("circle", "Circle shape", false));
	private final Setting.Choice mobs = add(new Setting.Choice("mobs", "Show entities", 1, "Off", "Players", "Players + hostile", "All mobs"));
	private final Setting.Bool facing = add(new Setting.Bool("facing", "Facing indicator", true));
	private final Setting.Bool coords = add(new Setting.Bool("coords", "Coordinates below", true));
	private final Setting.Bool slope = add(new Setting.Bool("slope", "Slope shading", true));

	private int[] colors = new int[0], base = new int[0], hts = new int[0];
	private int n, originX, originZ;
	private int ticks;

	public Minimap() {
		super("minimap", "Minimap", "Top-down map of nearby terrain (north is up).", Anchor.TR, -4, 80, false);
	}

	private int cells() {
		return size.i() / CELL;
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		if (ticks++ % 5 == 0) update(mc);
	}

	private void update(Minecraft mc) {
		Level level = mc.level;
		n = cells();
		int z = zoom.i();
		if (colors.length != n * n) {
			colors = new int[n * n];
			base = new int[n * n];
			hts = new int[n * n];
		}
		int px = mc.player.getBlockX(), pz = mc.player.getBlockZ(), py = mc.player.getBlockY();
		originX = px - n * z / 2;
		originZ = pz - n * z / 2;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int cz = 0; cz < n; cz++) {
			for (int cx = 0; cx < n; cx++) {
				int wx = originX + cx * z, wz = originZ + cz * z;
				pos.set(wx, py, wz);
				base[cz * n + cx] = 0;
				if (!level.hasChunkAt(pos)) continue;
				int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, wx, wz) - 1;
				int y = Math.min(top, py + 2);
				int min = level.getMinY();
				for (int i = 0; i < 40 && y >= min; i++, y--) {
					pos.set(wx, y, wz);
					BlockState st = level.getBlockState(pos);
					if (!st.isAir()) {
						int rgb = st.getMapColor(level, pos).col;
						base[cz * n + cx] = rgb == 0 ? 0 : 0xFF000000 | rgb;
						hts[cz * n + cx] = y;
						break;
					}
				}
			}
		}
		for (int cz = 0; cz < n; cz++) {
			for (int cx = 0; cx < n; cx++) {
				int b = base[cz * n + cx];
				if (b == 0) {
					colors[cz * n + cx] = 0;
					continue;
				}
				int y = hts[cz * n + cx];
				float f = 0.8f + (y - py) * 0.012f;
				if (slope.value && cx > 0 && cz > 0 && base[(cz - 1) * n + cx - 1] != 0) {
					f += (y - hts[(cz - 1) * n + cx - 1]) * 0.06f;
				}
				colors[cz * n + cx] = 0xFF000000 | shade(b, Math.max(0.5f, Math.min(1.25f, f)));
			}
		}
	}

	private static int shade(int rgb, float f) {
		int r = Math.min(255, (int) (((rgb >> 16) & 255) * f));
		int g = Math.min(255, (int) (((rgb >> 8) & 255) * f));
		int b = Math.min(255, (int) ((rgb & 255) * f));
		return (r << 16) | (g << 8) | b;
	}

	@Override
	protected int contentW(Minecraft mc) {
		return cells() * CELL;
	}

	@Override
	protected int contentH(Minecraft mc) {
		return cells() * CELL + (coords.value ? 11 : 0);
	}

	private int cellColor(int cx, int cz) {
		int c = colors[cz * n + cx];
		if (c != 0 && circle.value) {
			float h = n / 2f, dx = cx + 0.5f - h, dz = cz + 0.5f - h;
			if (dx * dx + dz * dz > h * h) return 0;
		}
		return c;
	}

	private void dot(GuiGraphics g, int x, int y, int side, double wx, double wz, int color, int sz) {
		int z = zoom.i();
		int dx = (int) ((wx - originX) / z * CELL), dz = (int) ((wz - originZ) / z * CELL);
		if (dx < 1 || dz < 1 || dx > side - sz - 1 || dz > side - sz - 1) return;
		if (circle.value) {
			float h = side / 2f, ax = dx - h, az = dz - h;
			if (ax * ax + az * az > h * h) return;
		}
		g.fill(x + dx, y + dz, x + dx + sz, y + dz + sz, color);
	}

	@Override
	protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
		int side = cells() * CELL;
		if (mc.player != null && mc.level != null && (colors.length != n * n || n != cells())) update(mc);
		if (colors.length == n * n && n > 0) {
			for (int cz = 0; cz < n; cz++) {
				int cx = 0;
				while (cx < n) {
					int c = cellColor(cx, cz);
					int start = cx;
					while (cx < n && cellColor(cx, cz) == c) cx++;
					if (c != 0) g.fill(x + start * CELL, y + cz * CELL, x + cx * CELL, y + cz * CELL + CELL, c);
				}
			}
		}
		if (mc.player != null && mc.level != null) {
			if (wps.value) {
				for (WaypointStore.Waypoint w : WaypointStore.here(mc)) dot(g, x, y, side, w.x, w.z, 0xFFFF5555, 3);
			}
			if (mobs.index > 0) {
				int shown = 0;
				for (Entity e : mc.level.entitiesForRendering()) {
					if (e == mc.player || !(e instanceof LivingEntity) || !e.isAlive() || shown > 80) continue;
					int col;
					if (e instanceof Player) col = 0xFF55AAFF;
					else if (mobs.index == 1) continue;
					else if (e instanceof Enemy) col = 0xFFFF3333;
					else if (mobs.index == 3) col = 0xFF55DD55;
					else continue;
					shown++;
					dot(g, x, y, side, e.getX(), e.getZ(), col, 2);
				}
			}
			double px = mc.player.getX(), pz = mc.player.getZ();
			if (facing.value) {
				double yaw = Math.toRadians(mc.player.getYRot());
				for (int i = 1; i <= 4; i++) {
					dot(g, x, y, side, px - Math.sin(yaw) * i * zoom.i() * 2.5, pz + Math.cos(yaw) * i * zoom.i() * 2.5,
						0xFFFFFF55, 1);
				}
			}
			dot(g, x, y, side, px - 0.5, pz - 0.5, 0xFF000000, 3);
			dot(g, x, y, side, px - 0.3, pz - 0.3, 0xFFFFFFFF, 1);
		}
		if (circle.value) {
			g.fill(x, y, x + 1, y + 1, 0);
		} else {
			Draw.outline(g, x, y, side, side, 0xFFFFFFFF);
		}
		text(g, mc, "N", x + side / 2 - 2, y + 2);
		if (coords.value && mc.player != null) {
			String s = mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ();
			text(g, mc, s, x + (side - mc.font.width(s)) / 2, y + side + 2);
		}
	}
}
