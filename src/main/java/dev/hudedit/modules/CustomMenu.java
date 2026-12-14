package dev.hudedit.modules;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import dev.hudedit.gui.NexoTitleScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;

/** Replaces the vanilla title screen with the Nexo menu. Hold Shift while the game starts to see the vanilla one. */
public final class CustomMenu extends Module {
	private static CustomMenu INSTANCE;

	private final Setting.Bool animate = add(new Setting.Bool("animate", "Animate the background (slow drift, mouse parallax, embers)", true));

	public CustomMenu() {
		super("custom_menu", "Custom main menu", "Replaces the vanilla title screen with the Nexo menu.", Category.UTILITY, false);
		INSTANCE = this;
	}

	public static boolean animated() {
		return INSTANCE == null || INSTANCE.animate.value;
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null) {
			NexoTitleScreen.passthrough = false; // back to the custom menu next time you leave a world
			return;
		}
		if (mc.screen instanceof TitleScreen && !NexoTitleScreen.passthrough && !mc.options.keyShift.isDown()) {
			mc.setScreen(new NexoTitleScreen());
		}
	}
}
