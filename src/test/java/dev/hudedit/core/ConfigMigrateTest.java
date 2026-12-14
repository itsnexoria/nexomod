package dev.hudedit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

class ConfigMigrateTest {
	private static JsonObject parse(String s) {
		return JsonParser.parseString(s).getAsJsonObject();
	}

	@Test
	void oldConfigGetsTheCurrentSchema() {
		JsonObject root = parse("{\"modules\":{}}");
		assertEquals(1, ConfigMigrate.schemaOf(root));
		ConfigMigrate.migrate(root);
		assertEquals(ConfigMigrate.SCHEMA, ConfigMigrate.schemaOf(root));
	}

	@Test
	void renamedModuleKeepsItsSettings() {
		ConfigMigrate.renameModule("test_old_mod", "test_new_mod");
		JsonObject root = parse("{\"modules\":{\"test_old_mod\":{\"enabled\":true,\"x\":4}}}");
		List<String> notes = ConfigMigrate.migrate(root);
		JsonObject mods = root.getAsJsonObject("modules");
		assertFalse(mods.has("test_old_mod"));
		assertEquals(4, mods.getAsJsonObject("test_new_mod").get("x").getAsInt());
		assertFalse(notes.isEmpty());
	}

	@Test
	void renameNeverOverwritesNewerData() {
		ConfigMigrate.renameModule("test_old_b", "test_new_b");
		JsonObject root = parse("{\"modules\":{\"test_old_b\":{\"x\":1},\"test_new_b\":{\"x\":2}}}");
		ConfigMigrate.migrate(root);
		assertEquals(2, root.getAsJsonObject("modules").getAsJsonObject("test_new_b").get("x").getAsInt());
	}

	@Test
	void renamedSettingKeepsItsValue() {
		ConfigMigrate.renameSetting("test_mod_c", "old_key", "new_key");
		JsonObject root = parse("{\"modules\":{\"test_mod_c\":{\"old_key\":9}}}");
		ConfigMigrate.migrate(root);
		JsonObject m = root.getAsJsonObject("modules").getAsJsonObject("test_mod_c");
		assertFalse(m.has("old_key"));
		assertEquals(9, m.get("new_key").getAsInt());
	}

	@Test
	void unknownModulesAreReported() {
		JsonObject mods = parse("{\"a\":{},\"gone\":{}}");
		List<String> u = ConfigMigrate.unknownModules(mods, Set.of("a"));
		assertEquals(List.of("gone"), u);
	}

	@Test
	void garbageDoesNotThrow() {
		ConfigMigrate.migrate(parse("{\"modules\":5,\"schema\":\"x\"}"));
		ConfigMigrate.migrate(null);
		assertTrue(true);
	}

	@Test
	void untouchedLookMovesToTheNexoStyleOnlyWhenLoadingTheMainConfig() {
		JsonObject loaded = parse("{\"modules\":{},\"theme\":{\"style\":0,\"accent\":0}}");
		ConfigMigrate.migrate(loaded, true);
		assertEquals(6, loaded.getAsJsonObject("theme").get("style").getAsInt());
		assertEquals(8, loaded.getAsJsonObject("theme").get("accent").getAsInt());

		JsonObject imported = parse("{\"modules\":{},\"theme\":{\"style\":0,\"accent\":0}}");
		ConfigMigrate.migrate(imported, false); // an import must never change the look it carries
		assertEquals(0, imported.getAsJsonObject("theme").get("style").getAsInt());
	}

	@Test
	void aChosenLookIsKeptAndTheMoveHappensOnlyOnce() {
		JsonObject chosen = parse("{\"modules\":{},\"theme\":{\"style\":3,\"accent\":5}}");
		ConfigMigrate.migrate(chosen, true);
		assertEquals(3, chosen.getAsJsonObject("theme").get("style").getAsInt());
		assertEquals(5, chosen.getAsJsonObject("theme").get("accent").getAsInt());

		JsonObject again = parse("{\"schema\":3,\"modules\":{},\"theme\":{\"style\":0,\"accent\":0}}");
		ConfigMigrate.migrate(again, true); // already on the new schema: the player may have picked Dark again
		assertEquals(0, again.getAsJsonObject("theme").get("style").getAsInt());
	}
}
