package dev.hudedit;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

import java.util.List;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;

import dev.hudedit.core.Module;
import dev.hudedit.core.Modules;

import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Layouts, presets, settings export / import, auto-switch and key profiles. */
final class SettingsCommands {
	static void register(CommandDispatcher<FabricClientCommandSource> d) {
		CmdSupport.sub(d, literal("layout")
			.then(literal("export").executes(c -> {
				String code = Modules.exportCode();
				if (code == null) return 0;
				Minecraft.getInstance().keyboardHandler.setClipboard(code);
				c.getSource().sendFeedback(Component.literal("Layout code copied to clipboard (" + code.length() + " chars)."));
				return 1;
			}))
			.then(literal("import")
				.executes(c -> layoutImport(c.getSource(), Minecraft.getInstance().keyboardHandler.getClipboard()))
				.then(argument("code", StringArgumentType.greedyString()).executes(c -> layoutImport(c.getSource(), StringArgumentType.getString(c, "code"))))));

		CmdSupport.sub(d, literal("modpreset")
			.then(literal("save").then(argument("module", StringArgumentType.word()).suggests((c, b) -> CmdSupport.suggest(b, moduleIds()))
				.then(argument("name", StringArgumentType.word()).executes(c -> modPreset(c.getSource(),
					dev.hudedit.core.ModPresets.save(StringArgumentType.getString(c, "module"), StringArgumentType.getString(c, "name")))))))
			.then(literal("load").then(argument("module", StringArgumentType.word()).suggests((c, b) -> CmdSupport.suggest(b, moduleIds()))
				.then(argument("name", StringArgumentType.word()).suggests((c, b) -> CmdSupport.suggest(b, dev.hudedit.core.ModPresets.names(StringArgumentType.getString(c, "module")))).executes(c -> modPreset(c.getSource(),
					dev.hudedit.core.ModPresets.load(StringArgumentType.getString(c, "module"), StringArgumentType.getString(c, "name")))))))
			.then(literal("delete").then(argument("module", StringArgumentType.word()).suggests((c, b) -> CmdSupport.suggest(b, moduleIds()))
				.then(argument("name", StringArgumentType.word()).suggests((c, b) -> CmdSupport.suggest(b, dev.hudedit.core.ModPresets.names(StringArgumentType.getString(c, "module")))).executes(c -> modPreset(c.getSource(),
					dev.hudedit.core.ModPresets.delete(StringArgumentType.getString(c, "module"), StringArgumentType.getString(c, "name")))))))
			.then(literal("list").then(argument("module", StringArgumentType.word()).suggests((c, b) -> CmdSupport.suggest(b, moduleIds())).executes(c -> modPreset(c.getSource(),
				dev.hudedit.core.ModPresets.list(StringArgumentType.getString(c, "module")))))));

		CmdSupport.sub(d, literal("settings")
			.then(literal("export")
				.executes(c -> settingsExport(c.getSource(), "nexo-settings"))
				.then(argument("name", StringArgumentType.word()).executes(c -> settingsExport(c.getSource(), StringArgumentType.getString(c, "name")))))
			.then(literal("import").then(argument("name", StringArgumentType.word()).suggests((c, b) -> CmdSupport.suggest(b, dev.hudedit.core.SettingsBundle.list()))
				.executes(c -> settingsImport(c.getSource(), StringArgumentType.getString(c, "name"), false))
				.then(literal("macros").executes(c -> settingsImport(c.getSource(), StringArgumentType.getString(c, "name"), true)))))
			.then(literal("diff")
				.executes(c -> settingsDiff(c.getSource(), dev.hudedit.core.SettingsBundle.fromCode(Minecraft.getInstance().keyboardHandler.getClipboard())))
				.then(argument("name", StringArgumentType.word()).suggests((c, b) -> CmdSupport.suggest(b, dev.hudedit.core.SettingsBundle.list())).executes(c -> settingsDiff(c.getSource(), dev.hudedit.core.SettingsBundle.fromFile(StringArgumentType.getString(c, "name"))))))
			.then(literal("pick")
				.executes(c -> settingsPick(c.getSource(), dev.hudedit.core.SettingsBundle.fromCode(Minecraft.getInstance().keyboardHandler.getClipboard())))
				.then(argument("name", StringArgumentType.word()).suggests((c, b) -> CmdSupport.suggest(b, dev.hudedit.core.SettingsBundle.list())).executes(c -> settingsPick(c.getSource(), dev.hudedit.core.SettingsBundle.fromFile(StringArgumentType.getString(c, "name"))))))
			.then(literal("list").executes(c -> {
				List<String> names = dev.hudedit.core.SettingsBundle.list();
				if (names.isEmpty()) c.getSource().sendFeedback(Component.literal("No exports yet. /nexo settings export <name> makes one."));
				for (String n : names) c.getSource().sendFeedback(Component.literal(n));
				return names.size();
			}))
			.then(literal("copy")
				.executes(c -> settingsCopy(c.getSource(), true))
				.then(literal("full").executes(c -> settingsCopy(c.getSource(), false))))
			.then(literal("paste")
				.executes(c -> settingsPaste(c.getSource(), Minecraft.getInstance().keyboardHandler.getClipboard(), false))
				.then(literal("macros").executes(c -> settingsPaste(c.getSource(), Minecraft.getInstance().keyboardHandler.getClipboard(), true)))));

		d.register(literal("nexo")
			.then(literal("lag")
				.executes(c -> {
					for (String l : dev.hudedit.modules.LagDoctor.report(Minecraft.getInstance())) c.getSource().sendFeedback(Component.literal(l));
					return 1;
				})
				.then(literal("export").executes(c -> {
					try {
						String path = dev.hudedit.modules.LagDoctor.export(Minecraft.getInstance());
						c.getSource().sendFeedback(Component.literal("Saved lag report to " + path));
					} catch (Exception ex) {
						c.getSource().sendFeedback(Component.literal("Could not save the report: " + ex.getMessage()));
					}
					return 1;
				}))
				.then(literal("clear").executes(c -> {
					dev.hudedit.modules.LagDoctor.clear();
					c.getSource().sendFeedback(Component.literal("Lag history cleared"));
					return 1;
				})))
			.then(literal("anim")
				.then(literal("none").executes(c -> animAll(c.getSource(), 0, "none")))
				.then(literal("fade").executes(c -> animAll(c.getSource(), 1, "fade")))
				.then(literal("slide").executes(c -> animAll(c.getSource(), 2, "slide")))
				.then(literal("fadeslide").executes(c -> animAll(c.getSource(), 3, "fade + slide")))
				.then(literal("pop").executes(c -> animAll(c.getSource(), 4, "pop")))
				.then(literal("zoom").executes(c -> animAll(c.getSource(), 5, "zoom in")))
				.then(literal("drop").executes(c -> animAll(c.getSource(), 6, "drop"))))
			.then(literal("setup").executes(c -> {
				Minecraft mc = Minecraft.getInstance();
				Modules.later(2, () -> mc.setScreen(new dev.hudedit.gui.SetupScreen(null)));
				return 1;
			}))
			.then(literal("report").executes(c -> {
				c.getSource().sendFeedback(Component.literal(dev.hudedit.core.ReportTool.create(Minecraft.getInstance())));
				return 1;
			}))
			.then(literal("swapedit").executes(c -> {
				Minecraft mc = Minecraft.getInstance();
				Modules.later(2, () -> mc.setScreen(new dev.hudedit.gui.SwapProfileScreen(null)));
				return 1;
			}))
			.then(literal("chatedit").executes(c -> {
				Minecraft mc = Minecraft.getInstance();
				Modules.later(2, () -> mc.setScreen(new dev.hudedit.gui.ChatEditorScreen(null)));
				return 1;
			}))
			.then(literal("seed")
				.executes(c -> {
					Long sd = dev.hudedit.modules.WorldSeed.current(Minecraft.getInstance());
					c.getSource().sendFeedback(Component.literal(sd == null
						? "Seed unknown. Run /seed (or /nexo seed ask) and it is saved for this server."
						: "Seed: " + sd + "  (/nexo seed copy copies it)"));
					return 1;
				})
				.then(literal("ask").executes(c -> {
					dev.hudedit.modules.WorldSeed.ask(Minecraft.getInstance());
					return 1;
				}))
				.then(literal("copy").executes(c -> {
					Minecraft mc = Minecraft.getInstance();
					Long sd = dev.hudedit.modules.WorldSeed.current(mc);
					if (sd != null) mc.keyboardHandler.setClipboard(String.valueOf(sd));
					c.getSource().sendFeedback(Component.literal(sd == null ? "Seed unknown" : "Seed copied"));
					return 1;
				}))
				.then(literal("set").then(argument("seed", com.mojang.brigadier.arguments.LongArgumentType.longArg()).executes(c -> {
					dev.hudedit.modules.WorldSeed.set(Minecraft.getInstance(), com.mojang.brigadier.arguments.LongArgumentType.getLong(c, "seed"));
					c.getSource().sendFeedback(Component.literal("Seed saved for this server"));
					return 1;
				}))))
			.then(literal("gallery").executes(c -> {
				Minecraft mc = Minecraft.getInstance();
				Modules.later(2, () -> dev.hudedit.gui.GalleryScreen.open(mc));
				return 1;
			}))
			.then(literal("tabs")
				.executes(c -> {
					for (String l : dev.hudedit.modules.ChatTabs.list()) c.getSource().sendFeedback(Component.literal(l));
					return 1;
				})
				.then(literal("add").then(argument("name", StringArgumentType.word())
					.then(argument("keywords", StringArgumentType.greedyString()).executes(c -> {
						c.getSource().sendFeedback(Component.literal(dev.hudedit.modules.ChatTabs.addTab(
							StringArgumentType.getString(c, "name"), StringArgumentType.getString(c, "keywords"))));
						return 1;
					}))))
				.then(literal("remove").then(argument("name", StringArgumentType.word()).executes(c -> {
					c.getSource().sendFeedback(Component.literal(dev.hudedit.modules.ChatTabs.removeTab(StringArgumentType.getString(c, "name"))));
					return 1;
				}))))
			.then(literal("preset")
				.then(literal("pvp").executes(c -> preset(c.getSource(), "pvp")))
				.then(literal("survival").executes(c -> preset(c.getSource(), "survival")))
				.then(literal("building").executes(c -> preset(c.getSource(), "building")))
				.then(literal("minimal").executes(c -> preset(c.getSource(), "minimal")))
				.then(literal("undo").executes(c -> {
					boolean ok = dev.hudedit.core.LayoutPresets.undo();
					Modules.save();
					c.getSource().sendFeedback(Component.literal(ok ? "HUD restored to how it was before the last preset" : "Nothing to undo"));
					return 1;
				})))
			.then(literal("music")
				.then(literal("toggle").executes(c -> {
					dev.hudedit.modules.MusicHud.control("play-pause");
					return 1;
				}))
				.then(literal("next").executes(c -> {
					dev.hudedit.modules.MusicHud.control("next");
					return 1;
				}))
				.then(literal("prev").executes(c -> {
					dev.hudedit.modules.MusicHud.control("previous");
					return 1;
				})))
			.then(literal("photo").executes(c -> {
				dev.hudedit.modules.PhotoCamera.toggleNow(Minecraft.getInstance());
				return 1;
			}))
			.then(literal("mods").executes(c -> {
				for (String l : dev.hudedit.core.ModCheck.report()) c.getSource().sendFeedback(Component.literal(l));
				return 1;
			}))
			.then(literal("jvm").executes(c -> {
				for (String l : dev.hudedit.modules.LagDoctor.jvm(Minecraft.getInstance())) c.getSource().sendFeedback(Component.literal(l));
				return 1;
			}))
			.then(literal("mode")
				.executes(c -> {
					c.getSource().sendFeedback(Component.literal("HUD mode: " + dev.hudedit.core.Modes.name() + "  (/nexo mode normal | pvp | grind | next | preset)"));
					return 1;
				})
				.then(literal("server")
					.then(literal("normal").executes(c -> serverMode(c.getSource(), 0)))
					.then(literal("pvp").executes(c -> serverMode(c.getSource(), 1)))
					.then(literal("grind").executes(c -> serverMode(c.getSource(), 2)))
					.then(literal("off").executes(c -> serverMode(c.getSource(), -1))))
				.then(literal("next").executes(c -> {
					dev.hudedit.core.Modes.cycle(Minecraft.getInstance());
					return 1;
				}))
				.then(literal("normal").executes(c -> {
					dev.hudedit.core.Modes.set(Minecraft.getInstance(), dev.hudedit.core.Modes.NORMAL);
					return 1;
				}))
				.then(literal("pvp").executes(c -> {
					dev.hudedit.core.Modes.set(Minecraft.getInstance(), dev.hudedit.core.Modes.PVP);
					return 1;
				}))
				.then(literal("grind").executes(c -> {
					dev.hudedit.core.Modes.set(Minecraft.getInstance(), dev.hudedit.core.Modes.GRIND);
					return 1;
				}))
				.then(literal("preset").executes(c -> {
					int n = dev.hudedit.core.Modes.applyPresets();
					Modules.save();
					c.getSource().sendFeedback(Component.literal("Preset applied to " + n + " widgets (PvP-only and Grind-only). Fine-tune in the HUD editor with the M key."));
					return 1;
				})))
			.then(literal("status").executes(c -> {
				StringBuilder on = new StringBuilder();
				for (dev.hudedit.core.Module m : Modules.ALL) if (m.enabled && m.category != dev.hudedit.core.Module.Category.VANILLA) on.append(m.id).append(' ');
				c.getSource().sendFeedback(Component.literal("Enabled: " + on));
				for (var e : dev.hudedit.core.Safe.ERRORS.entrySet()) c.getSource().sendFeedback(Component.literal("\u00a7c" + e.getKey() + ": " + e.getValue()));
				return 1;
			}))
			.then(literal("reload").executes(c -> {
				Modules.reload();
				c.getSource().sendFeedback(Component.literal("Config reloaded."));
				return 1;
			}))
			.then(literal("reset")
				.executes(c -> {
					resetAskedAt = System.currentTimeMillis();
					c.getSource().sendFeedback(Component.literal("This resets the position and size of EVERY widget. Your whole setup is saved first as before-last-reset. Type /nexo reset confirm within 30 seconds to go ahead."));
					return 1;
				})
				.then(literal("confirm").executes(c -> {
					if (System.currentTimeMillis() - resetAskedAt > 30_000L) {
						c.getSource().sendFeedback(Component.literal("Nothing to confirm. Run /nexo reset first."));
						return 0;
					}
					resetAskedAt = 0;
					try {
						dev.hudedit.core.SettingsBundle.exportFile(Minecraft.getInstance(), "before-last-reset");
					} catch (Exception e) {
						c.getSource().sendFeedback(Component.literal("Reset cancelled: could not back up first (" + e.getMessage() + ")."));
						return 0;
					}
					Modules.resetAll();
					Modules.save();
					dev.hudedit.modules.Toasts.push(Minecraft.getInstance(), "Widget positions and sizes reset (backup: before-last-reset)");
					return 1;
				})))
			.then(literal("safe").executes(c -> {
				boolean on = Modules.toggleSafeMode();
				c.getSource().sendFeedback(Component.literal(on ? "Safe mode ON: all modules off. Run /nexo safe again to restore." : "Safe mode OFF: modules restored."));
				return 1;
			}))
			.then(literal("theme")
				.then(literal("glass").then(argument("percent", IntegerArgumentType.integer(30, 150)).executes(c -> {
					dev.hudedit.modules.ThemeTuning.set((float) IntegerArgumentType.getInteger(c, "percent"), null);
					Modules.save();
					c.getSource().sendFeedback(Component.literal("Glass opacity: " + IntegerArgumentType.getInteger(c, "percent") + "% (Frosted style). The same slider is in the menu: Utility > Frosted style tuning."));
					return 1;
				})))
				.then(literal("glow").then(argument("percent", IntegerArgumentType.integer(0, 200)).executes(c -> {
					dev.hudedit.modules.ThemeTuning.set(null, (float) IntegerArgumentType.getInteger(c, "percent"));
					Modules.save();
					c.getSource().sendFeedback(Component.literal("Accent glow: " + IntegerArgumentType.getInteger(c, "percent") + "% (Frosted style)."));
					return 1;
				})))
				.executes(c -> {
					c.getSource().sendFeedback(Component.literal("Theme: " + dev.hudedit.core.Theme.NAMES[dev.hudedit.core.Theme.style] + ", glass "
						+ Math.round(dev.hudedit.modules.ThemeTuning.glass() * 100) + "%, glow " + Math.round(dev.hudedit.modules.ThemeTuning.glow() * 100)
						+ "%. Sliders: menu > Utility > Frosted style tuning."));
					return 1;
				}))
			.then(literal("competitive").executes(c -> {
				boolean on = Modules.toggleCompetitive();
				c.getSource().sendFeedback(Component.literal(on ? "Competitive mode ON: modules some servers ban are off (" + dev.hudedit.core.Risky.WHY.size() + " checked). Run /nexo competitive again to restore."
					: "Competitive mode OFF: those modules are back as they were."));
				return 1;
			}))
			.then(literal("doctor").executes(c -> {
				for (String line : Modules.doctor(Minecraft.getInstance())) c.getSource().sendFeedback(Component.literal(line));
				return 1;
			}))
			.then(literal("whatsnew").executes(c -> {
				c.getSource().sendFeedback(Component.literal("What's new in Nexo Mod " + Modules.version() + ":"));
				for (String line : dev.hudedit.core.Changelog.LINES) c.getSource().sendFeedback(Component.literal(line));
				return 1;
			}))
			.then(literal("toggle").then(argument("id", StringArgumentType.word()).suggests((sc, b) -> {
				for (dev.hudedit.core.Module m : Modules.ALL) b.suggest(m.id);
				return b.buildFuture();
			}).executes(c -> {
				dev.hudedit.core.Module m = Modules.byId(StringArgumentType.getString(c, "id"));
				if (m == null) {
					c.getSource().sendFeedback(Component.literal("Unknown module id."));
					return 0;
				}
				m.toggle();
				c.getSource().sendFeedback(Component.literal(m.name + (m.enabled ? " ON" : " OFF")));
				return 1;
			}))));

		CmdSupport.sub(d, literal("autoswitch")
			.executes(c -> {
				dev.hudedit.core.AutoSwitch.ensureLoaded();
				StringBuilder sb = new StringBuilder("Server keys: ");
				sb.append(dev.hudedit.core.AutoSwitch.SERVER_KEYS.isEmpty() ? "none" : dev.hudedit.core.AutoSwitch.SERVER_KEYS.toString());
				sb.append(" | States: ").append(dev.hudedit.core.AutoSwitch.STATES.isEmpty() ? "none" : dev.hudedit.core.AutoSwitch.STATES.toString());
				sb.append(" | Layouts: ").append(Modules.AUTO.isEmpty() ? "none" : Modules.AUTO.toString());
				c.getSource().sendFeedback(Component.literal(sb.toString()));
				return 1;
			})
			.then(literal("server")
				.then(literal("keys").then(argument("profile", StringArgumentType.greedyString()).executes(c -> {
					Minecraft mc = Minecraft.getInstance();
					if (mc.level == null) return 0;
					String p = StringArgumentType.getString(c, "profile").trim();
					dev.hudedit.core.KeyProfiles.ensureLoaded(mc);
					String real = null;
					for (String n : dev.hudedit.core.KeyProfiles.names()) if (n.equalsIgnoreCase(p)) real = n;
					if (!p.equalsIgnoreCase("off") && real == null) {
						c.getSource().sendFeedback(Component.literal("No such keybind profile."));
						return 0;
					}
					dev.hudedit.core.AutoSwitch.setServer(Modules.serverKey(mc), p.equalsIgnoreCase("off") ? null : real);
					c.getSource().sendFeedback(Component.literal("Keys on " + Modules.serverKey(mc) + ": " + (real == null ? "off" : real)));
					return 1;
				})))
				.then(literal("layout").then(argument("n", IntegerArgumentType.integer(0, 3)).executes(c -> {
					Minecraft mc = Minecraft.getInstance();
					if (mc.level == null) return 0;
					int n = IntegerArgumentType.getInteger(c, "n");
					if (n == 0) Modules.AUTO.remove(Modules.serverKey(mc)); else Modules.AUTO.put(Modules.serverKey(mc), n);
					Modules.save();
					c.getSource().sendFeedback(Component.literal("Layout on " + Modules.serverKey(mc) + ": " + (n == 0 ? "off" : "Layout " + n)));
					return 1;
				}))))
			.then(literal("state").then(argument("id", StringArgumentType.word()).suggests((sc, b) -> {
				for (dev.hudedit.core.Module m : Modules.ALL) b.suggest(m.id);
				return b.buildFuture();
			}).then(argument("profile", StringArgumentType.greedyString()).executes(c -> {
				Minecraft mc = Minecraft.getInstance();
				String id = StringArgumentType.getString(c, "id"), p = StringArgumentType.getString(c, "profile").trim();
				if (Modules.byId(id) == null) {
					c.getSource().sendFeedback(Component.literal("Unknown module id."));
					return 0;
				}
				dev.hudedit.core.KeyProfiles.ensureLoaded(mc);
				String real = null;
				for (String n : dev.hudedit.core.KeyProfiles.names()) if (n.equalsIgnoreCase(p)) real = n;
				if (!p.equalsIgnoreCase("off") && real == null) {
					c.getSource().sendFeedback(Component.literal("No such keybind profile."));
					return 0;
				}
				dev.hudedit.core.AutoSwitch.setState(id, p.equalsIgnoreCase("off") ? null : real);
				c.getSource().sendFeedback(Component.literal(id + " on -> keys " + (real == null ? "off" : real)));
				return 1;
			})))));

		CmdSupport.sub(d, literal("keyprofile")
			.executes(c -> {
				Minecraft mc = Minecraft.getInstance();
				dev.hudedit.core.KeyProfiles.ensureLoaded(mc);
				c.getSource().sendFeedback(Component.literal("Active: " + dev.hudedit.core.KeyProfiles.active
					+ "  |  All: " + String.join(", ", dev.hudedit.core.KeyProfiles.names())));
				return 1;
			})
			.then(literal("use").then(argument("name", StringArgumentType.greedyString()).executes(c -> {
				boolean ok = dev.hudedit.core.KeyProfiles.apply(Minecraft.getInstance(), StringArgumentType.getString(c, "name"));
				c.getSource().sendFeedback(Component.literal(ok ? "Keybind profile: " + dev.hudedit.core.KeyProfiles.active : "No such profile."));
				return ok ? 1 : 0;
			})))
			.then(literal("next").executes(c -> {
				dev.hudedit.core.KeyProfiles.cycle(Minecraft.getInstance(), 1);
				return 1;
			}))
			.then(literal("prev").executes(c -> {
				dev.hudedit.core.KeyProfiles.cycle(Minecraft.getInstance(), -1);
				return 1;
			}))
			.then(literal("save").executes(c -> {
				dev.hudedit.core.KeyProfiles.saveActive(Minecraft.getInstance());
				c.getSource().sendFeedback(Component.literal("Saved your keys into " + dev.hudedit.core.KeyProfiles.active));
				return 1;
			}))
			.then(literal("new").then(argument("name", StringArgumentType.greedyString()).executes(c -> {
				String n = dev.hudedit.core.KeyProfiles.create(Minecraft.getInstance(), StringArgumentType.getString(c, "name"));
				c.getSource().sendFeedback(Component.literal("Created profile " + n));
				return 1;
			})))
			.then(literal("delete").then(argument("name", StringArgumentType.greedyString()).executes(c -> {
				Minecraft mc = Minecraft.getInstance();
				boolean ok = dev.hudedit.core.KeyProfiles.delete(mc, StringArgumentType.getString(c, "name"));
				c.getSource().sendFeedback(Component.literal(ok ? "Deleted. Active: " + dev.hudedit.core.KeyProfiles.active : "Could not delete (unknown name or last profile)."));
				return ok ? 1 : 0;
			}))));
	}

