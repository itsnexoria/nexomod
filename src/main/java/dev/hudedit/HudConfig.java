package dev.hudedit;

import dev.hudedit.core.AtomicIO;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import net.fabricmc.loader.api.FabricLoader;

public final class HudConfig {
	public static final class Entry {
		public int dx;
		public int dy;
		public float scale = 1f;
		public boolean visible = true;

		public boolean isDefault() {
			return dx == 0 && dy == 0 && scale == 1f;
		}
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Type TYPE = new TypeToken<Map<String, Entry>>() {}.getType();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("hudedit.json");

	private static Map<String, Entry> entries = new HashMap<>();

	public static Entry get(HudItem item) {
		return entries.computeIfAbsent(item.key, k -> {
			Entry e = new Entry();
			e.visible = item.defaultVisible;
			return e;
		});
	}

	public static void reset(HudItem item) {
		Entry e = get(item);
		e.dx = 0;
		e.dy = 0;
		e.scale = 1f;
		e.visible = item.defaultVisible;
	}

	public static void resetAll() {
		for (HudItem item : HudItems.ALL) reset(item);
	}

	public static void load() {
		if (!Files.exists(FILE)) return;
		try (Reader r = Files.newBufferedReader(FILE)) {
			Map<String, Entry> loaded = GSON.fromJson(r, TYPE);
			if (loaded != null) entries = new HashMap<>(loaded);
		} catch (Exception e) {
			dev.hudedit.core.Log.warn("Failed to read config: " + e);
		}
	}

	public static void save() {
		try (Writer w = AtomicIO.writer(FILE)) {
			GSON.toJson(entries, TYPE, w);
		} catch (IOException e) {
			dev.hudedit.core.Log.warn("Failed to write config: " + e);
		}
	}

	private HudConfig() {}
}
