package dev.hudedit.modules;

import com.mojang.blaze3d.platform.InputConstants;

import dev.hudedit.core.Hooks;
import dev.hudedit.core.Module;
import dev.hudedit.core.RawKeys;
import dev.hudedit.core.Setting;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

/**
 * Screenshot camera: a free-flying camera that leaves your player standing still. WASD move, Space up, Shift down,
 * Sprint = fast, mouse wheel = speed. Your player cannot move or act while it is on, so use it somewhere safe.
 * Rotation reuses the Freelook hooks, position uses its own camera hook.
 */
public final class PhotoCamera extends Module {
	public static boolean active;

	private static PhotoCamera INSTANCE;
	private static double x, y, z, vx, vy, vz, ox, oy, oz;
	private static int inF, inS, inU;
	private static boolean fast;
	private static long last;
	private static float speed = 8f;

	private final Setting.Num range = add(new Setting.Num("range", "Max distance from you (blocks)", 64, 10, 200, 5));
	private final Setting.Num startSpeed = add(new Setting.Num("speed", "Start speed (blocks / s)", 8, 2, 40, 1));
	private final Setting.Num smooth = add(new Setting.Num("smooth", "Smoothing (0 = instant)", 3, 0, 10, 1));
	private final Setting.Bool hideHud = add(new Setting.Bool("hidehud", "Hide the HUD while on", true));
	private final Setting.Bool third = add(new Setting.Bool("third", "Show my player model", true));
	private final Setting.Bool exitOnHurt = add(new Setting.Bool("hurt", "Exit when I take damage", true));

	private KeyMapping key;
	private CameraType savedType;
	private boolean savedHide;
	private int activeTicks;
	private long posCallsAtStart, rotCallsAtStart;

	public PhotoCamera() {
		super("photo_camera", "Screenshot camera", "Free camera for screenshots: your player stays put, the camera flies.", Category.UTILITY, true);
		INSTANCE = this;
	}

	public static void init() {
		ClientTickEvents.START_CLIENT_TICK.register(PhotoCamera::startTick);
	}

	@Override
	public void registerKeys(KeyMapping.Category c) {
		key = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.hudedit.photo_camera", InputConstants.Type.KEYSYM, InputConstants.KEY_F8, c));
	}

	/** Runs before the player's own tick: reads the movement keys for the camera, then releases them so the player stays still. */
	private static void startTick(Minecraft mc) {
		if (!active || mc.player == null) return;
		Options o = mc.options;
		boolean live = mc.screen == null && mc.isWindowActive();
		inF = live ? (RawKeys.down(mc, o.keyUp) ? 1 : 0) - (RawKeys.down(mc, o.keyDown) ? 1 : 0) : 0;
		inS = live ? (RawKeys.down(mc, o.keyRight) ? 1 : 0) - (RawKeys.down(mc, o.keyLeft) ? 1 : 0) : 0;
		inU = live ? (RawKeys.down(mc, o.keyJump) ? 1 : 0) - (RawKeys.down(mc, o.keyShift) ? 1 : 0) : 0;
		fast = live && RawKeys.down(mc, o.keySprint);
		o.keyUp.setDown(false);
		o.keyDown.setDown(false);
		o.keyLeft.setDown(false);
		o.keyRight.setDown(false);
		o.keyJump.setDown(false);
		o.keyShift.setDown(false);
		o.keySprint.setDown(false);
		o.keyAttack.setDown(false);
		o.keyUse.setDown(false);
	}

