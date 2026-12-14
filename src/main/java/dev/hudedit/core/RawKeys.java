package dev.hudedit.core;

import java.lang.reflect.Method;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Reads the real (physical) state of a bound key straight from GLFW. KeyMapping.isDown() is only refreshed by key
 * events, so once a mod clears it (the Screenshot camera does) it stays false until the OS sends a key-repeat, which
 * made held movement keys stutter. Falls back to isDown() when anything about the lookup is unavailable.
 */
public final class RawKeys {
	private static Method handleMethod;
	private static boolean resolved, broken;

	private RawKeys() {
	}

	private static long handle(Minecraft mc) {
		if (broken) return 0L;
		try {
			Object window = mc.getWindow();
			if (!resolved) {
				resolved = true;
				for (String n : new String[] {"handle", "getWindow"}) {
					try {
						Method m = window.getClass().getMethod(n);
						if (m.getReturnType() == long.class) {
							handleMethod = m;
							break;
						}
					} catch (NoSuchMethodException ignored) {
					}
				}
			}
			if (handleMethod == null) {
				broken = true;
				return 0L;
			}
			return (long) handleMethod.invoke(window);
		} catch (Throwable t) {
			dev.hudedit.core.Log.debug("RawKeys.handle", t);
			broken = true;
			return 0L;
		}
	}

	/** True while the key bound to {@code km} is physically held down. */
	public static boolean down(Minecraft mc, KeyMapping km) {
		long h = handle(mc);
		if (h != 0L) {
			try {
				InputConstants.Key k = InputConstants.getKey(km.saveString());
				int v = k.getValue();
				if (v >= 0) {
					InputConstants.Type t = k.getType();
					if (t == InputConstants.Type.KEYSYM) return GLFW.glfwGetKey(h, v) == GLFW.GLFW_PRESS;
					if (t == InputConstants.Type.MOUSE) return GLFW.glfwGetMouseButton(h, v) == GLFW.GLFW_PRESS;
				}
			} catch (Throwable quiet) {
				dev.hudedit.core.Log.debug("RawKeys.down", quiet);
			}
		}
		return km.isDown();
	}
}
