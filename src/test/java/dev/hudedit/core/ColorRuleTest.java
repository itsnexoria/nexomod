package dev.hudedit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ColorRuleTest {
	@Test
	void higherIsBetter() {
		assertEquals(0, ColorRule.tint(1, 40, 20, 60));
		assertEquals(ColorRule.WARN, ColorRule.tint(1, 40, 20, 30));
		assertEquals(ColorRule.BAD, ColorRule.tint(1, 40, 20, 10));
		assertEquals(ColorRule.BAD, ColorRule.tint(1, 40, 20, 20)); // boundary counts as bad
	}

	@Test
	void lowerIsBetter() {
		assertEquals(0, ColorRule.tint(2, 80, 150, 40));
		assertEquals(ColorRule.WARN, ColorRule.tint(2, 80, 150, 100));
		assertEquals(ColorRule.BAD, ColorRule.tint(2, 80, 150, 200));
	}

	@Test
	void offKeepsNormalColour() {
		assertEquals(0, ColorRule.tint(0, 40, 20, 1));
	}

	@Test
	void firstNumber() {
		assertEquals(120f, ColorRule.firstNumber("FPS: 120"));
		assertEquals(-3.5f, ColorRule.firstNumber("dx -3.5 dz 2"));
		assertTrue(Float.isNaN(ColorRule.firstNumber("no digits")));
		assertTrue(Float.isNaN(ColorRule.firstNumber(null)));
	}
}
