package dev.hudedit.core;

import java.util.Set;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** Which parts of a settings bundle to import, and the filtering that goes with it. No Minecraft classes in here so it can be unit tested. */
public final class BundleFilter {
	public enum Section {
		MODULES("Modules, HUD layout and settings"),
		THEME("Menu theme"),
		KEYS("Keybind profiles"),
		CHAT("Chat rules and chat tabs"),
		AUTOSWITCH("Auto-switch rules"),
		MACROS("Macros (keys that send chat / commands)");

		public final String label;

		Section(String label) {
			this.label = label;
		}
	}

	private BundleFilter() {
	}

	/** Takes the server list out of a whole bundle: per-server layout rules, auto-switch rules and mode rules. For codes you post publicly. */
	public static void stripServers(JsonObject bundle) {
		try {
			if (bundle.has("main") && bundle.get("main").isJsonObject()) bundle.getAsJsonObject("main").remove("auto");
			if (bundle.has("files") && bundle.get("files").isJsonObject()) {
				JsonObject f = bundle.getAsJsonObject("files");
				f.remove("nexo_autoswitch.json");
				f.remove("nexo_modeauto.json");
			}
		} catch (Exception ignored) {
		}
	}

	/** Removes the macro texts of the macros module. Returns how many non-empty ones were removed. */
	public static int stripMacros(JsonObject root) {
		int n = 0;
		try {
			JsonObject mods = root.has("modules") && root.get("modules").isJsonObject() ? root.getAsJsonObject("modules") : null;
			if (mods != null && mods.has("macros") && mods.get("macros").isJsonObject()) {
				JsonObject m = mods.getAsJsonObject("macros");
				for (int i = 1; i <= 8; i++) {
					String k = "macro" + i;
					if (!m.has(k)) continue;
					JsonElement v = m.remove(k);
					if (v != null && v.isJsonPrimitive() && !v.getAsString().isEmpty()) n++;
				}
			}
		} catch (Exception ignored) {
		}
		return n;
	}

	/** How many non-empty macros the main config holds. */
	public static int countMacros(JsonObject main) {
		return stripMacros(main.deepCopy());
	}

	/** A filtered copy of the main config that contains only the chosen sections. */
	public static JsonObject filterMain(JsonObject main, Set<Section> keep) {
		JsonObject copy = main.deepCopy();
		if (!keep.contains(Section.MODULES)) {
			JsonObject only = new JsonObject();
			try {
				JsonObject mods = copy.has("modules") && copy.get("modules").isJsonObject() ? copy.getAsJsonObject("modules") : null;
				if (keep.contains(Section.MACROS) && mods != null && mods.has("macros")) only.add("macros", mods.get("macros"));
			} catch (Exception ignored) {
			}
			copy.add("modules", only);
			copy.remove("locked");
			copy.remove("auto");
			copy.remove("mode");
		}
		if (!keep.contains(Section.THEME)) copy.remove("theme");
		if (!keep.contains(Section.MACROS)) stripMacros(copy);
		return copy;
	}
}
