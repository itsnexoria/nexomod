package dev.hudedit.modules;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import dev.hudedit.core.HudModule;
import dev.hudedit.core.HudModule.Anchor;
import dev.hudedit.core.Draw;
import dev.hudedit.core.TextHud;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.Vec3;

public final class InfoWidgets {
	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
	private static final String[] CARDINAL = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
	private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

	public static List<HudModule> create() {
		List<HudModule> l = new ArrayList<>();
		l.add(new TextHud("fps", "FPS", "Frames per second.", Anchor.TL, 4, 4, true,
			"60 FPS", mc -> List.of(mc.getFps() + " FPS")).compact(s -> s.replace(" FPS", "")).rule(1, 60, 30).refreshHz(4));
		l.add(new TextHud("coords", "Coordinates", "Your XYZ position.", Anchor.TL, 4, 20, true,
			"XYZ: 0.0 / 64.0 / 0.0", mc -> {
				LocalPlayer p = mc.player;
				if (p == null) return List.of();
				return List.of("XYZ: " + dev.hudedit.core.Fmt.f1(p.getX()) + " / " + dev.hudedit.core.Fmt.f1(p.getY()) + " / " + dev.hudedit.core.Fmt.f1(p.getZ()));
			}).compact(s -> s.replace("XYZ: ", "").replaceAll("(-?\\d+)\\.\\d", "$1").replace(" / ", " ")));
		l.add(compass());
		l.add(new TextHud("ping", "Ping", "Latency to the server.", Anchor.TL, 4, 50, false,
			"Ping: 0 ms", mc -> {
				if (mc.player == null || mc.getConnection() == null) return List.of();
				var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
				return List.of(info == null ? "Ping: -" : "Ping: " + info.getLatency() + " ms");
			}).compact(s -> s.replace("Ping: ", "").replace(" ms", "ms")).rule(2, 100, 200).refreshHz(2));
		l.add(new TextHud("speed", "Speed", "Horizontal speed in blocks per second.", Anchor.TL, 4, 64, false,
			"Speed: 0.0 b/s", mc -> {
				if (mc.player == null) return List.of();
				Vec3 v = mc.player.getDeltaMovement();
				return List.of("Speed: " + dev.hudedit.core.Fmt.f1(Math.hypot(v.x, v.z) * 20) + " b/s");
			}).refreshHz(10));
		l.add(new TextHud("clock", "Clock", "Real-world time.", Anchor.TL, 4, 78, false,
			"00:00", mc -> List.of(LocalTime.now().format(CLOCK))).refreshHz(1));
		l.add(new TextHud("memory", "Memory", "Game memory use.", Anchor.TL, 4, 92, false,
			"Mem: 0/0 MB", mc -> {
				Runtime r = Runtime.getRuntime();
				return List.of("Mem: " + (r.totalMemory() - r.freeMemory()) / 1048576 + "/" + r.maxMemory() / 1048576 + " MB");
			}).compact(s -> s.replace("Mem: ", "").replace(" MB", "M")).refreshHz(1));
		l.add(new TextHud("health_text", "Health (number)", "Your health as a number. Turns orange, then red, as it drops.", Anchor.TL, 4, 106, false,
			"20", mc -> {
				LocalPlayer p = mc.player;
				if (p == null) return List.of();
				return List.of(dev.hudedit.core.Fmt.f0(p.getHealth() + p.getAbsorptionAmount()));
			}).rule(1, 12, 6));
		l.add(new TextHud("armor_dur", "Armor durability", "Durability of your most worn armor piece, in percent.", Anchor.TL, 4, 120, false,
			"100%", mc -> {
				LocalPlayer p = mc.player;
				if (p == null) return List.of();
				float low = 2f;
				for (net.minecraft.world.entity.EquipmentSlot s : new net.minecraft.world.entity.EquipmentSlot[] {
					net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
					net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET}) {
					net.minecraft.world.item.ItemStack st = p.getItemBySlot(s);
					if (st.isEmpty() || !st.isDamageableItem()) continue;
					low = Math.min(low, 1f - st.getDamageValue() / (float) st.getMaxDamage());
				}
				return low > 1f ? List.of() : List.of(Math.round(low * 100) + "%");
			}).rule(1, 40, 15).refreshHz(2));
		l.add(effects());
		l.add(waypoints());
		l.add(Combat.widget());
		return l;
	}

	private static TextHud compass() {
		return new TextHud("compass", "Compass", "Facing direction and yaw.", Anchor.T, 0, 4, true,
			"N 180", mc -> {
				if (mc.player == null) return List.of();
				float yaw = Mth.wrapDegrees(mc.player.getYRot());
				float n = (yaw + 360f) % 360f;
				return List.of(CARDINAL[Math.round(n / 45f) % 8] + " " + Math.round(n));
			});
	}

	private static TextHud effects() {
		return new TextHud("effects_list", "Potion timers", "Active effects with time left.", Anchor.TR, -4, 40, true,
			"Speed 2  1:30", mc -> {
				if (mc.player == null) return List.of();
				List<String> out = new ArrayList<>();
				for (MobEffectInstance i : mc.player.getActiveEffects()) {
					String time = i.isInfiniteDuration() ? "**" : Draw.time(i.getDuration());
					out.add(i.getEffect().value().getDisplayName().getString() + " " + (i.getAmplifier() + 1) + "  " + time);
				}
				return out;
			}).lineIcons(mc -> {
				List<net.minecraft.resources.Identifier> ids = new ArrayList<>();
				if (mc.player == null) return ids;
				for (MobEffectInstance i : mc.player.getActiveEffects()) {
					var key = i.getEffect().unwrapKey();
					ids.add(key.isEmpty() ? null : net.minecraft.resources.Identifier.fromNamespaceAndPath(
						key.get().identifier().getNamespace(), "textures/mob_effect/" + key.get().identifier().getPath() + ".png"));
				}
				return ids;
			});
	}

	private static TextHud waypoints() {
		TextHud t = new TextHud("waypoints_list", "Waypoints", "Nearest waypoints with direction arrows.",
			Anchor.TR, -4, 4, true, "↑ Home 120m", mc -> {
				LocalPlayer p = mc.player;
				if (p == null) return List.of();
				List<WaypointStore.Waypoint> wps = WaypointStore.here(mc);
				wps.sort(Comparator.comparingDouble(w -> dist2(p, w)));
				List<String> out = new ArrayList<>();
				for (int i = 0; i < Math.min(5, wps.size()); i++) {
					WaypointStore.Waypoint w = wps.get(i);
					double dx = w.x - p.getX(), dz = w.z - p.getZ();
					float target = (float) Math.toDegrees(Math.atan2(-dx, dz));
					float rel = (Mth.wrapDegrees(target - p.getYRot()) + 360f) % 360f;
					out.add(ARROWS[Math.round(rel / 45f) % 8] + " " + w.name + " " + Math.round(Math.sqrt(dist2(p, w))) + "m");
				}
				return out;
			});
		return t;
	}

	private static double dist2(LocalPlayer p, WaypointStore.Waypoint w) {
		double dx = w.x - p.getX(), dy = w.y - p.getY(), dz = w.z - p.getZ();
		return dx * dx + dy * dy + dz * dz;
	}

	private InfoWidgets() {}
}
