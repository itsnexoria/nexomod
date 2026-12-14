package dev.hudedit.modules;

import dev.hudedit.core.AtomicIO;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;

import dev.hudedit.core.HudModule;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/**
 * Coords tracker: give it coordinates (/goto x z, /goto x y z, /goto paste, /goto wp name) and it shows an arrow,
 * the distance and the direction until you get there. Crossing between Overworld and Nether converts coordinates.
 */
public final class Navigator extends HudModule {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nexo_nav.json");
	private static final String[] CARD = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
	private static final Pattern NUM = Pattern.compile("-?\\d+(?:\\.\\d+)?");

	private static boolean has, hasY, arrivedFired;
	private static double tx, ty, tz;
	private static int tdim;
	private static String tname = "";
	private static KeyMapping pasteKey, clearKey;
	private static boolean loaded;

	public Navigator() {
		super("nav", "Coords tracker", "Arrow + distance to coordinates you set with /nexo goto (or the paste key).", Anchor.T, 0, 30, false);
	}

	// ---- target state

	public static boolean has() {
		return has;
	}

	public static void ensureLoaded() {
		if (loaded) return;
		loaded = true;
		if (!Files.exists(FILE)) return;
		try (Reader r = Files.newBufferedReader(FILE)) {
			JsonObject o = GSON.fromJson(r, JsonObject.class);
			if (o == null || !o.has("x")) return;
			tx = o.get("x").getAsDouble();
			tz = o.get("z").getAsDouble();
			hasY = o.has("y");
			ty = hasY ? o.get("y").getAsDouble() : 0;
			tdim = o.has("dim") ? o.get("dim").getAsInt() : 0;
			tname = o.has("name") ? o.get("name").getAsString() : "";
			has = true;
		} catch (Exception e) {
			dev.hudedit.core.Log.warn("nav load failed: " + e);
		}
	}

	private static void persist() {
		JsonObject o = new JsonObject();
		if (has) {
			o.addProperty("x", tx);
			o.addProperty("z", tz);
			if (hasY) o.addProperty("y", ty);
			o.addProperty("dim", tdim);
			o.addProperty("name", tname);
		}
		try (Writer w = AtomicIO.writer(FILE)) {
			GSON.toJson(o, w);
		} catch (Exception e) {
			dev.hudedit.core.Log.warn("nav save failed: " + e);
		}
	}

	public static int dimOf(Minecraft mc) {
		if (mc.level == null) return 0;
		if (mc.level.dimension() == Level.OVERWORLD) return 0;
		if (mc.level.dimension() == Level.NETHER) return 1;
		if (mc.level.dimension() == Level.END) return 2;
		return 3;
	}

	public static void set(Minecraft mc, double x, Double y, double z, int dim, String name) {
		ensureLoaded();
		tx = x;
		tz = z;
		hasY = y != null;
		ty = hasY ? y : 0;
		tdim = dim;
		tname = name == null ? "" : name;
		has = true;
		arrivedFired = false;
		persist();
		dev.hudedit.core.Module m = dev.hudedit.core.Modules.byId("nav");
		if (m != null && !m.enabled) m.setEnabled(true);
	}

	public static void clear() {
		has = false;
		arrivedFired = false;
		persist();
	}

	/** Parses numbers from text like "100 64 -200" or an F3+C teleport command. Returns true if a target was set. */
	public static boolean setFromText(Minecraft mc, String text) {
		if (text == null) return false;
		double[] v = parseCoords(text);
		if (v == null) return false;
		String low = text.toLowerCase(java.util.Locale.ROOT);
		int dim = low.contains("nether") ? 1 : low.contains("the_end") ? 2 : low.contains("overworld") ? 0 : dimOf(mc);
		if (v.length == 2) set(mc, v[0], null, v[1], dim, "");
		else set(mc, v[0], v[1], v[2], dim, "");
		return true;
	}

	private static final String NS = "(-?\\d+(?:\\.\\d+)?)";

	private static double d(Matcher m, int g) {
		return Double.parseDouble(m.group(g));
	}

