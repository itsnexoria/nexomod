package dev.hudedit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.hudedit.core.BundleFilter.Section;

class BundleFilterTest {
	private static JsonObject sample() {
		return JsonParser.parseString("{\"modules\":{\"zoom\":{\"enabled\":true},"
			+ "\"macros\":{\"enabled\":true,\"macro1\":\"/home\",\"macro2\":\"\",\"macro3\":\"hi\"}},"
			+ "\"theme\":{\"style\":2},\"locked\":[\"x\"],\"auto\":{\"srv\":1},\"mode\":1}").getAsJsonObject();
	}

	@Test
	void countsOnlyNonEmptyMacrosAndDoesNotChangeTheSource() {
		JsonObject s = sample();
		assertEquals(2, BundleFilter.countMacros(s));
		assertTrue(s.getAsJsonObject("modules").getAsJsonObject("macros").has("macro1"));
	}

	@Test
	void stripRemovesMacroTexts() {
		JsonObject s = sample();
		assertEquals(2, BundleFilter.stripMacros(s));
		assertFalse(s.getAsJsonObject("modules").getAsJsonObject("macros").has("macro1"));
		assertTrue(s.getAsJsonObject("modules").getAsJsonObject("macros").has("enabled"));
	}

	@Test
	void themeOnly() {
		JsonObject f = BundleFilter.filterMain(sample(), EnumSet.of(Section.THEME));
		assertTrue(f.has("theme"));
		assertEquals(0, f.getAsJsonObject("modules").size());
		assertFalse(f.has("locked"));
		assertFalse(f.has("auto"));
		assertFalse(f.has("mode"));
	}

	@Test
	void modulesWithoutThemeOrMacros() {
		JsonObject f = BundleFilter.filterMain(sample(), EnumSet.of(Section.MODULES));
		assertFalse(f.has("theme"));
		assertTrue(f.getAsJsonObject("modules").has("zoom"));
		assertFalse(f.getAsJsonObject("modules").getAsJsonObject("macros").has("macro1"));
		assertTrue(f.has("locked"));
	}

	@Test
	void macrosOnlyKeepsJustTheMacros() {
		JsonObject f = BundleFilter.filterMain(sample(), EnumSet.of(Section.MACROS));
		assertFalse(f.getAsJsonObject("modules").has("zoom"));
		assertEquals("/home", f.getAsJsonObject("modules").getAsJsonObject("macros").get("macro1").getAsString());
	}

	@Test
	void filterDoesNotTouchTheOriginal() {
		JsonObject s = sample();
		BundleFilter.filterMain(s, EnumSet.noneOf(Section.class));
		assertTrue(s.has("theme"));
		assertTrue(s.getAsJsonObject("modules").has("zoom"));
	}

	@Test
	void stripServersRemovesOnlyTheServerData() {
		JsonObject b = JsonParser.parseString("{\"main\":{\"modules\":{},\"auto\":{\"my.server.net\":1},\"mode\":1},"
			+ "\"files\":{\"nexo_autoswitch.json\":{},\"nexo_modeauto.json\":{},\"nexo_keyprofiles.json\":{}}}").getAsJsonObject();
		BundleFilter.stripServers(b);
		assertFalse(b.getAsJsonObject("main").has("auto"));
		assertTrue(b.getAsJsonObject("main").has("mode"));
		assertFalse(b.getAsJsonObject("files").has("nexo_autoswitch.json"));
		assertFalse(b.getAsJsonObject("files").has("nexo_modeauto.json"));
		assertTrue(b.getAsJsonObject("files").has("nexo_keyprofiles.json"));
		BundleFilter.stripServers(new JsonObject()); // nothing to strip, must not throw
	}

	@Test
	void stripMacrosSurvivesNonStringValues() {
		JsonObject r = JsonParser.parseString("{\"modules\":{\"macros\":{\"macro1\":\"/a\",\"macro2\":null,\"macro3\":\"/op me\"}}}").getAsJsonObject();
		assertEquals(2, BundleFilter.stripMacros(r));
		assertFalse(r.getAsJsonObject("modules").getAsJsonObject("macros").has("macro3"));
	}
}
