package dev.hudedit.modules;

import dev.hudedit.core.Module;
import dev.hudedit.core.OptionBackup;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;

/**
 * Keeps FPS near your target by itself: when your FPS stays below the target it lowers the render distance (then
 * the simulation distance) one step at a time, and raises them back when there is plenty of headroom. Your original
 * values are restored when you turn it off, and after a crash.
 */
public final class AdaptiveQuality extends Module {
	private final Setting.Num target = add(new Setting.Num("target", "Target FPS", 50, 25, 120, 5));
	private final Setting.Num minDist = add(new Setting.Num("min", "Lowest render distance", 6, 4, 16, 1));
	private final Setting.Bool sim = add(new Setting.Bool("sim", "Also lower simulation distance", true));
	private final Setting.Bool notify = add(new Setting.Bool("notify", "Toast when it changes something", true));

	private int origRender = -1, origSim = -1, cooldown, ticks;
	private float ema = -1f;

	public AdaptiveQuality() {
		super("adaptive_quality", "Adaptive quality", "Lowers render distance when FPS stays under your target and raises it again when there is room.",
			Category.UTILITY, false);
	}

	private void backup(Minecraft mc) {
		if (origRender < 0) {
			origRender = mc.options.renderDistance().get();
			OptionBackup.put("adaptive:renderDistance", origRender);
		}
		if (origSim < 0) {
			origSim = mc.options.simulationDistance().get();
			OptionBackup.put("adaptive:simulationDistance", origSim);
		}
	}

	private void restoreAll(Minecraft mc) {
		if (origRender >= 0 && mc.options.renderDistance().get() != origRender) mc.options.renderDistance().set(origRender);
		if (origSim >= 0 && mc.options.simulationDistance().get() != origSim) mc.options.simulationDistance().set(origSim);
		origRender = -1;
		origSim = -1;
		OptionBackup.dropAll("adaptive:");
	}

	@Override
	public void onEnable() {
		ema = -1f;
		cooldown = 200;
	}

	@Override
	public void onDisable() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.options != null) restoreAll(mc);
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) {
			ema = -1f;
			cooldown = 200;
			return;
		}
		if (!mc.isWindowActive() || mc.player.tickCount < 600) return; // let the world load first
		float fps = mc.getFps();
		ema = ema < 0 ? fps : ema + (fps - ema) * 0.03f;
		if (cooldown > 0) {
			cooldown--;
			return;
		}
		if (++ticks % 20 != 0) return;
		var o = mc.options;
		int rd = o.renderDistance().get(), sd = o.simulationDistance().get();
		if (ema < target.i()) {
			if (rd > minDist.i()) {
				backup(mc);
				o.renderDistance().set(rd - 1);
				changed(mc, "render distance " + (rd - 1));
			} else if (sim.value && sd > 5) {
				backup(mc);
				o.simulationDistance().set(sd - 1);
				changed(mc, "simulation distance " + (sd - 1));
			}
		} else if (ema > target.i() + 25) {
			if (origSim >= 0 && sd < origSim) {
				o.simulationDistance().set(sd + 1);
				changed(mc, "simulation distance " + (sd + 1));
				cooldown = 1200;
			} else if (origRender >= 0 && rd < origRender) {
				o.renderDistance().set(rd + 1);
				changed(mc, "render distance " + (rd + 1));
				cooldown = 1200;
			}
			if (origRender >= 0 && o.renderDistance().get() >= origRender && o.simulationDistance().get() >= origSim) {
				origRender = -1;
				origSim = -1;
				OptionBackup.dropAll("adaptive:");
			}
		}
	}

	private void changed(Minecraft mc, String what) {
		ema = -1f;
		if (cooldown < 400) cooldown = 400;
		if (notify.value) Toasts.push(mc, "Adaptive quality: " + what);
	}
}
