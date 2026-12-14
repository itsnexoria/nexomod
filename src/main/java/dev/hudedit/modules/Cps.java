package dev.hudedit.modules;

import java.util.ArrayDeque;
import java.util.List;

import dev.hudedit.core.HudModule.Anchor;
import dev.hudedit.core.TextHud;
import net.minecraft.client.Minecraft;

/** Clicks-per-second tracking by polling the attack/use keys every frame. */
public final class Cps {
	private static final ArrayDeque<Long> LEFT = new ArrayDeque<>();
	private static final ArrayDeque<Long> RIGHT = new ArrayDeque<>();
	private static boolean prevL, prevR;

	public static void poll(Minecraft mc) {
		boolean l = mc.options.keyAttack.isDown(), r = mc.options.keyUse.isDown();
		long now = System.currentTimeMillis();
		if (l && !prevL) LEFT.add(now);
		if (r && !prevR) RIGHT.add(now);
		prevL = l;
		prevR = r;
		prune(LEFT, now);
		prune(RIGHT, now);
	}

	private static void prune(ArrayDeque<Long> q, long now) {
		while (!q.isEmpty() && now - q.peekFirst() > 1000) q.pollFirst();
	}

	public static int left() { return LEFT.size(); }

	public static int right() { return RIGHT.size(); }

	public static TextHud widget() {
		return new TextHud("cps", "CPS", "Clicks per second (left | right).", Anchor.TL, 4, 106, false,
			"CPS: 0 | 0", mc -> {
				poll(mc);
				return List.of("CPS: " + left() + " | " + right());
			});
	}

	private Cps() {}
}
