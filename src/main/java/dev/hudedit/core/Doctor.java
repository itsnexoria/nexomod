package dev.hudedit.core;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;

/** The /nexo doctor health report (split out of Modules). */
final class Doctor {
	public static List<String> report(Minecraft mc) {
		List<String> out = new ArrayList<>();
		int on = 0;
		for (Module m : Modules.ALL) if (m.enabled) on++;
		out.add("Nexo Mod " + Modules.version() + (Modules.safeMode ? "  [SAFE MODE]" : ""));
		out.add("Modules: " + on + " on / " + Modules.ALL.size() + " total, crashed: " + Safe.ERRORS.size()
			+ (Safe.ERRORS.isEmpty() ? "" : " " + Safe.ERRORS.keySet()));
		try {
			out.add("Config: " + (Files.exists(ConfigStore.FILE) ? Files.size(ConfigStore.FILE) / 1024.0 + " KB" : "missing") + ", backup: "
				+ (Files.exists(ConfigStore.FILE.resolveSibling("hudedit.json.bak")) ? "yes" : "no"));
		} catch (Exception quiet) {
			dev.hudedit.core.Log.debug("Doctor.report", quiet);
		}
		out.add("Mixin hooks, calls so far (0 after a few minutes in a world = that hook did not apply): camera "
			+ dev.hudedit.modules.Freelook.camCalls + ", mouse turn " + Hooks.turn + ", entity render " + Hooks.render
			+ ", particles " + Hooks.particle + ", scroll " + Hooks.scroll + " (scroll stays 0 until you use the wheel), photo camera "
			+ Hooks.camPos + " (stays 0 until you use the screenshot camera)");
		try {
			var res = mc.getResourceManager().getResource(net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "textures/gui/sprites/widget/button.png"));
			out.add("Button textures come from pack: " + (res.isPresent() ? res.get().sourcePackId() : "not found")
				+ "  (Nexo buttons active = a mod / fabric pack; 'vanilla' = the Nexo override is not being applied)");
		} catch (Throwable t) {
			out.add("Button texture check failed: " + t);
		}
		out.add("Optimization mods found: " + ModCheck.summary() + (ModCheck.conflicts().isEmpty() ? "" : "  (" + ModCheck.conflicts().size() + " overlap warning(s), see /nexo mods)"));
		out.add("Frame spikes over 60 ms this session: " + dev.hudedit.modules.LagDoctor.total() + "  (/nexo lag explains them, /nexo jvm checks Java memory)");
		out.add("Weather hooks (calls so far): rain " + Hooks.rain + ", thunder " + Hooks.thunder
			+ ". Sky hook (time changer) calls: " + Hooks.timeSky
			+ ", chunk-rebuild hook calls: " + Hooks.compile + "  (0 after a few minutes in a world = that hook is not firing)");
		out.add("Module decisions: particle limiter " + dev.hudedit.modules.ParticleLimiter.calls + ", entity cull "
			+ dev.hudedit.modules.EntityCull.calls + ". HUD mode: " + Modes.name());
		Runtime rt = Runtime.getRuntime();
		out.add("Memory: " + (rt.totalMemory() - rt.freeMemory()) / 1048576 + " / " + rt.maxMemory() / 1048576 + " MB, FPS " + mc.getFps());
		out.add("Config schema " + ConfigMigrate.SCHEMA + ", exports: " + dev.hudedit.core.SettingsBundle.list().size()
			+ (ConfigStore.orphanIds().isEmpty() ? "" : ", settings kept for modules this version lacks: " + ConfigStore.orphanIds()));
		out.add("Keybind profile: " + KeyProfiles.active + " (" + KeyProfiles.PROFILES.size() + " profiles)");
		if (!Modules.GUARD_FAILED.isEmpty()) out.add("Internal tasks that threw an error (see latest.log): " + Modules.GUARD_FAILED);
		return out;
	}

	private Doctor() {
	}
}
