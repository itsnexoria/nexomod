package dev.hudedit.modules;

import dev.hudedit.core.Draw;
import dev.hudedit.core.HudModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Frame-time bar graph: green under 60 FPS-worth of time, yellow under 30, red beyond. */
public final class FpsGraph extends HudModule {
	private static final int BARS = 60, H = 30;

	public FpsGraph() {
		super("fps_graph", "FPS graph", "Live frame-time graph (spikes show as tall red bars).", Anchor.TL, 4, 250, false);
	}

	@Override
	protected int contentW(Minecraft mc) {
		return BARS * 2;
	}

	@Override
	protected int contentH(Minecraft mc) {
		return H;
	}

	@Override
	protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
		float[] ms = FrameStats.recent(BARS);
		int a = Math.round(255 * alpha);
		for (int i = 0; i < ms.length; i++) {
			int h = Math.max(1, Math.min(H, Math.round(ms[i])));
			int c = ms[i] < 16.7f ? 0x55FF55 : ms[i] < 33.4f ? 0xFFFF55 : 0xFF5555;
			g.fill(x + i * 2, y + H - h, x + i * 2 + 2, y + H, (a << 24) | c);
		}
		Draw.outline(g, x - 1, y - 1, BARS * 2 + 2, H + 2, 0x66FFFFFF);
	}
}
