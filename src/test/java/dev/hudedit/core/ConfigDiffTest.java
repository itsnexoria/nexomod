package dev.hudedit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

class ConfigDiffTest {
	private static JsonObject p(String s) {
		return JsonParser.parseString(s).getAsJsonObject();
	}

	@Test
	void listsChangedSettingsOnly() {
		JsonObject cur = p("{\"modules\":{\"zoom\":{\"fov\":30,\"smooth\":true}},\"theme\":{\"style\":1},\"mode\":0}");
		JsonObject other = p("{\"modules\":{\"zoom\":{\"fov\":45,\"smooth\":true}},\"theme\":{\"style\":1},\"mode\":2}");
		List<String> d = ConfigDiff.diff(cur, other);
		assertEquals(List.of("zoom.fov: 30 -> 45", "mode: 0 -> 2"), d);
	}

	@Test
	void identicalConfigsHaveNoDifferences() {
		JsonObject c = p("{\"modules\":{\"a\":{\"x\":1.0}},\"theme\":{\"s\":2}}");
		assertTrue(ConfigDiff.diff(c, c.deepCopy()).isEmpty());
	}

	@Test
	void reportsUnknownModulesAndNewKeys() {
		JsonObject cur = p("{\"modules\":{\"a\":{}}}");
		JsonObject other = p("{\"modules\":{\"a\":{\"k\":5},\"b\":{\"x\":1}}}");
		List<String> d = ConfigDiff.diff(cur, other);
		assertEquals(List.of("a.k: (none) -> 5", "b: module not in your setup"), d);
	}

	@Test
	void themeAndLongValuesAreHandled() {
		JsonObject cur = p("{\"modules\":{},\"theme\":{\"name\":\"a\"}}");
		JsonObject other = p("{\"modules\":{},\"theme\":{\"name\":\"abcdefghijklmnopqrstuvwxyz0123456789\"}}");
		List<String> d = ConfigDiff.diff(cur, other);
		assertEquals(1, d.size());
		assertTrue(d.get(0).startsWith("theme.name: \"a\" -> \"abcdefghijklmnopqrs"));
		assertTrue(d.get(0).endsWith("..."));
	}

	@Test
	void garbageDoesNotThrow() {
		assertTrue(ConfigDiff.diff(null, null).isEmpty());
		assertTrue(ConfigDiff.diff(p("{}"), p("{\"modules\":5}")).isEmpty());
	}
}
