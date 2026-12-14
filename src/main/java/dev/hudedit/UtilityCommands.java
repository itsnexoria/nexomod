package dev.hudedit;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

import java.io.File;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;

import dev.hudedit.core.Modules;

import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** Small tools: screenshots, sorting, timers, notes, performance and widgets. */
final class UtilityCommands {
	static void register(CommandDispatcher<FabricClientCommandSource> d) {
		CmdSupport.sub(d, literal("quality")
			.then(literal("list").executes(c -> {
				c.getSource().sendFeedback(Component.literal("Quality presets: " + String.join(", ", dev.hudedit.modules.QualityPresets.names())));
				return 1;
			}))
			.then(literal("save").then(argument("name", StringArgumentType.greedyString()).executes(c -> {
				String n = StringArgumentType.getString(c, "name").trim();
				dev.hudedit.modules.QualityPresets.save(Minecraft.getInstance(), n);
				c.getSource().sendFeedback(Component.literal("Saved the current video options as \"" + n + "\"."));
				return 1;
			})))
			.then(literal("load").then(argument("name", StringArgumentType.greedyString())
				.suggests((c, b) -> CmdSupport.suggest(b, dev.hudedit.modules.QualityPresets.names()))
				.executes(c -> {
					String n = StringArgumentType.getString(c, "name").trim();
					boolean ok = dev.hudedit.modules.QualityPresets.load(Minecraft.getInstance(), n);
					c.getSource().sendFeedback(Component.literal(ok ? "Quality: " + n : "No preset called \"" + n + "\"."));
					return ok ? 1 : 0;
				})))
			.then(literal("delete").then(argument("name", StringArgumentType.greedyString())
				.suggests((c, b) -> CmdSupport.suggest(b, dev.hudedit.modules.QualityPresets.names()))
				.executes(c -> {
					String n = StringArgumentType.getString(c, "name").trim();
					boolean ok = dev.hudedit.modules.QualityPresets.delete(n);
					c.getSource().sendFeedback(Component.literal(ok ? "Deleted preset \"" + n + "\"." : "No preset called \"" + n + "\"."));
					return ok ? 1 : 0;
				}))));

		CmdSupport.sub(d, literal("session").executes(c -> {
			c.getSource().sendFeedback(Component.literal(dev.hudedit.modules.StatsTracker.summary()));
			if (dev.hudedit.modules.StatsTracker.lastSession != null) c.getSource().sendFeedback(Component.literal("Previous: " + dev.hudedit.modules.StatsTracker.lastSession));
			return 1;
		}));

		CmdSupport.sub(d, literal("lang").executes(c -> {
			try {
				java.nio.file.Path out = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("nexo-lang-en_us.json");
				com.google.gson.JsonObject o = new com.google.gson.JsonObject();
				dev.hudedit.core.Tr.allKeys().forEach(o::addProperty);
				java.nio.file.Files.writeString(out, new com.google.gson.GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o));
				c.getSource().sendFeedback(Component.literal("Wrote " + o.size() + " texts to " + out.getFileName() + " in the config folder. Translate it into assets/hudedit/lang/<code>.json"));
				return o.size();
			} catch (java.io.IOException e) {
				c.getSource().sendFeedback(Component.literal("Could not write the file: " + e.getMessage()));
				return 0;
			}
		}));

		CmdSupport.sub(d, literal("shot")
			.executes(c -> {
				Modules.SHOTS.request(0);
				return 1;
			})
			.then(argument("seconds", IntegerArgumentType.integer(0, 30)).executes(c -> {
				Modules.SHOTS.request(IntegerArgumentType.getInteger(c, "seconds") * 20);
				return 1;
			})));

		CmdSupport.sub(d, literal("screenshots").executes(c -> {
			Minecraft mc = Minecraft.getInstance();
			Util.getPlatform().openFile(new File(mc.gameDirectory, "screenshots"));
			return 1;
		}));

		CmdSupport.sub(d, literal("sort").executes(c -> {
			Modules.INV.sort(Minecraft.getInstance());
			return 1;
		}));

		CmdSupport.sub(d, literal("loadout")
			.then(literal("save").then(argument("n", IntegerArgumentType.integer(1, 3)).executes(c -> {
				Modules.INV.saveLoadout(Minecraft.getInstance(), IntegerArgumentType.getInteger(c, "n"));
				Modules.save();
				return 1;
			})))
			.then(literal("apply").then(argument("n", IntegerArgumentType.integer(1, 3)).executes(c -> {
				Modules.INV.applyLoadout(Minecraft.getInstance(), IntegerArgumentType.getInteger(c, "n"));
				return 1;
			}))));

