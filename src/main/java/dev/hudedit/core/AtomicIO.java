package dev.hudedit.core;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Crash-safe file writes: everything goes to "name.tmp" first and is moved over the real file only when complete,
 * so a crash or power loss mid-save can never leave a half-written config, chest list or tag file behind.
 */
public final class AtomicIO {
	private AtomicIO() {
	}

	private static Path tmpOf(Path file) {
		return file.resolveSibling(file.getFileName() + ".tmp");
	}

	private static void commit(Path tmp, Path file) throws IOException {
		try {
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (AtomicMoveNotSupportedException e) {
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	/** Drop-in for Files.newBufferedWriter(file): the file is replaced when the writer is closed. */
	public static BufferedWriter writer(Path file) throws IOException {
		Path dir = file.toAbsolutePath().getParent();
		if (dir != null) Files.createDirectories(dir);
		Path tmp = tmpOf(file);
		Writer inner = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8);
		return new BufferedWriter(inner) {
			private boolean closed;

			@Override
			public void close() throws IOException {
				if (closed) return;
				closed = true;
				super.close();
				commit(tmp, file);
			}
		};
	}

	public static void writeString(Path file, String text) throws IOException {
		try (Writer w = writer(file)) {
			w.write(text);
		}
	}

	public static void writeLines(Path file, Iterable<? extends CharSequence> lines) throws IOException {
		try (BufferedWriter w = writer(file)) {
			for (CharSequence l : lines) {
				w.append(l);
				w.newLine();
			}
		}
	}
}
