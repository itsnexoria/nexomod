package dev.hudedit.modules;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;

import dev.hudedit.core.AtomicIO;
import dev.hudedit.core.Module;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;

/**
 * Named sets of the video options that cost the most FPS, swapped with one key or a command: /nexo quality save|load|delete|list.
 * "Potato", "Balanced" and "Pretty" exist from the start; save your own from the options you have right now.
 */
public final class QualityPresets extends Module {
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nexo-quality.json");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Map<String, JsonObject> presets;
	private static int cycle = -1;
	private KeyMapping cycleKey;

	public QualityPresets() {
		super("quality_presets", "Quality presets", "Swap between saved video-option sets (Potato / Balanced / Pretty / your own) with one key.", Category.UTILITY, true);
	}

	@Override
	public void registerKeys(KeyMapping.Category c) {
		cycleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.hudedit.quality_cycle", InputConstants.Type.KEYSYM, -1, c));
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		while (cycleKey != null && cycleKey.consumeClick()) {
			List<String> names = names();
			if (names.isEmpty()) return;
			cycle = (cycle + 1) % names.size();
			String n = names.get(cycle);
			load(mc, n);
			Toasts.push(mc, "Quality: " + n);
		}
	}

	// ---- presets

	private static JsonObject preset(int render, int sim, ParticleStatus p, CloudStatus c, boolean shadows, int blend, double entityScale, boolean ao) {
		JsonObject o = new JsonObject();
		o.addProperty("renderDistance", render);
		o.addProperty("simulationDistance", sim);
		o.addProperty("particles", p.name());
		o.addProperty("cloudStatus", c.name());
		o.addProperty("entityShadows", shadows);
		o.addProperty("biomeBlendRadius", blend);
		o.addProperty("entityDistanceScaling", entityScale);
		o.addProperty("ambientOcclusion", ao);
		return o;
	}

	private static synchronized Map<String, JsonObject> all() {
		if (presets != null) return presets;
		presets = new LinkedHashMap<>();
		try {
			if (Files.exists(FILE)) {
				try (Reader r = Files.newBufferedReader(FILE)) {
					for (var e : JsonParser.parseReader(r).getAsJsonObject().entrySet()) presets.put(e.getKey(), e.getValue().getAsJsonObject());
				}
			}
		} catch (Exception e) {
			dev.hudedit.core.Log.warn("quality presets unreadable, using the built-in ones: " + e);
			presets.clear();
		}
		if (presets.isEmpty()) {
			presets.put("Potato", preset(6, 5, ParticleStatus.MINIMAL, CloudStatus.OFF, false, 0, 0.5, false));
			presets.put("Balanced", preset(12, 8, ParticleStatus.DECREASED, CloudStatus.OFF, false, 1, 0.75, true));
			presets.put("Pretty", preset(20, 12, ParticleStatus.ALL, CloudStatus.FAST, true, 2, 1.0, true));
			write();
		}
		return presets;
	}

	private static void write() {
		try {
			AtomicIO.writeString(FILE, GSON.toJson(presets));
		} catch (Exception e) {
			dev.hudedit.core.Log.warn("quality presets not saved: " + e);
		}
	}

	public static List<String> names() {
		return new ArrayList<>(all().keySet());
	}

	/** Saves the video options as they are right now under this name. */
	public static void save(Minecraft mc, String name) {
		Options o = mc.options;
		all().put(name, preset(o.renderDistance().get(), o.simulationDistance().get(), o.particles().get(), o.cloudStatus().get(),
			o.entityShadows().get(), o.biomeBlendRadius().get(), o.entityDistanceScaling().get(), o.ambientOcclusion().get()));
		write();
	}

	public static boolean delete(String name) {
		boolean had = all().remove(name) != null;
		if (had) write();
		return had;
	}

	public static boolean load(Minecraft mc, String name) {
		JsonObject p = all().get(name);
		if (p == null) return false;
		Options o = mc.options;
		try {
			o.renderDistance().set(p.get("renderDistance").getAsInt());
			o.simulationDistance().set(p.get("simulationDistance").getAsInt());
			o.particles().set(ParticleStatus.valueOf(p.get("particles").getAsString()));
			o.cloudStatus().set(CloudStatus.valueOf(p.get("cloudStatus").getAsString()));
			o.entityShadows().set(p.get("entityShadows").getAsBoolean());
			o.biomeBlendRadius().set(p.get("biomeBlendRadius").getAsInt());
			o.entityDistanceScaling().set(p.get("entityDistanceScaling").getAsDouble());
			o.ambientOcclusion().set(p.get("ambientOcclusion").getAsBoolean());
			o.save();
			return true;
		} catch (Exception e) {
			dev.hudedit.core.Log.warn("quality preset " + name + " could not be applied: " + e);
			return false;
		}
	}
}
