package dev.hudedit.modules;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/**
 * Sprint reset (W-tap): right after you hit something, releases the forward key for a tick or two so you
 * re-sprint and your next hit knocks back again. This is input automation: many servers' anti-cheat flags it.
 */
public final class SprintReset extends Module {
	private final Setting.Num delay = add(new Setting.Num("delay", "Delay after hit (ticks)", 0, 0, 3, 1));
	private final Setting.Num hold = add(new Setting.Num("hold", "Release time (ticks)", 1, 1, 3, 1));
	private final Setting.Bool onlySprint = add(new Setting.Bool("onlysprint", "Only when sprinting", true));
	private final Setting.Bool onlyPlayers = add(new Setting.Bool("onlyplayers", "Only when hitting players", false));

	private int seen, wait = -1, release;
	private boolean savedSprint, savedSneak;

	public SprintReset() {
		super("sprint_reset", "Sprint reset (W-tap)", "Taps forward after each hit so you re-sprint for extra knockback.",
			Category.UTILITY, false);
	}

	@Override
	public void onEnable() {
		seen = Combat.hitSerial;
		wait = -1;
		release = 0;
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		if (Combat.hitSerial != seen) {
			seen = Combat.hitSerial;
			boolean ok = mc.screen == null
				&& (!onlySprint.value || mc.player.isSprinting())
				&& (!onlyPlayers.value || Combat.lastTarget instanceof Player);
			if (ok && release == 0) wait = delay.i();
		}
		if (wait > 0) wait--;
		if (wait == 0) {
			wait = -1;
			release = hold.i() + 1;
			savedSprint = mc.options.keySprint.isDown();
			savedSneak = mc.options.keyShift.isDown();
		}
		if (release > 0) {
			if (release > 1) mc.options.keyUp.setDown(false);
			release--;
			if (release == 0) {
				KeyMapping.setAll();
				mc.options.keySprint.setDown(savedSprint);
				mc.options.keyShift.setDown(savedSneak);
			}
		}
	}

	@Override
	public void onDisable() {
		if (release > 0) KeyMapping.setAll();
		release = 0;
		wait = -1;
	}
}
