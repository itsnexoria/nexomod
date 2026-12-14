package dev.hudedit.modules;

import com.mojang.blaze3d.platform.InputConstants;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Hold a key to look around without turning your player. Camera is driven by mixins. */
public final class Freelook extends Module {
	public static boolean active;
	public static float yaw, pitch;
	public static float sens = 0.15f;
	public static boolean invertY;
	/** Counts camera hook invocations; if freelook is active and this never moves, the camera mixin did not apply. */
	public static long camCalls;
	public static boolean hookBroken;
	private int activeTicks;
	private long callsAtStart;

	private final Setting.Bool thirdPerson = add(new Setting.Bool("third", "Switch to third person", true));
	private final Setting.Choice mode = add(new Setting.Choice("mode", "Key mode", 0, "Hold", "Toggle"));
	private final Setting.Num sensitivity = add(new Setting.Num("sens", "Look sensitivity %", 100, 20, 300, 10));
	private final Setting.Bool invert = add(new Setting.Bool("invert", "Invert Y", false));
	private boolean toggled;
	private KeyMapping key;
	private CameraType saved;

	public Freelook() {
		super("freelook", "Freelook", "Hold the key to look around freely.", Category.UTILITY, true);
	}

	@Override
	public void registerKeys(KeyMapping.Category c) {
		key = KeyBindingHelper.registerKeyBinding(
			new KeyMapping("key.hudedit.freelook", InputConstants.Type.KEYSYM, InputConstants.KEY_LALT, c));
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			active = false;
			toggled = false;
			return;
		}
		if (key == null || PhotoCamera.active) return; // the screenshot camera drives freelook while it is on
		sens = sensitivity.value / 100f * 0.15f;
		invertY = invert.value;
		boolean down;
		if (mode.index == 1) {
			while (key.consumeClick()) toggled = !toggled;
			down = toggled;
		} else {
			toggled = false;
			down = key.isDown() && mc.screen == null;
		}
		if (active && mc.isWindowActive() && ++activeTicks >= 40 && camCalls == callsAtStart) {
			hookBroken = true;
			toggled = false;
			stop(mc);
			Toasts.push(mc, "Freelook disabled: camera hook did not apply on this game version");
			return;
		}
		if (down && !active && !hookBroken) {
			active = true;
			activeTicks = 0;
			callsAtStart = camCalls;
			yaw = mc.player.getYRot();
			pitch = mc.player.getXRot();
			saved = mc.options.getCameraType();
			if (thirdPerson.value) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		} else if (!down && active) {
			stop(mc);
		}
	}

	private void stop(Minecraft mc) {
		active = false;
		if (thirdPerson.value && saved != null) mc.options.setCameraType(saved);
	}

	@Override
	public void onDisable() {
		toggled = false;
		if (active) stop(Minecraft.getInstance());
	}
}
