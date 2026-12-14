package dev.hudedit.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** What importing a config would change: one line per setting whose value differs. No Minecraft classes in here so it can be unit tested. */
public final class ConfigDiff {
	private ConfigDiff() {
	}

	private static String show(JsonElement e) {
		String s = e == null ? "(none)" : e.toString();
		return s.length() > 24 ? s.substring(0, 21) + "..." : s;
	}

	private static JsonObject obj(JsonObject o, String key) {
		return o != null && o.has(key) && o.get(key).isJsonObject() ? o.getAsJsonObject(key) : null;
	}

	private static void compare(String prefix, JsonObject cur, JsonObject other, List<String> out) {
		for (Map.Entry<String, JsonElement> e : other.entrySet()) {
			JsonElement c = cur == null ? null : cur.get(e.getKey());
			if (c == null) out.add(prefix + e.getKey() + ": " + show(null) + " -> " + show(e.getValue()));
			else if (!c.equals(e.getValue())) out.add(prefix + e.getKey() + ": " + show(c) + " -> " + show(e.getValue()));
		}
	}

	/** Compares two main configs (as hudedit.json stores them). Lists what `other` would change in `current`. */
	public static List<String> diff(JsonObject current, JsonObject other) {
		List<String> out = new ArrayList<>();
		JsonObject cm = obj(current, "modules"), om = obj(other, "modules");
		if (om != null) {
			for (Map.Entry<String, JsonElement> e : om.entrySet()) {
				if (!e.getValue().isJsonObject()) continue;
				JsonObject cur = cm == null ? null : obj(cm, e.getKey());
				if (cur == null) {
					out.add(e.getKey() + ": module not in your setup");
					continue;
				}
				compare(e.getKey() + ".", cur, e.getValue().getAsJsonObject(), out);
			}
		}
		JsonObject ot = obj(other, "theme");
		if (ot != null) compare("theme.", obj(current, "theme"), ot, out);
		if (other != null && other.has("mode") && current != null && !other.get("mode").equals(current.get("mode"))) {
			out.add("mode: " + show(current.get("mode")) + " -> " + show(other.get("mode")));
		}
		return out;
	}
}
