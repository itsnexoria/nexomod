package dev.hudedit.core;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/** /nexo report: bundles version info, the doctor report, module states, your config and the end of the game log into one zip. */
public final class ReportTool {
	private ReportTool() {
	}

	private static void put(ZipOutputStream z, String name, byte[] data) throws IOException {
		z.putNextEntry(new ZipEntry(name));
		z.write(data);
		z.closeEntry();
	}

	/** Removes what people usually do not want to post publicly: home folder, account name, IP addresses. */
	private static String redact(String s) {
		String home = System.getProperty("user.home", "");
		if (!home.isEmpty()) s = s.replace(home, "~");
		String user = System.getProperty("user.name", "");
		if (user.length() > 2) s = s.replace(user, "<user>");
		s = s.replaceAll("Setting user: \\S+", "Setting user: <name>");
		return s.replaceAll("(?<![\\d.])(\\d{1,3}\\.){3}\\d{1,3}(?![\\d.])", "x.x.x.x");
	}

	/** Returns a message for the player: where the zip is, or what went wrong. */
	public static String create(Minecraft mc) {
		Path game = FabricLoader.getInstance().getGameDir();
		Path out = game.resolve("nexo-report.zip");
		try (OutputStream os = Files.newOutputStream(out); ZipOutputStream z = new ZipOutputStream(os)) {
			StringBuilder info = new StringBuilder();
			info.append("Nexo Mod ").append(Modules.version()).append('\n');
			FabricLoader.getInstance().getModContainer("minecraft")
				.ifPresent(c -> info.append("Minecraft ").append(c.getMetadata().getVersion().getFriendlyString()).append('\n'));
			FabricLoader.getInstance().getModContainer("fabricloader")
				.ifPresent(c -> info.append("Fabric Loader ").append(c.getMetadata().getVersion().getFriendlyString()).append('\n'));
			info.append("Java ").append(System.getProperty("java.version")).append(" / ").append(System.getProperty("os.name")).append('\n');
			info.append("Mods: ");
			FabricLoader.getInstance().getAllMods().forEach(m -> info.append(m.getMetadata().getId()).append(' '));
			put(z, "info.txt", info.toString().getBytes(StandardCharsets.UTF_8));

			List<String> doc = Modules.doctor(mc);
			put(z, "doctor.txt", String.join("\n", doc).getBytes(StandardCharsets.UTF_8));

			StringBuilder mods = new StringBuilder();
			for (Module m : Modules.ALL) mods.append(m.enabled ? "[on]  " : "[off] ").append(m.id).append('\n');
			put(z, "modules.txt", mods.toString().getBytes(StandardCharsets.UTF_8));

			Path cfg = FabricLoader.getInstance().getConfigDir().resolve("hudedit.json");
			if (Files.exists(cfg)) put(z, "hudedit.json", redact(Files.readString(cfg, StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8));

			Path log = game.resolve("logs").resolve("latest.log");
			if (Files.exists(log)) {
				List<String> lines = Files.readAllLines(log, StandardCharsets.UTF_8);
				int from = Math.max(0, lines.size() - 3000);
				put(z, "latest.log", redact(String.join("\n", lines.subList(from, lines.size()))).getBytes(StandardCharsets.UTF_8));
			}
		} catch (IOException | RuntimeException e) {
			return "Could not create the report: " + e.getMessage();
		}
		return "Report saved to " + out + " - it includes your config (server names) and the end of the game log (home folder, account name and IP addresses are blanked), so still check it before sharing.";
	}
}
