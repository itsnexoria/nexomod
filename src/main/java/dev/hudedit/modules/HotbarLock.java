package dev.hudedit.modules;

import com.mojang.blaze3d.platform.InputConstants;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Hotbar slot lock: while your locked slot (say your PvP sword) is selected the scroll wheel cannot move you off it by
 * accident. Number keys and the swap key still work, and holding the "scroll anyway" key lets the wheel through.
 */
public final class HotbarLock extends Module {
	private static HotbarLock INSTANCE;

	private final Setting.Num slot = add(new Setting.Num("slot", "Locked hotbar slot", 1f, 1f, 9f, 1f));
	private KeyMapping hold;

	public HotbarLock() {
		super("hotbar_lock", "Hotbar slot lock", "The scroll wheel cannot move you off your locked slot (number keys still work).",
			Category.UTILITY, false);
		INSTANCE = this;
	}

	@Override
	public void registerKeys(KeyMapping.Category c) {
		hold = KeyBindingHelper.registerKeyBinding(
			new KeyMapping("key.hudedit.hotbar_lock_hold", InputConstants.Type.KEYSYM, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_CONTROL, c));
	}

	/** True when this scroll event must be swallowed. */
	public static boolean blocksScroll() {
		HotbarLock l = INSTANCE;
		Minecraft mc = Minecraft.getInstance();
		if (l == null || !l.enabled || mc.player == null || mc.screen != null) return false;
		if (mc.player.getInventory().getSelectedSlot() != l.slot.i() - 1) return false;
		return l.hold == null || !l.hold.isDown();
	}
}
