package dev.hudedit.modules;

import java.util.Arrays;
import java.util.List;

import dev.hudedit.core.HudModule.Anchor;
import dev.hudedit.core.TextHud;

/** Frame-time statistics: average FPS, 1% lows and worst frame over the last ~10 seconds. */
public final class FrameStats {
	private static final int N = 600;
	private static final float[] MS = new float[N];
	private static int idx, count;
	private static long last;

	public static void frame() {
		long now = System.nanoTime();
		if (last != 0) {
			float ms = (now - last) / 1e6f;
			MS[idx] = ms;
			idx = (idx + 1) % N;
			count = Math.min(N, count + 1);
			LagDoctor.onFrame(ms);
		}
		last = now;
	}

	public static float[] recent(int k) {
		int m = Math.min(k, count);
		float[] out = new float[m];
		for (int i = 0; i < m; i++) out[i] = MS[Math.floorMod(idx - m + i, N)];
		return out;
	}

	public static TextHud widget() {
		return new TextHud("frame_stats", "Frame stats", "Average FPS, 1% lows and worst frame.",
			Anchor.TL, 4, 150, false, "Avg 144 | 1% 90 | Min 60", mc -> {
				if (count < 10) return List.of();
				float[] a = Arrays.copyOf(MS, count);
				Arrays.sort(a);
				float sum = 0;
				for (float f : a) sum += f;
				int worst = Math.max(1, count / 100);
				float lowAvg = 0;
				for (int i = count - worst; i < count; i++) lowAvg += a[i];
				lowAvg /= worst;
				return List.of("Avg " + dev.hudedit.core.Fmt.f0(1000f / (sum / count)) + " | 1% " + dev.hudedit.core.Fmt.f0(1000f / lowAvg)
					+ " | Min " + dev.hudedit.core.Fmt.f0(1000f / a[count - 1]));
			});
	}

	private FrameStats() {}
}
