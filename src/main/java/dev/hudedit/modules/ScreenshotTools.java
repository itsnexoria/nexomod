package dev.hudedit.modules;

import com.mojang.blaze3d.platform.InputConstants;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

/** Clean screenshot (HUD hidden for a moment) with optional delay. Also /shot [seconds] and /screenshots. */
public final class ScreenshotTools extends Module {
	private final Setting.Bool hideHud = add(new Setting.Bool("hide", "Hide HUD in shot", true));
	private final Setting.Num delay = add(new Setting.Num("delay", "Key delay (s)", 0, 0, 10, 1));

	private KeyMapping key;
	private int phase, wait;
	private boolean savedHide;

	public ScreenshotTools() {
		super("screenshots", "Screenshot tools", "Clean screenshots with delay. Saved in the screenshots folder.",
			Category.UTILITY, true);
	}

	@Override
	public void registerKeys(KeyMapping.Category c) {
		key = KeyBindingHelper.registerKeyBinding(
			new KeyMapping("key.hudedit.screenshot_clean", InputConstants.Type.KEYSYM, InputConstants.KEY_F9, c));
	}

	public void request(int delayTicks) {
		phase = 1;
		wait = delayTicks;
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		while (key != null && key.consumeClick()) request(delay.i() * 20);
		if (phase == 1 && wait-- <= 0) {
			savedHide = mc.options.hideGui;
			if (hideHud.value) mc.options.hideGui = true;
			phase = 2;
			wait = 3;
		} else if (phase == 2 && wait-- <= 0) {
			Screenshot.grab(mc.gameDirectory, mc.getMainRenderTarget(),
				msg -> mc.execute(() -> mc.gui.getChat().addMessage(msg)));
			mc.options.hideGui = savedHide;
			phase = 0;
		}
	}

	@Override
	public void onDisable() {
		if (phase == 2) Minecraft.getInstance().options.hideGui = savedHide;
		phase = 0;
	}
}
