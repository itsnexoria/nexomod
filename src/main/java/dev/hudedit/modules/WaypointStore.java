package dev.hudedit.modules;

import dev.hudedit.core.AtomicIO;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Persistent waypoint store + death marker. Waypoints are keyed by server address and dimension. */
public final class WaypointStore {
	public static final class Waypoint {
		public String name;
		public double x, y, z;
		public String world;
		public String dim;
		/** Epoch millis after which this waypoint disappears by itself; 0 = never. */
		public long expiresAt;
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Type TYPE = new TypeToken<List<Waypoint>>() {}.getType();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("hudedit_waypoints.json");
	private static List<Waypoint> all = new ArrayList<>();
	private static boolean deathRecorded;

	public static void load() {
		if (!Files.exists(FILE)) return;
		try (Reader r = Files.newBufferedReader(FILE)) {
			List<Waypoint> l = GSON.fromJson(r, TYPE);
			if (l != null) all = new ArrayList<>(l);
		} catch (Exception e) {
			dev.hudedit.core.Log.warn("waypoint load failed: " + e);
		}
	}

	public static void save() {
		try (Writer w = AtomicIO.writer(FILE)) {
			GSON.toJson(all, TYPE, w);
		} catch (Exception e) {
			dev.hudedit.core.Log.warn("waypoint save failed: " + e);
		}
	}

	/** Server address (or "singleplayer") the waypoints are filed under. */
	public static String worldKey(Minecraft mc) {
		return world(mc);
	}

	/**
	 * The stored form of a dimension id such as "minecraft:the_nether". It copies the shape of the current dimension's key,
	 * so imported waypoints match the ones made in game.
	 */
	public static String dimKeyOf(Minecraft mc, String dimensionId) {
		String cur = dim(mc);
		int i = cur.indexOf(" / ");
		return i < 0 ? dimensionId : cur.substring(0, i + 3) + dimensionId + "]";
	}

	/** Every waypoint of this server, any dimension (expired ones left out). */
	public static List<Waypoint> onThisServer(Minecraft mc) {
		List<Waypoint> out = new ArrayList<>();
		String w = world(mc);
		long now = System.currentTimeMillis();
		for (Waypoint p : all) if (w.equals(p.world) && (p.expiresAt == 0 || p.expiresAt > now)) out.add(p);
		return out;
	}

	/** Adds imported waypoints in one go (same name + dimension is replaced) and saves once. Returns how many were added. */
	public static int addAll(List<Waypoint> in) {
		for (Waypoint n : in) {
			all.removeIf(p -> p.name.equalsIgnoreCase(n.name) && java.util.Objects.equals(p.world, n.world) && java.util.Objects.equals(p.dim, n.dim));
			all.add(n);
		}
		if (!in.isEmpty()) save();
		return in.size();
	}

	private static String world(Minecraft mc) {
		return mc.getCurrentServer() != null ? mc.getCurrentServer().ip : "singleplayer";
	}

	private static String dim(Minecraft mc) {
		return mc.level == null ? "" : mc.level.dimension().toString();
	}

	/** Waypoints for the current server + dimension. */
	public static List<Waypoint> here(Minecraft mc) {
		List<Waypoint> out = new ArrayList<>();
		if (mc.level == null) return out;
		String w = world(mc), d = dim(mc);
		long now = System.currentTimeMillis();
		for (Waypoint p : all) if (w.equals(p.world) && d.equals(p.dim) && (p.expiresAt == 0 || p.expiresAt > now)) out.add(p);
		return out;
	}

	public static void add(Minecraft mc, String name, double x, double y, double z) {
		add(mc, name, x, y, z, 0L);
	}

	/** @param ttlMs how long the waypoint lives, 0 = forever */
	public static void add(Minecraft mc, String name, double x, double y, double z, long ttlMs) {
		all.removeIf(p -> p.name.equalsIgnoreCase(name) && world(mc).equals(p.world) && dim(mc).equals(p.dim));
		Waypoint p = new Waypoint();
		p.name = name;
		p.x = x;
		p.y = y;
		p.z = z;
		p.world = world(mc);
		p.dim = dim(mc);
		p.expiresAt = ttlMs > 0 ? System.currentTimeMillis() + ttlMs : 0L;
		all.add(p);
		save();
	}

	public static boolean remove(Minecraft mc, String name) {
		boolean r = all.removeIf(p -> p.name.equalsIgnoreCase(name) && world(mc).equals(p.world) && dim(mc).equals(p.dim));
		if (r) save();
		return r;
	}

	/** Call every tick: records the death position once per death. */
	public static void tickDeath(Minecraft mc, int minutes) {
		LocalPlayer p = mc.player;
		if (p == null) return;
		if (p.isDeadOrDying()) {
			if (!deathRecorded) {
				deathRecorded = true;
				add(mc, "Death", p.getX(), p.getY(), p.getZ(), minutes * 60_000L);
			}
		} else {
			deathRecorded = false;
			if (++purgeTicks >= 100) {
				purgeTicks = 0;
				long now = System.currentTimeMillis();
				if (all.removeIf(w -> w.expiresAt != 0 && w.expiresAt <= now)) save();
				for (Waypoint w : here(mc)) { // back at the spot: the pin has done its job
					if ("Death".equals(w.name) && Math.hypot(p.getX() - w.x, p.getZ() - w.z) < 3.0 && Math.abs(p.getY() - w.y) < 5.0) {
						remove(mc, "Death");
						Toasts.push(mc, "Death point reached");
						break;
					}
				}
			}
		}
	}

	private static int purgeTicks;

	private WaypointStore() {}
}
