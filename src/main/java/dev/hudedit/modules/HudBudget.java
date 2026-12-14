package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.hudedit.core.Fmt;
import dev.hudedit.core.Module;
import dev.hudedit.core.Modules;
import dev.hudedit.core.Safe;
import dev.hudedit.core.Setting;
import net.minecraft.client.Minecraft;

/**
 * Watches how long each widget takes to draw (the numbers the Performance meter shows). A widget that stays over the limit is
 * reported, or switched off if you choose that; widgets it switched off come back when the module is turned off.
 */
public final class HudBudget extends Module {
	private final Setting.Num limit = add(new Setting.Num("limit", "Cost limit per widget (microseconds per frame)", 400f, 100f, 3000f, 50f));
	private final Setting.Num grace = add(new Setting.Num("grace", "Only after it stays over for (seconds)", 8f, 3f, 60f, 1f));
	private final Setting.Choice action = add(new Setting.Choice("action", "When a widget is too costly", 0, "Only tell me", "Switch it off"));

	private final Map<String, Integer> over = new HashMap<>();
	private final List<String> switchedOff = new ArrayList<>();

	public HudBudget() {
		super("hud_budget", "HUD budget", "Tells you (or switches off) a widget that eats too much frame time.", Category.UTILITY, false);
	}

	@Override
	public void onDisable() {
		for (String id : switchedOff) {
			Module m = Modules.byId(id);
			if (m != null && !m.enabled) m.setEnabled(true);
		}
		switchedOff.clear();
		over.clear();
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.player.tickCount % 20 != 0) return;
		for (Map.Entry<String, Float> e : Safe.costs().entrySet()) {
			String id = e.getKey();
			Module m = Modules.byId(id);
			if (m == null || !m.enabled || id.equals("perf")) {
				over.remove(id);
				continue;
			}
			if (e.getValue() <= limit.value) {
				over.remove(id);
				continue;
			}
			int n = over.merge(id, 1, Integer::sum);
			if (n == grace.i()) {
				String msg = m.name + " costs " + Fmt.f0(e.getValue()) + " us per frame";
				if (action.index == 1) {
					m.setEnabled(false);
					switchedOff.add(id);
					Toasts.push(mc, "HUD budget: switched off " + m.name + " (" + Fmt.f0(e.getValue()) + " us)");
				} else {
					Toasts.push(mc, "HUD budget: " + msg);
				}
			}
		}
	}
}
