package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.List;

import dev.hudedit.core.Modules;
import dev.hudedit.core.TextHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** Countdown timers (/timer) and a stopwatch (/stopwatch). */
public final class Timers extends TextHud {
	private record T(String label, long end) {}

	private static final List<T> LIST = new ArrayList<>();
	private static long swStart, swAcc;
	private static boolean swRun, swUsed;

	public Timers() {
		super("timers", "Timers & stopwatch", "/nexo timer <seconds> [label], /nexo stopwatch start|stop|reset.",
			Anchor.TR, -4, 120, false, "Timer 0:30", mc -> lines());
	}

	private static String fmt(long ms) {
		long s = Math.max(0, ms) / 1000;
		return dev.hudedit.core.Fmt.mmss(s);
	}

	private static long swMs() {
		return swAcc + (swRun ? System.currentTimeMillis() - swStart : 0);
	}

	private static List<String> lines() {
		List<String> out = new ArrayList<>();
		long now = System.currentTimeMillis();
		for (T t : LIST) out.add(t.label() + " " + fmt(t.end() - now));
		if (swUsed) {
			long ms = swMs();
			out.add("Stopwatch " + fmt(ms) + "." + (ms / 100) % 10);
		}
		return out;
	}

	public static void add(int seconds, String label) {
		LIST.add(new T(label == null || label.isBlank() ? "Timer" : label, System.currentTimeMillis() + seconds * 1000L));
		Modules.byId("timers").setEnabled(true);
	}

	public static void clear() {
		LIST.clear();
	}

	public static void stopwatch(String action) {
		long now = System.currentTimeMillis();
		switch (action) {
			case "start" -> {
				if (!swRun) swStart = now;
				swRun = true;
				swUsed = true;
				Modules.byId("timers").setEnabled(true);
			}
			case "stop" -> {
				if (swRun) swAcc += now - swStart;
				swRun = false;
			}
			default -> {
				swRun = false;
				swAcc = 0;
				swUsed = false;
			}
		}
	}

	@Override
	public void tick() {
		long now = System.currentTimeMillis();
		Minecraft mc = Minecraft.getInstance();
		for (int i = LIST.size() - 1; i >= 0; i--) {
			T t = LIST.get(i);
			if (now >= t.end()) {
				LIST.remove(i);
				Toasts.push(mc, t.label() + " finished!");
				mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 1.2f));
			}
		}
	}
}
