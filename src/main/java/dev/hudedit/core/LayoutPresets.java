package dev.hudedit.core;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Ready-made HUD layouts: each preset shows only the widgets that make sense for that kind of play and hides the rest.
 * Positions and styles are left alone (use the HUD editor for those), and /nexo preset undo restores the previous state.
 */
public final class LayoutPresets {
	public static final String[] NAMES = {"PvP", "Survival", "Building", "Minimal"};

	private static final Map<String, Set<String>> SETS = new LinkedHashMap<>();
	private static Map<String, Boolean> before;

	static {
		SETS.put("pvp", Set.of("keystrokes", "cps", "combo", "atk_bar", "enemy", "enemy_cd", "shield_hud", "pearl_predictor",
			"cooldowns", "crit", "armor_hud", "effects_list", "fps", "ping", "target", "gear_alerts", "pvp_alerts",
			"nearby_players", "damage_numbers", "notifications"));
		SETS.put("survival", Set.of("coords", "compass_bar", "armor_hud", "effects_list", "clock", "fps", "light", "waypoints_list",
			"nav", "portal", "consume", "speed", "death_recap", "nearby_loot", "notifications"));
		SETS.put("building", Set.of("coords", "fps", "compass", "light", "chunk", "clock", "inventory_hud", "nav", "waypoints_list",
			"notes", "speed", "session", "notifications"));
		SETS.put("minimal", Set.of("fps", "coords", "notifications"));
	}

	public static boolean exists(String name) {
		return SETS.containsKey(name.toLowerCase(Locale.ROOT));
	}

	/** Shows the preset's widgets and hides every other HUD widget. Returns how many widgets changed, or -1 for an unknown name. */
	public static int apply(String name) {
		Set<String> keep = SETS.get(name.toLowerCase(Locale.ROOT));
		if (keep == null) return -1;
		Map<String, Boolean> snap = new HashMap<>();
		int changed = 0;
		for (HudModule m : Modules.HUD) {
			snap.put(m.id, m.enabled);
			boolean want = keep.contains(m.id);
			if (m.enabled != want) {
				m.setEnabled(want);
				changed++;
			}
		}
		before = snap;
		return changed;
	}

	/** Goes back to how the HUD was before the last preset. */
	public static boolean undo() {
		if (before == null) return false;
		for (HudModule m : Modules.HUD) {
			Boolean was = before.get(m.id);
			if (was != null && m.enabled != was) m.setEnabled(was);
		}
		before = null;
		return true;
	}

	private LayoutPresets() {}
}
