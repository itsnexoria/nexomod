package dev.hudedit.modules;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** Audio feedback for fights: hit confirm sound and a low-health warning. */
public final class PvpAlerts extends Module {
	private final Setting.Bool hit = add(new Setting.Bool("hit", "Hit confirm sound", true));
	private final Setting.Bool low = add(new Setting.Bool("low", "Low health sound", true));
	private final Setting.Num threshold = add(new Setting.Num("threshold", "Low health (hearts)", 3, 1, 9, 1));
	private final Setting.Bool pop = add(new Setting.Bool("pop", "Totem pop sound", true));
	private int seen, seenPops;
	private boolean warned;

	public PvpAlerts() {
		super("pvp_alerts", "PvP alerts", "Hit confirm sound and low-health warning.", Category.UTILITY, false);
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		if (Combat.hitSerial != seen) {
			seen = Combat.hitSerial;
			if (hit.value) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.4f));
		}
		if (StatsTracker.pops != seenPops) {
			if (pop.value && StatsTracker.pops > seenPops) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.TOTEM_USE, 1.0f));
			seenPops = StatsTracker.pops;
		}
		float hp = mc.player.getHealth();
		if (low.value && hp > 0 && hp <= threshold.value * 2) {
			if (!warned) {
				warned = true;
				mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS, 0.7f));
			}
		} else if (hp > threshold.value * 2 + 2) {
			warned = false;
		}
	}
}
