package dev.hudedit.modules;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;

/** Pulsing red screen-edge warning when health is low. */
public final class LowHealth extends Module {
	private final Setting.Num hearts = add(new Setting.Num("hearts", "Warn at (hearts)", 4, 1, 10, 1));
	private final Setting.Num strength = add(new Setting.Num("strength", "Strength %", 60, 10, 100, 10));

	public LowHealth() {
		super("lowhealth", "Low health warning", "Pulsing red edges when your health is low.", Category.HUD, false);
	}

	public void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.options.hideGui || p.isCreative() || p.isSpectator()) return;
		float hp = p.getHealth();
		if (hp <= 0 || hp > hearts.i() * 2) return;
		double pulse = 0.65 + 0.35 * Math.sin(System.currentTimeMillis() / 180.0);
		int w = g.guiWidth(), h = g.guiHeight(), layers = 8, step = 3;
		for (int i = 0; i < layers; i++) {
			int a = (int) (strength.value / 100f * 140 * pulse * (1 - i / (float) layers));
			if (a <= 0) continue;
			int c = (a << 24) | 0xFF0000, o = i * step;
			g.fill(o, o, w - o, o + step, c);
			g.fill(o, h - o - step, w - o, h - o, c);
			g.fill(o, o + step, o + step, h - o - step, c);
			g.fill(w - o - step, o + step, w - o, h - o - step, c);
		}
	}
}
