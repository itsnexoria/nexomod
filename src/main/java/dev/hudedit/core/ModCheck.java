package dev.hudedit.core;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.loader.api.FabricLoader;

/** Detects well-known optimization mods (by Fabric mod id) and warns when they overlap with Nexo's own modules. */
public final class ModCheck {
	private static final String[][] KNOWN = {
		{"sodium", "Sodium", "renderer, the biggest FPS gain"},
		{"lithium", "Lithium", "game logic"},
		{"ferritecore", "FerriteCore", "less RAM"},
		{"modernfix", "ModernFix", "less RAM and stutter"},
		{"immediatelyfast", "ImmediatelyFast", "faster UI / text"},
		{"sodium-extra", "Sodium Extra", "extra video options"},
		{"entityculling", "Entity Culling", "hides hidden entities"},
		{"moreculling", "More Culling", "hides hidden blocks / entities"},
		{"dynamicfps", "Dynamic FPS", "lowers FPS when unfocused"},
		{"exordium", "Exordium", "caches the HUD"},
		{"c2me", "C2ME", "multithreaded chunks"},
		{"iris", "Iris Shaders", "shaders (heavy on weak GPUs)"},
	};

	public static boolean has(String id) {
		try {
			return FabricLoader.getInstance().isModLoaded(id);
		} catch (Throwable t) {
			dev.hudedit.core.Log.debug("ModCheck.has", t);
			return false;
		}
	}

	private static boolean on(String moduleId) {
		Module m = Modules.byId(moduleId);
		return m != null && m.enabled;
	}

	public static List<String> conflicts() {
		List<String> c = new ArrayList<>();
		if ((has("entityculling") || has("moreculling")) && on("entity_cull")) {
			c.add("Entity Culling / More Culling is installed AND Nexo's Entity culling is on. They do the same job twice: turn one off (I would keep the mod and turn off Nexo's).");
		}
		if (has("dynamicfps") && on("fps_boost")) {
			c.add("Dynamic FPS and Nexo's FPS boost both change the frame cap when the window is unfocused. Turn off FPS boost > '30 FPS when window unfocused' or remove Dynamic FPS.");
		}
		if (has("sodium-extra") && on("particle_limit")) {
			c.add("Sodium Extra and Nexo's Particle limiter both reduce particles. Not harmful, but redundant.");
		}
		if (has("exordium")) {
			c.add("Exordium caches the HUD. If Nexo widgets look frozen or out of date, remove Exordium or disable its caching for modded HUD.");
		}
		if (has("iris")) {
			c.add("Iris shaders are very heavy on a weak GPU. Make sure a shader pack is not enabled if you want FPS.");
		}
		return c;
	}

	public static String summary() {
		StringBuilder have = new StringBuilder();
		for (String[] k : KNOWN) if (has(k[0])) have.append(have.length() > 0 ? ", " : "").append(k[1]);
		return have.length() == 0 ? "none of the usual FPS mods" : have.toString();
	}

	public static List<String> report() {
		List<String> o = new ArrayList<>();
		o.add("=== Optimization mods ===");
		o.add("Installed: " + summary());
		StringBuilder miss = new StringBuilder();
		for (String[] k : KNOWN) {
			boolean recommended = k[0].equals("sodium") || k[0].equals("lithium") || k[0].equals("ferritecore") || k[0].equals("modernfix");
			if (recommended && !has(k[0])) miss.append(miss.length() > 0 ? ", " : "").append(k[1]).append(" (").append(k[2]).append(")");
		}
		if (miss.length() > 0) o.add("Recommended but not found: " + miss);
		List<String> c = conflicts();
		if (c.isEmpty()) o.add("No overlaps with Nexo's own modules found.");
		else for (String s : c) o.add("! " + s);
		o.add("(Detected by Fabric mod id, so a mod that uses a different id will show as not installed.)");
		return o;
	}

	private ModCheck() {}
}
