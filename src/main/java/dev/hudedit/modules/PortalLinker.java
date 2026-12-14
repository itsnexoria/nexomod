package dev.hudedit.modules;

import dev.hudedit.core.AtomicIO;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.mojang.blaze3d.platform.InputConstants;

import dev.hudedit.core.Module;
import dev.hudedit.core.Modules;
import dev.hudedit.core.Setting;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.block.Blocks;

/**
 * Portal linker: remembers which Overworld portal leads to which Nether portal (recorded when you travel through
 * one) and tells you where to build the matching portal. Pairs are saved per server in config/nexo_portals.json.
 */
public final class PortalLinker extends Module {
	public static final class Pair {
		public String server;
		public double ox, oy, oz, nx, ny, nz;
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Type TYPE = new TypeToken<List<Pair>>() {}.getType();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nexo_portals.json");
	private static List<Pair> pairs = new ArrayList<>();
	private static boolean loaded;
	private static KeyMapping planKey;

	private final Setting.Bool auto = add(new Setting.Bool("auto", "Record portals you travel through", true));
	private final Setting.Bool notify = add(new Setting.Bool("notify", "Toast when a pair is saved", true));

	private int lastDim = -1, portalTicks;
	private double lx, ly, lz;

	public PortalLinker() {
		super("portal_linker", "Portal linker", "Remembers Overworld <-> Nether portal pairs and where to build the matching portal.",
			Category.UTILITY, true);
	}

	// ---- storage

	public static void ensureLoaded() {
		if (loaded) return;
		loaded = true;
		if (!Files.exists(FILE)) return;
		try (Reader r = Files.newBufferedReader(FILE)) {
			List<Pair> l = GSON.fromJson(r, TYPE);
			if (l != null) pairs = new ArrayList<>(l);
		} catch (Exception e) {
			dev.hudedit.core.Log.warn("portals load failed: " + e);
		}
	}

	private static void save() {
		try (Writer w = AtomicIO.writer(FILE)) {
			GSON.toJson(pairs, TYPE, w);
		} catch (Exception e) {
			dev.hudedit.core.Log.warn("portals save failed: " + e);
		}
	}

	/** Pairs saved for the server you are on. */
	public static List<Pair> here(Minecraft mc) {
		ensureLoaded();
		String key = Modules.serverKey(mc);
		List<Pair> out = new ArrayList<>();
		for (Pair p : pairs) if (key.equals(p.server)) out.add(p);
		return out;
	}

	public static boolean delete(Minecraft mc, int n) {
		List<Pair> l = here(mc);
		if (n < 1 || n > l.size()) return false;
		pairs.remove(l.get(n - 1));
		save();
		return true;
	}

	public static void clearHere(Minecraft mc) {
		pairs.removeAll(here(mc));
		save();
	}

	// ---- recording

	@Override
	public void registerKeys(KeyMapping.Category c) {
		planKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.hudedit.portal_plan", InputConstants.Type.KEYSYM, -1, c));
	}

	private void record(Minecraft mc, int fromDim, double fx, double fy, double fz, int toDim, double tx, double ty, double tz) {
		ensureLoaded();
		boolean fromOver = fromDim == 0;
		double ox = fromOver ? fx : tx, oy = fromOver ? fy : ty, oz = fromOver ? fz : tz;
		double nx = fromOver ? tx : fx, ny = fromOver ? ty : fy, nz = fromOver ? tz : fz;
		String key = Modules.serverKey(mc);
		for (Pair p : pairs) {
			if (key.equals(p.server) && Math.abs(p.ox - ox) < 4 && Math.abs(p.oz - oz) < 4 && Math.abs(p.nx - nx) < 4
				&& Math.abs(p.nz - nz) < 4) return; // already known
		}
		Pair p = new Pair();
		p.server = key;
		p.ox = ox;
		p.oy = oy;
		p.oz = oz;
		p.nx = nx;
		p.ny = ny;
		p.nz = nz;
		pairs.add(p);
		if (pairs.size() > 300) pairs.remove(0);
		save();
		if (notify.value) {
			Toasts.push(mc, "Portal linked: Overworld " + Math.round(ox) + " " + Math.round(oz) + "  <->  Nether "
				+ Math.round(nx) + " " + Math.round(nz));
		}
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null) {
			lastDim = -1;
			return;
		}
		while (planKey != null && planKey.consumeClick()) {
			if (mc.screen == null) Toasts.push(mc, plan(mc, p.getX(), p.getY(), p.getZ()));
		}
		int dim = Navigator.dimOf(mc);
		if (lastDim >= 0 && dim != lastDim && lastDim <= 1 && dim <= 1 && portalTicks > 0 && auto.value) {
			record(mc, lastDim, lx, ly, lz, dim, p.getX(), p.getY(), p.getZ());
			portalTicks = 0;
		}
		if (mc.level.getBlockState(p.blockPosition()).is(Blocks.NETHER_PORTAL)) portalTicks = 60;
		else if (portalTicks > 0) portalTicks--;
		lastDim = dim;
		lx = p.getX();
		ly = p.getY();
		lz = p.getZ();
	}

	// ---- planning

	/**
	 * Where to build the matching portal for coordinates in your current dimension.
	 * Nether destination searches 16 blocks around the target, Overworld destination 128.
	 */
	public static String plan(Minecraft mc, double x, double y, double z) {
		ensureLoaded();
		int cur = Navigator.dimOf(mc);
		if (cur > 1) return "Portals only link the Overworld and the Nether.";
		boolean toNether = cur == 0;
		double tx = toNether ? x / 8.0 : x * 8.0, tz = toNether ? z / 8.0 : z * 8.0;
		double ty = toNether ? Math.max(20, Math.min(110, y)) : y;
		double radius = toNether ? 16 : 128;
		Pair best = null;
		double bestD = Double.MAX_VALUE;
		for (Pair p : here(mc)) {
			double px = toNether ? p.nx : p.ox, pz = toNether ? p.nz : p.oz;
			double d = Math.max(Math.abs(px - tx), Math.abs(pz - tz));
			if (d <= radius && d < bestD) {
				bestD = d;
				best = p;
			}
		}
		String dest = toNether ? "Nether" : "Overworld";
		if (best != null) {
			double px = toNether ? best.nx : best.ox, py = toNether ? best.ny : best.oy, pz = toNether ? best.nz : best.oz;
			return String.format(Locale.ROOT, "A known %s portal at %d %d %d is in range, it should link there.", dest,
				Math.round(px), Math.round(py), Math.round(pz));
		}
		return String.format(Locale.ROOT, "No known %s portal in range. Build one near X %d Y %d Z %d to link.", dest,
			Math.round(tx), Math.round(ty), Math.round(tz));
	}
}
