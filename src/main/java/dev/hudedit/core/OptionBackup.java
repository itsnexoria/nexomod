package dev.hudedit.core;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.hudedit.mixin.OptionInstanceAccessor;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;

/**
 * Crash safety net for vanilla options that modules change (FPS boost, Fullbright, Visual tweaks).
 * The original values are written to disk while a module has them changed. After a normal exit the file is gone;
 * if the game crashed or was killed, the next start puts your original options back before any module touches them.
 */
public final class OptionBackup {
	private static final Gson GSON = new Gson();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nexo_option_backup.json");
	private static final Map<String, String> M = new LinkedHashMap<>();
	private static boolean checked;

	/** key format: "<module>:<optionName>", e.g. "fps:renderDistance". Only the first value per key is kept. */
	public static void put(String key, Object value) {
		if (M.containsKey(key)) return;
		M.put(key, value instanceof Enum<?> en ? en.name() : String.valueOf(value));
		write();
	}

	public static void drop(String key) {
		if (M.remove(key) != null) write();
	}

	public static void dropAll(String prefix) {
		if (M.keySet().removeIf(k -> k.startsWith(prefix))) write();
	}

	private static void write() {
		try {
			if (M.isEmpty()) {
				Files.deleteIfExists(FILE);
				return;
			}
			JsonObject o = new JsonObject();
			for (var e : M.entrySet()) o.addProperty(e.getKey(), e.getValue());
			try (Writer w = AtomicIO.writer(FILE)) {
				GSON.toJson(o, w);
			}
		} catch (Exception ex) {
			dev.hudedit.core.Log.warn("option backup failed: " + ex);
		}
	}

	/** First tick of a session: if a backup file exists the last session did not exit cleanly, so restore it. */
	public static void checkOnStart(Minecraft mc) {
		if (checked) return;
		checked = true;
		if (!Files.exists(FILE)) return;
		int n = 0;
		try (Reader r = Files.newBufferedReader(FILE)) {
			JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
			// "fpsidle:" entries first, so the real original value (an "fps:" entry for the same option) is applied last and wins
			for (int pass = 0; pass < 2; pass++) {
				for (var e : o.entrySet()) {
					if (e.getKey().startsWith("fpsidle:") != (pass == 0)) continue;
					try {
						apply(mc, e.getKey(), e.getValue().getAsString());
						n++;
					} catch (Exception quiet) {
						dev.hudedit.core.Log.debug("OptionBackup.checkOnStart", quiet);
					}
				}
			}
		} catch (Exception ex) {
			dev.hudedit.core.Log.warn("option backup read failed: " + ex);
		}
		try {
			Files.deleteIfExists(FILE);
		} catch (Exception quiet) {
			dev.hudedit.core.Log.debug("OptionBackup.checkOnStart", quiet);
		}
		if (n > 0) dev.hudedit.core.Log.info("restored " + n + " vanilla options after an unclean exit");
	}

	private static void apply(Minecraft mc, String key, String v) {
		Options o = mc.options;
		String opt = key.substring(key.indexOf(':') + 1);
		switch (opt) {
			case "renderDistance" -> o.renderDistance().set(Integer.parseInt(v));
			case "simulationDistance" -> o.simulationDistance().set(Integer.parseInt(v));
			case "particles" -> o.particles().set(ParticleStatus.valueOf(v));
			case "cloudStatus" -> o.cloudStatus().set(CloudStatus.valueOf(v));
			case "entityShadows" -> o.entityShadows().set(Boolean.parseBoolean(v));
			case "biomeBlendRadius" -> o.biomeBlendRadius().set(Integer.parseInt(v));
			case "entityDistanceScaling" -> o.entityDistanceScaling().set(Double.parseDouble(v));
			case "ambientOcclusion" -> o.ambientOcclusion().set(Boolean.parseBoolean(v));
			case "framerateLimit" -> o.framerateLimit().set(Integer.parseInt(v));
			case "enableVsync" -> o.enableVsync().set(Boolean.parseBoolean(v));
			case "gamma" -> ((OptionInstanceAccessor) (Object) o.gamma()).hudedit$setValue(Double.parseDouble(v));
			case "damageTiltStrength" -> o.damageTiltStrength().set(Double.parseDouble(v));
			case "screenEffectScale" -> o.screenEffectScale().set(Double.parseDouble(v));
			case "fovEffectScale" -> o.fovEffectScale().set(Double.parseDouble(v));
			case "fov" -> ((OptionInstanceAccessor) (Object) o.fov()).hudedit$setValue(Integer.valueOf(Integer.parseInt(v)));
			case "sensitivity" -> o.sensitivity().set(Double.parseDouble(v));
			case "pauseOnLostFocus" -> o.pauseOnLostFocus = Boolean.parseBoolean(v);
			default -> {
			}
		}
	}

	private OptionBackup() {}
}
