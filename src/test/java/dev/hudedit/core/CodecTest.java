package dev.hudedit.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class CodecTest {
	@Test
	void roundTrip() throws Exception {
		byte[] raw = "{\"modules\":{}} \u00e9\u00e8".getBytes(StandardCharsets.UTF_8);
		String code = Codec.encode("NEXO2:", raw);
		assertTrue(code.startsWith("NEXO2:"));
		assertArrayEquals(raw, Codec.decode("NEXO2:", code, 1024));
	}

	@Test
	void toleratesWhitespaceFromTheClipboard() throws Exception {
		String code = Codec.encode("NEXO2:", "hello".getBytes(StandardCharsets.UTF_8));
		String messy = "  " + code.substring(0, 10) + "\n" + code.substring(10) + " \r\n";
		assertArrayEquals("hello".getBytes(StandardCharsets.UTF_8), Codec.decode("NEXO2:", messy, 1024));
	}

	@Test
	void rejectsWrongPrefixGarbageAndNull() throws Exception {
		String code = Codec.encode("NEXO1:", "x".getBytes(StandardCharsets.UTF_8));
		assertNull(Codec.decode("NEXO2:", code, 1024));
		assertNull(Codec.decode("NEXO2:", "NEXO2:@@@not-base64@@@", 1024));
		assertNull(Codec.decode("NEXO2:", "NEXO2:aGVsbG8", 1024)); // valid base64, not gzip
		assertNull(Codec.decode("NEXO2:", null, 1024));
	}

	@Test
	void rejectsOversizedPayloads() throws Exception {
		byte[] big = new byte[10_000]; // compresses tiny, expands big: the zip-bomb case
		String code = Codec.encode("NEXO2:", big);
		assertNull(Codec.decode("NEXO2:", code, 1000));
		assertArrayEquals(big, Codec.decode("NEXO2:", code, 10_000));
	}
}
