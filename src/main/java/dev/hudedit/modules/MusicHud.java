package dev.hudedit.modules;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

import com.mojang.blaze3d.platform.NativeImage;

import dev.hudedit.core.Draw;
import dev.hudedit.core.HudModule.Anchor;
import dev.hudedit.core.Setting;
import dev.hudedit.core.TextHud;
import dev.hudedit.core.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * Now-playing widget for Spotify (or any media player that supports MPRIS, e.g. YouTube Music in the browser).
 * Linux only: it asks the "playerctl" tool (sudo apt install playerctl) about the current song every 2 seconds
 * on a background thread, so the game never waits for it. The album picture comes from the player's own art URL
 * (a web address or a local file) and is fetched once per song, also off the game thread.
 */
public final class MusicHud {
	private static final boolean LINUX = System.getProperty("os.name", "").toLowerCase().contains("linux");
	private static final String PLAYER = "--player=spotify,%any";

	private static final int MAX_ART_BYTES = 4 * 1024 * 1024;

	private static volatile String[] state; // status, artist, title
	private static volatile String artWanted = ""; // art URL of the current song
	private static volatile byte[] artPending; // downloaded picture waiting for the game thread to turn it into a texture
	private static volatile String artPendingUrl = "";
	private static volatile boolean artBusy;
	private static volatile int artPendingRgb = -1; // dominant colour of the pending picture
	/** Dominant colour of the current picture (0xRRGGBB), or -1 when there is none. */
	private static int artRgb = -1;
	private static volatile String playerName = "";
	private static volatile boolean scrollOn = true;
	private static volatile int winPx = 150;
	private static volatile boolean showPlayer;
	private static String artLoadedUrl = "";
	private static Identifier artId;
	private static int artW, artH, artCounter;
	private static volatile long posSec, lenSec, polledAt;
	private static volatile boolean missing, busy;
	private static int ticks = 39;

	private static String fmt(long sec) {
		sec = Math.max(0, sec);
		return dev.hudedit.core.Fmt.mmss(sec);
	}

	private static void poll() {
		if (!LINUX || busy || ++ticks % 40 != 0) return;
		busy = true;
		Thread t = new Thread(() -> {
			try {
				Process p = new ProcessBuilder("playerctl", PLAYER, "metadata", "--format",
					"{{status}}|||{{artist}}|||{{title}}|||{{position}}|||{{mpris:length}}|||{{mpris:artUrl}}|||{{playerName}}").redirectErrorStream(true).start();
				if (!p.waitFor(2, TimeUnit.SECONDS)) {
					p.destroyForcibly();
					state = null;
					return;
				}
				String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
				missing = false;
				String[] a = out.split("\\|\\|\\|", -1);
				if (a.length < 5) {
					state = null;
					return;
				}
				state = new String[] {a[0], a[1], a[2]};
				artWanted = a.length > 5 ? a[5].trim() : "";
				playerName = a.length > 6 ? a[6].trim() : "";
				posSec = parse(a[3]) / 1_000_000L;
				lenSec = parse(a[4]) / 1_000_000L;
				polledAt = System.currentTimeMillis();
			} catch (java.io.IOException e) {
				missing = true; // playerctl is not installed
			} catch (Throwable e) {
				dev.hudedit.core.Log.debug("MusicHud.poll", e);
				state = null;
			} finally {
				busy = false;
			}
		}, "hudedit-music");
		t.setDaemon(true);
		t.start();
	}

	private static long parse(String s) {
		try {
			return Long.parseLong(s.trim());
		} catch (Exception e) {
			dev.hudedit.core.Log.debug("MusicHud.parse", e);
			return 0;
		}
	}

	// ---- album art

