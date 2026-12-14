package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import dev.hudedit.core.HudModule;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;

/** Other players in range, nearest first. */
public final class NearbyPlayers extends HudModule {
	private final Setting.Num range = add(new Setting.Num("range", "Range (blocks)", 64, 16, 256, 16));
	private final Setting.Num count = add(new Setting.Num("count", "Max players", 5, 1, 10, 1));
	private final Setting.Bool health = add(new Setting.Bool("health", "Show health", true));

	public NearbyPlayers() {
		super("nearby_players", "Nearby players", "Players around you with distance and health.",
			Anchor.TL, 4, 180, false);
	}

	private List<String> cache = new ArrayList<>();
	private long cacheFrame = Long.MIN_VALUE / 2;

	/** The list is rebuilt only every 3rd frame; it was being rebuilt and sorted 4 times per frame. */
	private List<String> lines(Minecraft mc) {
		if (mc.level == null || mc.player == null) return new ArrayList<>();
		long f = LazyHud.frame;
		if (f - cacheFrame < 3 && f >= cacheFrame) return cache;
		cacheFrame = f;
		cache = build(mc);
		return cache;
	}

	private List<String> build(Minecraft mc) {
		List<String> out = new ArrayList<>();
		List<AbstractClientPlayer> ps = new ArrayList<>();
		for (AbstractClientPlayer o : mc.level.players()) {
			if (o != mc.player && mc.player.distanceTo(o) <= range.value) ps.add(o);
		}
		ps.sort(Comparator.comparingDouble(o -> mc.player.distanceTo(o)));
		for (int i = 0; i < Math.min(count.i(), ps.size()); i++) {
			AbstractClientPlayer o = ps.get(i);
			String s = PlayerTags.marker(o.getName().getString()) + o.getName().getString() + " " + Math.round(mc.player.distanceTo(o)) + "m";
			if (health.value) s += " " + dev.hudedit.core.Fmt.f1(o.getHealth());
			out.add(s);
		}
		return out;
	}

	private List<String> linesOrSample(Minecraft mc) {
		List<String> l = lines(mc);
		return l.isEmpty() ? List.of("Player 12m 20.0") : l;
	}

	@Override
	public void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || idle() || lines(mc).isEmpty()) return;
		super.render(g);
	}

	@Override
	protected int contentW(Minecraft mc) {
		int w = 0;
		for (String s : linesOrSample(mc)) w = Math.max(w, mc.font.width(s));
		return w;
	}

	@Override
	protected int contentH(Minecraft mc) {
		return linesOrSample(mc).size() * 10 - 1;
	}

	@Override
	protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
		int i = 0;
		int a = Math.max(5, Math.round(255 * alpha));
		for (String s : linesOrSample(mc)) {
			int yy = y + 10 * i++;
			if (s.startsWith("[E]")) g.drawString(mc.font, s, x, yy, (a << 24) | 0xFF5555, true);
			else if (s.startsWith("[F]")) g.drawString(mc.font, s, x, yy, (a << 24) | 0x55FF55, true);
			else text(g, mc, s, x, yy);
		}
	}
}
