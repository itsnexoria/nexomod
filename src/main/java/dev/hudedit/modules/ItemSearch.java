package dev.hudedit.modules;

import java.util.Locale;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/** The current item search ("/nexo search diamond", also set by "/nexo find"): previews highlight matches and dim the rest. */
public final class ItemSearch {
	private static String query = "";

	private ItemSearch() {
	}

	public static void set(String q) {
		query = q == null ? "" : q.toLowerCase(Locale.ROOT).trim();
	}

	public static String get() {
		return query;
	}

	public static boolean active() {
		return !query.isEmpty();
	}

	/** True when the name or the item id contains every word of the search. */
	public static boolean matches(String name, String id) {
		if (query.isEmpty()) return true;
		String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
		String i = id == null ? "" : id.toLowerCase(Locale.ROOT);
		for (String w : query.split("\\s+")) {
			if (!n.contains(w) && !i.contains(w) && !i.contains(w.replace(' ', '_'))) return false;
		}
		return true;
	}

	public static boolean matches(ItemStack st) {
		if (st == null || st.isEmpty()) return false;
		return matches(st.getHoverName().getString(), BuiltInRegistries.ITEM.getKey(st.getItem()).getPath());
	}
}
