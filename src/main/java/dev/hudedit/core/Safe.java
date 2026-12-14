package dev.hudedit.core;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import dev.hudedit.modules.Toasts;
import net.minecraft.client.Minecraft;

/** Crash protection + per-module cost measurement. A module that throws is disabled instead of crashing the game. */
public final class Safe {
	public static final Map<String, String> ERRORS = new LinkedHashMap<>();
	private static final Map<String, float[]> COST = new HashMap<>();
	private static final Set<String> BROKEN = new HashSet<>();
	private static final Set<String> OUT_OF_WORLD = new HashSet<>();

	public static boolean broken(String id) {
		return BROKEN.contains(id);
	}

	/** Microseconds per frame (smoothed) spent by a module. */
	public static float cost(String id) {
		float[] c = COST.get(id);
		return c == null ? 0f : c[0];
	}

	public static Map<String, Float> costs() {
		Map<String, Float> out = new HashMap<>();
		for (Map.Entry<String, float[]> e : COST.entrySet()) out.put(e.getKey(), e.getValue()[0]);
		return out;
	}

	private static void time(String id, long t0) {
		float us = (System.nanoTime() - t0) / 1000f;
		float[] c = COST.get(id);
		if (c == null) COST.put(id, new float[] {us});
		else c[0] += (us - c[0]) * 0.05f;
	}

	public static void fail(Module m, String id, String what, Throwable t) {
		String msg = t.getClass().getSimpleName() + ": " + t.getMessage();
		ERRORS.put(id, what + " - " + msg);
		BROKEN.add(id);
		Log.error(id + " crashed in " + what + ", disabling", t);
		if (m != null) {
			try {
				m.enabled = false;
				m.onDisable();
			} catch (Throwable quiet) {
				dev.hudedit.core.Log.debug("Safe.fail", quiet);
			}
		}
		try {
			Toasts.push(Minecraft.getInstance(), (m != null ? m.name : id) + " crashed and was disabled");
		} catch (Throwable quiet) {
			dev.hudedit.core.Log.debug("Safe.fail", quiet);
		}
	}

	/** Runs a module's render/tick and measures it. */
	public static void run(Module m, String what, Runnable r) {
		if (BROKEN.contains(m.id) && !m.enabled) return;
		long t0 = System.nanoTime();
		try {
			r.run();
		} catch (Throwable t) {
			Minecraft mc = Minecraft.getInstance();
			if (t instanceof NullPointerException && (mc.player == null || mc.level == null)) {
				// ticks also run on the title screen; a missing player there is not a crash, so keep the module on
				if (OUT_OF_WORLD.add(m.id)) Log.warn(m.id + " hit a NullPointerException in " + what + " outside a world (ignored, module kept on): " + t);
			} else {
				fail(m, m.id, what, t);
			}
		}
		time(m.id, t0);
	}

	/** For vanilla wrappers: on failure keep vanilla drawing so the game still works. */
	public static void vanilla(VanillaHud v, Runnable custom, Runnable fallback) {
		if (BROKEN.contains(v.id)) {
			fallback.run();
			return;
		}
		long t0 = System.nanoTime();
		try {
			custom.run();
		} catch (Throwable t) {
			fail(null, v.id, "render", t);
			fallback.run();
		}
		time(v.id, t0);
	}

	/** Lets the user re-enable a module after a crash. */
	public static void clear(String id) {
		BROKEN.remove(id);
		ERRORS.remove(id);
	}

	private Safe() {}
}
