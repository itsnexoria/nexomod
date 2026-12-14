package dev.hudedit.modules;

import com.mojang.blaze3d.platform.InputConstants;

import dev.hudedit.core.Module;
import dev.hudedit.core.OptionBackup;
import dev.hudedit.core.Setting;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Small conveniences: keep playing when the window loses focus, auto respawn, auto walk. */
public final class QoL extends Module {
	private final Setting.Bool noPause = add(new Setting.Bool("nopause", "No pause when window unfocused", true));
	private final Setting.Bool respawn = add(new Setting.Bool("respawn", "Auto respawn", false));
	private final Setting.Num delay = add(new Setting.Num("delay", "Respawn delay (ticks)", 20, 0, 100, 5));

	private KeyMapping walkKey;
	private boolean walking, savedPause, captured;
	private int deadTicks;

	public QoL() {
		super("qol", "Quality of life", "No pause on unfocus, auto respawn, auto walk key.", Category.UTILITY, false);
	}

	@Override
	public void registerKeys(KeyMapping.Category cat) {
		walkKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.hudedit.autowalk", InputConstants.Type.KEYSYM, -1, cat));
	}

	@Override
	public void onEnable() {
		captured = false; // the original value is read on the first tick, after crash recovery has run
	}

	@Override
	public void onDisable() {
		Minecraft mc = Minecraft.getInstance();
		if (captured) {
			mc.options.pauseOnLostFocus = savedPause;
			OptionBackup.drop("qol:pauseOnLostFocus");
			captured = false;
		}
		if (walking) mc.options.keyUp.setDown(false);
		walking = false;
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (noPause.value) {
			if (!captured) {
				savedPause = mc.options.pauseOnLostFocus;
				OptionBackup.put("qol:pauseOnLostFocus", savedPause);
				captured = true;
			}
			mc.options.pauseOnLostFocus = false;
		}
		if (walkKey != null) {
			while (walkKey.consumeClick()) {
				walking = !walking;
				if (!walking) mc.options.keyUp.setDown(false);
			}
		}
		if (mc.player == null) {
			walking = false; // never keep auto-walking into the next world
			return;
		}
		if (walking && mc.screen == null) mc.options.keyUp.setDown(true);
		if (respawn.value && mc.player.isDeadOrDying()) {
			if (++deadTicks >= delay.i()) {
				mc.player.respawn();
				deadTicks = 0;
			}
		} else {
			deadTicks = 0;
		}
	}
}
