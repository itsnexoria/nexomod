package dev.hudedit.core;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.regex.Pattern;

/** Rules for the daily automatic settings backups (auto-YYYY-MM-DD). No Minecraft classes in here so it can be unit tested. */
public final class BackupRotation {
	public static final String PREFIX = "auto-";
	private static final Pattern AUTO = Pattern.compile("auto-\\d{4}-\\d{2}-\\d{2}");

	private BackupRotation() {
	}

	public static String nameFor(LocalDate day) {
		return PREFIX + day;
	}

	/** True when there is no backup for this day yet. */
	public static boolean due(Collection<String> names, LocalDate today) {
		return !names.contains(nameFor(today));
	}

	/** The oldest automatic backups beyond the newest `keep`. Exports with other names (yours) are never listed. */
	public static List<String> toDelete(Collection<String> names, int keep) {
		List<String> auto = new ArrayList<>();
		for (String n : names) if (AUTO.matcher(n).matches()) auto.add(n);
		auto.sort(null); // ISO dates sort oldest to newest
		int extra = auto.size() - Math.max(0, keep);
		return extra <= 0 ? new ArrayList<>() : new ArrayList<>(auto.subList(0, extra));
	}
}