	/**
	 * Finds coordinates in pasted text. Understands F3+C teleport commands ("tp @s x y z"), the F3 line ("XYZ: x / y / z"),
	 * labelled values ("x: 1 y: 2 z: 3", "X=1 Z=3"), plain triples ("1, 64, -3") and pairs ("100 -200").
	 * Returns {x, y, z}, {x, z}, or null.
	 */
	static double[] parseCoords(String text) {
		Matcher m = Pattern.compile("tp\\s+@s\\s+" + NS + "\\s+" + NS + "\\s+" + NS).matcher(text);
		if (m.find()) return new double[] {d(m, 1), d(m, 2), d(m, 3)};
		m = Pattern.compile("(?i)xyz[^\\d\\-.]+" + NS + "[^\\d\\-.]+" + NS + "[^\\d\\-.]+" + NS).matcher(text);
		if (m.find()) return new double[] {d(m, 1), d(m, 2), d(m, 3)};
		Matcher mx = Pattern.compile("(?i)\\bx\\s*[:=]\\s*" + NS).matcher(text);
		Matcher my = Pattern.compile("(?i)\\by\\s*[:=]\\s*" + NS).matcher(text);
		Matcher mz = Pattern.compile("(?i)\\bz\\s*[:=]\\s*" + NS).matcher(text);
		if (mx.find() && mz.find()) return my.find() ? new double[] {d(mx, 1), d(my, 1), d(mz, 1)} : new double[] {d(mx, 1), d(mz, 1)};
		m = Pattern.compile(NS + "[\\s,/;]+" + NS + "[\\s,/;]+" + NS).matcher(text);
		if (m.find()) return new double[] {d(m, 1), d(m, 2), d(m, 3)};
		m = Pattern.compile(NS + "[\\s,/;]+" + NS).matcher(text);
		if (m.find()) return new double[] {d(m, 1), d(m, 2)};
		return null;
	}

	@Override
	public void registerKeys(KeyMapping.Category c) {
		pasteKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.hudedit.nav_paste", InputConstants.Type.KEYSYM, -1, c));
		clearKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.hudedit.nav_clear", InputConstants.Type.KEYSYM, -1, c));
	}

	/** Runs every tick even when the widget is off: paste / clear keys and the arrival check. */
	public static void poll(Minecraft mc) {
		ensureLoaded();
		while (pasteKey != null && pasteKey.consumeClick()) {
			if (mc.screen == null) {
				boolean ok = setFromText(mc, mc.keyboardHandler.getClipboard());
				Toasts.push(mc, ok ? "Tracking: " + describe() : "Clipboard has no coordinates");
			}
		}
		while (clearKey != null && clearKey.consumeClick()) {
			if (mc.screen == null && has) {
				clear();
				Toasts.push(mc, "Coords tracker cleared");
			}
		}
		if (has && mc.player != null && !arrivedFired) {
			double[] e = effective(mc);
			if (e != null && Math.hypot(e[0] - mc.player.getX(), e[1] - mc.player.getZ()) < 3.0
				&& (!hasY || Math.abs(ty - mc.player.getY()) < 6.0)) {
				arrivedFired = true;
				Toasts.push(mc, "Arrived at " + describe());
				clear();
			}
		}
	}

	public static String describe() {
		return (tname.isEmpty() ? "" : tname + " ") + Math.round(tx) + (hasY ? " " + Math.round(ty) : "") + " " + Math.round(tz);
	}

	/** Target x/z in the player's dimension, or null when the dimensions can't be converted. */
	public static double[] effective(Minecraft mc) {
		int pd = dimOf(mc);
		if (pd == tdim) return new double[] {tx, tz};
		if (tdim == 0 && pd == 1) return new double[] {tx / 8.0, tz / 8.0};
		if (tdim == 1 && pd == 0) return new double[] {tx * 8.0, tz * 8.0};
		return null;
	}

	private static String dimName(int d) {
		return d == 0 ? "Overworld" : d == 1 ? "Nether" : d == 2 ? "End" : "another dimension";
	}

	// ---- widget

	private static float playerYaw(Minecraft mc) {
		return Freelook.active ? Freelook.yaw : mc.player.getYRot();
	}

