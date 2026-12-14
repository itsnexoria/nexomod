package dev.hudedit.modules;

import dev.hudedit.core.Hooks;
import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;

/**
 * Chunk-rebuild limiter: while you sprint, glide or fly, new chunk rebuilds are only scheduled on every Nth frame
 * instead of every frame. That takes load off the main thread exactly when the world is changing fastest; new
 * terrain just shows up a few frames later. Standing still or walking is untouched.
 */
public final class MotionSaver extends Module {
	private static MotionSaver INSTANCE;
	private static int counter;

	private final Setting.Num every = add(new Setting.Num("every", "Schedule rebuilds only every N-th frame (1 = off)", 2f, 1f, 6f, 1f));
	private final Setting.Bool sprint = add(new Setting.Bool("sprint", "While sprinting", true));
	private final Setting.Bool fly = add(new Setting.Bool("fly", "While flying or gliding", true));
	private final Setting.Num below = add(new Setting.Num("below", "Only when FPS is below (0 = always)", 0f, 0f, 240f, 10f));

	public MotionSaver() {
		super("motion_saver", "Chunk rebuild limiter", "Fewer chunk rebuilds per second while sprinting or flying (smoother FPS).",
			Category.UTILITY, false);
		INSTANCE = this;
	}

	/** Called once per frame from the level renderer; true = skip scheduling chunk rebuilds this frame. */
	public static boolean skipThisFrame() {
		Hooks.compile++;
		MotionSaver m = INSTANCE;
		Minecraft mc = Minecraft.getInstance();
		if (m == null || !m.enabled || mc.player == null || m.every.i() <= 1) return false;
		boolean fast = (m.sprint.value && mc.player.isSprinting())
			|| (m.fly.value && (mc.player.isFallFlying() || mc.player.getAbilities().flying));
		if (!fast || (m.below.i() > 0 && mc.getFps() >= m.below.i())) {
			counter = 0;
			return false;
		}
		return ++counter % m.every.i() != 0;
	}
}
