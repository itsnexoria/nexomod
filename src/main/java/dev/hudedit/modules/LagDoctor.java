package dev.hudedit.modules;

import dev.hudedit.core.AtomicIO;
import java.io.IOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.hudedit.core.HudModule.Anchor;
import dev.hudedit.core.ModCheck;
import dev.hudedit.core.Modules;
import dev.hudedit.core.Safe;
import dev.hudedit.core.TextHud;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * Finds out WHY the game stutters. Every frame longer than 60 ms is recorded together with what was going on:
 * a garbage-collection pause, the system running out of RAM (swap), the CPU being throttled (heat / power saving),
 * or world loading. /nexo lag turns that into a report with concrete advice, /nexo jvm checks your Java memory setup.
 */
public final class LagDoctor {
	private record Spike(long at, float ms, int cause, int heap) {}

	private static final String[] CAUSES = {"Garbage-collection pause", "System RAM / swap pressure", "CPU throttling (heat / power saving)",
		"World loading", "Unknown (rendering or world work)"};
	private static final boolean LINUX = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("linux");
	private static final float SPIKE_MS = 60f;
	private static final List<Spike> SPIKES = new ArrayList<>();
	private static final int[] COUNT = new int[CAUSES.length];
	private static List<GarbageCollectorMXBean> gcs;
	private static long lastGcCount, lastGcTime;
	private static boolean primed;
	private static long lastVmMs, lastSwapPages = -1, swapDelta;

	/** Pages swapped in + out so far (Linux), or -1. Old pages merely sitting in swap are harmless; this counts real swapping. */
	private static long swapPages() {
		if (!LINUX) return -1;
		try {
			long n = 0;
			for (String l : Files.readAllLines(Path.of("/proc/vmstat"))) {
				if (l.startsWith("pswpin ") || l.startsWith("pswpout ")) n += Long.parseLong(l.substring(l.indexOf(' ') + 1).trim());
			}
			return n;
		} catch (Throwable t) {
			dev.hudedit.core.Log.debug("LagDoctor.swapPages", t);
			return -1;
		}
	}

	private static final class Sys {
		long memTotalMb = -1, availMb = -1, swapTotalMb, swapUsedMb;
		int freqPct = -1, tempC = -1;
	}

	/** Windows / macOS: total and free RAM and swap from the JDK (no swap activity counter there, no CPU frequency or temperature). */
	private static void fallbackMemory(Sys s) {
		try {
			var os = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
			s.memTotalMb = os.getTotalMemorySize() / 1048576L;
			s.availMb = os.getFreeMemorySize() / 1048576L;
			s.swapTotalMb = os.getTotalSwapSpaceSize() / 1048576L;
			s.swapUsedMb = Math.max(0, s.swapTotalMb - os.getFreeSwapSpaceSize() / 1048576L);
		} catch (Throwable quiet) {
			dev.hudedit.core.Log.debug("LagDoctor.fallbackMemory", quiet);
		}
	}

	private static Sys sys() {
		Sys s = new Sys();
		if (!LINUX) {
			fallbackMemory(s);
			return s;
		}
		try {
			long swapFree = 0;
			for (String l : Files.readAllLines(Path.of("/proc/meminfo"))) {
				if (l.startsWith("MemTotal:")) s.memTotalMb = kb(l);
				else if (l.startsWith("MemAvailable:")) s.availMb = kb(l);
				else if (l.startsWith("SwapTotal:")) s.swapTotalMb = kb(l);
				else if (l.startsWith("SwapFree:")) swapFree = kb(l);
			}
			s.swapUsedMb = Math.max(0, s.swapTotalMb - swapFree);
		} catch (Throwable quiet) {
			dev.hudedit.core.Log.debug("LagDoctor.sys", quiet);
		}
		try {
			long cur = Long.parseLong(Files.readString(Path.of("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq")).trim());
			long max = Long.parseLong(Files.readString(Path.of("/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq")).trim());
			if (max > 0) s.freqPct = (int) (cur * 100 / max);
		} catch (Throwable quiet) {
			dev.hudedit.core.Log.debug("LagDoctor.sys", quiet);
		}
		try {
			int hot = -1;
			for (int i = 0; i < 16; i++) {
				Path p = Path.of("/sys/class/thermal/thermal_zone" + i + "/temp");
				if (!Files.exists(p)) continue;
				hot = Math.max(hot, Integer.parseInt(Files.readString(p).trim()) / 1000);
			}
			s.tempC = hot;
		} catch (Throwable quiet) {
			dev.hudedit.core.Log.debug("LagDoctor.sys", quiet);
		}
		return s;
	}

