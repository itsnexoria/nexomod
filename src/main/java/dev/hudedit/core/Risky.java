package dev.hudedit.core;

import java.util.LinkedHashMap;
import java.util.Map;

/** Modules that some servers ban, with the reason (same list as the "Server rules" table in the README). */
public final class Risky {
	private Risky() {
	}

	public static final Map<String, String> WHY = new LinkedHashMap<>();

	static {
		WHY.put("freelook", "looks around without turning your character");
		WHY.put("fullbright", "removes darkness, helps with ore / mob finding");
		WHY.put("hitbox_view", "shows hitboxes");
		WHY.put("auto_tool", "switches tools for you");
		WHY.put("armor_swap", "swaps armor for you in combat");
		WHY.put("weapon_swap", "input automation in combat");
		WHY.put("sprint_reset", "input automation in combat");
		WHY.put("restack", "moves items for you");
		WHY.put("pearl_predictor", "combat information some servers class as an advantage");
		WHY.put("enemy", "combat information some servers class as an advantage");
		WHY.put("enemy_cd", "combat information some servers class as an advantage");
		WHY.put("chest_memory", "stores information about other players' bases");
		WHY.put("player_tags", "stores information about other players");
		WHY.put("nav", "tracks positions of other players");
		WHY.put("macros", "sends chat or commands for you");
		WHY.put("time_changer", "visual only, but some servers list it");
		WHY.put("custom_weather", "visual only, but some servers list it");
	}

	public static boolean is(Module m) {
		return WHY.containsKey(m.id);
	}
}