	/** Game thread: starts a download when the song's picture changed, and turns a finished one into a texture. */
	private static void artTick(boolean show, boolean web) {
		Minecraft mc = Minecraft.getInstance();
		byte[] ready = artPending;
		if (ready != null) {
			artPending = null;
			artLoadedUrl = artPendingUrl;
			releaseArt(mc);
			artRgb = artPendingRgb;
			if (ready.length > 0) uploadArt(mc, ready);
		}
		String want = show && state != null ? artWanted : "";
		if (want.isEmpty()) {
			if (artId != null) releaseArt(mc);
			artLoadedUrl = "";
			artRgb = -1;
			return;
		}
		if (!want.equals(artLoadedUrl) && !artBusy) {
			artBusy = true;
			Thread t = new Thread(() -> {
				try {
					byte[] b = loadArt(want, web);
					artPendingUrl = want;
					artPendingRgb = b == null ? -1 : dominant(b);
					artPending = b == null ? new byte[0] : b;
				} catch (Throwable e) {
					dev.hudedit.core.Log.debug("MusicHud.art", e);
					artPendingUrl = want;
					artPendingRgb = -1;
					artPending = new byte[0]; // do not retry the same address over and over
				} finally {
					artBusy = false;
				}
			}, "hudedit-music-art");
			t.setDaemon(true);
			t.start();
		}
	}

	/**
	 * The colour that stands out in a picture: an average that counts saturated pixels much more than grey ones, then lifted to a
	 * minimum brightness so it still shows on a dark HUD. Returns 0xRRGGBB, or -1 when the picture cannot be read.
	 */
	static int dominant(byte[] bytes) {
		try {
			java.awt.image.BufferedImage bi = javax.imageio.ImageIO.read(new ByteArrayInputStream(bytes));
			if (bi == null) return -1;
			int step = Math.max(1, Math.min(bi.getWidth(), bi.getHeight()) / 24);
			double r = 0, g = 0, b = 0, wsum = 0;
			for (int y = 0; y < bi.getHeight(); y += step) {
				for (int x = 0; x < bi.getWidth(); x += step) {
					int p = bi.getRGB(x, y);
					int pr = p >> 16 & 255, pg = p >> 8 & 255, pb = p & 255;
					int mx = Math.max(pr, Math.max(pg, pb)), mn = Math.min(pr, Math.min(pg, pb));
					double sat = mx == 0 ? 0 : (mx - mn) / (double) mx;
					double w = 0.05 + sat * sat * 3 + (mx > 40 ? 0.2 : 0);
					r += pr * w;
					g += pg * w;
					b += pb * w;
					wsum += w;
				}
			}
			if (wsum <= 0) return -1;
			r /= wsum;
			g /= wsum;
			b /= wsum;
			double mx = Math.max(r, Math.max(g, b));
			if (mx < 1) return -1;
			double lift = mx < 170 ? 170 / mx : 1; // keep it bright enough to see
			return (int) Math.min(255, r * lift) << 16 | (int) Math.min(255, g * lift) << 8 | (int) Math.min(255, b * lift);
		} catch (Throwable e) {
			dev.hudedit.core.Log.debug("MusicHud.dominant", e);
			return -1;
		}
	}

	/** A window of at most px pixels over the text; a long text scrolls through it (a pause at each end), a short one stays put. */
	private static String marquee(Minecraft mc, String text, int px) {
		if (!scrollOn || mc.font.width(text) <= px) return mc.font.width(text) <= px ? text : mc.font.plainSubstrByWidth(text, px - mc.font.width("...")) + "...";
		String loop = text + "     ";
		long t = System.currentTimeMillis() / 180;
		int n = loop.length();
		int start = (int) (t % (n + 10));
		start = Math.max(0, Math.min(n - 1, start - 5)); // hold the beginning for about a second
		String rotated = loop.substring(start) + loop.substring(0, start);
		return mc.font.plainSubstrByWidth(rotated, px);
	}

