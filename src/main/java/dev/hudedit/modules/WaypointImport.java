package dev.hudedit.modules;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.hudedit.core.Log;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/** Reads waypoints from the Xaero's and JourneyMap folders in the game directory into Nexo's own store. */
public final class WaypointImport {
	private WaypointImport() {
	}

	public record Result(int added, String message) {}

	private static Path gameDir() {
		return FabricLoader.getInstance().getGameDir();
	}

	/** Folder names a player can pick from: Xaero has one per server / world, JourneyMap has mp/ and sp/ folders. */
	public static List<String> folders(boolean xaero) {
		List<String> out = new ArrayList<>();
		try {
			if (xaero) {
				Path root = gameDir().resolve("XaeroWaypoints");
				if (Files.isDirectory(root)) try (var s = Files.list(root)) {
					s.filter(Files::isDirectory).forEach(p -> out.add(p.getFileName().toString()));
				}
			} else {
				for (String kind : new String[] {"mp", "sp"}) {
					Path root = gameDir().resolve("journeymap").resolve("data").resolve(kind);
					if (Files.isDirectory(root)) try (var s = Files.list(root)) {
						s.filter(Files::isDirectory).forEach(p -> out.add(kind + "/" + p.getFileName()));
					}
				}
			}
		} catch (IOException e) {
			Log.debug("WaypointImport.folders", e);
		}
		java.util.Collections.sort(out);
		return out;
	}

	/** The folder that belongs to the server / world the player is in right now, or null when it is not clear. */
	public static String guess(Minecraft mc, boolean xaero) {
		List<String> all = folders(xaero);
		String key = WaypointStore.worldKey(mc).toLowerCase(Locale.ROOT);
		String host = key.contains(":") ? key.substring(0, key.indexOf(':')) : key;
		List<String> hit = new ArrayList<>();
		for (String f : all) {
			String low = f.toLowerCase(Locale.ROOT).replace('~', '.').replace('_', '.');
			if (key.equals("singleplayer")) {
				if (f.toLowerCase(Locale.ROOT).startsWith("singleplayer_") || f.startsWith("sp/")) hit.add(f);
			} else if (!host.isEmpty() && low.contains(host.replace('_', '.'))) {
				hit.add(f);
			}
		}
		if (key.equals("singleplayer") && mc.getSingleplayerServer() != null) {
			String lvl = mc.getSingleplayerServer().getWorldData().getLevelName().toLowerCase(Locale.ROOT);
			List<String> narrowed = new ArrayList<>();
			for (String f : hit) if (f.toLowerCase(Locale.ROOT).contains(lvl)) narrowed.add(f);
			if (!narrowed.isEmpty()) hit = narrowed;
		}
		return hit.size() == 1 ? hit.get(0) : null;
	}

	public static Result run(Minecraft mc, boolean xaero, String folder) {
		try {
			List<WaypointStore.Waypoint> found = xaero ? readXaero(mc, folder) : readJourneyMap(mc, folder);
			int n = WaypointStore.addAll(found);
			return new Result(n, n == 0 ? "No waypoints found in " + folder : "Imported " + n + " waypoints from " + folder);
		} catch (Exception e) {
			Log.warn("waypoint import failed", e);
			return new Result(0, "Import failed: " + e.getMessage());
		}
	}

	private static WaypointStore.Waypoint make(Minecraft mc, String name, double x, double y, double z, String dimId) {
		WaypointStore.Waypoint w = new WaypointStore.Waypoint();
		w.name = name.length() > 40 ? name.substring(0, 40) : name;
		w.x = x;
		w.y = y;
		w.z = z;
		w.world = WaypointStore.worldKey(mc);
		w.dim = WaypointStore.dimKeyOf(mc, dimId);
		return w;
	}

	// ---- Xaero: XaeroWaypoints/<server>/dim%<n>/<set>.txt, lines "waypoint:name:initials:x:y:z:color:disabled:type:..."

