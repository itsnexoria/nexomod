package dev.hudedit.modules;

import dev.hudedit.core.AtomicIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.hudedit.core.HudModule.Anchor;
import dev.hudedit.core.Modules;
import dev.hudedit.core.TextHud;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * World seed display. In singleplayer the seed is read directly. On a server the client is never told the seed, so it is
 * picked up when you run /seed yourself (or /nexo seed ask) and the server answers; it is then remembered for that server.
 * When the seed is known the widget also tells you whether the chunk you are standing in is a slime chunk.
 */
public final class WorldSeed {
	private static final Map<String, Long> KNOWN = new LinkedHashMap<>();
	private static final Pattern SEED = Pattern.compile("^\\s*Seed:\\s*\\[?\\s*(-?\\d+)\\s*\\]?", Pattern.CASE_INSENSITIVE);
	private static boolean loaded;

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("nexo_seeds.json");
	}

	private static void load() {
		if (loaded) return;
		loaded = true;
		try {
			if (!Files.exists(file())) return;
			JsonObject o = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
			for (var e : o.entrySet()) KNOWN.put(e.getKey(), e.getValue().getAsLong());
		} catch (Throwable t) {
			dev.hudedit.core.Log.warn("seeds load: " + t);
		}
	}

	private static void save() {
		try {
			JsonObject o = new JsonObject();
			for (var e : KNOWN.entrySet()) o.addProperty(e.getKey(), e.getValue());
			AtomicIO.writeString(file(), o.toString());
		} catch (Throwable t) {
			dev.hudedit.core.Log.warn("seeds save: " + t);
		}
	}

	public static void init() {
		load();
		ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
			if (overlay) return;
			Matcher m = SEED.matcher(msg.getString());
			if (!m.find()) return;
			try {
				remember(Minecraft.getInstance(), Long.parseLong(m.group(1)));
			} catch (NumberFormatException ignored) {
			}
		});
	}

	public static void remember(Minecraft mc, long seed) {
		if (mc.getSingleplayerServer() != null || mc.level == null) return;
		load();
		KNOWN.put(Modules.serverKey(mc), seed);
		save();
		Toasts.push(mc, "World seed saved: " + seed);
	}

	/** The seed of the world you are in, or null when it is not known (yet). */
	public static Long current(Minecraft mc) {
		load();
		if (mc.getSingleplayerServer() != null) {
			try {
				return mc.getSingleplayerServer().overworld().getSeed();
			} catch (Throwable t) {
				dev.hudedit.core.Log.debug("WorldSeed.current", t);
				return null;
			}
		}
		if (mc.level == null) return null;
		return KNOWN.get(Modules.serverKey(mc));
	}

	/** Same formula Minecraft uses for slime chunks (overworld only). */
	public static boolean slimeChunk(long seed, int cx, int cz) {
		return new java.util.Random(seed + (long) (cx * cx * 0x4c1906) + (long) (cx * 0x5ac0db) + (long) (cz * cz) * 0x4307a7L
			+ (long) (cz * 0x5f24f) ^ 0x3ad8025fL).nextInt(10) == 0;
	}

	public static void ask(Minecraft mc) {
		if (mc.getConnection() != null) mc.getConnection().sendCommand("seed");
	}

	public static void set(Minecraft mc, long seed) {
		load();
		if (mc.level != null) KNOWN.put(Modules.serverKey(mc), seed);
		save();
	}

	public static TextHud widget() {
		return new TextHud("world_seed", "World seed", "Seed of the world (singleplayer, or after /seed on a server) and a slime chunk check.",
			Anchor.TL, 4, 215, true, "Seed: 123456789  Slime chunk: no", mc -> {
				Long s = current(mc);
				if (s == null || mc.player == null) return List.of();
				List<String> out = new ArrayList<>();
				out.add("Seed: " + s);
				if (Navigator.dimOf(mc) == 0) {
					boolean slime = slimeChunk(s, mc.player.getBlockX() >> 4, mc.player.getBlockZ() >> 4);
					out.add("Slime chunk: " + (slime ? "YES" : "no"));
				}
				return out;
			});
	}

	private WorldSeed() {}
}
