package dev.hudedit.modules;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;

/** Holds sprint (and optionally sneak) for you while enabled. Bind a key to toggle the module itself. */
public final class ToggleMove extends Module {
	private final Setting.Bool sprint = add(new Setting.Bool("sprint", "Auto sprint", true));
	private final Setting.Bool sneak = add(new Setting.Bool("sneak", "Auto sneak", false));

	public ToggleMove() {
		super("togglemove", "Toggle Sprint/Sneak", "Keeps sprint or sneak held. Bind a key in Controls to toggle.",
			Category.UTILITY, false);
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		if (sprint.value) mc.options.keySprint.setDown(true);
		if (sneak.value) mc.options.keyShift.setDown(true);
	}

	@Override
	public void onDisable() {
		Minecraft mc = Minecraft.getInstance();
		if (sprint.value) mc.options.keySprint.setDown(false);
		if (sneak.value) mc.options.keyShift.setDown(false);
	}
}
