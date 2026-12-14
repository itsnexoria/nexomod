package dev.hudedit.modules;

import dev.hudedit.core.AtomicIO;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import dev.hudedit.core.Module;
import dev.hudedit.core.Modules;
import dev.hudedit.core.Setting;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Chest memory: every chest, barrel, shulker box, hopper and dispenser you open is remembered (what is in it and
 * where). /find <item> lists the containers that have it and points the coords tracker at the nearest one.
 */
public final class ChestMemory extends Module {
	public static final class Item {
		public String id, name;
		public int count;
	}

	public static final class Rec {
		public String server, label;
		public int dim, slots;
		public double x, y, z;
		public long time;
		public List<Item> items = new ArrayList<>();
	}

	public static final class Hit {
		public final Rec rec;
		public final int count;
		public final double dist;

		Hit(Rec rec, int count, double dist) {
			this.rec = rec;
			this.count = count;
			this.dist = dist;
		}

		public String describe(Minecraft mc) {
			String d = rec.dim == Navigator.dimOf(mc) ? Math.round(dist) + " m" : "other dimension";
			return (count > 0 ? count + "x in " : "") + rec.label + " at " + Math.round(rec.x) + " " + Math.round(rec.y) + " "
				+ Math.round(rec.z) + " (" + d + ", " + PlayerTags.ago(System.currentTimeMillis() - rec.time) + " ago)";
		}
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Type TYPE = new TypeToken<List<Rec>>() {}.getType();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nexo_chests.json");
	private static List<Rec> recs = new ArrayList<>();
	private static boolean loaded;

	private final Setting.Num max = add(new Setting.Num("max", "Remember up to (containers)", 300, 50, 1000, 50));
	private final Setting.Bool verify = add(new Setting.Bool("verify", "Forget containers that were broken", true));

	private boolean open;
	private BlockPos pos;
	private List<Item> snap;
	private int snapSlots, ticks, verifyTicks;

	public ChestMemory() {
		super("chest_memory", "Chest memory", "Remembers what is in every container you open. Use /nexo find <item>.", Category.UTILITY, true);
	}

	// ---- storage

	public static void ensureLoaded() {
		if (loaded) return;
		loaded = true;
		if (!Files.exists(FILE)) return;
		try (Reader r = Files.newBufferedReader(FILE)) {
			List<Rec> l = GSON.fromJson(r, TYPE);
			if (l != null) recs = new ArrayList<>(l);
		} catch (Exception e) {
			dev.hudedit.core.Log.warn("chests load failed: " + e);
		}
	}

	private static void save() {
		try (Writer w = AtomicIO.writer(FILE)) {
			GSON.toJson(recs, TYPE, w);
		} catch (Exception e) {
			dev.hudedit.core.Log.warn("chests save failed: " + e);
		}
	}

	// ---- recording

	private static boolean storage(AbstractContainerMenu m) {
		return m instanceof ChestMenu || m instanceof ShulkerBoxMenu || m instanceof HopperMenu || m instanceof DispenserMenu;
	}

	private static BlockPos clicked(Minecraft mc) {
		if (mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK && mc.level != null) {
			// only a real container block counts (not minecart chests, ender chests or whatever block is behind the crosshair)
			if (mc.level.getBlockEntity(bhr.getBlockPos()) instanceof net.minecraft.world.Container) return bhr.getBlockPos();
		}
		return null;
	}

	private void read(Minecraft mc, AbstractContainerMenu menu) {
		Map<String, Item> agg = new LinkedHashMap<>();
		int slots = 0;
		for (Slot sl : menu.slots) {
			if (sl.container == mc.player.getInventory()) continue;
			slots++;
			ItemStack st = sl.getItem();
			if (st.isEmpty()) continue;
			String id = BuiltInRegistries.ITEM.getKey(st.getItem()).toString();
			Item it = agg.computeIfAbsent(id, k -> {
				Item i = new Item();
				i.id = k;
				i.name = st.getHoverName().getString();
				return i;
			});
			it.count += st.getCount();
		}
		snap = new ArrayList<>(agg.values());
		snapSlots = slots;
	}

	/** The other half of a double chest, or null for single containers. */
	static BlockPos partnerOf(Minecraft mc, BlockPos p) {
		BlockState st = mc.level.getBlockState(p);
		if (!(st.getBlock() instanceof ChestBlock)) return null;
		ChestType type = st.getValue(ChestBlock.TYPE);
		if (type == ChestType.SINGLE) return null;
		net.minecraft.core.Direction face = st.getValue(ChestBlock.FACING);
		return p.relative(type == ChestType.LEFT ? face.getClockWise() : face.getCounterClockWise());
	}

