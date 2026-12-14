package dev.hudedit.modules;

import dev.hudedit.core.Module;
import dev.hudedit.core.OptionBackup;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;

/**
 * Its own render distance for the Nether and the End (fog hides most of the Nether anyway, so a lower distance there is free FPS).
 * It only ever lowers your distance, and puts your own value back when you return to another dimension or turn the module off.
 */
public final class DimensionDistance extends Module {
	private final Setting.Num nether = add(new Setting.Num("nether", "Nether render distance (0 = leave alone)", 8f, 0f, 32f, 1f));
	private final Setting.Num end = add(new Setting.Num("end", "End render distance (0 = leave alone)", 10f, 0f, 32f, 1f));
	private final Setting.Num overworld = add(new Setting.Num("overworld", "Overworld render distance (0 = leave alone)", 0f, 0f, 32f, 1f));

	private String handsOff = "";
	private int original = -1, applied = -1; // applied: the distance this module set, so it only undoes its own change

	public DimensionDistance() {
		super("dimension_view", "Per-dimension view distance", "Lower render distance in the Nether / End for more FPS; your own value returns elsewhere.",
			Category.UTILITY, false);
	}

	@Override
	public void onDisable() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.options != null) restore(mc);
	}

	private void restore(Minecraft mc) {
		// only put the value back when nobody else (you, Adaptive quality, Battery saver) changed it since
		if (original >= 0 && applied >= 0 && mc.options.renderDistance().get() == applied) mc.options.renderDistance().set(original);
		original = -1;
		applied = -1;
		OptionBackup.dropAll("dimdist:");
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) {
			if (original >= 0 && mc.options != null) restore(mc);
			handsOff = "";
			return;
		}
		if (mc.player.tickCount % 20 != 0) return;
		String dim = mc.level.dimension().toString();
		if (!dim.equals(handsOff)) handsOff = "";
		int want = dim.contains("the_nether") ? nether.i() : dim.contains("the_end") ? end.i() : dim.contains("overworld") ? overworld.i() : 0;
		int cur = mc.options.renderDistance().get();
		if (dim.equals(handsOff)) return; // you (or another module) changed the distance here: leave it until the next dimension change
		if (want <= 0) {
			if (original >= 0) restore(mc);
			return;
		}
		if (original < 0) {
			if (want >= cur) return; // never raise the distance
			original = cur;
			OptionBackup.put("dimdist:renderDistance", cur);
			applied = -1;
		}
		int target = Math.min(want, original);
		if (applied < 0 || cur == applied) { // still the value this module set (or the first time): keep it at the target
			if (cur != target) mc.options.renderDistance().set(target);
			applied = target;
		} else { // changed by someone else
			handsOff = dim;
			original = -1;
			applied = -1;
			OptionBackup.dropAll("dimdist:");
		}
	}
}
