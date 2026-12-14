package dev.hudedit.modules;

import dev.hudedit.core.AtomicIO;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import dev.hudedit.core.Module;
import dev.hudedit.core.Modules;
import dev.hudedit.core.Setting;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/**
 * Player tags: /tag enemy|friend <name>. Tagged players are marked in the nearby list, get their own hitbox color,
 * enemies trigger an alert when they come into range, and the last position each tagged player was seen at is
 * remembered per server (/where <name> points the coords tracker there, /seen lists them).
 */
public final class PlayerTags extends Module {
	public static final class Tag {
		public String name, type;
	}

	public static final class Seen {
		public String server, name;
		public double x, y, z;
		public int dim;
		public long time;
	}

	private static final class Store {
		List<Tag> tags = new ArrayList<>();
		List<Seen> seen = new ArrayList<>();
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nexo_tags.json");
	private static Store store = new Store();
	private static final Map<String, Seen> SEEN = new HashMap<>();
	private static final Map<String, Long> ALERTED = new HashMap<>();
	private static boolean loaded, dirty;

	private final Setting.Bool alerts = add(new Setting.Bool("alerts", "Alert when an enemy comes into range", true));
	private final Setting.Num alertRange = add(new Setting.Num("alertrange", "Alert range (blocks)", 64, 16, 128, 16));
	private final Setting.Bool sound = add(new Setting.Bool("sound", "Alert sound", true));
	private final Setting.Bool trackAll = add(new Setting.Bool("trackall", "Remember last seen of everyone (not only tagged)", false));

	private int ticks;

	public PlayerTags() {
		super("player_tags", "Player tags", "Tag enemies / friends with /nexo tag, get alerts and last-seen positions.", Category.UTILITY, true);
	}

	// ---- storage

	public static void ensureLoaded() {
		if (loaded) return;
		loaded = true;
		if (!Files.exists(FILE)) return;
		try (Reader r = Files.newBufferedReader(FILE)) {
			Store s = GSON.fromJson(r, Store.class);
			if (s != null) {
				store = s;
				if (store.tags == null) store.tags = new ArrayList<>();
				if (store.seen == null) store.seen = new ArrayList<>();
				for (Seen x : store.seen) SEEN.put(x.server + "|" + x.name.toLowerCase(Locale.ROOT), x);
			}
		} catch (Exception e) {
			dev.hudedit.core.Log.warn("tags load failed: " + e);
		}
	}

	/** Writes tags and last-seen positions to disk if anything changed. */
	public static void flush() {
		if (!dirty) return;
		dirty = false;
		store.seen = new ArrayList<>(SEEN.values());
		try (Writer w = AtomicIO.writer(FILE)) {
			GSON.toJson(store, w);
		} catch (Exception e) {
			dev.hudedit.core.Log.warn("tags save failed: " + e);
		}
	}

	// ---- tags

	public static Tag tag(String name) {
		ensureLoaded();
		for (Tag t : store.tags) if (t.name.equalsIgnoreCase(name)) return t;
		return null;
	}

	/** type "enemy" or "friend"; null removes the tag. */
	public static void setTag(String name, String type) {
		ensureLoaded();
		store.tags.removeIf(t -> t.name.equalsIgnoreCase(name));
		if (type != null) {
			Tag t = new Tag();
			t.name = name;
			t.type = type;
			store.tags.add(t);
		}
		dirty = true;
		flush();
	}

	public static void clearTags() {
		ensureLoaded();
		store.tags.clear();
		dirty = true;
		flush();
	}

	public static List<Tag> tags() {
		ensureLoaded();
		return new ArrayList<>(store.tags);
	}

	/** "[E] " for enemies, "[F] " for friends, "" for everyone else. */
	public static String marker(String name) {
		Tag t = tag(name);
		return t == null ? "" : "enemy".equals(t.type) ? "[E] " : "[F] ";
	}

	/** RGB color for hitboxes, or 0 when the player is not tagged. */
	public static int colorFor(String name) {
		Tag t = tag(name);
		if (t == null) return 0;
		return "enemy".equals(t.type) ? 0xFF3399 : 0x55AAFF;
	}

	public static List<String> names(Minecraft mc) {
		ensureLoaded();
		Set<String> out = new LinkedHashSet<>();
		for (Tag t : store.tags) out.add(t.name);
		if (mc.level != null) {
			for (AbstractClientPlayer p : mc.level.players()) if (p != mc.player) out.add(p.getName().getString());
		}
		return new ArrayList<>(out);
	}

