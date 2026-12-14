package dev.hudedit.modules;

import dev.hudedit.core.HudModule;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Weapon cooldown bar: hit when it is full for max damage. */
public final class AttackBar extends HudModule {
	private final Setting.Bool hideFull = add(new Setting.Bool("hidefull", "Hide when ready", false));
	private final Setting.Num width = add(new Setting.Num("width", "Bar width", 60, 30, 150, 10));

	public AttackBar() {
		super("atk_bar", "Attack cooldown", "Weapon cooldown bar for perfect-damage hits.", Anchor.B, 0, -60, false);
		background.value = false;
	}

	@Override
	public void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || idle()) return;
		if (hideFull.value && mc.player.getAttackStrengthScale(0f) >= 1f) return;
		super.render(g);
	}

	@Override
	protected int contentW(Minecraft mc) {
		return width.i();
	}

	@Override
	protected int contentH(Minecraft mc) {
		return 5;
	}

	@Override
	protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
		float f = mc.player == null ? 1f : Math.min(1f, mc.player.getAttackStrengthScale(0f));
		int a = Math.round(255 * alpha), w = width.i();
		int col = f >= 1f ? 0xFF55FF55 : 0xFFFFAA00;
		g.fill(x, y, x + w, y + 5, ((a * 0x66 / 255) << 24));
		g.fill(x, y, x + Math.round(w * f), y + 5, (a << 24) | (col & 0xFFFFFF));
	}
}
