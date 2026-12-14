package dev.hudedit.core;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.fabricmc.loader.api.FabricLoader;

/**
 * /nexo modpreset: save the settings of ONE module under a name and load them back later (for example a "pvp" and a "building"
 * look for the same widget). Loading never turns the module on or off. Stored in config/nexo_modpresets.json.
 */
public final class ModPresets {
	private static ModPresetStore store = new ModPresetStore();
	private static boolean loaded;

	private ModPresets() {
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("nexo_modpresets.json");
	}

	private static void ensureLoaded() {
		if (loaded) return;
		loaded = true;
		try {
			if (Files.exists(file())) store = ModPresetStore.fromJson(JsonParser.parseString(Files.readString(file(), StandardCharsets.UTF_8)).getAsJsonObject());
		} catch (Exception e) {
			Log.warn("module presets load failed: " + e);
		}
	}

	private static void write() {
		try {
			AtomicIO.writeString(file(), store.toJson().toString());
		} catch (Exception e) {
			Log.warn("module presets save failed: " + e);
		}
	}

	/** Preset names of a module (for tab-completion). */
	public static List<String> names(String moduleId) {
		ensureLoaded();
		return store.names(moduleId);
	}

	/** Re-reads the presets file (after an import). */
	public static void reloadFromDisk() {
		store = new ModPresetStore();
		loaded = false;
		ensureLoaded();
	}

	public static String save(String moduleId, String rawName) {
		ensureLoaded();
		Module m = Modules.byId(moduleId);
		String name = ModPresetStore.cleanName(rawName);
		if (m == null) return "No module with id '" + moduleId + "'. The ids are in the module list of /nexo doctor and the toggle key names.";
		if (name == null) return "Give the preset a name.";
		JsonObject o = new JsonObject();
		m.save(o);
		o.remove("enabled"); // a preset is about the look and settings, not whether the module is on
		if (!store.put(m.id, name, o)) return m.name + " already has " + ModPresetStore.MAX_PER_MODULE + " presets. Delete one first.";
		write();
		return m.name + ": saved preset '" + name + "'.";
	}

	public static String load(String moduleId, String rawName) {
		ensureLoaded();
		Module m = Modules.byId(moduleId);
		String name = ModPresetStore.cleanName(rawName);
		if (m == null) return "No module with id '" + moduleId + "'.";
		JsonObject o = name == null ? null : store.get(m.id, name);
		if (o == null) return m.name + " has no preset '" + rawName + "'. /nexo modpreset list " + m.id + " shows them.";
		try {
			m.load(o);
			Modules.save();
		} catch (Exception e) {
			return "Could not load the preset: " + e.getMessage();
		}
		return m.name + ": loaded preset '" + name + "'.";
	}

	public static String delete(String moduleId, String rawName) {
		ensureLoaded();
		Module m = Modules.byId(moduleId);
		String name = ModPresetStore.cleanName(rawName);
		if (m == null) return "No module with id '" + moduleId + "'.";
		if (name == null || !store.remove(m.id, name)) return m.name + " has no preset '" + rawName + "'.";
		write();
		return m.name + ": deleted preset '" + name + "'.";
	}

	public static String list(String moduleId) {
		ensureLoaded();
		Module m = Modules.byId(moduleId);
		if (m == null) return "No module with id '" + moduleId + "'.";
		List<String> names = store.names(m.id);
		return names.isEmpty() ? m.name + " has no presets yet. /nexo modpreset save " + m.id + " <name>" : m.name + " presets: " + String.join(", ", names);
	}
}
