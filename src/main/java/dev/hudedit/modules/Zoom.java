package dev.hudedit.modules;

import com.mojang.blaze3d.platform.InputConstants;

import dev.hudedit.core.Module;
import dev.hudedit.core.OptionBackup;
import dev.hudedit.core.Setting;
import dev.hudedit.mixin.OptionInstanceAccessor;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Hold to zoom. Smooth animation, scroll wheel adjusts the level, and FOV can go below the vanilla minimum. */
public final class Zoom extends Module {
	public static Zoom INSTANCE;

	private final Setting.Num fov = add(new Setting.Num("fov", "Zoom FOV", 30, 5, 70, 5));
	private final Setting.Bool smooth = add(new Setting.Bool("smooth", "Smooth animation", true));
	private final Setting.Bool scroll = add(new Setting.Bool("scroll", "Scroll to adjust", true));
	private final Setting.Bool lowerSens = add(new Setting.Bool("sens", "Lower sensitivity", true));

	private final Setting.Num speed = add(new Setting.Num("speed", "Animation speed", 14, 4, 30, 1));
	private final Setting.Num step = add(new Setting.Num("step", "Scroll step", 3, 1, 8, 1));
	private final Setting.Choice mode = add(new Setting.Choice("mode", "Key mode", 0, "Hold", "Toggle"));
	private final Setting.Bool remember = add(new Setting.Bool("remember", "Remember scrolled level", false));
	private boolean toggled;
	private KeyMapping key;
	private boolean pressed, running;
	private int savedFov;
	private double savedSens, cur;
	private float level;
	private long lastNs;

	public Zoom() {
		super("zoom", "Zoom", "Hold the zoom key. Scroll changes the level.", Category.UTILITY, true);
		INSTANCE = this;
	}

	@Override
	public void registerKeys(KeyMapping.Category c) {
		key = KeyBindingHelper.registerKeyBinding(
			new KeyMapping("key.hudedit.zoom", InputConstants.Type.KEYSYM, InputConstants.KEY_C, c));
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (key == null || mc.level == null) return;
		boolean down;
		if (mode.index == 1) {
			while (key.consumeClick()) toggled = !toggled;
			down = toggled && mc.screen == null;
		} else {
			toggled = false;
			down = key.isDown() && mc.screen == null;
		}
		if (down && !pressed) {
			pressed = true;
			if (!running) {
				running = true;
				savedFov = mc.options.fov().get();
				savedSens = mc.options.sensitivity().get();
				OptionBackup.put("zoom:fov", savedFov);
				OptionBackup.put("zoom:sensitivity", savedSens);
				cur = savedFov;
				lastNs = System.nanoTime();
			}
			if (!remember.value || level <= 0f) level = fov.value;
		} else if (!down && pressed) {
			pressed = false;
		}
		if (mc.options.hideGui) frame();
	}

	/** Called every rendered frame (and from tick when the HUD is hidden). */
	public void frame() {
		if (!running) return;
		Minecraft mc = Minecraft.getInstance();
		long n = System.nanoTime();
		float dt = (n - lastNs) / 1e9f;
		lastNs = n;
		double target = pressed ? level : savedFov;
		cur = smooth.value ? cur + (target - cur) * Math.min(1.0, dt * speed.value) : target;
		if (!pressed && Math.abs(cur - savedFov) < 0.6) {
			restore(mc);
			return;
		}
		setFov(mc, (int) Math.round(cur));
		if (lowerSens.value) mc.options.sensitivity().set(savedSens * cur / savedFov);
	}

	private static void setFov(Minecraft mc, int v) {
		((OptionInstanceAccessor) (Object) mc.options.fov()).hudedit$setValue(Integer.valueOf(v));
	}

	private void restore(Minecraft mc) {
		running = false;
		pressed = false;
		setFov(mc, savedFov);
		mc.options.sensitivity().set(savedSens);
		OptionBackup.drop("zoom:fov");
		OptionBackup.drop("zoom:sensitivity");
	}

	/** Called from the mouse scroll mixin; returns true if the scroll was consumed. */
	public static boolean onScroll(double dy) {
		Zoom z = INSTANCE;
		if (z == null || !z.enabled || !z.pressed || !z.scroll.value) return false;
		z.level = Math.max(4f, Math.min(70f, z.level - (float) dy * z.step.value));
		return true;
	}

	@Override
	public void onDisable() {
		toggled = false;
		if (running) restore(Minecraft.getInstance());
	}
}
