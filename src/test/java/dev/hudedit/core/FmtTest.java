package dev.hudedit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Locale;
import java.util.Random;

import org.junit.jupiter.api.Test;

class FmtTest {
	@Test
	void matchesStringFormat() {
		Random r = new Random(42);
		for (int i = 0; i < 20000; i++) {
			// avoid exact .x5 ties, where %.Nf rounds the exact binary value and Fmt rounds the scaled one
			double v = (r.nextDouble() - 0.5) * 20000 + 0.0001;
			for (int d = 0; d <= 2; d++) {
				String want = String.format(Locale.ROOT, "%." + d + "f", v).replaceFirst("^-(0(\\.0+)?)$", "$1"); // Fmt never prints "-0"
				assertEquals(want, Fmt.fixed(v, d), v + " d=" + d);
			}
		}
	}

	@Test
	void smallFractionsKeepLeadingZeros() {
		assertEquals("1.05", Fmt.f2(1.0501));
		assertEquals("0.007", Fmt.fixed(0.0071, 3));
		assertEquals("0.0", Fmt.f1(-0.01));
		assertEquals("-3.2", Fmt.f1(-3.21));
	}

	@Test
	void clockHelpers() {
		assertEquals("0:05", Fmt.mmss(5));
		assertEquals("2:30", Fmt.mmss(150));
		assertEquals("1:01:01", Fmt.hmmss(3661));
	}
}
