package dev.hudedit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

class ModPresetStoreTest {
	private static JsonObject p(String s) {
		return JsonParser.parseString(s).getAsJsonObject();
	}

	@Test
	void storesCopiesNotReferences() {
		ModPresetStore s = new ModPresetStore();
		JsonObject o = p("{\"fov\":30}");
		s.put("zoom", "pvp", o);
		o.addProperty("fov", 99); // later changes to the original must not leak in
		assertEquals(30, s.get("zoom", "pvp").get("fov").getAsInt());
		s.get("zoom", "pvp").addProperty("fov", 1); // and neither may changes to what get() returned
		assertEquals(30, s.get("zoom", "pvp").get("fov").getAsInt());
	}

	@Test
	void namesAreCleanedAndLimited() {
		assertEquals("my_preset_1", ModPresetStore.cleanName("  my preset!1 "));
		assertEquals(24, ModPresetStore.cleanName("x".repeat(80)).length());
		assertNull(ModPresetStore.cleanName("   "));
		assertNull(ModPresetStore.cleanName(null));
	}

	@Test
	void capsThePresetsPerModule() {
		ModPresetStore s = new ModPresetStore();
		for (int i = 0; i < ModPresetStore.MAX_PER_MODULE; i++) assertTrue(s.put("m", "p" + i, p("{}")));
		assertFalse(s.put("m", "one-too-many", p("{}")));
		assertTrue(s.put("m", "p0", p("{\"x\":1}"))); // replacing an existing name is fine
	}

	@Test
	void removeAndList() {
		ModPresetStore s = new ModPresetStore();
		s.put("zoom", "b", p("{}"));
		s.put("zoom", "a", p("{}"));
		assertEquals(List.of("a", "b"), s.names("zoom"));
		assertTrue(s.remove("zoom", "a"));
		assertFalse(s.remove("zoom", "a"));
		assertEquals(List.of("b"), s.names("zoom"));
		assertTrue(s.names("nothing").isEmpty());
	}

	@Test
	void jsonRoundTrip() {
		ModPresetStore s = new ModPresetStore();
		s.put("zoom", "pvp", p("{\"fov\":30}"));
		s.put("fps", "min", p("{\"x\":1}"));
		ModPresetStore back = ModPresetStore.fromJson(s.toJson());
		assertEquals(30, back.get("zoom", "pvp").get("fov").getAsInt());
		assertEquals(List.of("min"), back.names("fps"));
		assertTrue(ModPresetStore.fromJson(null).names("zoom").isEmpty());
		assertTrue(ModPresetStore.fromJson(p("{\"zoom\":5}")).names("zoom").isEmpty());
	}
}
