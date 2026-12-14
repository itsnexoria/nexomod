package dev.hudedit.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonObject;

/**
 * Upgrades an older config in place, so renaming a module or a setting never silently drops what the player had set.
 * Register a rename here whenever a module id or a setting key changes; it is applied on every load and import.
 * No Minecraft classes in here so it can be unit tested.
 */
public final class ConfigMigrate {
	/** Bumped when the layout of hudedit.json changes. 1 = everything before 4.17 (no "schema" field), 3 = 4.20 (new default look). */
	public static final int SCHEMA = 3;

	private static final Map<String, String> MODULE_RENAMES = new LinkedHashMap<>();
	private static final Map<String, Map<String, String>> SETTING_RENAMES = new LinkedHashMap<>();

	private ConfigMigrate() {
	}

	/** The module that used to be called oldId is now newId. */
	public static void renameModule(String oldId, String newId) {
		MODULE_RENAMES.put(oldId, newId);
	}

	/** In module moduleId (its new id) the setting oldKey is now newKey. */
	public static void renameSetting(String moduleId, String oldKey, String newKey) {
		SETTING_RENAMES.computeIfAbsent(moduleId, k -> new LinkedHashMap<>()).put(oldKey, newKey);
	}

	public static int schemaOf(JsonObject root) {
		try {
			return root.has("schema") ? root.get("schema").getAsInt() : 1;
		} catch (Exception e) {
			return 1;
		}
	}

	public static List<String> migrate(JsonObject root) {
		return migrate(root, false);
	}

	/**
	 * Upgrades root in place and returns notes about what was changed (empty when nothing was).
	 * loadingMainConfig is true only when hudedit.json itself is loaded (not for imports): then a menu look that was never changed
	 * (still the old default Dark style / blue accent) moves to the new default Nexo style / red accent once.
	 */
	public static List<String> migrate(JsonObject root, boolean loadingMainConfig) {
		List<String> notes = new ArrayList<>();
		if (root == null) return notes;
		int from = schemaOf(root);
		if (loadingMainConfig && from < 3) upgradeDefaultLook(root, notes);
		JsonObject mods = null;
		try {
			mods = root.has("modules") && root.get("modules").isJsonObject() ? root.getAsJsonObject("modules") : null;
		} catch (Exception ignored) {
		}
		if (mods != null) {
			for (Map.Entry<String, String> r : MODULE_RENAMES.entrySet()) {
				if (mods.has(r.getKey()) && !mods.has(r.getValue())) {
					mods.add(r.getValue(), mods.remove(r.getKey()));
					notes.add("module " + r.getKey() + " is now " + r.getValue());
				}
			}
			for (Map.Entry<String, Map<String, String>> m : SETTING_RENAMES.entrySet()) {
				if (!mods.has(m.getKey()) || !mods.get(m.getKey()).isJsonObject()) continue;
				JsonObject o = mods.getAsJsonObject(m.getKey());
				for (Map.Entry<String, String> r : m.getValue().entrySet()) {
					if (o.has(r.getKey()) && !o.has(r.getValue())) {
						o.add(r.getValue(), o.remove(r.getKey()));
						notes.add("setting " + m.getKey() + "." + r.getKey() + " is now " + r.getValue());
					}
				}
			}
		}
		if (schemaOf(root) < SCHEMA) notes.add("config upgraded from schema " + schemaOf(root) + " to " + SCHEMA);
		root.addProperty("schema", SCHEMA);
		return notes;
	}

	private static void upgradeDefaultLook(JsonObject root, List<String> notes) {
		try {
			if (!root.has("theme") || !root.get("theme").isJsonObject()) return;
			JsonObject t = root.getAsJsonObject("theme");
			if (!t.has("style") || t.get("style").getAsInt() == 0) {
				t.addProperty("style", 6);
				notes.add("menu look moved to the new Nexo style");
			}
			if (!t.has("accent") || t.get("accent").getAsInt() == 0) {
				t.addProperty("accent", 8);
				notes.add("menu accent moved to Nexo red");
			}
		} catch (Exception ignored) {
		}
	}

	/** Module ids in the file that no module claims (renamed or removed in this version). */
	public static List<String> unknownModules(JsonObject mods, Set<String> known) {
		List<String> out = new ArrayList<>();
		if (mods == null) return out;
		for (String id : mods.keySet()) if (!known.contains(id)) out.add(id);
		return out;
	}
}
