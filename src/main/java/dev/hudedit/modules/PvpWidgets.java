package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.List;

import dev.hudedit.core.HudModule;
import dev.hudedit.core.HudModule.Anchor;
import dev.hudedit.core.TextHud;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffects;

/** Small PvP info widgets. */
public final class PvpWidgets {
	public static List<HudModule> create() {
		List<HudModule> l = new ArrayList<>();
		TextHud crit = new TextHud("crit", "Crit indicator", "Shows CRIT while a hit right now would be a critical hit.",
			Anchor.C, 0, 24, false, "CRIT", mc -> {
				LocalPlayer p = mc.player;
				if (p == null) return List.of();
				boolean ok = p.getDeltaMovement().y < 0 && !p.onGround() && !p.onClimbable() && !p.isInWater()
					&& !p.isPassenger() && !p.isSprinting() && !p.hasEffect(MobEffects.BLINDNESS)
					&& p.getAttackStrengthScale(0.5f) > 0.9f;
				return ok ? List.of("CRIT") : List.of();
			});
		crit.background.value = false;
		crit.textColor.rgb = 0x55FF55;
		l.add(crit);
		return l;
	}

	private PvpWidgets() {}
}
