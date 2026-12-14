package dev.hudedit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;

class SettingTest {
	@Test
	void numClampsAndSnapsToStep() {
		Setting.Num n = new Setting.Num("x", "X", 5, 0, 10, 2);
		n.set(100);
		assertEquals(10f, n.value);
		n.set(-50);
		assertEquals(0f, n.value);
		n.set(5.1f); // snaps to the step grid
		assertEquals(6f, n.value);
	}

	@Test
	void loadClampsOutOfRangeValues() {
		Setting.Num n = new Setting.Num("x", "X", 5, 0, 10, 1);
		JsonObject o = new JsonObject();
		o.addProperty("x", 999);
		n.load(o);
		assertEquals(10f, n.value);
	}

	@Test
	void choiceWrapsIndex() {
		Setting.Choice c = new Setting.Choice("c", "C", 0, "a", "b", "c");
		JsonObject o = new JsonObject();
		o.addProperty("c", -1);
		c.load(o);
		assertEquals(2, c.index);
		o.addProperty("c", 7);
		c.load(o);
		assertEquals(1, c.index);
	}

	@Test
	void missingOrNullKeysKeepTheCurrentValue() {
		Setting.Bool b = new Setting.Bool("b", "B", true);
		JsonObject o = new JsonObject();
		b.load(o);
		assertTrue(b.value);
		o.add("b", com.google.gson.JsonNull.INSTANCE);
		b.load(o);
		assertTrue(b.value);
	}

	@Test
	void isDefaultAndReset() {
		Setting.Bool b = new Setting.Bool("b", "B", false);
		assertTrue(b.isDefault());
		b.value = true;
		assertFalse(b.isDefault());
		b.reset();
		assertTrue(b.isDefault());

		Setting.Num n = new Setting.Num("n", "N", 3, 0, 10, 1);
		n.set(8);
		assertFalse(n.isDefault());
		n.reset();
		assertEquals(3f, n.value);

		Setting.Color col = new Setting.Color("c", "C", 0xFF112233);
		col.rgb = 0xABCDEF;
		assertFalse(col.isDefault());
		col.reset();
		assertEquals(0x112233, col.rgb);
	}

	@Test
	void saveLoadRoundTrip() {
		Setting.Num n = new Setting.Num("n", "N", 3, 0, 10, 1);
		n.set(7);
		JsonObject o = new JsonObject();
		n.save(o);
		Setting.Num m = new Setting.Num("n", "N", 3, 0, 10, 1);
		m.load(o);
		assertEquals(7f, m.value);
	}
}