	/** Called every frame by the camera mixin: moves the camera and returns its position. */
	public static double[] position() {
		long now = System.nanoTime();
		double dt = Math.min(0.1, (now - last) / 1e9);
		last = now;
		PhotoCamera m = INSTANCE;
		double yaw = Math.toRadians(Freelook.yaw), pit = Math.toRadians(Freelook.pitch);
		double fx = -Math.sin(yaw) * Math.cos(pit), fy = -Math.sin(pit), fz = Math.cos(yaw) * Math.cos(pit);
		double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
		double sp = speed * (fast ? 3 : 1);
		double tx = (fx * inF + rx * inS) * sp, ty = (fy * inF + inU) * sp, tz = (fz * inF + rz * inS) * sp;
		double k = Math.min(1.0, dt * (14 - (m == null ? 3 : m.smooth.value) * 1.2));
		vx += (tx - vx) * k;
		vy += (ty - vy) * k;
		vz += (tz - vz) * k;
		x += vx * dt;
		y += vy * dt;
		z += vz * dt;
		double max = m == null ? 64 : m.range.value;
		double dx = x - ox, dy = y - oy, dz = z - oz, d = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (d > max) {
			x = ox + dx * max / d;
			y = oy + dy * max / d;
			z = oz + dz * max / d;
		}
		return new double[] {x, y, z};
	}

	/** Mouse wheel changes the camera speed while it is on. Returns true when the scroll was used. */
	public static boolean onScroll(double yOffset) {
		if (!active) return false;
		speed = Math.max(1f, Math.min(80f, speed * (yOffset > 0 ? 1.25f : 0.8f)));
		Minecraft mc = Minecraft.getInstance();
		Toasts.push(mc, "Camera speed " + Math.round(speed) + " blocks/s");
		return true;
	}

	public static void toggleNow(Minecraft mc) {
		PhotoCamera m = INSTANCE;
		if (m == null || !m.enabled) {
			Toasts.push(mc, "Screenshot camera is turned off in the Nexo menu");
			return;
		}
		if (active) m.stop(mc); else m.start(mc);
	}

	private void start(Minecraft mc) {
		if (mc.player == null || mc.screen != null || Freelook.active) return;
		if (Freelook.hookBroken) {
			Toasts.push(mc, "Screenshot camera unavailable: the camera hook did not apply on this game version");
			return;
		}
		ox = mc.player.getX();
		oy = mc.player.getEyeY();
		oz = mc.player.getZ();
		x = ox;
		y = oy;
		z = oz;
		vx = vy = vz = 0;
		speed = startSpeed.value;
		last = System.nanoTime();
		Freelook.yaw = mc.player.getYRot();
		Freelook.pitch = mc.player.getXRot();
		Freelook.active = true;
		savedType = mc.options.getCameraType();
		if (third.value) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		savedHide = mc.options.hideGui;
		if (hideHud.value) mc.options.hideGui = true;
		active = true;
		activeTicks = 0;
		posCallsAtStart = Hooks.camPos;
		rotCallsAtStart = Freelook.camCalls;
		Toasts.push(mc, "Screenshot camera ON: WASD / Space / Shift fly, wheel = speed, press the key again to exit");
	}

	private void stop(Minecraft mc) {
		active = false;
		Freelook.active = false;
		inF = inS = inU = 0;
		fast = false;
		if (savedType != null) mc.options.setCameraType(savedType);
		mc.options.hideGui = savedHide;
	}

	@Override
	public void onDisable() {
		if (active) stop(Minecraft.getInstance());
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		boolean pressed = false;
		while (key != null && key.consumeClick()) pressed = true;
		if (mc.player == null) {
			if (active) stop(mc);
			return;
		}
		if (pressed && mc.screen == null) {
			if (active) stop(mc); else start(mc);
			return;
		}
		if (!active) return;
		if (exitOnHurt.value && mc.player.hurtTime > 0) {
			stop(mc);
			Toasts.push(mc, "Screenshot camera off: you took damage");
			return;
		}
		if (mc.isWindowActive() && ++activeTicks >= 40 && (Hooks.camPos == posCallsAtStart || Freelook.camCalls == rotCallsAtStart)) {
			stop(mc);
			Toasts.push(mc, "Screenshot camera disabled: a camera hook did not apply on this game version");
		}
	}
}
