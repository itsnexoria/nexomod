package dev.hudedit.modules;

import java.util.List;

import dev.hudedit.core.HudModule;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Fading toast-style notifications. */
public final class NotifyHud extends HudModule {
	public final Setting.Bool food = add(new Setting.Bool("food", "Low hunger", true));
	public final Setting.Bool durability = add(new Setting.Bool("durability", "Low durability", true));
	public final Setting.Bool waypoints = add(new Setting.Bool("waypoints", "Waypoint reached", true));

	private static final long LIFE = 3500, FADE = 600;

	public NotifyHud() {
		super("notifications", "Notifications", "Popups for module toggles, low hunger/durability and waypoints.",
			Anchor.T, 0, 28, false);
	}

	private void prune() {
		long now = System.currentTimeMillis();
		Toasts.QUEUE.removeIf(e -> now - e.born() > LIFE);
	}

	@Override
	public void render(GuiGraphics g) {
		prune();
		if (idle() || Toasts.QUEUE.isEmpty()) return;
		super.render(g);
	}

	private List<Toasts.Entry> entries() {
		return Toasts.QUEUE.isEmpty() ? List.of(new Toasts.Entry("Notification", System.currentTimeMillis())) : Toasts.QUEUE;
	}

	@Override
	protected int contentW(Minecraft mc) {
		int w = 0;
		for (Toasts.Entry e : entries()) w = Math.max(w, mc.font.width(e.text()));
		return w;
	}

	@Override
	protected int contentH(Minecraft mc) {
		return entries().size() * 10 - 1;
	}

	@Override
	protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
		long now = System.currentTimeMillis();
		int i = 0;
		for (Toasts.Entry e : entries()) {
			long age = now - e.born();
			int a = age > LIFE - FADE ? (int) (255 * Math.max(0, (LIFE - age) / (float) FADE)) : 255;
			if (a > 8) g.drawString(mc.font, e.text(), x, y + 10 * i, (a << 24) | textColor.rgb, shadow.value);
			i++;
		}
	}
}
