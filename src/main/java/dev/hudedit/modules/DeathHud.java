package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.hudedit.core.TextHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/** Remembers where/when you died and what you lost, and guides you back. /death prints it. */
public final class DeathHud extends TextHud {
	private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

	private static boolean wasDead, has;
	private static double dx, dy, dz;
	private static String dim = "";
	private static long diedAt;
	private static Map<String, Integer> snapshot = new LinkedHashMap<>();
	private static Map<String, Integer> lost = new LinkedHashMap<>();
	private static int snapTick;

	public DeathHud() {
		super("death_recap", "Death recap", "Last death: time, lost items and a guide back (/nexo death).",
			Anchor.L, 4, 40, true, "Died 0:30 ago", mc -> lines(mc, false));
	}

	public static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null) return;
		boolean dead = p.isDeadOrDying();
		if (dead && !wasDead) {
			has = true;
			dx = p.getX();
			dy = p.getY();
			dz = p.getZ();
			dim = mc.level.dimension().identifier().getPath();
			diedAt = System.currentTimeMillis();
			lost = snapshot;
			snapshot = new LinkedHashMap<>();
		}
		wasDead = dead;
		if (!dead && ++snapTick % 10 == 0) {
			Map<String, Integer> m = new LinkedHashMap<>();
			var inv = p.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) {
				ItemStack s = inv.getItem(i);
				if (!s.isEmpty()) m.merge(s.getHoverName().getString(), s.getCount(), Integer::sum);
			}
			snapshot = m;
			// back at the spot: forget the guide
			if (has && dim.equals(mc.level.dimension().identifier().getPath())
				&& Math.hypot(p.getX() - dx, p.getZ() - dz) < 3 && Math.abs(p.getY() - dy) < 4) {
				has = false;
			}
		}
	}

	public static List<String> lines(Minecraft mc, boolean full) {
		List<String> out = new ArrayList<>();
		LocalPlayer p = mc.player;
		if (!has || p == null || mc.level == null) {
			if (full) out.add("No death recorded this session.");
			return out;
		}
		long s = (System.currentTimeMillis() - diedAt) / 1000;
		out.add("§cDied " + dev.hudedit.core.Fmt.mmss(s) + " ago");
		String here = mc.level.dimension().identifier().getPath();
		if (!here.equals(dim)) {
			out.add("In " + dim.replace('_', ' '));
		} else {
			double ddx = dx - p.getX(), ddz = dz - p.getZ();
			double want = Math.toDegrees(Math.atan2(-ddx, ddz));
			int i = Math.floorMod(Math.round((float) (want - p.getYRot()) / 45f), 8);
			out.add(ARROWS[i] + " " + dev.hudedit.core.Fmt.f0(Math.hypot(ddx, ddz)) + " blocks");
			out.add((int) dx + " " + (int) dy + " " + (int) dz);
		}
		int shown = 0, total = 0;
		for (var e : lost.entrySet()) total += e.getValue();
		if (full) {
			for (var e : lost.entrySet()) out.add(" " + e.getValue() + "x " + e.getKey());
		} else if (!lost.isEmpty()) {
			out.add("Lost " + total + " items (" + lost.size() + " types)");
		}
		return out;
	}

	public static boolean recorded() {
		return has;
	}
}