	private static long kb(String line) {
		return Long.parseLong(line.replaceAll("[^0-9]", "")) / 1024;
	}

	private static int heapPct() {
		Runtime r = Runtime.getRuntime();
		return (int) ((r.totalMemory() - r.freeMemory()) * 100 / Math.max(1, r.maxMemory()));
	}

	/** Called once per rendered frame with the frame time in milliseconds. */
	public static void onFrame(float ms) {
		try {
			if (gcs == null) gcs = ManagementFactory.getGarbageCollectorMXBeans();
			long cnt = 0, time = 0;
			for (GarbageCollectorMXBean b : gcs) {
				long c = b.getCollectionCount(), t = b.getCollectionTime();
				if (c > 0) cnt += c;
				if (t > 0) time += t;
			}
			long nowMs = System.currentTimeMillis();
			if (nowMs - lastVmMs >= 1000) {
				lastVmMs = nowMs;
				long p = swapPages();
				if (p >= 0) {
					swapDelta = lastSwapPages < 0 ? 0 : p - lastSwapPages;
					lastSwapPages = p;
				}
			}
			long dTime = time - lastGcTime;
			lastGcCount = cnt;
			lastGcTime = time;
			if (!primed) {
				primed = true;
				return;
			}
			if (ms < SPIKE_MS) return;
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null || mc.player == null || !mc.isWindowActive()) return;
			int cause;
			if (dTime >= 40 || dTime >= ms * 0.4f) {
				cause = 0;
			} else {
				Sys s = sys();
				if ((s.availMb >= 0 && s.availMb < 350) || swapDelta > 256) cause = 1;
				else if ((s.freqPct > 0 && s.freqPct < 65) || s.tempC >= 90) cause = 2;
				else if (mc.player.tickCount < 200) cause = 3;
				else cause = 4;
			}
			COUNT[cause]++;
			SPIKES.add(new Spike(System.currentTimeMillis(), ms, cause, heapPct()));
			if (SPIKES.size() > 40) SPIKES.remove(0);
		} catch (Throwable quiet) {
			dev.hudedit.core.Log.debug("LagDoctor.onFrame", quiet);
		}
	}

	/** {hottest sensor in C or -1, CPU clock as % of max or -1} (Linux only). */
	public static int[] cpu() {
		Sys s = sys();
		return new int[] {s.tempC, s.freqPct};
	}

	/** Writes the full report, the doctor output, the mod check and every recorded spike to config/nexo_lag_report.txt. */
	public static String export(Minecraft mc) throws IOException {
		Path f = FabricLoader.getInstance().getConfigDir().resolve("nexo_lag_report.txt");
		List<String> l = new ArrayList<>();
		l.add("Nexo Mod lag report " + java.time.LocalDateTime.now());
		l.add("");
		l.addAll(report(mc));
		l.add("");
		l.addAll(Modules.doctor(mc));
		l.add("");
		l.addAll(ModCheck.report());
		l.add("");
		l.add("All recorded spikes (oldest first):");
		for (Spike s : SPIKES) {
			l.add("  " + java.time.Instant.ofEpochMilli(s.at) + "  " + Math.round(s.ms) + " ms  " + CAUSES[s.cause] + "  heap " + s.heap + "%");
		}
		AtomicIO.writeLines(f, l);
		return f.toString();
	}

	public static int total() {
		int t = 0;
		for (int n : COUNT) t += n;
		return t;
	}

	public static void clear() {
		SPIKES.clear();
		Arrays.fill(COUNT, 0);
	}

	private static String ago(long at) {
		long s = (System.currentTimeMillis() - at) / 1000;
		return s < 90 ? s + "s ago" : s / 60 + " min ago";
	}

	public static TextHud widget() {
		return new TextHud("lag_cause", "Lag cause", "Shows what caused the last frame spike (GC pause, RAM, throttling...).",
			Anchor.TL, 4, 165, false, "Spike 180 ms: Garbage-collection pause", mc -> {
				if (SPIKES.isEmpty()) return List.of();
				Spike s = SPIKES.get(SPIKES.size() - 1);
				if (System.currentTimeMillis() - s.at > 15000) return List.of();
				return List.of("Spike " + Math.round(s.ms) + " ms: " + CAUSES[s.cause]);
			});
	}

	public static List<String> report(Minecraft mc) {
		List<String> o = new ArrayList<>();
		o.add("=== Lag doctor ===");
		float[] ms = FrameStats.recent(600);
		if (ms.length >= 20) {
			float[] a = ms.clone();
			Arrays.sort(a);
			float sum = 0;
			for (float f : a) sum += f;
			int worst = Math.max(1, a.length / 100);
			float low = 0;
			for (int i = a.length - worst; i < a.length; i++) low += a[i];
			low /= worst;
			o.add(String.format(Locale.ROOT, "Last ~10 s: avg %.0f FPS, 1%% low %.0f FPS, worst frame %.0f ms",
				1000f / (sum / a.length), 1000f / low, a[a.length - 1]));
		}
		int total = total();
		int top = 0;
		for (int i = 1; i < COUNT.length; i++) if (COUNT[i] > COUNT[top]) top = i;
		if (total == 0) {
			o.add("No frame spikes over 60 ms recorded yet. Play until it lags, then run /nexo lag again.");
		} else {
			o.add("Spikes over 60 ms this session: " + total);
			for (int i = 0; i < COUNT.length; i++) if (COUNT[i] > 0) o.add("  " + CAUSES[i] + ": " + COUNT[i]);
			for (int i = SPIKES.size() - 1; i >= Math.max(0, SPIKES.size() - 5); i--) {
				Spike s = SPIKES.get(i);
				o.add("  " + ago(s.at) + ": " + Math.round(s.ms) + " ms, " + CAUSES[s.cause] + " (heap " + s.heap + "%)");
			}
		}
		Sys s = sys();
		Runtime r = Runtime.getRuntime();
		long maxMb = r.maxMemory() >> 20;
		o.add("Java heap: " + ((r.totalMemory() - r.freeMemory()) >> 20) + " / " + maxMb + " MB used");
		if (s.memTotalMb > 0) {
			o.add("System RAM: " + s.availMb + " MB free of " + s.memTotalMb + " MB" + (s.swapTotalMb > 0 ? ", swap holds " + s.swapUsedMb + " MB (old pages, harmless unless it is actively swapping)" : ""));
			o.add("Swap activity right now: " + (swapDelta * 4 / 1024) + " MB in the last second");
		}
		if (s.freqPct > 0 || s.tempC > 0) {
			o.add("CPU: " + (s.freqPct > 0 ? s.freqPct + "% of max clock" : "clock unknown") + (s.tempC > 0 ? ", hottest sensor " + s.tempC + " C" : ""));
		}
		float hud = 0;
		StringBuilder worstHud = new StringBuilder();
		List<Map.Entry<String, Float>> costs = new ArrayList<>(Safe.costs().entrySet());
		costs.sort((a, b) -> Float.compare(b.getValue(), a.getValue()));
		for (Map.Entry<String, Float> e : costs) hud += e.getValue();
		for (int i = 0; i < Math.min(3, costs.size()); i++) worstHud.append(i > 0 ? ", " : "").append(costs.get(i).getKey());
		o.add(String.format(Locale.ROOT, "Nexo widgets cost about %.0f us per frame%s", hud, worstHud.length() > 0 ? " (heaviest: " + worstHud + ")" : ""));

		o.add("--- What to try ---");
		boolean said = false;
		if (total > 0 && top == 0 || heapPct() > 88) {
			said = true;
			if (maxMb < 1500) o.add("* Java only has " + maxMb + " MB. Give the game 2 GB (launcher memory slider / -Xmx2G) so it collects less often.");
			else if (s.memTotalMb > 0 && maxMb > s.memTotalMb * 0.6) o.add("* Java has " + maxMb + " MB of your " + s.memTotalMb + " MB. That is too much for this machine and causes swapping: lower it to about 2 GB.");
			o.add("* Do NOT use forced garbage collection (FPS boost's old Auto-GC is now off by default). Run /nexo jvm for launcher flags that shorten GC pauses.");
		}
		if (swapDelta > 256 || (s.availMb >= 0 && s.availMb < 350)) {
			said = true;
			o.add("* Your system is low on RAM / actively swapping, which causes huge freezes. Close the browser / Discord, lower the game memory, and enable zram (sudo apt install zram-config).");
		}
		if ((s.freqPct > 0 && s.freqPct < 65) || s.tempC >= 90) {
			said = true;
			o.add("* The CPU is being throttled (heat or power saving). Cap the frame rate (FPS boost > Frame cap 60-75), clean the fans, and use the performance governor while gaming.");
		}
		if (hud > 1500) {
			said = true;
			o.add("* Nexo widgets are costing a lot. Turn off the heaviest ones or use Safe mode to compare.");
		}
		if (!said) {
			o.add("* RAM, GC and CPU clock look fine, so the spikes come from rendering / world or network work. Install Sodium, cap FPS at 60, lower render distance, try Adaptive quality, and check whether spikes happen only in one place (many hoppers, furnaces or mobs) or when the connection icon shows.");
		}
		return o;
	}

	public static List<String> jvm(Minecraft mc) {
		List<String> o = new ArrayList<>();
		o.add("=== Java memory check ===");
		Runtime r = Runtime.getRuntime();
		long maxMb = r.maxMemory() >> 20;
		Sys s = sys();
		o.add("Java " + System.getProperty("java.version") + " (" + System.getProperty("java.vm.name") + ")");
		try {
			StringBuilder gc = new StringBuilder();
			for (GarbageCollectorMXBean b : ManagementFactory.getGarbageCollectorMXBeans()) gc.append(gc.length() > 0 ? ", " : "").append(b.getName());
			o.add("Garbage collector: " + gc);
		} catch (Throwable quiet) {
			dev.hudedit.core.Log.debug("LagDoctor.jvm", quiet);
		}
		try {
			List<String> keep = new ArrayList<>();
			for (String a : ManagementFactory.getRuntimeMXBean().getInputArguments()) {
				if (a.startsWith("-Xm") || a.startsWith("-Xs") || a.startsWith("-XX:")) keep.add(a);
			}
			o.add("Launcher memory/GC flags: " + (keep.isEmpty() ? "none" : String.join(" ", keep.subList(0, Math.min(10, keep.size())))));
		} catch (Throwable quiet) {
			dev.hudedit.core.Log.debug("LagDoctor.jvm", quiet);
		}
		o.add("Game heap limit: " + maxMb + " MB" + (s.memTotalMb > 0 ? "   System RAM: " + s.memTotalMb + " MB (" + s.availMb + " MB free now)" : ""));
		long rec;
		if (s.memTotalMb <= 0) rec = 2048;
		else if (s.memTotalMb <= 4500) rec = 2048;
		else if (s.memTotalMb <= 6500) rec = 3072;
		else if (s.memTotalMb <= 9000) rec = 4096;
		else rec = 4096;
		o.add("Recommended heap for this machine: about " + rec + " MB. More than that rarely helps and can hurt.");
		if (maxMb < rec * 0.7) o.add("-> Your heap is small: expect frequent GC pauses. Raise it to " + rec + " MB.");
		else if (maxMb > rec * 1.35) o.add("-> Your heap is larger than needed: the system may swap or the GC may run long pauses. Lower it to " + rec + " MB.");
		else o.add("-> Heap size looks fine.");
		o.add("Launcher JVM arguments to try (TLauncher: Settings > Java arguments):");
		o.add("  -Xms1G -Xmx" + (rec / 1024) + "G -XX:+UseG1GC -XX:MaxGCPauseMillis=40 -XX:+ParallelRefProcEnabled -XX:+DisableExplicitGC -XX:G1NewSizePercent=30 -XX:G1ReservePercent=15");
		o.add("Memory-hungry things on a shared-memory GPU also take RAM from the game, so keep other apps closed while playing.");
		return o;
	}

	private LagDoctor() {}
}
