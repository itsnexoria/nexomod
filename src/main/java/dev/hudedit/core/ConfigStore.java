package dev.hudedit.core;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/** Loading, saving, layout slots and import / export of the whole Nexo Mod setup (split out of Modules). */
final class ConfigStore {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("hudedit.json");
	private static String lastSaved = "";
	static String seenVersion = "";

	private static Path slot(int n) {
		return FabricLoader.getInstance().getConfigDir().resolve("hudedit_profile_" + n + ".json");
	}

	public static boolean hasProfile(int n) {
		return Files.exists(slot(n));
	}

	public static void saveProfile(int n) {
		write(slot(n));
	}

	public static boolean loadProfile(int n) {
		if (!hasProfile(n)) return false;
		read(slot(n), false);
		save();
		return true;
	}

	static final String VERSION = FabricLoader.getInstance().getModContainer("hudedit")
		.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("unknown");

	private static boolean hookAdded;

	public static void load() {
		backupOnUpgrade();
		read(FILE, true);
		lastSaved = buildRoot().toString();
		if (hookAdded) return;
		hookAdded = true;
		try {
			Runtime.getRuntime().addShutdownHook(new Thread(() -> {
				try {
					save();
				} catch (Throwable quiet) {
					dev.hudedit.core.Log.debug("ConfigStore.load", quiet);
				}
			}, "hudedit-save"));
		} catch (Throwable quiet) {
			dev.hudedit.core.Log.debug("ConfigStore.load", quiet);
		}
	}

	/** While a per-server layout is active, saves go to that layout's slot so your own layout in hudedit.json is never overwritten. */
	public static void save() {
		dirtyAt = 0;
		if (preAuto != null && autoApplied > 0) write(slot(autoApplied));
		else write(FILE);
		lastSaved = buildRoot().toString();
	}

	private static long dirtyAt;

	/** Asks for a save about a second from now; many changes in a row (dragging a slider, a command burst) end up as one write. */
	public static void markDirty() {
		if (dirtyAt == 0) dirtyAt = System.currentTimeMillis();
	}

	public static boolean isDirty() {
		return dirtyAt != 0;
	}

	/** Called every client tick: writes a pending save once it is a second old. */
	static void tickDirty() {
		if (dirtyAt != 0 && System.currentTimeMillis() - dirtyAt >= 1000) flushDirty();
	}

	/** Writes a pending save right now (screen close, leaving a world, shutdown). */
	public static void flushDirty() {
		if (dirtyAt == 0) return;
		dirtyAt = 0;
		save();
	}

	/** Saves only when something changed. Runs every 30 s, on leaving a world and on shutdown. */
	public static void autosave() {
		try {
			String now = buildRoot().toString();
			if (!now.equals(lastSaved)) save();
		} catch (Throwable t) {
			dev.hudedit.core.Log.warn("autosave failed: " + t);
		}
	}

