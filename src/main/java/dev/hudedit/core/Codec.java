package dev.hudedit.core;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Copy-paste codes: PREFIX + url-safe base64 of gzip. No Minecraft classes in here so it can be unit tested. */
public final class Codec {
	private Codec() {
	}

	public static String encode(String prefix, byte[] raw) throws IOException {
		ByteArrayOutputStream bo = new ByteArrayOutputStream();
		try (GZIPOutputStream gz = new GZIPOutputStream(bo)) {
			gz.write(raw);
		}
		return prefix + Base64.getUrlEncoder().withoutPadding().encodeToString(bo.toByteArray());
	}

	/** Returns the original bytes, or null if the code does not start with the prefix, is damaged, or decodes to more than maxBytes. */
	public static byte[] decode(String prefix, String code, int maxBytes) {
		try {
			if (code == null) return null;
			code = code.trim().replaceAll("\\s+", "");
			if (!code.startsWith(prefix)) return null;
			byte[] gz = Base64.getUrlDecoder().decode(code.substring(prefix.length()));
			try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(gz))) {
				byte[] raw = in.readNBytes(maxBytes + 1);
				return raw.length > maxBytes ? null : raw;
			}
		} catch (Exception e) {
			return null;
		}
	}
}
