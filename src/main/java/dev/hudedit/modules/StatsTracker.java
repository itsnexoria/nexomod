package dev.hudedit.modules;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Session counters. Totem pops are an estimate (totem count dropped right after taking damage). */
public final class StatsTracker {
	public static int kills, deaths, pops, streak, best;
	/** Session: when this world was joined, blocks walked, and the summary of the world left last. */
	public static long joinedAt = System.currentTimeMillis();
	public static double walked;
	public static String lastSession;
	private static double lastX, lastZ;
	private static boolean haveLast;
	private static boolean wasDead;
	private static int prevTotems = -1;
	private static long lastHurtMs;
	private static int seenSerial;
	private static LivingEntity watched;
	private static long watchedUntil;

	public static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null) {
			prevTotems = -1;
			return;
		}
		long now = System.currentTimeMillis();
		if (haveLast) {
			double dx = p.getX() - lastX, dz = p.getZ() - lastZ, d = Math.sqrt(dx * dx + dz * dz);
			if (d < 10) walked += d; // a bigger jump is a teleport, not walking
		}
		lastX = p.getX();
		lastZ = p.getZ();
		haveLast = true;
		boolean dead = p.isDeadOrDying();
		if (dead && !wasDead) {
			deaths++;
			streak = 0;
		}
		wasDead = dead;

		if (p.hurtTime > 0) lastHurtMs = now;
		int t = totems(p);
		if (prevTotems >= 0 && t < prevTotems && now - lastHurtMs < 600 && !dead) pops += prevTotems - t;
		prevTotems = t;

		if (Combat.hitSerial != seenSerial) {
			seenSerial = Combat.hitSerial;
			watched = Combat.lastTarget instanceof LivingEntity le ? le : null;
			watchedUntil = now + 4000;
		}
		if (watched != null) {
			if (watched.isDeadOrDying() || (watched.isRemoved() && watched.getHealth() <= 0.0f)) {
				kills++;
				streak++;
				best = Math.max(best, streak);
				watched = null;
			} else if (now > watchedUntil) {
				watched = null;
			}
		}
	}

	private static int totems(LocalPlayer p) {
		int n = 0;
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.is(Items.TOTEM_OF_UNDYING)) n += s.getCount();
		}
		return n;
	}

	public static void reset() {
		kills = deaths = pops = streak = best = 0;
	}

	/** New world: the session timer and distance start over (the kill / death counters keep running). */
	public static void newSession() {
		walked = 0;
		joinedAt = System.currentTimeMillis();
		haveLast = false;
		kills0 = kills;
		deaths0 = deaths;
	}
	private static int kills0, deaths0;

	/** One line about the current session: time in the world, distance, kills, deaths, pops. */
	public static String summary() {
		long sec = (System.currentTimeMillis() - joinedAt) / 1000;
		return "Session " + dev.hudedit.core.Fmt.hmmss(sec) + ", walked " + Math.round(walked) + " blocks, " + kills + " kills, " + deaths
			+ " deaths" + (pops > 0 ? ", " + pops + " totem pops" : "") + (best > 1 ? ", best streak " + best : "");
	}

	private StatsTracker() {}
}
