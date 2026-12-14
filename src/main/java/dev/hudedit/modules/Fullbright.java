package dev.hudedit.modules;

import dev.hudedit.core.Module;
import dev.hudedit.core.OptionBackup;
import dev.hudedit.mixin.OptionInstanceAccessor;
import net.minecraft.client.Minecraft;

/** Forces the gamma option far above the vanilla maximum. Restored when disabled or on exit. */
public final class Fullbright extends Module {
	private double saved = 0.5;
	private boolean applied;

	public Fullbright() {
		super("fullbright", "Fullbright", "Maximum brightness everywhere.", Category.UTILITY, false);
	}

	private static void force(Minecraft mc, double v) {
		((OptionInstanceAccessor) (Object) mc.options.gamma()).hudedit$setValue(v);
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (!applied) {
			saved = mc.options.gamma().get();
			applied = true;
			OptionBackup.put("fb:gamma", saved);
		}
		force(mc, 15.0);
	}

	@Override
	public void onDisable() {
		if (!applied) return;
		applied = false;
		force(Minecraft.getInstance(), saved);
		OptionBackup.drop("fb:gamma");
	}
}