	// ---- last seen

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		if (++ticks % 10 != 0) return;
		ensureLoaded();
		String server = Modules.serverKey(mc);
		int dim = Navigator.dimOf(mc);
		long now = System.currentTimeMillis();
		for (AbstractClientPlayer p : mc.level.players()) {
			if (p == mc.player) continue;
			String name = p.getName().getString();
			Tag t = tag(name);
			if (t == null && !trackAll.value) continue;
			String key = server + "|" + name.toLowerCase(Locale.ROOT);
			Seen s = SEEN.get(key);
			if (s == null) {
				s = new Seen();
				s.server = server;
				s.name = name;
				s.time = now; // must be set before the size check below or the new entry evicts itself
				SEEN.put(key, s);
				if (SEEN.size() > 600) {
					String oldest = null;
					long ot = Long.MAX_VALUE;
					for (var e : SEEN.entrySet()) if (e.getValue().time < ot) {
						ot = e.getValue().time;
						oldest = e.getKey();
					}
					if (oldest != null) SEEN.remove(oldest);
				}
			}
			s.x = p.getX();
			s.y = p.getY();
			s.z = p.getZ();
			s.dim = dim;
			s.time = now;
			dirty = true;
			if (t != null && "enemy".equals(t.type) && alerts.value) {
				float d = mc.player.distanceTo(p);
				Long last = ALERTED.get(key);
				if (d <= alertRange.value && (last == null || now - last > 60000)) {
					if (ALERTED.size() > 600) ALERTED.clear();
					ALERTED.put(key, now);
					Toasts.push(mc, "ENEMY " + name + " nearby (" + Math.round(d) + " m)");
					if (sound.value) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS, 1.0f));
				}
			}
		}
		if (ticks % 1200 == 0) flush();
	}

	public static String ago(long ms) {
		long s = ms / 1000;
		if (s < 5) return "just now";
		if (s < 60) return s + "s";
		if (s < 3600) return s / 60 + "m";
		if (s < 86400) return s / 3600 + "h";
		return s / 86400 + "d";
	}

	private static String dimName(int d) {
		return d == 0 ? "Overworld" : d == 1 ? "Nether" : d == 2 ? "End" : "another dimension";
	}

	/** Points the coords tracker at a player (live if in range, else last seen). Returns a message. */
	public static String where(Minecraft mc, String name) {
		ensureLoaded();
		if (mc.level == null || mc.player == null) return "Join a world first.";
		for (AbstractClientPlayer p : mc.level.players()) {
			if (p != mc.player && p.getName().getString().equalsIgnoreCase(name)) {
				Navigator.set(mc, p.getX(), p.getY(), p.getZ(), Navigator.dimOf(mc), p.getName().getString());
				return p.getName().getString() + " is " + Math.round(mc.player.distanceTo(p)) + " m away (live). Tracking.";
			}
		}
		Seen s = SEEN.get(Modules.serverKey(mc) + "|" + name.toLowerCase(Locale.ROOT));
		if (s == null) {
			return "No last-seen position for " + name + " on this server. Tag them (/nexo tag enemy " + name + ") and get in range once.";
		}
		Navigator.set(mc, s.x, s.y, s.z, s.dim, s.name + " (last seen)");
		return s.name + ": last seen " + ago(System.currentTimeMillis() - s.time) + " ago at " + Math.round(s.x) + " "
			+ Math.round(s.y) + " " + Math.round(s.z) + " (" + dimName(s.dim) + "). Tracking.";
	}

	public static List<String> seenLines(Minecraft mc) {
		ensureLoaded();
		List<String> out = new ArrayList<>();
		String server = Modules.serverKey(mc);
		for (Tag t : store.tags) {
			Seen s = SEEN.get(server + "|" + t.name.toLowerCase(Locale.ROOT));
			String mark = "enemy".equals(t.type) ? "[E] " : "[F] ";
			out.add(mark + t.name + ": " + (s == null ? "not seen on this server yet"
				: "last seen " + ago(System.currentTimeMillis() - s.time) + " ago at " + Math.round(s.x) + " " + Math.round(s.y)
					+ " " + Math.round(s.z) + " (" + dimName(s.dim) + ")"));
		}
		if (out.isEmpty()) out.add("No tagged players. Use /nexo tag enemy <name> or /nexo tag friend <name>.");
		return out;
	}
}