	private static int animAll(FabricClientCommandSource src, int index, String name) {
		for (dev.hudedit.core.HudModule m : Modules.HUD) m.anim.index = index;
		Modules.save();
		src.sendFeedback(Component.literal("Every HUD widget now uses the \"" + name + "\" entrance animation (change one widget in its settings)."));
		return 1;
	}


	private static int preset(FabricClientCommandSource src, String name) {
		int n = dev.hudedit.core.LayoutPresets.apply(name);
		Modules.save();
		src.sendFeedback(Component.literal(n < 0 ? "Unknown preset" : "HUD preset " + name + " applied (" + n + " widgets changed). /nexo preset undo goes back."));
		return 1;
	}


	private static int serverMode(FabricClientCommandSource src, int mode) {
		Minecraft mc = Minecraft.getInstance();
		String key = Modules.serverKey(mc);
		dev.hudedit.modules.ModeAuto.setServer(key, mode);
		Module m = Modules.byId("mode_auto");
		String what = mode < 0 ? "Rule removed for " + key : key + " will switch the HUD to " + dev.hudedit.core.Modes.NAMES[mode] + " mode when you join";
		if (m != null && !m.enabled) what += " (turn on 'Mode auto-switch' in the Nexo menu for rules to apply)";
		src.sendFeedback(Component.literal(what));
		return 1;
	}


