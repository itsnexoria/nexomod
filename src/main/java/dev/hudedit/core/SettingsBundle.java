package dev.hudedit.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.hudedit.core.BundleFilter.Section;
import dev.hudedit.modules.ChatEditor;
import dev.hudedit.modules.ChatTabs;
import dev.hudedit.modules.ModeAuto;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * Export / import of the whole Nexo setup as one bundle: modules and their settings, HUD positions and scales, menu theme,
 * locked widgets, per-server layout rules, HUD mode, keybind profiles, chat rules, chat tabs, auto-switch rules and
 * mode auto-switch rules. A bundle is either a file in config/nexo-exports or a copy-paste code (NEXO2:...).
 * Personal data (waypoints, chest memory, tags, logs) is never exported. On import the player can pick sections;
 * macros are only imported when asked for.
 */
public final class SettingsBundle {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final String FORMAT = "nexo-settings";
	private static final String CODE_PREFIX = "NEXO2:";
	private static final int MAX_BYTES = 4 * 1024 * 1024;
	private static final String BACKUP_NAME = "before-last-import";
	private static final String KEYS = "nexo_keyprofiles.json", RULES = "nexo_chatrules.json", TABS = "nexo_chattabs.json",
		AUTO = "nexo_autoswitch.json", MODE = "nexo_modeauto.json", PRESETS = "nexo_modpresets.json";
	private static final String[] AUX = {KEYS, RULES, TABS, AUTO, MODE, PRESETS};

	/** Either a parsed bundle or a message saying why there is none. */
	public record Result(JsonObject bundle, String error) {
	}

	private SettingsBundle() {
	}

	private static Path config() {
		return FabricLoader.getInstance().getConfigDir();
	}

	public static Path dir() {
		return config().resolve("nexo-exports");
	}

	private static String cleanName(String raw) {
		String n = raw == null ? "" : raw.trim().replaceAll("[^A-Za-z0-9._-]", "_");
		while (n.startsWith(".")) n = n.substring(1);
		if (n.length() > 40) n = n.substring(0, 40);
		return n.isEmpty() ? "nexo-settings" : n;
	}

	private static Path fileFor(String name) {
		return dir().resolve(cleanName(name) + ".nexo.json");
	}

	public static String shortPath(String name) {
		return "config/nexo-exports/" + cleanName(name) + ".nexo.json";
	}

	// ---- export