	private static byte[] loadArt(String url, boolean web) throws Exception {
		if (url.startsWith("file:")) {
			Path p = Path.of(URI.create(url));
			String n = p.getFileName() == null ? "" : p.getFileName().toString().toLowerCase();
			boolean image = n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".webp") || n.isEmpty() || !n.contains(".");
			if (!image || !Files.isRegularFile(p) || Files.size(p) > MAX_ART_BYTES) return null;
			return Files.readAllBytes(p);
		}
		if (!web || !url.startsWith("https://")) return null;
		HttpClient c = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).followRedirects(HttpClient.Redirect.NORMAL).build();
		HttpResponse<java.io.InputStream> r = c.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(5)).GET().build(),
			HttpResponse.BodyHandlers.ofInputStream());
		if (r.statusCode() != 200) return null;
		try (java.io.InputStream in = r.body()) {
			byte[] b = in.readNBytes(MAX_ART_BYTES + 1);
			return b.length > MAX_ART_BYTES ? null : b;
		}
	}

	private static void uploadArt(Minecraft mc, byte[] bytes) {
		try {
			NativeImage img;
			try {
				img = NativeImage.read(new ByteArrayInputStream(bytes));
			} catch (Exception notReadable) { // some formats (JPEG from Spotify) need converting to PNG first
				dev.hudedit.core.Log.debug("MusicHud.uploadArt direct read", notReadable);
				java.awt.image.BufferedImage bi = javax.imageio.ImageIO.read(new ByteArrayInputStream(bytes));
				if (bi == null) return;
				ByteArrayOutputStream png = new ByteArrayOutputStream();
				javax.imageio.ImageIO.write(bi, "png", png);
				img = NativeImage.read(new ByteArrayInputStream(png.toByteArray()));
			}
			Identifier id = Identifier.fromNamespaceAndPath("hudedit", "music/art" + artCounter++);
			artW = img.getWidth();
			artH = img.getHeight();
			mc.getTextureManager().register(id, new DynamicTexture(id::toString, img));
			artId = id;
		} catch (Throwable e) {
			dev.hudedit.core.Log.debug("MusicHud.uploadArt", e);
			artId = null;
		}
	}

	private static void releaseArt(Minecraft mc) {
		if (artId != null) mc.getTextureManager().release(artId);
		artId = null;
	}

	private static long position() {
		boolean playing = state != null && "Playing".equals(state[0]);
		long pos = posSec + (playing ? (System.currentTimeMillis() - polledAt) / 1000 : 0);
		return lenSec > 0 ? Math.min(pos, lenSec) : pos;
	}

	/** play-pause, next or previous. */
	public static void control(String what) {
		if (!LINUX) return;
		Thread t = new Thread(() -> {
			try {
				new ProcessBuilder("playerctl", PLAYER, what).redirectErrorStream(true).start().waitFor(2, TimeUnit.SECONDS);
			} catch (Throwable quiet) {
				dev.hudedit.core.Log.debug("MusicHud.control", quiet);
			}
		}, "hudedit-music-ctl");
		t.setDaemon(true);
		t.start();
	}

	public static TextHud widget() {
		return new TextHud("music", "Now playing", "Shows the song playing in Spotify or any MPRIS player, with its album art (Linux, needs playerctl).",
			Anchor.TL, 4, 185, false, "> Song title - Artist  1:23 / 3:45", mc -> {
				if (!LINUX) return List.of("Music widget needs Linux + playerctl");
				if (missing) return List.of("Install playerctl: sudo apt install playerctl");
				String[] s = state;
				if (s == null || s[0].equals("Stopped")) return List.of();
				boolean playing = s[0].equals("Playing");
				long pos = position();
				String time = fmt(pos) + (lenSec > 0 ? " / " + fmt(lenSec) : "");
				String who = showPlayer && !playerName.isEmpty() ? "  " + playerName : "";
				return List.of((playing ? "> " : "|| ") + marquee(mc, s[2], winPx), marquee(mc, s[1], Math.max(40, winPx - mc.font.width(time + who) - 8)) + "  " + time + who);
			}) {
			private final Setting.Bool art = add(new Setting.Bool("art", "Show album art", true));
			private final Setting.Num artSize = add(new Setting.Num("artsize", "Album art size", 36f, 20f, 80f, 2f));
			private final Setting.Bool web = add(new Setting.Bool("artweb", "Download the picture from the web (the URL your player gives)", true));
			private final Setting.Bool bar = add(new Setting.Bool("bar", "Progress bar", true));
			private final Setting.Bool artColor = add(new Setting.Bool("artcolor", "Colour bar and glow from the album art", true));
			private final Setting.Bool glow = add(new Setting.Bool("glow", "Glow behind the album art", true));
			private final Setting.Bool eq = add(new Setting.Bool("eq", "Animated bars on the art while playing", true));
			private final Setting.Bool scroll = add(new Setting.Bool("scroll", "Scroll long titles", true));
			private final Setting.Num textWidth = add(new Setting.Num("textwidth", "Text width (pixels)", 150f, 90f, 300f, 10f));
			private final Setting.Bool player = add(new Setting.Bool("player", "Show the player's name", false));

			private int tint() {
				return artColor.value && artRgb >= 0 ? artRgb : Theme.accent() & 0xFFFFFF;
			}

			private boolean hasArt() {
				return art.value && artId != null && state != null;
			}

			private boolean hasBar() {
				return bar.value && state != null && lenSec > 0;
			}

			private net.minecraft.client.KeyMapping kPrev, kPlay, kNext;

			@Override
			public void registerKeys(net.minecraft.client.KeyMapping.Category c) {
				kPrev = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(new net.minecraft.client.KeyMapping(
					"key.hudedit.music_prev", com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM, -1, c));
				kPlay = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(new net.minecraft.client.KeyMapping(
					"key.hudedit.music_play", com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM, -1, c));
				kNext = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(new net.minecraft.client.KeyMapping(
					"key.hudedit.music_next", com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM, -1, c));
			}

			@Override
			public void tick() {
				while (kPrev != null && kPrev.consumeClick()) control("previous");
				while (kPlay != null && kPlay.consumeClick()) control("play-pause");
				while (kNext != null && kNext.consumeClick()) control("next");
				scrollOn = scroll.value;
				winPx = textWidth.i();
				showPlayer = player.value;
				poll();
				artTick(art.value, web.value);
			}

			@Override
			protected int contentW(Minecraft mc) {
				int w = state != null && scroll.value ? Math.max(super.contentW(mc), textWidth.i()) : super.contentW(mc);
				return hasArt() ? w + artSize.i() + 6 : w;
			}

			@Override
			protected int contentH(Minecraft mc) {
				int h = super.contentH(mc) + (hasBar() ? 5 : 0);
				return hasArt() ? Math.max(h, artSize.i()) : h;
			}

			@Override
			protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
				int off = 0, total = contentH(mc), textH = super.contentH(mc) + (hasBar() ? 5 : 0);
				if (hasArt()) {
					int sz = artSize.i();
					int side = Math.min(artW, artH);
					int u = (artW - side) / 2, v = (artH - side) / 2; // centre square of the picture
					if (glow.value) Draw.glow(g, x, y, x + sz, y + sz, 2, tint(), 1.3f);
					Draw.rounded(g, x - 1, y - 1, x + sz + 1, y + sz + 1, 2, 0x99000000);
					g.blit(RenderPipelines.GUI_TEXTURED, artId, x, y, (float) u, (float) v, sz, sz, side, side, artW, artH);
					if (eq.value && "Playing".equals(state[0])) { // three bars that bounce, in the corner of the picture
						double t = System.currentTimeMillis() / 1000.0;
						Draw.rounded(g, x + 2, y + sz - 14, x + 13, y + sz - 2, 2, 0x99000000);
						for (int i = 0; i < 3; i++) {
							int h = 2 + (int) Math.round(7 * Math.abs(Math.sin(t * 3.1 + i * 1.9)));
							g.fill(x + 4 + i * 3, y + sz - 4 - h, x + 6 + i * 3, y + sz - 4, 0xFF000000 | tint());
						}
					}
					off = sz + 6;
				}
				int ty = y + Math.max(0, (total - textH) / 2);
				super.renderContent(g, mc, x + off, ty);
				if (hasBar()) {
					int bw = Math.max(20, super.contentW(mc)), by = ty + super.contentH(mc) + 2;
					g.fill(x + off, by, x + off + bw, by + 2, 0x66FFFFFF);
					int done = Math.round(bw * Math.min(1f, position() / (float) lenSec));
					g.fill(x + off, by, x + off + done, by + 2, 0xFF000000 | tint());
					g.fill(x + off + Math.max(0, done - 1), by - 1, x + off + done + 1, by + 3, 0xFFFFFFFF); // the playhead
				}
			}

			@Override
			public void onDisable() {
				releaseArt(Minecraft.getInstance());
				artLoadedUrl = "";
			}
		};
	}

	private MusicHud() {}
}
