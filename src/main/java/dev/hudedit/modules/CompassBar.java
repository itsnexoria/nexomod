package dev.hudedit.modules;

import dev.hudedit.core.HudModule;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Horizontal compass strip showing +-90 degrees with cardinal marks and waypoint markers. */
public final class CompassBar extends HudModule {
	private static final String[] NAMES = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

	private final Setting.Num width = add(new Setting.Num("width", "Width (px)", 180, 120, 300, 20));
	private final Setting.Bool wps = add(new Setting.Bool("wps", "Show waypoints", true));
	private final Setting.Bool degrees = add(new Setting.Bool("degrees", "Show heading", true));

	public CompassBar() {
		super("compass_bar", "Compass bar", "Direction strip with cardinal marks and waypoint markers.",
			Anchor.T, 0, 2, false);
	}

	@Override
	protected int contentW(Minecraft mc) {
		return width.i();
	}

	@Override
	protected int contentH(Minecraft mc) {
		return degrees.value ? 24 : 15;
	}

	@Override
	protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
		if (mc.player == null) return;
		int w = width.i(), cx = x + w / 2;
		float yaw = Mth.wrapDegrees(mc.player.getYRot());
		float ppd = w / 180f;
		int tickColor = 0xFF000000 | textColor.rgb;

		for (int k = -12; k < 12; k++) {
			int world = k * 15;
			float rel = Mth.wrapDegrees(world - yaw);
			if (Math.abs(rel) > 88) continue;
			int px = cx + Math.round(rel * ppd);
			boolean major = world % 45 == 0;
			g.fill(px, y + 10, px + 1, y + 10 + (major ? 5 : 3), tickColor);
			if (major) {
				String n = NAMES[Math.floorMod(world / 45, 8)];
				int tw = mc.font.width(n);
				if (px - tw / 2 >= x && px + tw / 2 <= x + w) text(g, mc, n, px - tw / 2, y);
			}
		}

		if (wps.value) {
			for (WaypointStore.Waypoint wp : WaypointStore.here(mc)) {
				double dx = wp.x - mc.player.getX(), dz = wp.z - mc.player.getZ();
				float target = (float) Math.toDegrees(Math.atan2(-dx, dz));
				float rel = Mth.wrapDegrees(target - yaw);
				if (Math.abs(rel) > 88) continue;
				int px = cx + Math.round(rel * ppd);
				int c = "Death".equals(wp.name) ? 0xFFAA00AA : 0xFFFF5555;
				g.fill(px - 1, y + 7, px + 2, y + 10, c);
			}
		}

		float navRel = Navigator.relativeAngle(mc);
		if (!Float.isNaN(navRel) && Math.abs(navRel) <= 88) {
			int px = cx + Math.round(navRel * ppd);
			g.fill(px - 2, y + 6, px + 3, y + 10, 0xFF55FF55);
			g.fill(px - 1, y + 10, px + 2, y + 12, 0xFF55FF55);
		}

		g.fill(cx, y + 8, cx + 1, y + 16, 0xFFFF5555);
		if (degrees.value) {
			String s = Math.round((yaw + 360f) % 360f) + "";
			text(g, mc, s, cx - mc.font.width(s) / 2, y + 16);
		}
	}
}
