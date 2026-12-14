package dev.hudedit;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

final class HudRenderer {
	static void renderVanilla(HudItem item, HudElement original, GuiGraphics g, DeltaTracker dt) {
		HudConfig.Entry e = HudConfig.get(item);
		if (!e.visible) return;
		if (e.isDefault()) {
			original.render(g, dt);
			return;
		}
		HudItem.Rect r = item.bounds.get(g.guiWidth(), g.guiHeight(), Minecraft.getInstance());
		begin(g, r, e);
		original.render(g, dt);
		g.pose().popMatrix();
	}

	static void renderCustom(HudItem item, GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		HudConfig.Entry e = HudConfig.get(item);
		if (!e.visible || mc.player == null || mc.options.hideGui) return;
		HudItem.Rect r = item.bounds.get(g.guiWidth(), g.guiHeight(), mc);
		begin(g, r, e);
		g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), 0x80000000);
		g.drawString(mc.font, item.text.get(), r.x() + 3, r.y() + 2, 0xFFFFFFFF, true);
		g.pose().popMatrix();
	}

	/** Moves/scales around the element's default top-left corner. Caller must popMatrix(). */
	private static void begin(GuiGraphics g, HudItem.Rect r, HudConfig.Entry e) {
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(r.x() + e.dx, r.y() + e.dy);
		pose.scale(e.scale, e.scale);
		pose.translate(-r.x(), -r.y());
	}

	private HudRenderer() {}
}
