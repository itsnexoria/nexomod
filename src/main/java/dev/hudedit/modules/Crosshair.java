package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.List;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec3;

/**
 * Custom crosshair editor: 7 shapes, opacity, dynamic gap, sprint/target colors, hit marker and a cooldown bar.
 * Replaces the vanilla crosshair (the vanilla attack-cooldown indicator is not drawn). A live preview shows in the menu.
 */
public final class Crosshair extends Module {
	private final Setting.Choice style = add(new Setting.Choice("style", "Style", 0,
		"Cross", "Dot", "Cross + Dot", "Circle", "Square", "T-shape", "X", "Diamond", "Chevron"));
	private final Setting.Num length = add(new Setting.Num("length", "Length", 5, 1, 20, 1));
	private final Setting.Num gap = add(new Setting.Num("gap", "Gap", 3, 0, 12, 1));
	private final Setting.Num thick = add(new Setting.Num("thick", "Thickness", 1, 1, 4, 1));
	private final Setting.Color color = add(new Setting.Color("color", "Color", 0x55FF55));
	private final Setting.Bool outline = add(new Setting.Bool("outline", "Outline", true));
	private final Setting.Bool highlight = add(new Setting.Bool("highlight", "Red on entity", true));
	private final Setting.Num opacity = add(new Setting.Num("opacity", "Opacity %", 100, 20, 100, 10));
	private final Setting.Bool dynamic = add(new Setting.Bool("dynamic", "Dynamic gap (moving / cooldown)", false));
	private final Setting.Bool sprintCol = add(new Setting.Bool("sprintcol", "Different color when sprinting", false));
	private final Setting.Color sprintColor = add(new Setting.Color("sprintcolor", "Sprint color", 0x55FFFF));
	private final Setting.Bool hitMarker = add(new Setting.Bool("hitmarker", "Hit marker flash", true));
	private final Setting.Color hitColor = add(new Setting.Color("hitcolor", "Hit marker color", 0xFFFFFF));
	private final Setting.Choice hitDot = add(new Setting.Choice("hitdot", "Hit dot (centre dot reacts to hits)", 1, "Off", "Flashes", "Pulses (grows)"));
	private final Setting.Color hitDotColor = add(new Setting.Color("hitdotcolor", "Hit dot color", 0xFF4444));
	private final Setting.Choice cooldown = add(new Setting.Choice("cooldown", "Attack cooldown", 0, "Off", "Bar under"));

	private float dynGap;
	private int seenHit;
	private long hitUntil;

	public Crosshair() {
		super("crosshair", "Crosshair", "Custom crosshair replacing the vanilla one (preview in menu).", Category.HUD, false);
	}

