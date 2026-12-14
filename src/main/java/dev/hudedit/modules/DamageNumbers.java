package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.List;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Floating damage numbers near the crosshair: yellow on the right for damage dealt, red on the left for damage taken. */
public final class DamageNumbers extends Module {
	private record Popup(String text, int rgb, int side, long born) {}

	private final Setting.Bool dealt = add(new Setting.Bool("dealt", "Damage dealt", true));
	private final Setting.Bool taken = add(new Setting.Bool("taken", "Damage taken", true));
	private final Setting.Num duration = add(new Setting.Num("duration", "Duration (ms)", 1000, 500, 2500, 250));

	private final List<Popup> popups = new ArrayList<>();
	private int seenSerial;
	private LivingEntity tracked;
	private float seenHp;
	private long trackUntil;
	private float prevHp = -1;

	public DamageNumbers() {
		super("damage_numbers", "Damage numbers", "Floating damage dealt/taken numbers near the crosshair.",
			Category.HUD, false);
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null) {
			prevHp = -1;
			return;
		}
		long now = System.currentTimeMillis();
		if (Combat.hitSerial != seenSerial) {
			seenSerial = Combat.hitSerial;
			if (Combat.lastTarget instanceof LivingEntity le) {
				tracked = le;
				seenHp = le.getHealth();
				trackUntil = now + 1200;
			}
		}
		if (tracked != null) {
			float h = tracked.getHealth();
			if (h < seenHp - 0.01f && dealt.value) add(seenHp - h, 0xFFFF55, 1, now);
			seenHp = h;
			if (now > trackUntil || tracked.isRemoved()) tracked = null;
		}
		float hp = p.getHealth();
		if (prevHp >= 0 && hp < prevHp - 0.01f && taken.value) add(prevHp - hp, 0xFF5555, -1, now);
		prevHp = hp;
		popups.removeIf(o -> now - o.born() > duration.value);
	}

	private void add(float dmg, int rgb, int side, long now) {
		popups.add(new Popup((side > 0 ? "" : "-") + dev.hudedit.core.Fmt.f1(dmg), rgb, side, now));
	}

	public void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.options.hideGui || popups.isEmpty()) return;
		long now = System.currentTimeMillis();
		for (Popup o : popups) {
			float t = Math.min(1f, (now - o.born()) / duration.value);
			int a = (int) (255 * (1 - t));
			if (a < 8) continue;
			int w = mc.font.width(o.text());
			int x = g.guiWidth() / 2 + (o.side() > 0 ? 12 : -12 - w);
			int y = g.guiHeight() / 2 - 8 - (int) (t * 26);
			g.drawString(mc.font, o.text(), x, y, (a << 24) | o.rgb(), true);
		}
	}
}