	private void commit(Minecraft mc) {
		ensureLoaded();
		Rec r = new Rec();
		r.server = Modules.serverKey(mc);
		r.dim = Navigator.dimOf(mc);
		r.x = pos.getX() + 0.5;
		r.y = pos.getY();
		r.z = pos.getZ() + 0.5;
		r.time = System.currentTimeMillis();
		r.slots = snapSlots;
		r.items = snap;
		r.label = mc.level.getBlockState(pos).getBlock().getName().getString();
		BlockPos partner = partnerOf(mc, pos);
		Iterator<Rec> it = recs.iterator();
		while (it.hasNext()) {
			Rec o = it.next();
			if (!r.server.equals(o.server) || o.dim != r.dim) continue;
			double dx = Math.abs(o.x - r.x), dy = Math.abs(o.y - r.y), dz = Math.abs(o.z - r.z);
			boolean same = dx < 0.1 && dy < 0.1 && dz < 0.1;
			boolean doubleChest = partner != null && Math.abs(o.x - (partner.getX() + 0.5)) < 0.1 && Math.abs(o.y - partner.getY()) < 0.1
				&& Math.abs(o.z - (partner.getZ() + 0.5)) < 0.1;
			if (same || doubleChest) it.remove();
		}
		recs.add(r);
		while (recs.size() > max.i()) recs.remove(0);
		save();
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) {
			open = false;
			return;
		}
		Screen s = mc.screen;
		if (s instanceof AbstractContainerScreen<?> acs && storage(acs.getMenu())) {
			if (!open) {
				open = true;
				pos = clicked(mc);
				snap = null;
				ticks = 0;
			}
			ticks++;
			if (pos != null) read(mc, acs.getMenu()); // every tick so closing right after moving items still records the final contents
		} else if (open) {
			open = false;
			if (pos != null && snap != null && (ticks >= 4 || !snap.isEmpty())) commit(mc);
			pos = null;
			snap = null;
		}
		if (verify.value && ++verifyTicks % 40 == 0) verify(mc);
	}

	/** A remembered container whose block is gone (and the chunk is loaded) is forgotten. */
	private void verify(Minecraft mc) {
		ensureLoaded();
		String key = Modules.serverKey(mc);
		int dim = Navigator.dimOf(mc);
		boolean changed = false;
		Iterator<Rec> it = recs.iterator();
		while (it.hasNext()) {
			Rec r = it.next();
			if (!key.equals(r.server) || r.dim != dim) continue;
			if (Math.abs(r.x - mc.player.getX()) > 8 || Math.abs(r.z - mc.player.getZ()) > 8) continue;
			BlockPos bp = BlockPos.containing(r.x, r.y, r.z);
			if (mc.level.hasChunkAt(bp) && (mc.level.getBlockState(bp).isAir() || !(mc.level.getBlockEntity(bp) instanceof net.minecraft.world.Container))) {
				it.remove();
				changed = true;
			}
		}
		if (changed) save();
	}

	// ---- queries

	/** Remembered containers on this server, nearest first (current dimension first). */
	public static List<Rec> here(Minecraft mc) {
		ensureLoaded();
		String key = Modules.serverKey(mc);
		int dim = Navigator.dimOf(mc);
		List<Rec> out = new ArrayList<>();
		for (Rec r : recs) if (key.equals(r.server)) out.add(r);
		out.sort(Comparator.comparingDouble((Rec r) -> r.dim == dim ? dist(mc, r) : 1.0E12 + dist(mc, r)));
		return out;
	}

	private static double dist(Minecraft mc, Rec r) {
		if (mc.player == null) return 0;
		return Math.sqrt(sq(r.x - mc.player.getX()) + sq(r.y - mc.player.getY()) + sq(r.z - mc.player.getZ()));
	}

	private static double sq(double v) {
		return v * v;
	}

	public static List<Hit> find(Minecraft mc, String query) {
		String q = query.toLowerCase(Locale.ROOT).trim();
		String idq = q.replace(' ', '_');
		List<Hit> out = new ArrayList<>();
		if (q.isEmpty()) return out;
		for (Rec r : here(mc)) {
			int n = 0;
			for (Item it : r.items) {
				if (it.id.toLowerCase(Locale.ROOT).contains(idq) || (it.name != null && it.name.toLowerCase(Locale.ROOT).contains(q))) n += it.count;
			}
			if (n > 0) out.add(new Hit(r, n, dist(mc, r)));
		}
		return out;
	}

	/** Points the coords tracker at a hit (same dimension only). Returns false when it is in another dimension. */
	public static boolean track(Minecraft mc, Hit h) {
		if (h.rec.dim != Navigator.dimOf(mc)) return false;
		Navigator.set(mc, h.rec.x, h.rec.y, h.rec.z, h.rec.dim, h.rec.label);
		return true;
	}

	/** Used by the command palette: find and track the nearest, with a toast. */
	public static void findAndTrack(Minecraft mc, String query) {
		List<Hit> hits = find(mc, query);
		if (hits.isEmpty()) {
			Toasts.push(mc, "No remembered container has \"" + query + "\"");
			return;
		}
		Hit h = hits.get(0);
		boolean ok = track(mc, h);
		Toasts.push(mc, h.describe(mc) + (ok ? " - tracking" : ""));
	}

	public static void clearHere(Minecraft mc) {
		ensureLoaded();
		String key = Modules.serverKey(mc);
		recs.removeIf(r -> key.equals(r.server));
		save();
	}

	public static String summary(Rec r) {
		if (r.items.isEmpty()) return "empty";
		List<Item> l = new ArrayList<>(r.items);
		l.sort((a, b) -> Integer.compare(b.count, a.count));
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < Math.min(3, l.size()); i++) {
			if (i > 0) sb.append(", ");
			String id = l.get(i).id;
			sb.append(l.get(i).count).append("x ").append(id.substring(id.indexOf(':') + 1));
		}
		if (l.size() > 3) sb.append(" +").append(l.size() - 3).append(" more");
		return sb.toString();
	}
}
