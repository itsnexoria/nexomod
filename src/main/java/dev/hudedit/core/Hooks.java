package dev.hudedit.core;

/** Call counters for the mixin hooks, shown by /nexo doctor so a hook that did not apply on a game version is easy to spot. */
public final class Hooks {
	public static long turn, scroll, render, particle, camPos, rain, thunder, timeSky, compile;

	private Hooks() {}
}
