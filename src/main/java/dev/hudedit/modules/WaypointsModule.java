package dev.hudedit.modules;

import com.mojang.blaze3d.platform.InputConstants;

import dev.hudedit.core.Module;
import dev.hudedit.core.Setting;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Quick-add key and death marker. Commands: /wp add|del|list. Shown via the Waypoints widget and minimap. */
public final class WaypointsModule extends Module {
	private final Setting.Bool death = add(new Setting.Bool("death", "Death marker", true));
	private final Setting.Num deathMinutes = add(new Setting.Num("deathMinutes", "Death waypoint lasts (minutes, 0 = forever)", 30f, 0f, 240f, 5f));
	private KeyMapping addKey;

	public WaypointsModule() {
		super("waypoints", "Waypoints", "Save locations (key B or /nexo wp add <name>) and mark where you died.",
			Category.UTILITY, true);
	}

	@Override
	public void registerKeys(KeyMapping.Category c) {
		addKey = KeyBindingHelper.registerKeyBinding(
			new KeyMapping("key.hudedit.waypoint_add", InputConstants.Type.KEYSYM, InputConstants.KEY_B, c));
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		if (death.value) WaypointStore.tickDeath(mc, deathMinutes.i());
		while (addKey != null && addKey.consumeClick()) {
			String name = "WP" + (WaypointStore.here(mc).size() + 1);
			WaypointStore.add(mc, name, mc.player.getX(), mc.player.getY(), mc.player.getZ());
			mc.player.displayClientMessage(Component.literal("Waypoint saved: " + name), true);
		}
	}
}