	public void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.options.hideGui || !mc.options.getCameraType().isFirstPerson()) return;
		drawAt(g, g.guiWidth() / 2, g.guiHeight() / 2, mc, false);
	}

	/** Static preview for the menu (no player-dependent effects). */
	public void drawPreview(GuiGraphics g, int cx, int cy) {
		drawAt(g, cx, cy, Minecraft.getInstance(), true);
	}

	private static void rect(List<int[]> l, int x0, int y0, int x1, int y1) {
		l.add(new int[] {x0, y0, x1, y1});
	}

	private void drawAt(GuiGraphics g, int cx, int cy, Minecraft mc, boolean preview) {
		int t = thick.i(), half = t / 2, len = length.i();
		float targetGap = gap.i();
		int rgb = color.rgb;
		boolean live = !preview && mc.player != null;
		if (live) {
			if (dynamic.value) {
				Vec3 v = mc.player.getDeltaMovement();
				targetGap += Math.min(6, (float) (Math.hypot(v.x, v.z) * 30.0));
				targetGap += (1f - Math.min(1f, mc.player.getAttackStrengthScale(0f))) * 3f;
			}
			if (highlight.value && mc.crosshairPickEntity != null) rgb = 0xFF5555;
			else if (sprintCol.value && mc.player.isSprinting()) rgb = sprintColor.rgb;
			if (Combat.hitSerial != seenHit) {
				seenHit = Combat.hitSerial;
				hitUntil = System.currentTimeMillis() + 180;
			}
		}
		dynGap += (targetGap - dynGap) * (preview ? 1f : 0.35f);
		int gp = Math.round(dynGap);
		int a = Math.round(opacity.value * 2.55f);
		int col = (a << 24) | (rgb & 0xFFFFFF), black = a << 24;

		List<int[]> bars = new ArrayList<>();
		int st = style.index;
		int x0 = cx - half, y0 = cy - half;
		if (st == 0 || st == 2 || st == 5) {
			rect(bars, x0 - gp - len, y0, x0 - gp, y0 + t);
			rect(bars, x0 + t + gp, y0, x0 + t + gp + len, y0 + t);
			if (st != 5) rect(bars, x0, y0 - gp - len, x0 + t, y0 - gp);
			rect(bars, x0, y0 + t + gp, x0 + t, y0 + t + gp + len);
		}
		if (st == 1 || st == 2) {
			int d = Math.max(2, t);
			rect(bars, cx - d / 2, cy - d / 2, cx - d / 2 + d, cy - d / 2 + d);
		}
		if (st == 3) {
			int r = Math.max(3, gp + len / 2);
			int n = Math.max(16, r * 6);
			for (int i = 0; i < n; i++) {
				double ang = Math.PI * 2 * i / n;
				int px = cx + (int) Math.round(r * Math.cos(ang)) - half, py = cy + (int) Math.round(r * Math.sin(ang)) - half;
				rect(bars, px, py, px + t, py + t);
			}
		}
		if (st == 4) {
			int r = Math.max(2, gp + len / 2);
			int l = cx - r, rt = cx + r, tp = cy - r, bt = cy + r;
			rect(bars, l, tp, rt + t, tp + t);
			rect(bars, l, bt, rt + t, bt + t);
			rect(bars, l, tp, l + t, bt + t);
			rect(bars, rt, tp, rt + t, bt + t);
		}
		if (st == 6) {
			for (int k = gp; k < gp + len; k++) {
				rect(bars, cx + k - half, cy + k - half, cx + k - half + t, cy + k - half + t);
				rect(bars, cx - k - half, cy + k - half, cx - k - half + t, cy + k - half + t);
				rect(bars, cx + k - half, cy - k - half, cx + k - half + t, cy - k - half + t);
				rect(bars, cx - k - half, cy - k - half, cx - k - half + t, cy - k - half + t);
			}
		}
		if (st == 7) {
			int r = Math.max(3, gp + len / 2);
			for (int i = -r; i <= r; i++) {
				int dy = r - Math.abs(i);
				rect(bars, cx + i - half, cy + dy - half, cx + i - half + t, cy + dy - half + t);
				rect(bars, cx + i - half, cy - dy - half, cx + i - half + t, cy - dy - half + t);
			}
		}
		if (st == 8) {
			for (int k = 0; k < len; k++) {
				int yy = cy - gp + k * 1 - half;
				rect(bars, cx - k - half, yy, cx - k - half + t, yy + t);
				rect(bars, cx + k - half, yy, cx + k - half + t, yy + t);
			}
		}
		if (outline.value) {
			for (int[] b : bars) g.fill(b[0] - 1, b[1] - 1, b[2] + 1, b[3] + 1, black);
		}
		for (int[] b : bars) g.fill(b[0], b[1], b[2], b[3], col);

		if (live && hitMarker.value && System.currentTimeMillis() < hitUntil) {
			int hc = 0xFF000000 | hitColor.rgb;
			for (int k = 4; k < 9; k++) {
				g.fill(cx + k, cy + k, cx + k + 2, cy + k + 2, hc);
				g.fill(cx - k - 1, cy + k, cx - k + 1, cy + k + 2, hc);
				g.fill(cx + k, cy - k - 1, cx + k + 2, cy - k + 1, hc);
				g.fill(cx - k - 1, cy - k - 1, cx - k + 1, cy - k + 1, hc);
			}
		}
		long left = hitUntil - System.currentTimeMillis();
		if (live && hitDot.index > 0 && left > 0) {
			int d = hitDot.index == 2 ? 3 + Math.round(4f * left / 180f) : 3;
			int x1 = cx - d / 2, y1 = cy - d / 2;
			if (outline.value) g.fill(x1 - 1, y1 - 1, x1 + d + 1, y1 + d + 1, black);
			g.fill(x1, y1, x1 + d, y1 + d, (a << 24) | (hitDotColor.rgb & 0xFFFFFF));
		}
		if (cooldown.index == 1) {
			float s = live ? Math.min(1f, mc.player.getAttackStrengthScale(0f)) : 0.6f;
			if (!live || s < 1f) {
				int by = cy + gp + len + 6, bw = 20;
				g.fill(cx - bw / 2 - 1, by - 1, cx + bw / 2 + 1, by + 3, 0xA0000000);
				g.fill(cx - bw / 2, by, cx - bw / 2 + Math.round(bw * s), by + 2, col);
			}
		}
	}
}
