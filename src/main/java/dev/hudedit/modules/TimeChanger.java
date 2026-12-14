package dev.hudedit.modules;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.SkyRenderState;
import net.minecraft.world.level.Level;

/**
 * Change the time of day you see (the server's time is untouched): fixed time, or a faster day cycle.
 * Minecraft 1.21.11 draws the sky from environment attributes, so this shifts the sun / moon / star angles and
 * blends sky colour, star brightness and the sunrise glow for the chosen time. Terrain lighting and fog still follow
 * the real time. Overworld only.
 */
public final class TimeChanger extends Module {
	private static TimeChanger INSTANCE;

	private final Setting.Choice mode = add(new Setting.Choice("mode", "Time", 0, "Server time", "Fixed time", "Faster cycle"));
	private final Setting.Num time = add(new Setting.Num("time", "Fixed time (0 sunrise, 6000 noon, 12000 sunset, 18000 midnight)", 6000, 0, 23500, 500));
	private final Setting.Num speed = add(new Setting.Num("speed", "Faster cycle speed (x)", 4, 1, 20, 1));
	private final Setting.Bool flip = add(new Setting.Bool("flip", "Flip sky direction (only if the sun moves the wrong way)", false));

	public TimeChanger() {
		super("time_changer", "Time changer", "Change the time of day you see (only for you, sky only).", Category.UTILITY, false);
		INSTANCE = this;
	}

	/** The day time (ticks) to show, or -1 to leave the real one alone. */
	private static long target(TimeChanger m) {
		if (m.mode.index == 1) return (long) m.time.value;
		return Math.floorMod((System.currentTimeMillis() / 50L) * (long) m.speed.value, 24000L); // free-running day cycle
	}

	/** 0 = full day, 1 = full night for a day time in ticks. */
	static float dark(long t) {
		t = Math.floorMod(t, 24000L);
		if (t < 12000) return 0f;
		if (t < 13800) return (t - 12000) / 1800f;
		if (t < 22200) return 1f;
		return 1f - (t - 22200) / 1800f;
	}

	private static int lerpRgb(int a, int b, float k) {
		int r = Math.round(((a >> 16) & 255) * (1 - k) + ((b >> 16) & 255) * k);
		int g = Math.round(((a >> 8) & 255) * (1 - k) + ((b >> 8) & 255) * k);
		int bl = Math.round((a & 255) * (1 - k) + (b & 255) * k);
		return (r << 16) | (g << 8) | bl;
	}

	/** Called after the game filled the sky state for this frame. */
	public static void sky(ClientLevel level, SkyRenderState s) {
		TimeChanger m = INSTANCE;
		if (m == null || !m.enabled || m.mode.index == 0 || level == null || s == null) return;
		if (level.dimension() != Level.OVERWORLD) return;
		long tgt = target(m);
		long real = level.getDayTime();
		double f = Math.floorMod(tgt - real, 24000L) / 24000.0;
		if (m.flip.value) f = -f;
		// the angles are radians in this version; fall back to degrees if the values clearly are
		boolean degrees = Math.abs(s.sunAngle) > 7f || Math.abs(s.moonAngle) > 7f;
		float shift = (float) (f * (degrees ? 360.0 : Math.PI * 2.0));
		s.sunAngle += shift;
		s.moonAngle += shift;
		s.starAngle += shift;
		float d = dark(tgt);
		s.starBrightness = d * 0.5f;
		int alpha = s.skyColor & 0xFF000000;
		s.skyColor = alpha | lerpRgb(0x78A7FF, 0x00000A, d);
		long t = Math.floorMod(tgt, 24000L);
		boolean glow = t >= 22300 || t < 700 || (t >= 11800 && t < 13800);
		if (!glow) s.sunriseAndSunsetColor = 0;
	}
}
