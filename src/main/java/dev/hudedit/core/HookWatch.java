package dev.hudedit.core;

import java.util.ArrayList;
import java.util.List;

import dev.hudedit.modules.Freelook;
import dev.hudedit.modules.Toasts;
import net.minecraft.client.Minecraft;

/**
 * The mixins are all optional (require = 0), so a Minecraft update that moves a method breaks a hook without any error.
 * After a minute in a world this checks that the hooks which fire every frame really did, and says so in the log
 * (and with a toast for the important ones). /nexo doctor shows the same counters.
 */
public final class HookWatch {
	private static final int AFTER_TICKS = 1200; // 60 s in a world
	private static int ticks;
	private static boolean done;

	private HookWatch() {
	}

	public static void tick(Minecraft mc) {
		if (done) return;
		if (mc.player == null || mc.level == null) {
			ticks = 0;
			return;
		}
		if (++ticks < AFTER_TICKS) return;
		done = true;
		List<String> major = new ArrayList<>();
		List<String> minor = new ArrayList<>();
		if (Freelook.camCalls == 0) major.add("camera rotation (freelook, zoom smoothing)");
		if (Hooks.render == 0) major.add("entity rendering (entity culling)");
		if (Hooks.timeSky == 0) major.add("sky (time changer)");
		if (Hooks.rain == 0) minor.add("weather (weather changer)");
		if (Hooks.compile == 0) minor.add("chunk rebuild (motion saver)");
		if (major.isEmpty() && minor.isEmpty()) {
			Log.info("all per-frame mixin hooks fired");
			return;
		}
		if (!major.isEmpty()) Log.warn("Mixin hooks that never fired in 60 s (this Minecraft version probably moved them): " + String.join(", ", major));
		if (!minor.isEmpty()) Log.warn("Mixin hooks that did not fire in 60 s (may be normal): " + String.join(", ", minor));
		if (!major.isEmpty()) Toasts.push(mc, "Nexo: " + major.size() + " hook(s) not firing, see /nexo doctor");
	}
}
