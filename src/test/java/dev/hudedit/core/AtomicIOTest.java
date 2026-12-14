package dev.hudedit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

class AtomicIOTest {
	private static Path tmpDir() throws Exception {
		Path d = Files.createTempDirectory("nexo-atomicio");
		d.toFile().deleteOnExit();
		return d;
	}

	@Test
	void createsMissingFoldersAndLeavesNoTempFile() throws Exception {
		Path f = tmpDir().resolve("a/b/c.json");
		AtomicIO.writeString(f, "{}");
		assertEquals("{}", Files.readString(f));
		assertFalse(Files.exists(f.resolveSibling("c.json.tmp")));
	}

	@Test
	void replacesAnExistingFile() throws Exception {
		Path f = tmpDir().resolve("x.txt");
		AtomicIO.writeString(f, "old");
		AtomicIO.writeString(f, "new");
		assertEquals("new", Files.readString(f));
	}

	@Test
	void aWriteThatNeverFinishesKeepsTheOldFile() throws Exception {
		Path f = tmpDir().resolve("keep.txt");
		AtomicIO.writeString(f, "good");
		Writer w = AtomicIO.writer(f); // simulate a crash: written but never closed
		w.write("half a fi");
		w.flush();
		assertEquals("good", Files.readString(f));
		w.close();
		assertEquals("half a fi", Files.readString(f)); // only closing commits
	}

	@Test
	void writesLinesAndUnicode() throws Exception {
		Path f = tmpDir().resolve("l.txt");
		AtomicIO.writeLines(f, List.of("caf\u00e9", "\u2603"));
		List<String> back = Files.readAllLines(f, StandardCharsets.UTF_8);
		assertEquals(List.of("caf\u00e9", "\u2603"), back);
		assertTrue(Files.size(f) > 6); // multi-byte characters really were written as UTF-8
	}

	@Test
	void closingTwiceIsHarmless() throws Exception {
		Path f = tmpDir().resolve("twice.txt");
		Writer w = AtomicIO.writer(f);
		w.write("x");
		w.close();
		w.close();
		assertEquals("x", Files.readString(f));
	}
}
