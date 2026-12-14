package dev.hudedit.core;

/**
 * Allocation-light number formatting for code that runs every frame. String.format parses its pattern and builds a
 * Formatter each call; these build the string straight from a StringBuilder. Rounding is half-up like %.Nf.
 */
public final class Fmt {
	private static final long[] POW = {1, 10, 100, 1000};

	private Fmt() {
	}

	/** Like String.format(Locale.ROOT, "%.Nf", v) for N = 0..3. */
	public static String fixed(double v, int decimals) {
		return fixed(new StringBuilder(12), v, decimals).toString();
	}

	public static StringBuilder fixed(StringBuilder sb, double v, int decimals) {
		if (Double.isNaN(v)) return sb.append("NaN");
		if (Double.isInfinite(v)) return sb.append(v > 0 ? "Infinity" : "-Infinity");
		int d = Math.max(0, Math.min(3, decimals));
		long scaled = Math.round(Math.abs(v) * POW[d]);
		if (v < 0 && scaled != 0) sb.append('-');
		sb.append(scaled / POW[d]);
		if (d > 0) {
			sb.append('.');
			long frac = scaled % POW[d];
			for (long p = POW[d] / 10; p > frac && p > 1; p /= 10) sb.append('0');
			sb.append(frac);
		}
		return sb;
	}

	public static String f0(double v) {
		return fixed(v, 0);
	}

	public static String f1(double v) {
		return fixed(v, 1);
	}

	public static String f2(double v) {
		return fixed(v, 2);
	}

	/** Two digits with a leading zero ("%02d"). */
	public static String pad2(long v) {
		return v >= 0 && v < 10 ? "0" + v : Long.toString(v);
	}

	/** m:ss from seconds. */
	public static String mmss(long sec) {
		return (sec / 60) + ":" + pad2(sec % 60);
	}

	/** h:mm:ss from seconds. */
	public static String hmmss(long sec) {
		return (sec / 3600) + ":" + pad2(sec / 60 % 60) + ":" + pad2(sec % 60);
	}
}
