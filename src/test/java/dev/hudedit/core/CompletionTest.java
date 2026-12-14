package dev.hudedit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class CompletionTest {
	@Test
	void prefixMatchIgnoresCaseAndSorts() {
		assertEquals(List.of("Zoom", "zoom_smooth"), Completion.filter("zo", List.of("zoom_smooth", "fps", "Zoom")));
	}

	@Test
	void emptyOrNullPrefixReturnsEverything() {
		assertEquals(List.of("a", "b"), Completion.filter("", List.of("b", "a")));
		assertEquals(List.of("a"), Completion.filter(null, List.of("a")));
	}

	@Test
	void removesDuplicatesAndNulls() {
		assertEquals(List.of("x"), Completion.filter("x", java.util.Arrays.asList("x", null, "x")));
		assertTrue(Completion.filter("q", List.of("a")).isEmpty());
	}
}
