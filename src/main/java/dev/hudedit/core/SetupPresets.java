package dev.hudedit.core;

import net.minecraft.client.Minecraft;

/** One-click starting setups: switches a whole set of modules on or off (settings you changed are kept). */
public final class SetupPresets {
	public static final String[] NAMES = {"PvP", "Survival", "Builder", "Low-end PC"};
	public static final String[] INFO = {
		"Combat widgets, crosshair, enemy bar, damage direction, safety alerts, weapon swap, fight recap.",
		"Coordinates, minimap, waypoints, chest memory and preview, effects, hunger, death recap.",
		"Coordinates, light level, biome, chest memory, inventory tools, screenshots.",
		"FPS boost, entity culling, particle limiter, adaptive quality, chunk rebuild limiter; heavy widgets off."};

	private static final String[][] ON = {
		{"status_strip", "keystrokes", "cps", "combo", "crosshair", "enemy", "damage_dir", "safety_alerts", "weapon_swap", "pvp_alerts",
			"shield_hud", "health_text", "armor_dur", "fight_recap", "fps_boost", "restack"},
		{"coords", "compass", "status_strip", "minimap", "waypoints", "chest_memory", "chest_preview", "hunger", "effects_list",
			"armor_dur", "death_recap", "nearby_loot", "safety_alerts", "shulker_preview"},
		{"coords", "compass_bar", "status_strip", "light", "biome", "chest_memory", "chest_preview", "invtools", "shulker_preview", "screenshots"},
		{"status_strip", "fps_boost", "entity_cull", "particle_limit", "adaptive_quality", "motion_saver", "lazy_hud"}};
	private static final String[][] OFF = {
		{"minimap", "notes", "music", "world_seed", "light", "biome"},
		{"cps", "combo", "enemy", "damage_dir", "keystrokes", "crit", "fight_recap"},
		{"cps", "combo", "enemy", "damage_dir", "keystrokes", "crit", "safety_alerts", "fight_recap"},
		{"minimap", "fps_graph", "damage_numbers", "hud_anim", "nearby_players", "hitbox_view", "custom_weather", "time_changer",
			"fps", "ping", "clock", "memory"}};

	private SetupPresets() {
	}

	/** Applies preset {@code i}; returns how many modules changed. */
	public static int apply(int i) {
		int changed = 0;
		for (String id : OFF[i]) changed += set(id, false);
		for (String id : ON[i]) changed += set(id, true);
		Modules.save();
		return changed;
	}

	private static int set(String id, boolean on) {
		Module m = Modules.byId(id);
		if (m == null || m.enabled == on) return 0;
		m.setEnabled(on);
		return 1;
	}

	public static void announce(Minecraft mc, int i, int changed) {
		Toasts(mc, NAMES[i] + " setup applied (" + changed + " modules changed). Undo anything in the menu.");
	}

	private static void Toasts(Minecraft mc, String s) {
		dev.hudedit.modules.Toasts.push(mc, s);
	}
}
