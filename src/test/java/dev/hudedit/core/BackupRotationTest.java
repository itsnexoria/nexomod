package dev.hudedit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

class BackupRotationTest {
	@Test
	void nameAndDue() {
		LocalDate d = LocalDate.of(2026, 12, 8);
		assertEquals("auto-2026-12-08", BackupRotation.nameFor(d));
		assertTrue(BackupRotation.due(List.of("auto-2026-12-07"), d));
		assertFalse(BackupRotation.due(List.of("auto-2026-12-08"), d));
	}

	@Test
	void keepsTheNewestAndOnlyDeletesAutoBackups() {
		List<String> names = List.of("auto-2026-12-01", "auto-2026-12-05", "my-setup", "auto-2026-12-03", "auto-my-own", "before-last-import", "auto-2026-12-07");
		assertEquals(List.of("auto-2026-12-01", "auto-2026-12-03"), BackupRotation.toDelete(names, 2));
	}

	@Test
	void nothingToDeleteWhenUnderTheLimit() {
		assertTrue(BackupRotation.toDelete(List.of("auto-2026-12-01"), 7).isEmpty());
		assertTrue(BackupRotation.toDelete(List.of(), 7).isEmpty());
		assertEquals(2, BackupRotation.toDelete(List.of("auto-2026-12-01", "auto-2026-12-02"), 0).size());
	}
}
