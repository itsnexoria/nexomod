package dev.hudedit.core;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import dev.hudedit.modules.Toasts;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * Switches keybind profiles automatically: per server (when you join it) and per mod state (e.g. PvP mode on).
 * When no rule applies any more, your previous profile comes back. Layout auto-load per server lives in Modules.AUTO.
 */
public final class AutoSwitch {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nexo_autoswitch.json");

	/** server address -> keybind profile name. */
	public static final Map<String, String> SERVER_KEYS = new LinkedHashMap<>();
	/** module id -> keybind profile name, active while that module is on. */
	public static final Map<String, String> STATES = new LinkedHashMap<>();

	private static boolean loaded, engaged;
	private static String lastDesired, base;
	private static int ticks;

	public static void ensureLoaded() {
		if (loaded) return;
		loaded = true;
		if (!Files.exists(FILE)) {
			STATES.put("pvp_mode", "PVP");
			return;
		}
		try (Reader r = Files.newBufferedReader(FILE)) {
			JsonObject o = GSON.fromJson(r, JsonObject.class);
			if (o == null) return;
			if (o.has("servers")) for (var e : o.getAsJsonObject("servers").entrySet()) SERVER_KEYS.put(e.getKey(), e.getValue().getAsString());
			if (o.has("states")) for (var e : o.getAsJsonObject("states").entrySet()) STATES.put(e.getKey(), e.getValue().getAsString());
		} catch (Exception ex) {
			dev.hudedit.core.Log.warn("autoswitch load failed: " + ex);
		}
	}

	/** Re-reads the rules file (after an import). */
	public static void reloadFromDisk() {
		loaded = false;
		SERVER_KEYS.clear();
		STATES.clear();
		ensureLoaded();
		lastDesired = "\u0000"; // force re-evaluation
	}

	public static void save() {
		JsonObject o = new JsonObject(), s = new JsonObject(), st = new JsonObject();
		for (var e : SERVER_KEYS.entrySet()) s.addProperty(e.getKey(), e.getValue());
		for (var e : STATES.entrySet()) st.addProperty(e.getKey(), e.getValue());
		o.add("servers", s);
		o.add("states", st);
		try (Writer w = AtomicIO.writer(FILE)) {
			GSON.toJson(o, w);
		} catch (Exception ex) {
			dev.hudedit.core.Log.warn("autoswitch save failed: " + ex);
		}
	}

	public static void setServer(String server, String profile) {
		ensureLoaded();
		if (profile == null) SERVER_KEYS.remove(server); else SERVER_KEYS.put(server, profile);
		save();
		lastDesired = "\u0000"; // force re-evaluation
	}

	public static void setState(String moduleId, String profile) {
		ensureLoaded();
		if (profile == null) STATES.remove(moduleId); else STATES.put(moduleId, profile);
		save();
		lastDesired = "\u0000";
	}

	private static String desired(Minecraft mc) {
		if (mc.level == null) return null;
		for (var e : STATES.entrySet()) {
			Module m = Modules.byId(e.getKey());
			if (m != null && m.enabled && KeyProfiles.PROFILES.containsKey(e.getValue())) return e.getValue();
		}
		String s = SERVER_KEYS.get(Modules.serverKey(mc));
		return s != null && KeyProfiles.PROFILES.containsKey(s) ? s : null;
	}

	/** Called every tick; only acts when the wanted profile changes, so manual switching is never fought. */
	public static void tick(Minecraft mc) {
		if (ticks++ % 10 != 0) return;
		ensureLoaded();
		KeyProfiles.ensureLoaded(mc);
		String d = desired(mc);
		if ((d == null ? "" : d).equals(lastDesired == null ? "" : lastDesired)) return;
		lastDesired = d;
		if (d != null) {
			if (!engaged) {
				base = KeyProfiles.active;
				engaged = true;
			}
			if (!d.equalsIgnoreCase(KeyProfiles.active) && KeyProfiles.apply(mc, d)) Toasts.push(mc, "Keybind profile: " + d);
		} else if (engaged) {
			engaged = false;
			if (base != null && KeyProfiles.PROFILES.containsKey(base) && !base.equalsIgnoreCase(KeyProfiles.active)
				&& KeyProfiles.apply(mc, base)) {
				Toasts.push(mc, "Keybind profile: " + base);
			}
		}
	}

	private AutoSwitch() {}
}