	private static List<WaypointStore.Waypoint> readXaero(Minecraft mc, String folder) throws IOException {
		List<WaypointStore.Waypoint> out = new ArrayList<>();
		Path base = safe(gameDir().resolve("XaeroWaypoints"), folder);
		try (var dims = Files.list(base)) {
			for (Path dim : (Iterable<Path>) dims.filter(Files::isDirectory)::iterator) {
				String dimId = xaeroDim(dim.getFileName().toString());
				if (dimId == null) continue;
				try (var files = Files.list(dim)) {
					for (Path f : (Iterable<Path>) files.filter(x -> x.toString().endsWith(".txt"))::iterator) {
						for (String line : Files.readAllLines(f, StandardCharsets.UTF_8)) {
							WaypointStore.Waypoint w = xaeroLine(mc, line, dimId);
							if (w != null) out.add(w);
						}
					}
				}
			}
		}
		return out;
	}

	static String xaeroDim(String folder) {
		if (!folder.startsWith("dim%")) return null;
		String d = folder.substring(4);
		return switch (d) {
			case "0" -> "minecraft:overworld";
			case "-1" -> "minecraft:the_nether";
			case "1" -> "minecraft:the_end";
			default -> d.contains("$") ? d.replace('$', ':') : null;
		};
	}

	static WaypointStore.Waypoint xaeroLine(Minecraft mc, String line, String dimId) {
		if (!line.startsWith("waypoint:")) return null;
		String[] f = line.split(":", -1);
		if (f.length < 6) return null;
		try {
			int type = f.length > 8 && !f[8].isEmpty() ? Integer.parseInt(f[8]) : 0;
			if (type == 1 || type == 2) return null; // Xaero's own death points
			String name = f[1].replace("§§", ":").trim();
			if (name.isEmpty()) return null;
			double x = Double.parseDouble(f[3]);
			double y = f[4].equals("~") ? 64 : Double.parseDouble(f[4]);
			double z = Double.parseDouble(f[5]);
			return make(mc, name, x, y, z, dimId);
		} catch (NumberFormatException e) {
			Log.debug("WaypointImport.xaeroLine", e);
			return null;
		}
	}

	// ---- JourneyMap: journeymap/data/<mp|sp>/<folder>/waypoints/*.json

	private static List<WaypointStore.Waypoint> readJourneyMap(Minecraft mc, String folder) throws IOException {
		List<WaypointStore.Waypoint> out = new ArrayList<>();
		Path base = safe(gameDir().resolve("journeymap").resolve("data"), folder).resolve("waypoints");
		if (!Files.isDirectory(base)) return out;
		try (var files = Files.list(base)) {
			for (Path f : (Iterable<Path>) files.filter(x -> x.toString().endsWith(".json"))::iterator) {
				try {
					JsonObject o = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
					String name = o.has("name") ? o.get("name").getAsString().trim() : "";
					if (name.isEmpty()) continue;
					String type = o.has("type") ? o.get("type").getAsString() : "Normal";
					if (type.equalsIgnoreCase("Death")) continue;
					for (String dim : journeyDims(o)) {
						out.add(make(mc, name, o.get("x").getAsDouble(), o.has("y") ? o.get("y").getAsDouble() : 64, o.get("z").getAsDouble(), dim));
					}
				} catch (Exception e) {
					Log.debug("WaypointImport.readJourneyMap " + f.getFileName(), e);
				}
			}
		}
		return out;
	}

	static List<String> journeyDims(JsonObject o) {
		List<String> dims = new ArrayList<>();
		if (o.has("dimensions") && o.get("dimensions").isJsonArray()) {
			JsonArray a = o.getAsJsonArray("dimensions");
			for (JsonElement e : a) dims.add(e.getAsString());
		} else if (o.has("dimension")) {
			String d = o.get("dimension").getAsString();
			dims.add(switch (d) {
				case "0" -> "minecraft:overworld";
				case "-1" -> "minecraft:the_nether";
				case "1" -> "minecraft:the_end";
				default -> d;
			});
		}
		if (dims.isEmpty()) dims.add("minecraft:overworld");
		return dims;
	}

	/** A folder name from a command must stay inside its parent (no "..", no absolute paths). */
	private static Path safe(Path root, String folder) throws IOException {
		Path p = root.resolve(folder).normalize();
		if (!p.startsWith(root.normalize()) || !Files.isDirectory(p)) throw new IOException("No such folder: " + folder);
		return p;
	}
}
