package dev.hudedit.modules;

import java.util.HashMap;
import java.util.Map;

import com.google.gson.JsonObject;

import dev.hudedit.core.Module;
import dev.hudedit.core.Modules;
import dev.hudedit.core.Setting;

/** One key for combat: turns on the PvP widgets, optional FPS boost and calm visuals; restores everything on exit. */
public final class PvpMode extends Module {
	private static final String[] PACK = {"keystrokes", "cps", "armor_hud", "enemy", "combo", "atk_bar", "effects_list"};
	private final Setting.Bool pack = add(new Setting.Bool("pack", "Enable PvP widgets", true));
	private final Setting.Bool boost = add(new Setting.Bool("boost", "Enable FPS boost", true));
	private final Setting.Bool calm = add(new Setting.Bool("calm", "Enable Visual tweaks", true));
	private final Map<String, Boolean> saved = new HashMap<>();

	public PvpMode() {
		super("pvp_mode", "PvP mode", "One switch: PvP widgets + FPS boost + calm visuals. Restores on exit.", Category.UTILITY, false);
	}

	private void force(String id, boolean on) {
		Module m = Modules.byId(id);
		if (m == null) return;
		saved.putIfAbsent(id, m.enabled);
		m.setEnabled(on);
	}

	private boolean fromSave;

	/** Remember what the forced modules were before PvP mode, so a restart in PvP mode can still restore them. */
	@Override
	public void save(JsonObject o) {
		super.save(o);
		if (enabled && !saved.isEmpty()) {
			JsonObject r = new JsonObject();
			for (var e : saved.entrySet()) r.addProperty(e.getKey(), e.getValue());
			o.add("restore", r);
		}
	}

	@Override
	public void load(JsonObject o) {
		super.load(o);
		saved.clear();
		fromSave = false;
		try {
			if (o.has("restore")) {
				for (var e : o.getAsJsonObject("restore").entrySet()) saved.put(e.getKey(), e.getValue().getAsBoolean());
				fromSave = !saved.isEmpty();
			}
		} catch (Exception quiet) {
			dev.hudedit.core.Log.debug("PvpMode.load", quiet);
		}
	}

	@Override
	public void onEnable() {
		if (fromSave) {
			fromSave = false;
			return;
		}
		saved.clear();
		dev.hudedit.core.Modes.enter(net.minecraft.client.Minecraft.getInstance(), dev.hudedit.core.Modes.PVP);
		if (pack.value) for (String id : PACK) force(id, true);
		if (boost.value) {
			force("fps_boost", true);
			force("entity_cull", true);
		}
		if (calm.value) force("visual_tweaks", true);
	}

	@Override
	public void onDisable() {
		for (var e : saved.entrySet()) {
			Module m = Modules.byId(e.getKey());
			if (m != null) m.setEnabled(e.getValue());
		}
		saved.clear();
		dev.hudedit.core.Modes.leave(net.minecraft.client.Minecraft.getInstance(), dev.hudedit.core.Modes.PVP);
	}
}
