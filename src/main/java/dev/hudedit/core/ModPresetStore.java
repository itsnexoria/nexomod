package dev.hudedit.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** Named presets for single modules (all settings of one module under a name). No Minecraft classes in here so it can be unit tested. */
public final class ModPresetStore {
	public static final int MAX_PER_MODULE = 20;
	private final Map<String, Map<String, JsonObject>> data = new TreeMap<>();

	/** Letters, digits, dash and underscore, at most 24 characters; null when nothing usable is left. */
	public static String cleanName(String raw) {
		if (raw == null) return null;
		String n = raw.trim().replaceAll("[^A-Za-z0-9_-]", "_");
		if (n.length() > 24) n = n.substring(0, 24);
		return n.isEmpty() ? null : n;
	}

	/** Returns false when the module already has the maximum number of presets (and this name is new). */
	public boolean put(String module, String name, JsonObject settings) {
		Map<String, JsonObject> m = data.computeIfAbsent(module, k -> new TreeMap<>());
		if (!m.containsKey(name) && m.size() >= MAX_PER_MODULE) return false;
		m.put(name, settings.deepCopy());
		return true;
	}

	public JsonObject get(String module, String name) {
		Map<String, JsonObject> m = data.get(module);
		JsonObject o = m == null ? null : m.get(name);
		return o == null ? null : o.deepCopy();
	}

	public boolean remove(String module, String name) {
		Map<String, JsonObject> m = data.get(module);
		boolean had = m != null && m.remove(name) != null;
		if (m != null && m.isEmpty()) data.remove(module);
		return had;
	}

	public List<String> names(String module) {
		Map<String, JsonObject> m = data.get(module);
		return m == null ? new ArrayList<>() : new ArrayList<>(m.keySet());
	}

	public JsonObject toJson() {
		JsonObject root = new JsonObject();
		for (Map.Entry<String, Map<String, JsonObject>> e : data.entrySet()) {
			JsonObject mo = new JsonObject();
			for (Map.Entry<String, JsonObject> p : e.getValue().entrySet()) mo.add(p.getKey(), p.getValue().deepCopy());
			root.add(e.getKey(), mo);
		}
		return root;
	}

	public static ModPresetStore fromJson(JsonObject root) {
		ModPresetStore s = new ModPresetStore();
		if (root == null) return s;
		for (Map.Entry<String, JsonElement> e : root.entrySet()) {
			if (!e.getValue().isJsonObject()) continue;
			for (Map.Entry<String, JsonElement> p : e.getValue().getAsJsonObject().entrySet()) {
				if (p.getValue().isJsonObject()) s.put(e.getKey(), p.getKey(), p.getValue().getAsJsonObject());
			}
		}
		return s;
	}
}
