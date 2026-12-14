package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.hudedit.core.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Notification queue plus the triggers that feed it. Falls back to the action bar when the widget is off. */
public final class Toasts {
	public record Entry(String text, long born) {}

	public static final List<Entry> QUEUE = new ArrayList<>();
	private static boolean lowFood;
	private static Set<String> lowItems = new HashSet<>();
	private static final Set<String> reached = new HashSet<>();

	public static void reset() {
		lowFood = false;
		lowItems = new HashSet<>();
		reached.clear();
		QUEUE.clear();
	}

	public static void push(Minecraft mc, String msg) {
		if (Modules.NOTIFY != null && Modules.NOTIFY.enabled) {
			QUEUE.add(new Entry(msg, System.currentTimeMillis()));
			if (QUEUE.size() > 5) QUEUE.remove(0);
		} else if (mc.player != null) {
			mc.player.displayClientMessage(Component.literal(msg), true);
		}
	}

	public static void tick(Minecraft mc) {
		NotifyHud n = Modules.NOTIFY;
		LocalPlayer p = mc.player;
		if (n == null || !n.enabled || p == null) return;

		if (n.food.value) {
			int f = p.getFoodData().getFoodLevel();
			if (f <= 6 && !lowFood) {
				lowFood = true;
				push(mc, "Hunger is low");
			} else if (f > 8) {
				lowFood = false;
			}
		}

		if (n.durability.value) {
			Set<String> now = new HashSet<>();
			EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
			for (EquipmentSlot s : slots) {
				ItemStack st = p.getItemBySlot(s);
				if (st.isEmpty() || !st.isDamageableItem()) continue;
				int left = st.getMaxDamage() - st.getDamageValue();
				if (left * 10 > st.getMaxDamage()) continue;
				String key = s.getName() + ":" + st.getHoverName().getString();
				now.add(key);
				if (!lowItems.contains(key)) push(mc, st.getHoverName().getString() + " durability low");
			}
			lowItems = now;
		}

		if (n.waypoints.value) {
			for (WaypointStore.Waypoint w : WaypointStore.here(mc)) {
				double dx = w.x - p.getX(), dy = w.y - p.getY(), dz = w.z - p.getZ();
				double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
				if (d <= 6 && reached.add(w.name)) push(mc, "Reached " + w.name);
				else if (d > 20) reached.remove(w.name);
			}
		}
	}

	private Toasts() {}
}
