package dev.hudedit.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/** Tab-completion matching for the commands. No Minecraft classes in here so it can be unit tested. */
public final class Completion {
	private Completion() {
	}

	/** Options that start with what was typed so far (ignoring case), sorted, without duplicates. */
	public static List<String> filter(String typed, Collection<String> options) {
		String p = typed == null ? "" : typed.toLowerCase(Locale.ROOT);
		List<String> out = new ArrayList<>();
		for (String o : options) if (o != null && o.toLowerCase(Locale.ROOT).startsWith(p) && !out.contains(o)) out.add(o);
		out.sort(String.CASE_INSENSITIVE_ORDER);
		return out;
	}
}