	/** Registers a command as a subcommand of /nexo, so it can never shadow a server command of the same name. */
	private static int layoutImport(FabricClientCommandSource src, String code) {
		boolean ok = Modules.importCode(code);
		src.sendFeedback(Component.literal(ok ? "Layout imported." : "Invalid layout code. Copy a NEXO1 code first, then run /nexo layout import with nothing after it."));
		return ok ? 1 : 0;
	}


	private static int settingsExport(FabricClientCommandSource src, String name) {
		try {
			dev.hudedit.core.SettingsBundle.exportFile(Minecraft.getInstance(), name);
			src.sendFeedback(Component.literal("Exported to " + dev.hudedit.core.SettingsBundle.shortPath(name)));
			return 1;
		} catch (Exception e) {
			src.sendFeedback(Component.literal("Could not export: " + e.getMessage()));
			return 0;
		}
	}


	private static int settingsImport(FabricClientCommandSource src, String name, boolean macros) {
		src.sendFeedback(Component.literal(dev.hudedit.core.SettingsBundle.importFile(Minecraft.getInstance(), name, macros)));
		return 1;
	}


	/** Opens the screen where you tick which sections of an export to import. */
	private static int settingsPick(FabricClientCommandSource src, dev.hudedit.core.SettingsBundle.Result r) {
		if (r.bundle() == null) {
			src.sendFeedback(Component.literal(r.error()));
			return 0;
		}
		Minecraft mc = Minecraft.getInstance();
		Modules.later(2, () -> mc.setScreen(new dev.hudedit.gui.ImportScreen(null, r.bundle())));
		return 1;
	}


