package dev.hudedit;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;

/** Catalog of every element the editor knows about. Later entries are hit-tested first. */
public final class HudItems {
	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

	public static final List<HudItem> ALL = List.of(
		// Vanilla elements. Default rects are approximations used for the editor boxes;
		// the actual drawing is the unmodified vanilla code, just translated/scaled.
		HudItem.vanilla("hotbar", "Hotbar", VanillaHudElements.HOTBAR,
			(w, h, mc) -> new HudItem.Rect(w / 2 - 91, h - 22, 182, 22)),
		HudItem.vanilla("xp_bar", "XP bar", VanillaHudElements.INFO_BAR,
			(w, h, mc) -> new HudItem.Rect(w / 2 - 91, h - 29, 182, 5)),
		HudItem.vanilla("xp_level", "XP level", VanillaHudElements.EXPERIENCE_LEVEL,
			(w, h, mc) -> new HudItem.Rect(w / 2 - 10, h - 35, 20, 9)),
		HudItem.vanilla("armor", "Armor", VanillaHudElements.ARMOR_BAR,
			(w, h, mc) -> new HudItem.Rect(w / 2 - 91, h - 49, 81, 9)),
		HudItem.vanilla("health", "Health", VanillaHudElements.HEALTH_BAR,
			(w, h, mc) -> new HudItem.Rect(w / 2 - 91, h - 39, 81, 9)),
		HudItem.vanilla("food", "Food", VanillaHudElements.FOOD_BAR,
			(w, h, mc) -> new HudItem.Rect(w / 2 + 10, h - 39, 81, 9)),
		HudItem.vanilla("air", "Air", VanillaHudElements.AIR_BAR,
			(w, h, mc) -> new HudItem.Rect(w / 2 + 10, h - 49, 81, 9)),
		HudItem.vanilla("held_item", "Held item name", VanillaHudElements.HELD_ITEM_TOOLTIP,
			(w, h, mc) -> new HudItem.Rect(w / 2 - 60, h - 59, 120, 10)),
		HudItem.vanilla("effects", "Status effects", VanillaHudElements.STATUS_EFFECTS,
			(w, h, mc) -> new HudItem.Rect(w - 52, 1, 51, 25)),
		HudItem.vanilla("boss_bar", "Boss bar", VanillaHudElements.BOSS_BAR,
			(w, h, mc) -> new HudItem.Rect(w / 2 - 91, 12, 182, 19)),
		HudItem.vanilla("scoreboard", "Scoreboard", VanillaHudElements.SCOREBOARD,
			(w, h, mc) -> new HudItem.Rect(w - 120, h / 2 - 40, 118, 80)),

		// Custom widgets
		HudItem.custom("fps", "FPS", 4, 4, () -> Minecraft.getInstance().getFps() + " FPS", true),
		HudItem.custom("coords", "Coordinates", 4, 18, HudItems::coords, true),
		HudItem.custom("facing", "Facing", 4, 32, HudItems::facing, false),
		HudItem.custom("ping", "Ping", 4, 46, HudItems::ping, false),
		HudItem.custom("clock", "Clock", 4, 60, () -> LocalTime.now().format(CLOCK), false)
	);

	private static String coords() {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null) return "";
		return "XYZ: " + dev.hudedit.core.Fmt.f1(p.getX()) + " / " + dev.hudedit.core.Fmt.f1(p.getY()) + " / " + dev.hudedit.core.Fmt.f1(p.getZ());
	}

	private static String facing() {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null) return "";
		String n = p.getDirection().getName();
		return "Facing: " + Character.toUpperCase(n.charAt(0)) + n.substring(1);
	}

	private static String ping() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.getConnection() == null) return "";
		PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
		return info == null ? "Ping: -" : "Ping: " + info.getLatency() + " ms";
	}

	private HudItems() {}
}
