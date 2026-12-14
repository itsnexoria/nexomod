package dev.hudedit.modules;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;

/** Toast when the CPU gets close to throttling, before the FPS dips start. Reads Linux sysfs, so it does nothing elsewhere. */
public final class HeatWarning extends Module {
	private final Setting.Num warn = add(new Setting.Num("warn", "Warn above (C)", 92, 70, 100, 1));
	private final Setting.Num every = add(new Setting.Num("every", "Repeat at most every (minutes)", 3, 1, 15, 1));
	private final Setting.Bool throttle = add(new Setting.Bool("throttle", "Also warn when the CPU clock is under 65%", true));

	private int ticks;
	private long lastWarn;

	public HeatWarning() {
		super("heat_warning", "Heat warning", "Warns before your CPU throttles (Linux).", Category.UTILITY, true);
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || ++ticks % 200 != 0) return;
		long now = System.currentTimeMillis();
		if (now - lastWarn < every.i() * 60000L) return;
		int[] c = LagDoctor.cpu();
		if (c[0] >= warn.i()) {
			lastWarn = now;
			Toasts.push(mc, "CPU at " + c[0] + " C, close to throttling. Cap FPS at 60 or let it cool.");
		} else if (throttle.value && c[1] > 0 && c[1] < 65) {
			lastWarn = now;
			Toasts.push(mc, "CPU is throttled (" + c[1] + "% clock). Heat or power saving is limiting your FPS.");
		}
	}
}