	/** First start on a new mod version: keep a copy of the old settings so an update can never lose them. */
	private static void backupOnUpgrade() {
		try {
			if (!Files.exists(FILE)) return;
			JsonObject r = GSON.fromJson(Files.readString(FILE), JsonObject.class);
			String old = r != null && r.has("mod_version") ? r.get("mod_version").getAsString() : "older";
			if (!old.equals(VERSION)) {
				Files.copy(FILE, FILE.resolveSibling("hudedit.json.from-" + old.replaceAll("[^A-Za-z0-9._-]", "_") + ".bak"),
					java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (Exception quiet) {
			dev.hudedit.core.Log.debug("ConfigStore.backupOnUpgrade", quiet);
		}
	}

	private static String preAuto;
	private static int autoApplied;

	/** Joining a server with a layout rule: remember your layout, load the server's one. */
	public static void autoProfile(Minecraft mc) {
		Integer n = Modules.AUTO.get(Modules.serverKey(mc));
		if (n == null || n <= 0 || !hasProfile(n)) return;
		if (preAuto == null) preAuto = buildRoot().toString();
		autoApplied = n;
		loadProfile(n);
	}

	/** Leaving: keep any edits you made on this server in its layout slot, then bring your own layout back. */
	public static void leaveServer() {
		try {
			if (preAuto != null) {
				if (autoApplied > 0) saveProfile(autoApplied);
				JsonObject root = GSON.fromJson(preAuto, JsonObject.class);
				apply(root, false);
				preAuto = null;
				autoApplied = 0;
			}
		} catch (Exception e) {
			dev.hudedit.core.Log.warn("layout restore failed: " + e);
		}
		save();
	}

	private static boolean recovered;

	/** True once (then false again) if a damaged config file had to be replaced by its backup. */
	public static boolean takeRecovered() {
		boolean r = recovered;
		recovered = false;
		return r;
	}

	private static void read(Path file, boolean full) {
		if (!Files.exists(file)) return;
		boolean ok = false;
		try (Reader r = Files.newBufferedReader(file)) {
			JsonObject root = GSON.fromJson(r, JsonObject.class);
			if (root != null && root.has("modules")) {
				apply(root, full);
				ok = true;
			} else {
				dev.hudedit.core.Log.warn("config " + file.getFileName() + " has no modules section");
			}
		} catch (Exception e) {
			dev.hudedit.core.Log.warn("config load failed: " + e);
		}
		Path bak = file.resolveSibling(file.getFileName() + ".bak");
		if (!ok && !file.getFileName().toString().endsWith(".bak") && Files.exists(bak)) {
			dev.hudedit.core.Log.warn("using the backup " + bak.getFileName() + " instead");
			recovered = true;
			read(bak, full);
		}
	}

	/** Settings of modules this version does not have (renamed, removed, or from a newer version). Kept so saving never throws them away. */
	private static final JsonObject ORPHANS = new JsonObject();

	/** Module ids whose settings are kept in the file although this version has no such module. */
	public static java.util.Set<String> orphanIds() {
		return new java.util.TreeSet<>(ORPHANS.keySet());
	}

	private static void apply(JsonObject root, boolean full) {
		for (String note : ConfigMigrate.migrate(root, full)) dev.hudedit.core.Log.info("config: " + note);
		try {
			if (root.has("theme")) Theme.load(root.getAsJsonObject("theme"));
		} catch (Exception ex) {
			dev.hudedit.core.Log.warn("theme load: " + ex);
		}
		try {
			if (full && root.has("seen_version")) seenVersion = root.get("seen_version").getAsString();
		} catch (Exception ex) {
			dev.hudedit.core.Log.warn("seen version: " + ex);
		}
		try {
			if (full && root.has("mode")) Modes.current = Math.floorMod(root.get("mode").getAsInt(), Modes.NAMES.length);
		} catch (Exception ex) {
			dev.hudedit.core.Log.warn("mode load: " + ex);
		}
		try {
			if (full && root.has("auto")) {
				Modules.AUTO.clear();
				for (var e : root.getAsJsonObject("auto").entrySet()) Modules.AUTO.put(e.getKey(), e.getValue().getAsInt());
			}
		} catch (Exception ex) {
			dev.hudedit.core.Log.warn("auto rules load: " + ex);
		}
		try {
			if (root.has("locked")) {
				Modules.LOCKED.clear();
				for (var e : root.getAsJsonArray("locked")) Modules.LOCKED.add(e.getAsString());
			}
		} catch (Exception ex) {
			dev.hudedit.core.Log.warn("locks load: " + ex);
		}
		try {
			if (full && root.has("favorites")) {
				Modules.FAVORITES.clear();
				for (var e : root.getAsJsonArray("favorites")) Modules.FAVORITES.add(e.getAsString());
			}
		} catch (Exception ex) {
			dev.hudedit.core.Log.warn("favorites load: " + ex);
		}
		JsonObject mods = root.has("modules") && root.get("modules").isJsonObject() ? root.getAsJsonObject("modules") : null;
		if (mods == null) return;
		java.util.Set<String> known = new java.util.HashSet<>();
		for (Module m : Modules.ALL) known.add(m.id);
		for (String id : ConfigMigrate.unknownModules(mods, known)) {
			if (!ORPHANS.has(id)) dev.hudedit.core.Log.warn("config has settings for '" + id + "', which this version does not have (renamed or removed?). They are kept in the file.");
			ORPHANS.add(id, mods.get(id));
		}
		for (Module m : Modules.ALL) {
			if (mods.has(m.id) && mods.get(m.id).isJsonObject()) {
				boolean was = m.enabled;
				try {
					m.load(mods.getAsJsonObject(m.id));
					if (was && !m.enabled) m.onDisable();
					else if (!was && m.enabled) m.onEnable();
				} catch (Exception ex) {
					dev.hudedit.core.Log.warn("could not load " + m.id + ": " + ex);
				}
			}
		}
	}

	private static JsonObject buildRoot() {
		JsonObject root = new JsonObject();
		JsonObject mods = new JsonObject();
		for (Module m : Modules.ALL) {
			JsonObject o = new JsonObject();
			m.save(o);
			if (Modules.safeMode && Modules.SAFE_SAVED.containsKey(m.id)) o.addProperty("enabled", Modules.SAFE_SAVED.get(m.id));
			mods.add(m.id, o);
		}
		for (var e : ORPHANS.entrySet()) if (!mods.has(e.getKey())) mods.add(e.getKey(), e.getValue());
		root.add("modules", mods);
		root.addProperty("schema", ConfigMigrate.SCHEMA);
		root.addProperty("seen_version", seenVersion);
		root.addProperty("mode", Modes.current);
		com.google.gson.JsonArray lk = new com.google.gson.JsonArray();
		for (String id : Modules.LOCKED) lk.add(id);
		root.add("locked", lk);
		com.google.gson.JsonArray fav = new com.google.gson.JsonArray();
		for (String id : Modules.FAVORITES) fav.add(id);
		root.add("favorites", fav);
		JsonObject theme = new JsonObject();
		Theme.save(theme);
		root.add("theme", theme);
		JsonObject auto = new JsonObject();
		for (var e : Modules.AUTO.entrySet()) auto.addProperty(e.getKey(), e.getValue());
		root.add("auto", auto);
		return root;
	}

	private static synchronized void write(Path file) {
		JsonObject root = buildRoot();
		root.addProperty("mod_version", VERSION);
		try {
			if (Files.exists(file) && Files.size(file) > 2) {
				Files.copy(file, file.resolveSibling(file.getFileName() + ".bak"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (Exception quiet) {
			dev.hudedit.core.Log.debug("ConfigStore.write", quiet);
		}
		try {
			AtomicIO.writeString(file, GSON.toJson(root));
		} catch (Exception e) {
			dev.hudedit.core.Log.warn("config save failed: " + e);
		}
	}

	/** Layout-only copy-paste code (NEXO1). The complete setup is SettingsBundle (NEXO2). */
	public static String exportCode() {
		try {
			return Codec.encode("NEXO1:", buildRoot().toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
		} catch (Exception e) {
			dev.hudedit.core.Log.debug("ConfigStore.exportCode", e);
			return null;
		}
	}

	public static boolean importCode(String code) {
		try {
			byte[] raw = Codec.decode("NEXO1:", code, 4 * 1024 * 1024);
			if (raw == null) return false;
			JsonObject root = GSON.fromJson(new String(raw, java.nio.charset.StandardCharsets.UTF_8), JsonObject.class);
			if (root == null || !root.has("modules")) return false;
			BundleFilter.stripMacros(root); // a code from someone else must not plant chat / command macros
			apply(root, false);
			save();
			return true;
		} catch (Exception e) {
			dev.hudedit.core.Log.debug("ConfigStore.importCode", e);
			return false;
		}
	}

	/** The whole main config as it is right now (used by the settings bundle export). */
	static JsonObject snapshot() {
		JsonObject root = buildRoot();
		root.addProperty("mod_version", VERSION);
		return root;
	}

	/** Applies the main part of a settings bundle (already filtered to the sections the player picked): modules, theme, locks, mode and per-server layout rules. */
	static void importMain(JsonObject root) {
		apply(root, false);
		try {
			if (root.has("mode")) Modes.current = Math.floorMod(root.get("mode").getAsInt(), Modes.NAMES.length);
		} catch (Exception ex) {
			dev.hudedit.core.Log.warn("import mode: " + ex);
		}
		try {
			if (root.has("auto")) {
				Modules.AUTO.clear();
				for (var e : root.getAsJsonObject("auto").entrySet()) Modules.AUTO.put(e.getKey(), e.getValue().getAsInt());
			}
		} catch (Exception ex) {
			dev.hudedit.core.Log.warn("import auto rules: " + ex);
		}
		save();
	}

	public static void reload() {
		dirtyAt = 0; // reload means: take what is on disk, drop unsaved edits
		read(FILE, true);
		lastSaved = buildRoot().toString();
	}

	private ConfigStore() {
	}
}
