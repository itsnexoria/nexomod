package dev.hudedit.modules;

import com.mojang.blaze3d.platform.InputConstants;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Copy coordinates with a key. Commands: /coords (share in chat), /coords copy, /convert, /wp dist <name>. */
public final class CoordTools extends Module {
	private final Setting.Choice format = add(new Setting.Choice("format", "Copy format", 0, "x y z", "x, y, z"));
	private KeyMapping key;

	public CoordTools() {
		super("coordtools", "Coordinate tools", "Copy/share coordinates (/nexo coords, /nexo convert, /nexo wp dist).",
			Category.UTILITY, true);
	}

	@Override
	public void registerKeys(KeyMapping.Category c) {
		key = KeyBindingHelper.registerKeyBinding(
			new KeyMapping("key.hudedit.copy_coords", InputConstants.Type.KEYSYM, -1, c));
	}

	public String text(Minecraft mc) {
		String sep = format.index == 1 ? ", " : " ";
		return mc.player.getBlockX() + sep + mc.player.getBlockY() + sep + mc.player.getBlockZ();
	}

	public void copy(Minecraft mc) {
		if (mc.player == null) return;
		String s = text(mc);
		mc.keyboardHandler.setClipboard(s);
		Toasts.push(mc, "Copied: " + s);
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		while (key != null && key.consumeClick()) copy(mc);
	}
}