	/** Compass-bar helper: relative angle to the target in degrees, or NaN when there is none. */
	public static float relativeAngle(Minecraft mc) {
		if (!has || mc.player == null) return Float.NaN;
		double[] e = effective(mc);
		if (e == null) return Float.NaN;
		double dx = e[0] - mc.player.getX(), dz = e[1] - mc.player.getZ();
		return Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - playerYaw(mc));
	}

	private String[] lines(Minecraft mc) {
		if (!has || mc.player == null) return new String[] {"123 m", "NE  X 100 Z 200", "Up 12"};
		double[] e = effective(mc);
		if (e == null) return new String[] {"Different dimension", "Target is in the " + dimName(tdim), describe()};
		double dx = e[0] - mc.player.getX(), dz = e[1] - mc.player.getZ();
		double dist = Math.hypot(dx, dz);
		float yawT = (float) Math.toDegrees(Math.atan2(-dx, dz));
		String card = CARD[Math.floorMod(Math.round(Mth.wrapDegrees(yawT) / 45f), 8)];
		String l1 = Math.round(dist) + " m";
		String l2 = card + "  X " + Math.round(e[0]) + " Z " + Math.round(e[1]);
		String l3 = "";
		if (tdim != dimOf(mc)) l3 = "via " + dimName(dimOf(mc)) + " coords";
		else if (hasY) {
			double dy = ty - mc.player.getY();
			if (Math.abs(dy) >= 3) l3 = (dy > 0 ? "Up " : "Down ") + Math.round(Math.abs(dy));
		}
		if (!tname.isEmpty()) l3 = l3.isEmpty() ? tname : tname + "  " + l3;
		return new String[] {l1, l2, l3};
	}

	@Override
	public void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || idle() || !has) return;
		super.render(g);
	}

	@Override
	protected int contentW(Minecraft mc) {
		int w = 0;
		for (String s : lines(mc)) w = Math.max(w, mc.font.width(s));
		return 44 + Math.max(60, w);
	}

	@Override
	protected int contentH(Minecraft mc) {
		return 40;
	}

	private static void dot(GuiGraphics g, double x, double y, int size, int col) {
		int ix = (int) Math.round(x) - size / 2, iy = (int) Math.round(y) - size / 2;
		g.fill(ix, iy, ix + size, iy + size, col);
	}

	private static void line(GuiGraphics g, double x0, double y0, double x1, double y1, int size, int col) {
		int steps = Math.max(1, (int) Math.ceil(Math.hypot(x1 - x0, y1 - y0)));
		for (int i = 0; i <= steps; i++) {
			double t = i / (double) steps;
			dot(g, x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, size, col);
		}
	}

	@Override
	protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
		float rel = has && mc.player != null ? relativeAngle(mc) : 35f;
		boolean ok = !Float.isNaN(rel);
		double cx = x + 20, cy = y + 20, r = 15;
		int a = Math.round(255 * alpha);
		int col = (a << 24) | (ok ? 0x55FF55 : 0xAAAAAA), black = (a << 24);
		if (ok) {
			double ar = Math.toRadians(rel);
			double sx = Math.sin(ar), sy = -Math.cos(ar);
			double tipX = cx + sx * r, tipY = cy + sy * r, tailX = cx - sx * r * 0.7, tailY = cy - sy * r * 0.7;
			double w1 = Math.toRadians(rel + 150), w2 = Math.toRadians(rel - 150);
			double ax = tipX + Math.sin(w1) * 8, ay = tipY - Math.cos(w1) * 8;
			double bx = tipX + Math.sin(w2) * 8, by = tipY - Math.cos(w2) * 8;
			line(g, tailX, tailY, tipX, tipY, 4, black);
			line(g, tipX, tipY, ax, ay, 4, black);
			line(g, tipX, tipY, bx, by, 4, black);
			line(g, tailX, tailY, tipX, tipY, 2, col);
			line(g, tipX, tipY, ax, ay, 2, col);
			line(g, tipX, tipY, bx, by, 2, col);
		} else {
			g.fill(x + 8, y + 18, x + 32, y + 22, col);
		}
		String[] l = lines(mc);
		int ty0 = y + 6;
		for (int i = 0; i < l.length; i++) {
			if (l[i].isEmpty()) continue;
			text(g, mc, l[i], x + 44, ty0 + i * 10);
		}
	}
}
