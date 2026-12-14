package dev.hudedit.core;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Keybind profiles that cover EVERY key in the game (vanilla and other mods too), not only Nexo's.
 * The active profile always mirrors your live keys: rebinding in the Nexo keybinds screen updates it, and
 * switching profiles first saves the current keys into the profile you are leaving.
 */
public final class KeyProfiles {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nexo_keyprofiles.json");

	/** profile name -> (key mapping id -> key name like "key.keyboard.w"). */
	public static final Map<String, Map<String, String>> PROFILES = new LinkedHashMap<>();
	public static String active = "Default";
	private static boolean loaded;

	public static void ensureLoaded(Minecraft mc) {
		if (loaded) return;
		loaded = true;
		read();
		if (PROFILES.isEmpty()) {
			for (String n : new String[] {"Default", "PVP", "Grinding", "PVE"}) PROFILES.put(n, snapshot(mc));
			active = "Default";
			write();
		}
		if (!PROFILES.containsKey(active)) active = PROFILES.keySet().iterator().next();
	}

	/** Re-reads the profiles file (after an import) and applies the active profile's keys. */
	public static void reloadFromDisk(Minecraft mc) {
		loaded = false;
		PROFILES.clear();
		ensureLoaded(mc);
		load(mc, active);
	}

	public static Map<String, String> snapshot(Minecraft mc) {
		Map<String, String> m = new LinkedHashMap<>();
		for (KeyMapping km : mc.options.keyMappings) m.put(km.getName(), km.saveString());
		return m;
	}

	public static List<String> names() {
		return new ArrayList<>(PROFILES.keySet());
	}

	private static String find(String name) {
		if (name == null) return null;
		for (String n : PROFILES.keySet()) if (n.equalsIgnoreCase(name.trim())) return n;
		return null;
	}

	/** Stores the live keys into the active profile. */
	public static void saveActive(Minecraft mc) {
		ensureLoaded(mc);
		PROFILES.put(active, snapshot(mc));
		write();
	}

	/** Switches to a profile: saves the current keys into the old one, then sets every key from the new one. */
	public static boolean apply(Minecraft mc, String name) {
		ensureLoaded(mc);
		String real = find(name);
		if (real == null) return false;
		PROFILES.put(active, snapshot(mc));
		load(mc, real);
		return true;
	}

	/** Sets every key from a profile and makes it active. Does NOT save the current keys anywhere first. */
	private static void load(Minecraft mc, String real) {
		Map<String, String> p = PROFILES.get(real);
		for (KeyMapping km : mc.options.keyMappings) {
			String k = p.get(km.getName());
			if (k == null) continue;
			try {
				km.setKey(InputConstants.getKey(k));
			} catch (Exception quiet) {
				dev.hudedit.core.Log.debug("KeyProfiles.load", quiet);
			}
		}
		KeyMapping.resetMapping();
		mc.options.save();
		active = real;
		write();
	}

	public static void cycle(Minecraft mc, int dir) {
		ensureLoaded(mc);
		List<String> n = names();
		int i = Math.floorMod(n.indexOf(active) + dir, n.size());
		if (apply(mc, n.get(i)) && mc.player != null) {
			dev.hudedit.modules.Toasts.push(mc, "Keybind profile: " + active);
		}
	}

	private static String clean(String name) {
		String s = name == null ? "" : name.trim();
		return s.length() > 24 ? s.substring(0, 24) : s;
	}

	/** New profile from the live keys; becomes the active one. Returns its final name. */
	public static String create(Minecraft mc, String name) {
		ensureLoaded(mc);
		PROFILES.put(active, snapshot(mc));
		String base = clean(name);
		if (base.isEmpty()) base = "Profile";
		String n = base;
		for (int i = 2; find(n) != null; i++) n = base + " " + i;
		PROFILES.put(n, snapshot(mc));
		active = n;
		write();
		return n;
	}

	public static boolean delete(Minecraft mc, String name) {
		ensureLoaded(mc);
		String real = find(name);
		if (real == null || PROFILES.size() <= 1) return false;
		PROFILES.remove(real);
		if (real.equals(active)) {
			// the live keys belonged to the deleted profile, so just load the next one without saving over it
			load(mc, PROFILES.keySet().iterator().next());
		} else {
			write();
		}
		return true;
	}

	public static boolean rename(Minecraft mc, String from, String to) {
		ensureLoaded(mc);
		String real = find(from), neu = clean(to);
		if (real == null || neu.isEmpty() || (find(neu) != null && !real.equalsIgnoreCase(neu))) return false;
		Map<String, Map<String, String>> copy = new LinkedHashMap<>();
		for (var e : PROFILES.entrySet()) copy.put(e.getKey().equals(real) ? neu : e.getKey(), e.getValue());
		PROFILES.clear();
		PROFILES.putAll(copy);
		if (active.equals(real)) active = neu;
		write();
		return true;
	}

	private static void read() {
		if (!Files.exists(FILE)) return;
		try (Reader r = Files.newBufferedReader(FILE)) {
			JsonObject root = GSON.fromJson(r, JsonObject.class);
			if (root == null || !root.has("profiles")) return;
			PROFILES.clear();
			for (var e : root.getAsJsonObject("profiles").entrySet()) {
				Map<String, String> m = new LinkedHashMap<>();
				for (var k : e.getValue().getAsJsonObject().entrySet()) m.put(k.getKey(), k.getValue().getAsString());
				PROFILES.put(e.getKey(), m);
			}
			if (root.has("active")) active = root.get("active").getAsString();
		} catch (Exception ex) {
			dev.hudedit.core.Log.warn("key profiles load failed: " + ex);
		}
	}

	private static void write() {
		JsonObject root = new JsonObject();
		root.addProperty("active", active);
		JsonObject ps = new JsonObject();
		for (var e : PROFILES.entrySet()) {
			JsonObject o = new JsonObject();
			for (var k : e.getValue().entrySet()) o.addProperty(k.getKey(), k.getValue());
			ps.add(e.getKey(), o);
		}
		root.add("profiles", ps);
		try (Writer w = AtomicIO.writer(FILE)) {
			GSON.toJson(root, w);
		} catch (Exception ex) {
			dev.hudedit.core.Log.warn("key profiles save failed: " + ex);
		}
	}

	private KeyProfiles() {}
}