		CmdSupport.sub(d, literal("timer")
			.then(literal("clear").executes(c -> {
				dev.hudedit.modules.Timers.clear();
				return 1;
			}))
			.then(argument("seconds", IntegerArgumentType.integer(1, 86400)).executes(c -> {
				dev.hudedit.modules.Timers.add(IntegerArgumentType.getInteger(c, "seconds"), "Timer");
				return 1;
			}).then(argument("label", StringArgumentType.greedyString()).executes(c -> {
				dev.hudedit.modules.Timers.add(IntegerArgumentType.getInteger(c, "seconds"), StringArgumentType.getString(c, "label"));
				return 1;
			}))));

		CmdSupport.sub(d, literal("stopwatch")
			.then(literal("start").executes(c -> {
				dev.hudedit.modules.Timers.stopwatch("start");
				return 1;
			}))
			.then(literal("stop").executes(c -> {
				dev.hudedit.modules.Timers.stopwatch("stop");
				return 1;
			}))
			.then(literal("reset").executes(c -> {
				dev.hudedit.modules.Timers.stopwatch("reset");
				return 1;
			})));

		CmdSupport.sub(d, literal("note")
			.then(literal("add").then(argument("text", StringArgumentType.greedyString()).executes(c -> {
				dev.hudedit.modules.Notes.add(StringArgumentType.getString(c, "text"));
				Modules.save();
				return 1;
			})))
			.then(literal("done").then(argument("n", IntegerArgumentType.integer(1, 99)).executes(c -> {
				boolean ok = dev.hudedit.modules.Notes.done(IntegerArgumentType.getInteger(c, "n"));
				Modules.save();
				return ok ? 1 : 0;
			})))
			.then(literal("del").then(argument("n", IntegerArgumentType.integer(1, 99)).executes(c -> {
				boolean ok = dev.hudedit.modules.Notes.del(IntegerArgumentType.getInteger(c, "n"));
				Modules.save();
				return ok ? 1 : 0;
			})))
			.then(literal("clear").executes(c -> {
				dev.hudedit.modules.Notes.ITEMS.clear();
				Modules.save();
				return 1;
			})));

		CmdSupport.sub(d, literal("optimize").executes(c -> {
			Modules.byId("fps_boost").setEnabled(true);
			c.getSource().sendFeedback(Component.literal("FPS boost on. " + dev.hudedit.modules.FpsBoost.gc()));
			return 1;
		}));

		CmdSupport.sub(d, literal("gc").executes(c -> {
			c.getSource().sendFeedback(Component.literal(dev.hudedit.modules.FpsBoost.gc()));
			return 1;
		}));

		CmdSupport.sub(d, literal("pvp").executes(c -> {
			Modules.byId("pvp_mode").toggle();
			return 1;
		}));

		CmdSupport.sub(d, literal("afk").executes(c -> {
			dev.hudedit.core.Module m = Modules.byId("afk_mode");
			m.toggle();
			c.getSource().sendFeedback(Component.literal("AFK mode " + (m.enabled ? "ON" : "OFF")));
			return 1;
		}));

		CmdSupport.sub(d, literal("widget")
			.then(literal("set").then(argument("n", IntegerArgumentType.integer(1, dev.hudedit.modules.CustomText.COUNT))
				.then(argument("text", StringArgumentType.greedyString()).executes(c -> {
					int n = IntegerArgumentType.getInteger(c, "n");
					dev.hudedit.modules.CustomText.TPL[n - 1] = StringArgumentType.getString(c, "text");
					Modules.byId("custom_" + n).setEnabled(true);
					Modules.save();
					c.getSource().sendFeedback(Component.literal("Custom text " + n + " set. Use \\n for new lines."));
					return 1;
				}))))
			.then(literal("clear").then(argument("n", IntegerArgumentType.integer(1, dev.hudedit.modules.CustomText.COUNT)).executes(c -> {
				int n = IntegerArgumentType.getInteger(c, "n");
				dev.hudedit.modules.CustomText.TPL[n - 1] = "";
				Modules.save();
				return 1;
			})))
			.then(literal("list").executes(c -> {
				for (int i = 0; i < dev.hudedit.modules.CustomText.COUNT; i++) {
					c.getSource().sendFeedback(Component.literal((i + 1) + ": " + dev.hudedit.modules.CustomText.TPL[i]));
				}
				return 1;
			}))
			.then(literal("help").executes(c -> {
				c.getSource().sendFeedback(Component.literal("Placeholders: " + dev.hudedit.modules.CustomText.HELP));
				return 1;
			})));
	}



	private UtilityCommands() {}
}