	private static JsonObject build(Minecraft mc, boolean share) {
		try {
			KeyProfiles.ensureLoaded(mc);
			KeyProfiles.saveActive(mc); // make sure the live keys are in the active profile
		} catch (Throwable t) {
			Log.warn("export: keybind profiles: " + t);
		}
		JsonObject b = new JsonObject();
		b.addProperty("format", FORMAT);
		b.addProperty("bundle", 1);
		b.addProperty("mod_version", ConfigStore.VERSION);
		b.addProperty("exported", LocalDateTime.now().toString());
		b.add("main", ConfigStore.snapshot());
		JsonObject files = new JsonObject();
		for (String f : AUX) {
			Path p = config().resolve(f);
			try {
				if (Files.exists(p) && Files.size(p) <= MAX_BYTES) files.add(f, JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)));
			} catch (Exception e) {
				Log.warn("export: skipped " + f + ": " + e);
			}
		}
		b.add("files", files);
		if (share) BundleFilter.stripServers(b);
		return b;
	}

	/** Writes config/nexo-exports/&lt;name&gt;.nexo.json and returns its path. */
	public static String exportFile(Minecraft mc, String name) throws IOException {
		Path p = fileFor(name);
		AtomicIO.writeString(p, GSON.toJson(build(mc, false)));
		return p.toString();
	}

	/** The whole setup as a copy-paste code, or null if it could not be built. With share set, the server list (per-server layouts and rules) is left out, so the code is safe to post. */
	public static String exportCode(Minecraft mc, boolean share) {
		try {
			return Codec.encode(CODE_PREFIX, build(mc, share).toString().getBytes(StandardCharsets.UTF_8));
		} catch (Exception e) {
			dev.hudedit.core.Log.debug("SettingsBundle.exportCode", e);
			return null;
		}
	}

	/** Names of the exports in config/nexo-exports. */
	public static List<String> list() {
		List<String> out = new ArrayList<>();
		try (Stream<Path> s = Files.list(dir())) {
			s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".nexo.json")).sorted()
				.forEach(n -> out.add(n.substring(0, n.length() - ".nexo.json".length())));
		} catch (Exception quiet) {
			dev.hudedit.core.Log.debug("SettingsBundle.list", quiet);
		}
		return out;
	}

	// ---- reading a bundle

	public static Result fromFile(String name) {
		Path p = fileFor(name);
		try {
			if (!Files.exists(p)) return new Result(null, "No export named " + cleanName(name) + ". /nexo settings list shows what you have.");
			if (Files.size(p) > MAX_BYTES) return new Result(null, "That file is too big to be a settings export.");
			return parse(Files.readString(p, StandardCharsets.UTF_8));
		} catch (Exception e) {
			return new Result(null, "Could not read the export: " + e.getMessage());
		}
	}

	/** Codes carry a whole bundle, so they are read from the clipboard, never typed in chat (chat stops at 256 characters). */
	public static Result fromCode(String code) {
		String trimmed = code == null ? "" : code.trim();
		if (!trimmed.startsWith(CODE_PREFIX)) {
			return new Result(null, "That is not a Nexo settings code (it must start with NEXO2:). Layout-only codes start with NEXO1: and use /nexo layout import.");
		}
		byte[] raw = Codec.decode(CODE_PREFIX, trimmed, MAX_BYTES);
		if (raw == null) return new Result(null, "That settings code is damaged, incomplete or too big.");
		return parse(new String(raw, StandardCharsets.UTF_8));
	}

	private static Result parse(String json) {
		try {
			JsonElement e = JsonParser.parseString(json);
			if (!e.isJsonObject()) return new Result(null, "That is not a Nexo settings export.");
			JsonObject b = e.getAsJsonObject();
			if (!b.has("format") || !FORMAT.equals(b.get("format").getAsString()) || !b.has("main") || !b.get("main").isJsonObject()) {
				return new Result(null, "That is not a Nexo settings export.");
			}
			return new Result(b, null);
		} catch (Exception e) {
			dev.hudedit.core.Log.debug("SettingsBundle.parse", e);
			return new Result(null, "That is not a Nexo settings export.");
		}
	}

	/** Which sections the bundle actually contains. */
	public static Set<Section> available(JsonObject b) {
		Set<Section> out = EnumSet.noneOf(Section.class);
		JsonObject main = b.getAsJsonObject("main");
		if (main.has("modules") && main.get("modules").isJsonObject() && !main.getAsJsonObject("modules").isEmpty()) out.add(Section.MODULES);
		if (main.has("theme")) out.add(Section.THEME);
		if (BundleFilter.countMacros(main) > 0) out.add(Section.MACROS);
		JsonObject fs = b.has("files") && b.get("files").isJsonObject() ? b.getAsJsonObject("files") : new JsonObject();
		if (fs.has(KEYS)) out.add(Section.KEYS);
		if (fs.has(RULES) || fs.has(TABS)) out.add(Section.CHAT);
		if (fs.has(AUTO) || fs.has(MODE)) out.add(Section.AUTOSWITCH);
		return out;
	}

	/** What importing this bundle would change in your current main config, one line per setting. */
	public static List<String> diff(JsonObject b) {
		return ConfigDiff.diff(ConfigStore.snapshot(), b.getAsJsonObject("main"));
	}

	private static int autoTicks;
	private static boolean autoDone;

	/** Once per game session, a minute into a world: writes today's automatic backup (auto-YYYY-MM-DD) and keeps the newest 7. */
	public static void autoBackupTick(Minecraft mc) {
		if (autoDone) return;
		if (mc.player == null || mc.level == null) {
			autoTicks = 0;
			return;
		}
		if (++autoTicks < 1200) return;
		autoDone = true;
		try {
			java.time.LocalDate today = java.time.LocalDate.now();
			if (!BackupRotation.due(list(), today)) return;
			exportFile(mc, BackupRotation.nameFor(today));
			for (String old : BackupRotation.toDelete(list(), 7)) Files.deleteIfExists(fileFor(old));
			Log.info("daily settings backup written: " + shortPath(BackupRotation.nameFor(today)));
		} catch (Exception e) {
			Log.warn("daily settings backup failed: " + e);
		}
	}

	/** Header line for the import screen: which version made it and when. */
	public static String describe(JsonObject b) {
		String v = b.has("mod_version") ? b.get("mod_version").getAsString() : "?";
		String t = b.has("exported") ? b.get("exported").getAsString().replace('T', ' ') : "?";
		int dot = t.indexOf('.');
		if (dot > 0) t = t.substring(0, dot);
		return "Exported by Nexo " + v + " on " + t;
	}

	// ---- importing

	/** Imports everything in the file except macros (unless asked). Returns a message for the player. */
	public static String importFile(Minecraft mc, String name, boolean macros) {
		return importResult(mc, fromFile(name), macros);
	}

	/** Imports everything in the code except macros (unless asked). Returns a message for the player. */
	public static String importCode(Minecraft mc, String code, boolean macros) {
		return importResult(mc, fromCode(code), macros);
	}

	private static String importResult(Minecraft mc, Result r, boolean macros) {
		if (r.bundle() == null) return r.error();
		Set<Section> all = available(r.bundle());
		if (!macros) all.remove(Section.MACROS);
		return apply(mc, r.bundle(), all);
	}

	/** Imports the chosen sections. Your current setup is saved first as before-last-import. Returns a message for the player. */
	public static String apply(Minecraft mc, JsonObject b, Set<Section> sections) {
		if (sections.isEmpty()) return "Nothing selected, nothing imported.";
		try {
			exportFile(mc, BACKUP_NAME); // always keep a way back
		} catch (Exception e) {
			return "Import cancelled: could not back up your current settings first (" + e.getMessage() + ").";
		}
		JsonObject main = b.getAsJsonObject("main");
		int skippedMacros = sections.contains(Section.MACROS) ? 0 : BundleFilter.countMacros(main);
		try {
			ConfigStore.importMain(BundleFilter.filterMain(main, sections));
		} catch (Exception e) {
			return "Import failed half way (" + e.getMessage() + "). Your previous settings are in " + shortPath(BACKUP_NAME) + ".";
		}
		int extra = 0;
		JsonObject fs = b.has("files") && b.get("files").isJsonObject() ? b.getAsJsonObject("files") : new JsonObject();
		if (sections.contains(Section.MODULES) && write(fs, PRESETS)) {
			extra++;
			reload(ModPresets::reloadFromDisk);
		}
		if (sections.contains(Section.KEYS) && write(fs, KEYS)) {
			extra++;
			reload(() -> KeyProfiles.reloadFromDisk(mc));
		}
		if (sections.contains(Section.CHAT)) {
			if (write(fs, RULES)) {
				extra++;
				reload(ChatEditor::reloadFromDisk);
			}
			if (write(fs, TABS)) {
				extra++;
				reload(ChatTabs::reloadFromDisk);
			}
		}
		if (sections.contains(Section.AUTOSWITCH)) {
			if (write(fs, AUTO)) {
				extra++;
				reload(AutoSwitch::reloadFromDisk);
			}
			if (write(fs, MODE)) {
				extra++;
				reload(ModeAuto::reloadFromDisk);
			}
		}
		String msg = "Settings imported (" + sections.size() + " sections, " + extra + " extra files)";
		if (skippedMacros > 0) msg += ", " + skippedMacros + " macros skipped";
		return msg + ". Undo: /nexo settings import " + BACKUP_NAME;
	}

	private static boolean write(JsonObject fs, String name) {
		if (!fs.has(name) || !fs.get(name).isJsonObject()) return false;
		try {
			AtomicIO.writeString(config().resolve(name), fs.get(name).toString());
			return true;
		} catch (Exception e) {
			Log.warn("import: could not write " + name + ": " + e);
			return false;
		}
	}

	private static void reload(Runnable r) {
		try {
			r.run();
		} catch (Throwable t) {
			Log.warn("import: reload failed: " + t);
		}
	}
}
