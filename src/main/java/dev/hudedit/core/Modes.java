package dev.hudedit.core;

import dev.hudedit.modules.Toasts;
import net.minecraft.client.Minecraft;

/**
 * HUD modes (Normal / PvP / Grind). Every HUD widget has a "show in this mode" switch per mode, so each mode
 * only shows the widgets you want. Switch with the mode key, /nexo mode, the command palette or the HUD editor.
 */
public final class Modes {
	public static final String[] NAMES = {"Normal", "PvP", "Grind"};
	public static final int NORMAL = 0, PVP = 1, GRIND = 2;

	private static final String[] PVP_ONLY = {"keystrokes", "cps", "combo", "atk_bar", "enemy", "enemy_cd", "shield_hud",
		"pearl_predictor", "cooldowns", "crit", "nearby_players"};
	private static final String[] GRIND_ONLY = {"held_count", "hunger", "session", "stats", "timers", "notes", "biome", "light"};

	public static int current;
	/** When the mode last changed (ms), used by the HUD animation engine to stagger widgets. */
	public static long changedAt;
	private static int previous;

	public static String name() {
		return NAMES[Math.floorMod(current, NAMES.length)];
	}

	/** 0..2 for normal / pvp / grind, -1 when unknown. */
	public static int parse(String s) {
		if (s == null) return -1;
		for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equalsIgnoreCase(s.trim())) return i;
		return -1;
	}

	public static void set(Minecraft mc, int mode) {
		int m = Math.floorMod(mode, NAMES.length);
		if (m == current) return;
		current = m;
		changedAt = System.currentTimeMillis();
		if (mc != null && mc.player != null) Toasts.push(mc, "HUD mode: " + NAMES[m]);
	}

	public static void cycle(Minecraft mc) {
		set(mc, current + 1);
	}

	/** Switches to a mode and remembers where you came from (used by PvP mode). */
	public static void enter(Minecraft mc, int mode) {
		if (current == mode) return;
		previous = current;
		set(mc, mode);
	}

	/** Goes back to the mode before enter(), but only if you are still in the mode that enter() set. */
	public static void leave(Minecraft mc, int mode) {
		if (current != mode) return;
		set(mc, previous == mode ? NORMAL : previous);
	}

	private static int preset(String[] ids, int only) {
		int n = 0;
		for (String id : ids) {
			Module m = Modules.byId(id);
			if (m instanceof HudModule h) {
				for (int i = 0; i < NAMES.length; i++) h.setMode(i, i == only);
				n++;
			}
		}
		return n;
	}

	/** Sets the obvious PvP widgets to PvP-only and the obvious grinding widgets to Grind-only. Returns how many widgets changed. */
	public static int applyPresets() {
		return preset(PVP_ONLY, PVP) + preset(GRIND_ONLY, GRIND);
	}

	private Modes() {}
}
