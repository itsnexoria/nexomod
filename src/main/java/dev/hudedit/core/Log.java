package dev.hudedit.core;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** One logger for the whole mod, so everything shows up in latest.log with a proper level and the [hudedit] name. */
public final class Log {
	private static final Logger L = LoggerFactory.getLogger("hudedit");

	private Log() {
	}

	public static void debug(String msg) {
		L.debug(msg);
	}

	/** For catches that are expected to fail now and then (bad user input, a file that is not there): visible with debug logging only. */
	public static void debug(String msg, Throwable t) {
		if (L.isDebugEnabled()) L.debug(msg + ": " + t);
	}

	public static void info(String msg) {
		L.info(msg);
	}

	public static void warn(String msg) {
		L.warn(msg);
	}

	public static void warn(String msg, Throwable t) {
		L.warn(msg, t);
	}

	public static void error(String msg, Throwable t) {
		L.error(msg, t);
	}
}
