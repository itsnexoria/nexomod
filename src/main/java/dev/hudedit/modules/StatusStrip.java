package dev.hudedit.modules;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import dev.hudedit.core.ColorRule;
import dev.hudedit.core.Glyphs;
import dev.hudedit.core.HudModule;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec3;

/** Ping, FPS, clock and memory (and more) in one compact line: icon + value, icon + value... */
public final class StatusStrip extends HudModule {
	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

	private final Setting.Bool showPing = add(new Setting.Bool("ping", "Show ping", true));
	private final Setting.Bool showFps = add(new Setting.Bool("fps", "Show FPS", true));
	private final Setting.Bool showClock = add(new Setting.Bool("clock", "Show clock", true));
	private final Setting.Bool showMem = add(new Setting.Bool("memory", "Show memory", true));
	private final Setting.Bool showSpeed = add(new Setting.Bool("speed", "Show speed", false));
	private final Setting.Bool byValue = add(new Setting.Bool("byValue", "Colour by value (FPS, ping, memory)", true));
	private final Setting.Bool outline = add(new Setting.Bool("iconOutline", "Icon outline", false));
	private final Setting.Num gap = add(new Setting.Num("gap", "Gap between items", 6f, 2f, 16f, 1f));

	private record Seg(String glyph, String text, int tint) {
	}

	private List<Seg> cache = List.of();
	private int cacheFrame = -1;
	private long cacheAt;

	public StatusStrip() {
		super("status_strip", "Status strip", "Ping, FPS, clock and memory in one compact line of icons.", Anchor.TL, 4, 4, false);
	}

	private int latency(Minecraft mc) {
		if (mc.player == null || mc.getConnection() == null) return -1;
		var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
		return info == null ? -1 : info.getLatency();
	}

	private List<Seg> build(Minecraft mc) {
		long now = System.currentTimeMillis();
		if (cacheFrame == LazyHud.frame || now - cacheAt < 250) return cache;
		List<Seg> out = new ArrayList<>();
		boolean rules = byValue.value;
		if (showPing.value) {
			int ms = latency(mc);
			out.add(new Seg("ping", ms < 0 ? "-" : ms + "ms", rules && ms >= 0 ? ColorRule.tint(2, 100, 200, ms) : 0));
		}
		if (showFps.value) {
			int f = mc.getFps();
			out.add(new Seg("fps", String.valueOf(f), rules ? ColorRule.tint(1, 60, 30, f) : 0));
		}
		if (showClock.value) out.add(new Seg("clock", LocalTime.now().format(CLOCK), 0));
		if (showMem.value) {
			Runtime r = Runtime.getRuntime();
			long used = (r.totalMemory() - r.freeMemory()) / 1048576, max = Math.max(1, r.maxMemory() / 1048576);
			float pct = used * 100f / max;
			out.add(new Seg("memory", used + "M", rules ? ColorRule.tint(2, 85, 95, pct) : 0));
		}
		if (showSpeed.value && mc.player != null) {
			Vec3 v = mc.player.getDeltaMovement();
			out.add(new Seg("speed", dev.hudedit.core.Fmt.f1(Math.hypot(v.x, v.z) * 20), 0));
		}
		cache = out;
		cacheFrame = LazyHud.frame;
		cacheAt = now;
		return out;
	}

	private List<Seg> segs(Minecraft mc) {
		List<Seg> l = build(mc);
		return l.isEmpty() ? List.of(new Seg("ping", "42ms", 0), new Seg("fps", "144", 0)) : l;
	}

	@Override
	protected int contentW(Minecraft mc) {
		int w = 0, n = 0;
		for (Seg s : segs(mc)) {
			w += 11 + mc.font.width(s.text());
			n++;
		}
		return w + Math.max(0, n - 1) * Math.round(gap.value);
	}

	@Override
	protected int contentH(Minecraft mc) {
		return 9;
	}

	@Override
	protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
		int cx = x;
		for (Seg s : segs(mc)) {
			if (alpha > 0.3f) Glyphs.draw(g, s.glyph(), cx, y, mc, s.tint() != 0 ? s.tint() : -1, outline.value);
			tint = s.tint();
			text(g, mc, s.text(), cx + 11, y + 1);
			tint = 0;
			cx += 11 + mc.font.width(s.text()) + Math.round(gap.value);
		}
	}
}
