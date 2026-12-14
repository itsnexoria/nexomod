package dev.hudedit.core;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.client.resources.language.I18n;

/**
 * Display text for modules and settings. The English text in the code is the fallback; a language file can translate any of it with keys
 * hudedit.module.&lt;id&gt;.name / .desc and hudedit.setting.&lt;module&gt;.&lt;key&gt;. "/nexo lang" writes a file listing every key to start from.
 */
public final class Tr {
	private Tr() {
	}

	private static String or(String key, String fallback) {
		return I18n.exists(key) ? I18n.get(key) : fallback;
	}

	/** Any other text: the language file entry when there is one, else the English text given here. */
	public static String t(String key, String fallback) {
		return or(key, fallback);
	}

	public static String name(Module m) {
		return or("hudedit.module." + m.id + ".name", m.name);
	}

	public static String desc(Module m) {
		return or("hudedit.module." + m.id + ".desc", m.description);
	}

	public static String label(Module m, Setting s) {
		return or("hudedit.setting." + m.id + "." + s.key, s.label);
	}

	public static String category(Module.Category c) {
		return or("hudedit.category." + c.name().toLowerCase(java.util.Locale.ROOT), c.label);
	}

	/** Every translatable text of every module, in the shape of a language file. */
	public static Map<String, String> allKeys() {
		Map<String, String> out = new LinkedHashMap<>();
		for (Module.Category c : Module.Category.values()) out.put("hudedit.category." + c.name().toLowerCase(java.util.Locale.ROOT), c.label);
		for (Module m : Modules.ALL) {
			out.put("hudedit.module." + m.id + ".name", m.name);
			out.put("hudedit.module." + m.id + ".desc", m.description);
			for (Setting s : m.settings) out.put("hudedit.setting." + m.id + "." + s.key, s.label);
		}
		return out;
	}
}
