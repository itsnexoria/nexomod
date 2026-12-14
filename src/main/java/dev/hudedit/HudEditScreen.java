package dev.hudedit;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class HudEditScreen extends Screen {
	private HudItem dragging;
	private int startDx, startDy;
	private double accX, accY;
	private double lastMx, lastMy;

	public HudEditScreen() {
		super(Component.literal("HUD Editor"));
	}

	@Override
	protected void init() {
		int cy = height / 2 + 24;
		addRenderableWidget(Button.builder(Component.literal("Reset all"), b -> HudConfig.resetAll())
			.bounds(width / 2 - 105, cy, 100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
			.bounds(width / 2 + 5, cy, 100, 20).build());
	}

	@Override
	public void removed() {
		HudConfig.save();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
		g.fill(0, 0, width, height, 0x55000000);
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		lastMx = mx;
		lastMy = my;
		HudItem hovered = hit(mx, my);

		for (HudItem item : HudItems.ALL) {
			HudItem.Rect r = rect(item);
			HudConfig.Entry e = HudConfig.get(item);
			int color = !e.visible ? 0x88FF5555
				: item == dragging ? 0xFF55FF55
				: item == hovered ? 0xFFFFFF55
				: 0x99FFFFFF;
			outline(g, r, color);
			if (item == hovered || item == dragging) {
				String s = item.label + (e.visible ? "" : " (hidden)") + "  x" + dev.hudedit.core.Fmt.f1(e.scale);
				int ty = r.y() >= 12 ? r.y() - 11 : r.y() + r.h() + 3;
				g.drawString(font, s, r.x(), ty, color, true);
			}
		}

		String help = "Drag: move   Scroll: resize   Right-click: show/hide   R: reset hovered";
		g.drawString(font, help, (width - font.width(help)) / 2, height / 2 + 4, 0xFFCCCCCC, true);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true;
		HudItem hit = hit(event.x(), event.y());
		if (hit == null) return false;
		HudConfig.Entry e = HudConfig.get(hit);
		if (event.button() == 0) {
			dragging = hit;
			startDx = e.dx;
			startDy = e.dy;
			accX = 0;
			accY = 0;
			return true;
		}
		if (event.button() == 1) {
			e.visible = !e.visible;
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (dragging != null && event.button() == 0) {
			accX += dragX;
			accY += dragY;
			HudItem.Rect r = defaultRect(dragging);
			HudConfig.Entry e = HudConfig.get(dragging);
			e.dx = startDx + (int) Math.round(accX);
			e.dy = startDy + (int) Math.round(accY);
			clamp(r, e);
			return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = null;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		HudItem hit = hit(mx, my);
		if (hit == null || scrollY == 0) return super.mouseScrolled(mx, my, scrollX, scrollY);
		HudConfig.Entry e = HudConfig.get(hit);
		float s = e.scale + (scrollY > 0 ? 0.1f : -0.1f);
		e.scale = Math.round(Math.min(3f, Math.max(0.5f, s)) * 10f) / 10f;
		clamp(defaultRect(hit), e);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_R) {
			HudItem hit = hit(lastMx, lastMy);
			if (hit != null) {
				HudConfig.reset(hit);
				return true;
			}
		}
		return super.keyPressed(event);
	}

	private HudItem.Rect defaultRect(HudItem item) {
		return item.bounds.get(width, height, Minecraft.getInstance());
	}

	/** Current on-screen rect (default + offset + scale). */
	private HudItem.Rect rect(HudItem item) {
		HudItem.Rect r = defaultRect(item);
		HudConfig.Entry e = HudConfig.get(item);
		return new HudItem.Rect(r.x() + e.dx, r.y() + e.dy, Math.round(r.w() * e.scale), Math.round(r.h() * e.scale));
	}

	private HudItem hit(double mx, double my) {
		for (int i = HudItems.ALL.size() - 1; i >= 0; i--) {
			HudItem item = HudItems.ALL.get(i);
			if (rect(item).contains(mx, my)) return item;
		}
		return null;
	}

	/** Keep the element fully on screen. */
	private void clamp(HudItem.Rect def, HudConfig.Entry e) {
		int w = Math.round(def.w() * e.scale);
		int h = Math.round(def.h() * e.scale);
		int nx = Math.min(Math.max(def.x() + e.dx, 0), Math.max(0, width - w));
		int ny = Math.min(Math.max(def.y() + e.dy, 0), Math.max(0, height - h));
		e.dx = nx - def.x();
		e.dy = ny - def.y();
	}

	private static void outline(GuiGraphics g, HudItem.Rect r, int c) {
		g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + 1, c);
		g.fill(r.x(), r.y() + r.h() - 1, r.x() + r.w(), r.y() + r.h(), c);
		g.fill(r.x(), r.y(), r.x() + 1, r.y() + r.h(), c);
		g.fill(r.x() + r.w() - 1, r.y(), r.x() + r.w(), r.y() + r.h(), c);
	}
}
