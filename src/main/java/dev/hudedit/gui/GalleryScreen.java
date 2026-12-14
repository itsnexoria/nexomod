package dev.hudedit.gui;

import dev.hudedit.core.AtomicIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;

import dev.hudedit.core.Draw;
import dev.hudedit.core.Theme;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Screenshot gallery: thumbnails of everything in your screenshots folder, click one to view it large, then browse,
 * favorite, copy its path or delete it. Thumbnails are decoded on a background thread so opening it never hitches.
 */
public final class GalleryScreen extends Screen {
	private record Shot(Path path, long time, String name) {}

	private record Loaded(Path path, byte[] bytes, boolean full) {}

	private static final int TW = 256, TH = 160;
	private static final ExecutorService EX = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "hudedit-gallery");
		t.setDaemon(true);
		return t;
	});
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

	private final Screen parent;
	private final ConcurrentLinkedQueue<Loaded> done = new ConcurrentLinkedQueue<>();
	private final Set<Path> pending = ConcurrentHashMap.newKeySet();
	private final Set<Path> failed = ConcurrentHashMap.newKeySet();
	private final Map<Path, Identifier> thumbs = new HashMap<>();
	private final Set<String> favs = new HashSet<>();
	private List<Shot> all = new ArrayList<>(), shown = new ArrayList<>();
	private boolean favOnly;
	private int page, cols = 4, rows = 2, perPage = 8, view = -1, counter;
	private int gx, gy, cellW, thumbH, cellH;
	private Identifier fullId;
	private int fullW, fullH;
	private Path fullPath;
	private long deleteArm, slideAt;
	private boolean slide;
	private volatile String status = ""; // also written from the worker thread

	public GalleryScreen(Screen parent) {
		super(Component.literal("Screenshots"));
		this.parent = parent;
		loadFavs();
		scan();
	}

	public static void open(Minecraft mc) {
		mc.setScreen(new GalleryScreen(mc.screen));
	}

	// ---- data

	private Path dir() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots");
	}

	private static Path favFile() {
		return FabricLoader.getInstance().getConfigDir().resolve("nexo_gallery.json");
	}

	private void loadFavs() {
		try {
			if (!Files.exists(favFile())) return;
			JsonObject o = JsonParser.parseString(Files.readString(favFile())).getAsJsonObject();
			for (var e : o.getAsJsonArray("fav")) favs.add(e.getAsString());
		} catch (Throwable t) {
			dev.hudedit.core.Log.warn("gallery favorites: " + t);
		}
	}

	private void saveFavs() {
		try {
			JsonArray a = new JsonArray();
			for (String f : favs) a.add(f);
			JsonObject o = new JsonObject();
			o.add("fav", a);
			AtomicIO.writeString(favFile(), o.toString());
		} catch (Throwable t) {
			dev.hudedit.core.Log.warn("gallery favorites save: " + t);
		}
	}

	private void scan() {
		List<Shot> out = new ArrayList<>();
		try (Stream<Path> s = Files.list(dir())) {
			s.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".png")).forEach(p -> {
				try {
					out.add(new Shot(p, Files.getLastModifiedTime(p).toMillis(), p.getFileName().toString()));
				} catch (Exception quiet) {
					dev.hudedit.core.Log.debug("GalleryScreen.scan", quiet);
				}
			});
		} catch (Exception quiet) {
			dev.hudedit.core.Log.debug("GalleryScreen.scan", quiet);
		}
		out.sort(Comparator.comparingLong(Shot::time).reversed());
		all = out;
		filter();
	}

	private void filter() {
		List<Shot> out = new ArrayList<>();
		for (Shot s : all) if (!favOnly || favs.contains(s.name())) out.add(s);
		shown = out;
		int pages = Math.max(1, (shown.size() + perPage - 1) / perPage);
		page = Math.max(0, Math.min(page, pages - 1));
		if (view >= shown.size()) view = shown.isEmpty() ? -1 : shown.size() - 1;
	}

	// ---- loading (background decode, textures created on the main thread)

	private static BufferedImage scaleTo(BufferedImage src, int w, int h) {
		BufferedImage cur = src;
		while (cur.getWidth() > w * 2 && cur.getHeight() > h * 2) {
			BufferedImage half = new BufferedImage(cur.getWidth() / 2, cur.getHeight() / 2, BufferedImage.TYPE_INT_ARGB);
			Graphics2D g = half.createGraphics();
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			g.drawImage(cur, 0, 0, half.getWidth(), half.getHeight(), null);
			g.dispose();
			cur = half;
		}
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(cur, 0, 0, w, h, null);
		g.dispose();
		return out;
	}

	private void requestThumb(Path p) {
		if (thumbs.containsKey(p) || failed.contains(p) || !pending.add(p)) return;
		EX.submit(() -> {
			try {
				System.setProperty("java.awt.headless", "true");
				BufferedImage src = ImageIO.read(p.toFile());
				if (src == null) throw new IllegalStateException("not an image");
				// "cover" crop to the thumbnail shape
				double sc = Math.max(TW / (double) src.getWidth(), TH / (double) src.getHeight());
				int cw = (int) Math.min(src.getWidth(), Math.round(TW / sc)), chh = (int) Math.min(src.getHeight(), Math.round(TH / sc));
				BufferedImage crop = src.getSubimage((src.getWidth() - cw) / 2, (src.getHeight() - chh) / 2, cw, chh);
				BufferedImage thumb = scaleTo(crop, TW, TH);
				ByteArrayOutputStream bo = new ByteArrayOutputStream();
				ImageIO.write(thumb, "png", bo);
				done.add(new Loaded(p, bo.toByteArray(), false));
			} catch (Throwable t) {
				dev.hudedit.core.Log.debug("GalleryScreen.requestThumb", t);
				failed.add(p);
				pending.remove(p);
			}
		});
	}

	private void requestFull(Path p) {
		EX.submit(() -> {
			try {
				done.add(new Loaded(p, Files.readAllBytes(p), true));
			} catch (Throwable t) {
				dev.hudedit.core.Log.debug("GalleryScreen.requestFull", t);
				failed.add(p);
			}
		});
	}

	private void pump() {
		Loaded l;
		int n = 0;
		while (n < 2 && (l = done.poll()) != null) {
			n++;
			try {
				if (l.full()) {
					if (view < 0 || view >= shown.size() || !shown.get(view).path().equals(l.path())) continue;
					NativeImage img = NativeImage.read(new ByteArrayInputStream(l.bytes()));
					releaseFull();
					fullId = Identifier.fromNamespaceAndPath("hudedit", "gallery/f" + counter++);
					fullW = img.getWidth();
					fullH = img.getHeight();
					fullPath = l.path();
					final Identifier id = fullId;
					minecraft.getTextureManager().register(id, new DynamicTexture(id::toString, img));
				} else {
					NativeImage img = NativeImage.read(new ByteArrayInputStream(l.bytes()));
					Identifier id = Identifier.fromNamespaceAndPath("hudedit", "gallery/t" + counter++);
					minecraft.getTextureManager().register(id, new DynamicTexture(id::toString, img));
					thumbs.put(l.path(), id);
					pending.remove(l.path());
				}
			} catch (Throwable t) {
				dev.hudedit.core.Log.debug("GalleryScreen.pump", t);
				failed.add(l.path());
				pending.remove(l.path());
			}
		}
	}

	private void releaseFull() {
		if (fullId != null) minecraft.getTextureManager().release(fullId);
		fullId = null;
		fullPath = null;
	}

	@Override
	public void removed() {
		for (Identifier id : thumbs.values()) minecraft.getTextureManager().release(id);
		thumbs.clear();
		releaseFull();
	}

	// ---- layout / widgets

	@Override
	protected void init() {
		int cw = Math.max(2, Math.min(6, (width - 40) / 170));
		cols = cw;
		cellW = (width - 40) / cols - 6;
		thumbH = cellW * TH / TW;
		cellH = thumbH + 12;
		rows = Math.max(1, (height - 62) / (cellH + 6));
		perPage = cols * rows;
		gx = (width - (cols * (cellW + 6) - 6)) / 2;
		gy = 26;
		filter();

		if (view < 0) {
			addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose()).bounds(width - 66, 4, 60, 18).build());
			addRenderableWidget(Button.builder(Component.literal("Open folder"), b -> openFolder()).bounds(width - 150, 4, 80, 18).build());
			addRenderableWidget(Button.builder(Component.literal(favOnly ? "Favorites: on" : "Favorites: off"), b -> {
				favOnly = !favOnly;
				page = 0;
				rebuildWidgets();
			}).bounds(width - 262, 4, 108, 18).build());
			addRenderableWidget(Button.builder(Component.literal("<"), b -> {
				page--;
				filter();
			}).bounds(width / 2 - 50, height - 24, 40, 18).build());
			addRenderableWidget(Button.builder(Component.literal(">"), b -> {
				page++;
				filter();
			}).bounds(width / 2 + 10, height - 24, 40, 18).build());
		} else {
			int gap = 4, bw = Math.min(100, (width - 16 - gap * 4) / 5), bx = (width - (5 * bw + 4 * gap)) / 2, by = height - 24, by2 = by - 22;
			boolean fav = !shown.isEmpty() && favs.contains(shown.get(view).name());
			addRenderableWidget(Button.builder(Component.literal("< Prev"), b -> nav(-1)).bounds(bx, by, bw, 18).build());
			addRenderableWidget(Button.builder(Component.literal("Next >"), b -> nav(1)).bounds(bx + (bw + gap), by, bw, 18).build());
			addRenderableWidget(Button.builder(Component.literal(slide ? "Slideshow: on" : "Slideshow"), b -> {
				slide = !slide;
				slideAt = System.currentTimeMillis();
				rebuildWidgets();
			}).bounds(bx + (bw + gap) * 2, by, bw, 18).build());
			addRenderableWidget(Button.builder(Component.literal(fav ? "Unfavorite" : "Favorite"), b -> toggleFav()).bounds(bx + (bw + gap) * 3, by, bw, 18).build());
			addRenderableWidget(Button.builder(Component.literal("Back"), b -> closeView()).bounds(bx + (bw + gap) * 4, by, bw, 18).build());
			addRenderableWidget(Button.builder(Component.literal("Copy image"), b -> copyImage()).bounds(bx, by2, bw, 18).build());
			addRenderableWidget(Button.builder(Component.literal("Copy path"), b -> copyPath()).bounds(bx + (bw + gap), by2, bw, 18).build());
			addRenderableWidget(Button.builder(Component.literal("Open file"), b -> openFile()).bounds(bx + (bw + gap) * 2, by2, bw, 18).build());
			addRenderableWidget(Button.builder(Component.literal("Delete"), b -> delete()).bounds(bx + (bw + gap) * 3, by2, bw, 18).build());
		}
	}

	private void openView(int idx) {
		view = idx;
		releaseFull();
		requestFull(shown.get(idx).path());
		status = "";
		rebuildWidgets();
	}

	private void closeView() {
		view = -1;
		slide = false;
		releaseFull();
		page = Math.max(0, Math.min(page, Math.max(0, (shown.size() - 1) / perPage)));
		rebuildWidgets();
	}

	private void nav(int d) {
		if (shown.isEmpty()) return;
		view = Math.floorMod(view + d, shown.size());
		releaseFull();
		requestFull(shown.get(view).path());
		status = "";
		rebuildWidgets();
	}

	private void toggleFav() {
		if (view < 0 || view >= shown.size()) return;
		String n = shown.get(view).name();
		if (!favs.remove(n)) favs.add(n);
		saveFavs();
		rebuildWidgets();
	}

	private void copyPath() {
		if (view < 0 || view >= shown.size()) return;
		minecraft.keyboardHandler.setClipboard(shown.get(view).path().toString());
		status = "Path copied";
	}

	private void delete() {
		if (view < 0 || view >= shown.size()) return;
		long now = System.currentTimeMillis();
		if (now - deleteArm > 3000) {
			deleteArm = now;
			status = "Click Delete again within 3 seconds to confirm";
			return;
		}
		Shot s = shown.get(view);
		try {
			Files.deleteIfExists(s.path());
			favs.remove(s.name());
			saveFavs();
			Identifier t = thumbs.remove(s.path());
			if (t != null) minecraft.getTextureManager().release(t);
			all.remove(s);
			filter();
			if (shown.isEmpty()) {
				closeView();
			} else {
				view = Math.min(view, shown.size() - 1);
				releaseFull();
				requestFull(shown.get(view).path());
				rebuildWidgets();
			}
			status = "Deleted " + s.name();
		} catch (Exception e) {
			status = "Could not delete: " + e.getMessage();
		}
	}

	private static String[] opener(String target) {
		String os = System.getProperty("os.name", "").toLowerCase();
		return os.contains("win") ? new String[] {"explorer", target} : os.contains("mac") ? new String[] {"open", target} : new String[] {"xdg-open", target};
	}

	private void openFile() {
		if (view < 0 || view >= shown.size()) return;
		try {
			new ProcessBuilder(opener(shown.get(view).path().toString())).start();
		} catch (Exception e) {
			status = "Could not open the file: " + e.getMessage();
		}
	}

	/** Puts the picture itself on the clipboard using the system tools (xclip / wl-copy on Linux, osascript on macOS). */
	private void copyImage() {
		if (view < 0 || view >= shown.size()) return;
		Path p = shown.get(view).path();
		String os = System.getProperty("os.name", "").toLowerCase();
		ProcessBuilder pb;
		if (os.contains("mac")) {
			pb = new ProcessBuilder("osascript", "-e", "set the clipboard to (read (POSIX file \"" + p.toString().replace("\\", "\\\\").replace("\"", "\\\"") + "\") as \u00ABclass PNGf\u00BB)");
		} else if (os.contains("win")) {
			status = "Copy image is not supported on Windows yet. Use Open file, or Copy path.";
			return;
		} else if (System.getenv("WAYLAND_DISPLAY") != null) {
			pb = new ProcessBuilder("wl-copy", "--type", "image/png").redirectInput(p.toFile());
		} else {
			pb = new ProcessBuilder("xclip", "-selection", "clipboard", "-t", "image/png", "-i", p.toString());
		}
		status = "Copying image...";
		final ProcessBuilder run = pb;
		EX.submit(() -> {
			try {
				Process proc = run.start();
				if (!proc.waitFor(8, java.util.concurrent.TimeUnit.SECONDS)) {
					proc.destroyForcibly();
					status = "Copy timed out";
					return;
				}
				status = proc.exitValue() == 0 ? "Image copied" : "Could not copy the image";
			} catch (Exception e) {
				dev.hudedit.core.Log.debug("GalleryScreen.copyImage", e);
				status = "Needs xclip (sudo apt install xclip) or wl-clipboard on Linux";
			}
		});
	}

	private void openFolder() {
		try {
			new ProcessBuilder(opener(dir().toString())).start();
		} catch (Exception e) {
			status = "Could not open the folder: " + e.getMessage();
		}
	}

	// ---- input

	private int cellAt(double mx, double my) {
		if (view >= 0) return -1;
		for (int k = 0; k < perPage; k++) {
			int idx = page * perPage + k;
			if (idx >= shown.size()) break;
			int x = gx + (k % cols) * (cellW + 6), y = gy + (k / cols) * (cellH + 6);
			if (mx >= x && mx < x + cellW && my >= y && my < y + cellH) return idx;
		}
		return -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
		if (e.button() == 0) {
			int i = cellAt(e.x(), e.y());
			if (i >= 0) {
				openView(i);
				return true;
			}
		}
		return super.mouseClicked(e, dbl);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (view >= 0) {
			nav(sy > 0 ? -1 : 1);
		} else {
			page -= sy > 0 ? 1 : -1;
			filter();
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		int k = e.key();
		if (k == InputConstants.KEY_ESCAPE && view >= 0) {
			closeView();
			return true;
		}
		if (k == InputConstants.KEY_LEFT || k == InputConstants.KEY_PAGEUP) {
			if (view >= 0) nav(-1); else {
				page--;
				filter();
			}
			return true;
		}
		if (k == InputConstants.KEY_RIGHT || k == InputConstants.KEY_PAGEDOWN) {
			if (view >= 0) nav(1); else {
				page++;
				filter();
			}
			return true;
		}
		if (k == InputConstants.KEY_DELETE && view >= 0) {
			delete();
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}

	// ---- drawing

	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
		if (Theme.frosted()) super.renderBackground(g, mx, my, pt); // the game's menu blur
		Draw.screenBack(g, width, height);
		Draw.headerBar(g, width);
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		pump();
		if (slide && view >= 0 && !shown.isEmpty() && System.currentTimeMillis() - slideAt > 4000) {
			slideAt = System.currentTimeMillis();
			nav(1);
		}
		int pages = Math.max(1, (shown.size() + perPage - 1) / perPage);
		if (view < 0) {
			g.drawString(font, "Screenshots (" + shown.size() + ")" + (favOnly ? " - favorites" : ""), 8, 8, Theme.headText(), true);
			if (shown.isEmpty()) {
				g.drawString(font, favOnly ? "No favorites yet. Open a screenshot and press Favorite." : "No screenshots yet. Press F2 in game.", gx, gy + 6, 0xFFAAAAAA, true);
			}
			for (int k = 0; k < perPage; k++) {
				int idx = page * perPage + k;
				if (idx >= shown.size()) break;
				Shot s = shown.get(idx);
				int x = gx + (k % cols) * (cellW + 6), y = gy + (k / cols) * (cellH + 6);
				boolean hov = mx >= x && mx < x + cellW && my >= y && my < y + cellH;
				g.fill(x - 1, y - 1, x + cellW + 1, y + cellH + 1, hov ? Theme.accent() : 0x60FFFFFF);
				Identifier id = thumbs.get(s.path());
				if (id != null) {
					g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, 0f, 0f, cellW, thumbH, TW, TH, TW, TH);
				} else {
					g.fill(x, y, x + cellW, y + thumbH, 0xFF202028);
					g.drawString(font, failed.contains(s.path()) ? "unreadable" : "loading...", x + 6, y + thumbH / 2 - 4, 0xFF888888, false);
					requestThumb(s.path());
				}
				g.fill(x, y + thumbH, x + cellW, y + cellH, 0xFF15151A);
				String cap = s.name().replace(".png", "");
				while (cap.length() > 3 && font.width(cap) > cellW - 14) cap = cap.substring(0, cap.length() - 1);
				g.drawString(font, cap, x + 3, y + thumbH + 2, 0xFFCCCCCC, false);
				if (favs.contains(s.name())) g.drawString(font, "*", x + cellW - 8, y + thumbH + 2, 0xFFFFD84A, true);
			}
			String pg = (page + 1) + " / " + pages;
			g.drawString(font, pg, (width - font.width(pg)) / 2, height - 36, 0xFFAAAAAA, false);
		} else if (view < shown.size()) {
			Shot s = shown.get(view);
			g.drawString(font, s.name() + "   " + DATE.format(Instant.ofEpochMilli(s.time())) + (fullW > 0 && fullId != null ? "   " + fullW + " x " + fullH : "")
				+ "   (" + (view + 1) + " / " + shown.size() + ")", 8, 8, Theme.headText(), true);
			int ax = 12, ay = 30, aw = width - 24, ah = height - 84;
			if (fullId != null && fullPath != null && fullPath.equals(s.path())) {
				double sc = Math.min(aw / (double) fullW, ah / (double) fullH);
				int w = Math.max(1, (int) Math.round(fullW * sc)), h = Math.max(1, (int) Math.round(fullH * sc));
				int x = ax + (aw - w) / 2, y = ay + (ah - h) / 2;
				g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0x80FFFFFF);
				g.blit(RenderPipelines.GUI_TEXTURED, fullId, x, y, 0f, 0f, w, h, fullW, fullH, fullW, fullH);
			} else {
				g.drawString(font, failed.contains(s.path()) ? "Could not read this file" : "Loading...", ax + 4, ay + 4, 0xFF888888, true);
			}
		}
		if (!status.isEmpty()) g.drawString(font, status, 8, view >= 0 ? height - 58 : height - 36, 0xFFFFDD66, true);
	}
}
