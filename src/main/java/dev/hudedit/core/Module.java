package dev.hudedit.core;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonObject;

public abstract class Module {
	public enum Category {
		HUD("HUD"), UTILITY("Utility"), VANILLA("Vanilla HUD");

		public final String label;

		Category(String label) { this.label = label; }
	}

	public final String id;
	public final String name;
	public final String description;
	public final Category category;
	public boolean enabled;
	public final List<Setting> settings = new ArrayList<>();

	protected Module(String id, String name, String description, Category category, boolean defaultEnabled) {
		this.id = id;
		this.name = name;
		this.description = description;
		this.category = category;
		this.enabled = defaultEnabled;
	}

	protected <T extends Setting> T add(T s) {
		settings.add(s);
		return s;
	}

	public void toggle() {
		setEnabled(!enabled);
	}

	public void setEnabled(boolean on) {
		if (enabled == on) return;
		enabled = on;
		if (on) Safe.clear(id);
		if (on) onEnable(); else onDisable();
	}

	/** Lets a module register extra keybinds (hold keys etc.). */
	public void registerKeys(net.minecraft.client.KeyMapping.Category category) {}

	public void onEnable() {}

	public void onDisable() {}

	/** Called every client tick while the module is enabled. */
	public void tick() {}

	public void load(JsonObject o) {
		try {
			if (o.has("enabled")) enabled = o.get("enabled").getAsBoolean();
		} catch (Exception quiet) {
			dev.hudedit.core.Log.debug("Module.load", quiet);
		}
		for (Setting s : settings) {
			try {
				s.load(o);
			} catch (Exception quiet) {
				// one bad or changed setting must never wipe the others
				dev.hudedit.core.Log.debug("Module.load", quiet);
			}
		}
	}

	public void save(JsonObject o) {
		o.addProperty("enabled", enabled);
		for (Setting s : settings) s.save(o);
	}

	public void resetToDefaults() {}

	/** Resets every setting of this module to its default (not position / scale). */
	public void resetSettings() {
		for (Setting s : settings) s.reset();
	}
}
