package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.List;

import dev.hudedit.core.HudModule;
import dev.hudedit.core.HudModule.Anchor;
import dev.hudedit.core.TextHud;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public final class ExtraWidgets {
	private static final long START = System.currentTimeMillis();

	public static List<HudModule> create() {
		List<HudModule> l = new ArrayList<>();
		l.add(new TextHud("light", "Light level", "Block and sky light at your feet.", Anchor.TL, 4, 120, false,
			"Light: B15 S15", mc -> {
				LocalPlayer p = mc.player;
				if (p == null || mc.level == null) return List.of();
				BlockPos bp = p.blockPosition();
				return List.of("Light: B" + mc.level.getBrightness(LightLayer.BLOCK, bp)
					+ " S" + mc.level.getBrightness(LightLayer.SKY, bp));
			}));
		l.add(new TextHud("chunk", "Chunk", "Chunk coordinates and position inside the chunk.", Anchor.TL, 4, 134, false,
			"Chunk: 0 0 [0 0]", mc -> {
				LocalPlayer p = mc.player;
				if (p == null) return List.of();
				int x = p.getBlockX(), z = p.getBlockZ();
				return List.of("Chunk: " + (x >> 4) + " " + (z >> 4) + " [" + (x & 15) + " " + (z & 15) + "]");
			}));
		l.add(new TextHud("session", "Session timer", "Time since the game started.", Anchor.TL, 4, 148, false,
			"0:00:00", mc -> {
				long s = (System.currentTimeMillis() - START) / 1000;
				return List.of(dev.hudedit.core.Fmt.hmmss(s));
			}));
		l.add(new TextHud("portal", "Portal coords", "Matching Nether/Overworld coordinates for portal building.",
			Anchor.TL, 4, 162, false, "Nether: 0 / 0", mc -> {
				LocalPlayer p = mc.player;
				if (p == null || mc.level == null) return List.of();
				boolean nether = mc.level.dimension() == Level.NETHER;
				if (!nether && mc.level.dimension() != Level.OVERWORLD) return List.of();
				double f = nether ? 8.0 : 0.125;
				return List.of((nether ? "Overworld" : "Nether") + ": " + dev.hudedit.core.Fmt.f0(p.getX() * f)
					+ " / " + dev.hudedit.core.Fmt.f0(p.getZ() * f));
			}));
		l.add(new TextHud("target", "Target info", "Name and health of what you are looking at.", Anchor.C, 0, 24, false,
			"Target: Zombie 20.0/20.0", mc -> {
				if (mc.player == null || mc.level == null) return List.of();
				Entity e = mc.crosshairPickEntity;
				if (e != null) {
					String s = "Target: " + e.getName().getString();
					if (e instanceof LivingEntity le) {
						s += " " + dev.hudedit.core.Fmt.f1(le.getHealth()) + "/" + dev.hudedit.core.Fmt.f1(le.getMaxHealth());
					}
					return List.of(s);
				}
				if (mc.hitResult instanceof BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK) {
					return List.of("Looking at: " + mc.level.getBlockState(bh.getBlockPos()).getBlock().getName().getString());
				}
				return List.of();
			}));
		return l;
	}

	private ExtraWidgets() {}
}
