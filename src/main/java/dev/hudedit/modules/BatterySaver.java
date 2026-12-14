package dev.hudedit.modules;

import java.nio.file.Files;
import java.nio.file.Path;

import dev.hudedit.core.Module;
import dev.hudedit.core.OptionBackup;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;

/**
 * Linux laptops: while the battery is discharging, caps the frame rate (and optionally the render distance) so the game uses less
 * power; everything goes back when the charger is plugged in. Reads /sys/class/power_supply, so it does nothing on desktops or other systems.
 */
public final class BatterySaver extends Module {
	private final Setting.Num cap = add(new Setting.Num("cap", "FPS cap on battery", 60f, 20f, 144f, 10f));
	private final Setting.Num dist = add(new Setting.Num("dist", "Render distance on battery (0 = leave alone)", 10f, 0f, 32f, 1f));
	private final Setting.Num low = add(new Setting.Num("low", "Extra saving below this charge (%)", 20f, 0f, 60f, 5f));
	private final Setting.Num lowCap = add(new Setting.Num("lowcap", "FPS cap when the charge is low", 30f, 15f, 60f, 5f));
	private final Setting.Bool notify = add(new Setting.Bool("notify", "Toast when it switches", true));

	private static final Path ROOT = Path.of("/sys/class/power_supply");
	private int origFps = -1, origDist = -1, appliedFps = -1, appliedDist = -1; // applied*: what this module set, so it only undoes its own change
	private boolean saving;
	private int pollTicks = 1000; // first look right away

	public BatterySaver() {
		super("battery_saver", "Battery saver (Linux)", "On battery power: caps FPS and render distance. Back to normal when plugged in.", Category.UTILITY, false);
	}

	/** {discharging 0/1, percent}, or null when there is no battery. */
	private static int[] read() {
		try (var dirs = Files.list(ROOT)) {
			for (Path d : (Iterable<Path>) dirs::iterator) {
				Path type = d.resolve("type");
				if (!Files.exists(type) || !Files.readString(type).trim().equalsIgnoreCase("Battery")) continue;
				String status = Files.readString(d.resolve("status")).trim();
				int pct = Integer.parseInt(Files.readString(d.resolve("capacity")).trim());
				return new int[] {status.equalsIgnoreCase("Discharging") ? 1 : 0, pct};
			}
		} catch (Exception e) {
			dev.hudedit.core.Log.debug("BatterySaver.read", e);
		}
		return null;
	}

	@Override
	public void onDisable() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.options != null) restore(mc);
		pollTicks = 1000;
	}

	private void restore(Minecraft mc) {
		if (origFps >= 0 && appliedFps >= 0 && mc.options.framerateLimit().get() == appliedFps) mc.options.framerateLimit().set(origFps);
		if (origDist >= 0 && appliedDist >= 0 && mc.options.renderDistance().get() == appliedDist) mc.options.renderDistance().set(origDist);
		origFps = -1;
		origDist = -1;
		appliedFps = -1;
		appliedDist = -1;
		saving = false;
		OptionBackup.dropAll("battery:");
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.options == null || ++pollTicks < 100) return; // every 5 seconds
		pollTicks = 0;
		int[] b = read();
		boolean want = b != null && b[0] == 1;
		if (!want) {
			if (saving) {
				restore(mc);
				if (notify.value) Toasts.push(mc, "Charger connected: normal FPS limit back");
			}
			return;
		}
		int fps = b[1] <= low.i() ? lowCap.i() : cap.i();
		if (origFps < 0) {
			origFps = mc.options.framerateLimit().get();
			OptionBackup.put("battery:framerateLimit", origFps);
		}
		if (mc.options.framerateLimit().get() != fps && (origFps >= 260 || fps < origFps)) mc.options.framerateLimit().set(fps); // never raise a lower cap
		appliedFps = mc.options.framerateLimit().get();
		if (dist.i() > 0 && mc.options.renderDistance().get() > dist.i()) {
			if (origDist < 0) {
				origDist = mc.options.renderDistance().get();
				OptionBackup.put("battery:renderDistance", origDist);
			}
			mc.options.renderDistance().set(dist.i());
			appliedDist = dist.i();
		}
		if (!saving) {
			saving = true;
			if (notify.value) Toasts.push(mc, "On battery (" + b[1] + "%): FPS capped at " + fps);
		}
	}
}
