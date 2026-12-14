package dev.hudedit.modules;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import dev.hudedit.core.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;

/** After a fight ends, a small card sums it up: how long it lasted, hits you landed, damage you took, best combo, who you fought. */
public final class FightRecap extends Module {
	private final Setting.Num seconds = add(new Setting.Num("seconds", "Card stays for (s)", 10f, 3f, 30f, 1f));

	private boolean active;
	private long start, lastActivity, shownAt;
	private int hits, bestCombo, lastSerial;
	private float taken, lastHp = -1f;
	private final Set<String> targets = new LinkedHashSet<>();
	private String card[] = new String[0];

	public FightRecap() {
		super("fight_recap", "Fight recap", "A summary card after each fight: duration, hits, damage taken, best combo, opponents.", Category.HUD, false);
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			active = false;
			lastHp = -1f;
			return;
		}
		long now = System.currentTimeMillis();
		float hp = mc.player.getHealth();
		boolean fighting = Combat.inCombat();
		if (fighting && !active) {
			active = true;
			start = lastActivity = now;
			hits = 0;
			taken = 0f;
			bestCombo = 0;
			targets.clear();
			lastSerial = Combat.hitSerial;
		}
		if (active) {
			if (Combat.hitSerial != lastSerial) {
				hits += Combat.hitSerial - lastSerial;
				lastSerial = Combat.hitSerial;
				lastActivity = now;
			}
			if (lastHp >= 0f && hp < lastHp - 0.01f) {
				taken += lastHp - hp;
				lastActivity = now;
			}
			bestCombo = Math.max(bestCombo, Combat.combo());
			if (Combat.lastTarget instanceof LivingEntity le && targets.size() < 3) targets.add(le.getName().getString());
			if (!fighting) {
				active = false;
				if (hits > 0 || taken > 0f) {
					card = new String[] {
						String.format(Locale.ROOT, "Fight over  -  %.1fs", Math.max(1, lastActivity - start) / 1000.0),
						"Hits landed: " + hits + "   Best combo: " + bestCombo,
						String.format(Locale.ROOT, "Damage taken: %.1f (%.1f hearts)", taken, taken / 2f),
						targets.isEmpty() ? "" : "Against: " + String.join(", ", targets)};
					shownAt = now;
				}
			}
		}
		lastHp = hp;
	}

	public void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (!enabled || mc.player == null || mc.options.hideGui || shownAt == 0) return;
		long age = System.currentTimeMillis() - shownAt, life = (long) (seconds.value * 1000);
		if (age > life) return;
		float fade = Math.min(1f, Math.min(age / 250f, (life - age) / 500f));
		int a = Math.max(0, Math.round(255 * fade));
		int w = 0, rows = 0;
		for (String s : card) if (!s.isEmpty()) {
			w = Math.max(w, mc.font.width(s));
			rows++;
		}
		w += 12;
		int h = 6 + rows * 11;
		int x = g.guiWidth() - w - 8, y = g.guiHeight() / 2 - h / 2;
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, (a << 24) | (Theme.accent() & 0xFFFFFF));
		g.fill(x, y, x + w, y + h, (Math.round(a * 0.85f) << 24) | 0x101014);
		int row = 0;
		for (String s : card) {
			if (s.isEmpty()) continue;
			g.drawString(mc.font, s, x + 6, y + 4 + row * 11, (a << 24) | (row == 0 ? 0xFFC857 : 0xFFFFFF), true);
			row++;
		}
	}
}
