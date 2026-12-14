package dev.hudedit.modules;

import java.util.List;

import dev.hudedit.core.HudModule.Anchor;
import dev.hudedit.core.TextHud;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.Vec3;

/** Tracks hit combo and reach for the Combo widget. */
public final class Combat {
	private static int combo;
	private static long lastHit;
	private static double reach;
	private static int prevHurt;
	public static net.minecraft.world.entity.Entity lastTarget;
	public static int hitSerial;
	private static long lastCombat;

	public static int combo() {
		return combo;
	}

	public static boolean inCombat() {
		return System.currentTimeMillis() - lastCombat < 8000;
	}

	/** Called on join / leave so a new world never inherits the old fight. */
	public static void reset() {
		combo = 0;
		lastHit = 0;
		prevHurt = 0;
		lastCombat = 0;
		lastTarget = null;
	}

	public static void init() {
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			Minecraft mc = Minecraft.getInstance();
			if (player == mc.player) {
				lastTarget = entity;
				hitSerial++;
				lastCombat = System.currentTimeMillis();
				combo++;
				lastHit = System.currentTimeMillis();
				Vec3 eye = player.getEyePosition();
				reach = Math.sqrt(entity.getBoundingBox().distanceToSqr(eye));
			}
			return InteractionResult.PASS;
		});
	}

	public static void tick(Minecraft mc) {
		if (mc.player == null) return;
		int h = mc.player.hurtTime;
		if (h > prevHurt) combo = 0;
		if (h > 0) lastCombat = System.currentTimeMillis();
		prevHurt = h;
		if (System.currentTimeMillis() - lastHit > 3000) combo = 0;
	}

	public static TextHud widget() {
		return new TextHud("combo", "Combo / Reach", "Hit combo and last hit distance.",
			Anchor.C, 40, 30, false, "Combo: 0", mc -> {
				long age = System.currentTimeMillis() - lastHit;
				if (age > 3000) return List.of();
				return List.of("Combo: " + combo, "Reach: " + dev.hudedit.core.Fmt.f2(reach));
			});
	}

	private Combat() {}
}