	private static int settingsDiff(FabricClientCommandSource src, dev.hudedit.core.SettingsBundle.Result r) {
		if (r.bundle() == null) {
			src.sendFeedback(Component.literal(r.error()));
			return 0;
		}
		List<String> d = dev.hudedit.core.SettingsBundle.diff(r.bundle());
		src.sendFeedback(Component.literal(d.isEmpty() ? "Same as your current setup: importing it would change nothing." : d.size() + " settings would change:"));
		for (int i = 0; i < Math.min(12, d.size()); i++) src.sendFeedback(Component.literal(" " + d.get(i)));
		if (d.size() > 12) src.sendFeedback(Component.literal(" ... and " + (d.size() - 12) + " more. /nexo settings pick lets you choose what to import."));
		return d.size();
	}


	private static int modPreset(FabricClientCommandSource src, String message) {
		src.sendFeedback(Component.literal(message));
		return 1;
	}


	private static int settingsCopy(FabricClientCommandSource src, boolean share) {
		String code = dev.hudedit.core.SettingsBundle.exportCode(Minecraft.getInstance(), share);
		if (code == null) {
			src.sendFeedback(Component.literal("Could not build the settings code."));
			return 0;
		}
		Minecraft.getInstance().keyboardHandler.setClipboard(code);
		src.sendFeedback(Component.literal("Settings code copied (" + code.length() + " chars)"
			+ (share ? ", without your server list, so it is safe to post. /nexo settings copy full keeps it." : ", including your server list. Do not post it publicly.")
			+ " On the other PC run /nexo settings paste."));
		return 1;
	}


	private static java.util.List<String> moduleIds() {
		java.util.List<String> l = new java.util.ArrayList<>();
		for (dev.hudedit.core.Module m : Modules.ALL) l.add(m.id);
		return l;
	}


	private static long resetAskedAt;


	private static int settingsPaste(FabricClientCommandSource src, String code, boolean macros) {
		src.sendFeedback(Component.literal(dev.hudedit.core.SettingsBundle.importCode(Minecraft.getInstance(), code, macros)));
		return 1;
	}

	private SettingsCommands() {}
}
