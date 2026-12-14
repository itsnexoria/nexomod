package dev.hudedit;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

import java.util.List;
import java.util.Locale;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import dev.hudedit.core.Modules;

import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Chat: scoreboard filters, the searchable chat log and chat tool lists. */
final class ChatCommands {
	static void register(CommandDispatcher<FabricClientCommandSource> d) {
		CmdSupport.sub(d, literal("sb")
			.then(literal("list").executes(c -> {
				List<String> raw = Modules.SB.rawPlain(Minecraft.getInstance());
				if (raw.isEmpty()) c.getSource().sendFeedback(Component.literal("No sidebar scoreboard on this server."));
				for (int i = 0; i < raw.size(); i++) {
					c.getSource().sendFeedback(Component.literal((i + 1) + ": " + raw.get(i)
						+ (Modules.SB.hidden(raw.get(i)) ? "  [hidden]" : "")));
				}
				return raw.size();
			}))
			.then(literal("hide").then(argument("n", IntegerArgumentType.integer(1, 15)).executes(c -> {
				List<String> raw = Modules.SB.rawPlain(Minecraft.getInstance());
				int n = IntegerArgumentType.getInteger(c, "n");
				if (n > raw.size()) return 0;
				String f = dev.hudedit.modules.ScoreboardHud.normalize(raw.get(n - 1));
				if (!f.isEmpty() && !Modules.SB.filters.contains(f)) Modules.SB.filters.add(f);
				Modules.SB.setEnabled(true);
				Modules.save();
				c.getSource().sendFeedback(Component.literal("Hiding lines like: " + f));
				return 1;
			})))
			.then(literal("filter")
				.then(literal("add").then(argument("text", StringArgumentType.greedyString()).executes(c -> {
					String f = dev.hudedit.modules.ScoreboardHud.normalize(StringArgumentType.getString(c, "text"));
					if (!f.isEmpty() && !Modules.SB.filters.contains(f)) Modules.SB.filters.add(f);
					Modules.SB.setEnabled(true);
					Modules.save();
					c.getSource().sendFeedback(Component.literal("Hiding lines containing: " + f));
					return 1;
				})))
				.then(literal("remove").then(argument("text", StringArgumentType.greedyString()).executes(c -> {
					String f = dev.hudedit.modules.ScoreboardHud.normalize(StringArgumentType.getString(c, "text"));
					boolean ok = Modules.SB.filters.remove(f);
					Modules.save();
					c.getSource().sendFeedback(Component.literal(ok ? "Removed: " + f : "Not found: " + f));
					return ok ? 1 : 0;
				})))
				.then(literal("list").executes(c -> {
					c.getSource().sendFeedback(Component.literal(Modules.SB.filters.isEmpty()
						? "(no filters)" : String.join(" | ", Modules.SB.filters)));
					return Modules.SB.filters.size();
				})))
			.then(literal("reset").executes(c -> {
				Modules.SB.filters.clear();
				Modules.save();
				return 1;
			})));

		CmdSupport.sub(d, literal("chatlog")
			.then(literal("search").then(argument("text", StringArgumentType.greedyString()).executes(c -> {
				String q = StringArgumentType.getString(c, "text").toLowerCase(Locale.ROOT);
				List<String> log = new java.util.ArrayList<>(dev.hudedit.modules.ChatTools.LOG);
				int shown = 0;
				for (int i = log.size() - 1; i >= 0 && shown < 15; i--) {
					if (!log.get(i).toLowerCase(Locale.ROOT).contains(q)) continue;
					c.getSource().sendFeedback(Component.literal("#" + (log.size() - i) + " " + log.get(i)));
					shown++;
				}
				if (shown == 0) c.getSource().sendFeedback(Component.literal("No matches (enable Chat tools to log chat)."));
				return shown;
			})))
			.then(literal("copy").then(argument("n", IntegerArgumentType.integer(1, 1000)).executes(c -> {
				List<String> log = new java.util.ArrayList<>(dev.hudedit.modules.ChatTools.LOG);
				int n = IntegerArgumentType.getInteger(c, "n");
				if (n > log.size()) return 0;
				String line = log.get(log.size() - n);
				Minecraft.getInstance().keyboardHandler.setClipboard(line.length() > 9 ? line.substring(9) : line);
				c.getSource().sendFeedback(Component.literal("Copied #" + n));
				return 1;
			})))
			.then(literal("export").executes(c -> {
				try {
					java.nio.file.Path f = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("nexo_chat.txt");
					java.nio.file.Files.write(f, dev.hudedit.modules.ChatTools.LOG);
					c.getSource().sendFeedback(Component.literal("Saved " + dev.hudedit.modules.ChatTools.LOG.size() + " lines to config/nexo_chat.txt"));
					return 1;
				} catch (Exception ex) {
					c.getSource().sendFeedback(Component.literal("Export failed: " + ex.getMessage()));
					return 0;
				}
			}))
			.then(literal("clear").executes(c -> {
				dev.hudedit.modules.ChatTools.LOG.clear();
				return 1;
			})));

		CmdSupport.sub(d, literal("chattools")
			.then(listCmd("highlight", Modules.CHAT.highlights))
			.then(listCmd("filter", Modules.CHAT.filters))
			.then(listCmd("ignore", Modules.CHAT.ignored)));
	}


	private static LiteralArgumentBuilder<FabricClientCommandSource> listCmd(String name, List<String> list) {
		return literal(name)
			.then(literal("add").then(argument("word", StringArgumentType.greedyString()).executes(c -> {
				String w = StringArgumentType.getString(c, "word").trim();
				if (!w.isEmpty() && !list.contains(w)) list.add(w);
				Modules.save();
				c.getSource().sendFeedback(Component.literal("Added to " + name + ": " + w));
				return 1;
			})))
			.then(literal("remove").then(argument("word", StringArgumentType.greedyString()).executes(c -> {
				String w = StringArgumentType.getString(c, "word").trim();
				boolean ok = list.remove(w);
				Modules.save();
				c.getSource().sendFeedback(Component.literal(ok ? "Removed: " + w : "Not in list: " + w));
				return ok ? 1 : 0;
			})))
			.then(literal("list").executes(c -> {
				c.getSource().sendFeedback(Component.literal(name + ": " + (list.isEmpty() ? "(none)" : String.join(", ", list))));
				return list.size();
			}));
	}

	private ChatCommands() {}
}
