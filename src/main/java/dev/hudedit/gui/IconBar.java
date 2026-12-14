package dev.hudedit.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import dev.hudedit.core.Draw;
import dev.hudedit.core.Icons;
import dev.hudedit.core.Theme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The row of small item-icon buttons at the bottom of the menu: drawing, hover tooltip and clicks. */
final class IconBar {
	private record Btn(int x, int y, int w, int h, ItemStack icon, Supplier<String> tip, Supplier<String> badge, BooleanSupplier on, Runnable act) {}

	private final List<Btn> btns = new ArrayList<>();
	/** Tooltip of the button under the mouse after the last draw, or null. */
	String hoverTip;

	void clear() {
		btns.clear();
	}

	void add(int x, int y, int w, int h, Item icon, Supplier<String> tip, Supplier<String> badge, BooleanSupplier on, Runnable act) {
		btns.add(new Btn(x, y, w, h, new ItemStack(icon), tip, badge, on, act));
	}

	void draw(GuiGraphics g, Font font, int mx, int my) {
		hoverTip = null;
		for (Btn b : btns) {
			boolean hov = mx >= b.x() && mx < b.x() + b.w() && my >= b.y() && my < b.y() + b.h();
			boolean on = b.on().getAsBoolean();
			if (Theme.frosted() && (hov || on)) Draw.glow(g, b.x(), b.y(), b.x() + b.w(), b.y() + b.h(), 2, Theme.accent(), hov ? 0.9f : 0.4f);
			Draw.rounded(g, b.x(), b.y(), b.x() + b.w(), b.y() + b.h(), 2, hov ? Theme.rowHover() : Theme.row());
			if (Theme.frosted()) Draw.glassFinish(g, b.x(), b.y(), b.x() + b.w(), b.y() + b.h(), 2, 0.6f);
			g.fill(b.x() + 2, b.y() + b.h() - 2, b.x() + b.w() - 2, b.y() + b.h(), on ? Theme.accent() : 0xFF553333);
			boolean big = b.w() >= 24;
			int isz = big ? 16 : 13;
			Icons.draw(g, b.icon(), b.x() + (b.w() - isz) / 2, b.y() + (b.h() - 2 - isz) / 2, big ? 1.0f : 0.8f);
			if (!on) g.fill(b.x(), b.y(), b.x() + b.w(), b.y() + b.h(), 0x88000000);
			String bd = b.badge().get();
			if (!bd.isEmpty()) g.drawString(font, bd, b.x() + b.w() - font.width(bd) - 2, b.y() + b.h() - 11, 0xFFFFFFFF, true);
			if (hov) hoverTip = b.tip().get();
		}
	}

	/** Runs the button under the mouse. @return true when one was hit */
	boolean click(double mx, double my) {
		for (Btn b : btns) {
			if (mx >= b.x() && mx < b.x() + b.w() && my >= b.y() && my < b.y() + b.h()) {
				Theme.play(1.0f);
				b.act().run();
				return true;
			}
		}
		return false;
	}
}
