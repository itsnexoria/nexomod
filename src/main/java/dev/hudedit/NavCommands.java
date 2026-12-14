package dev.hudedit;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

import java.util.List;
import java.util.Locale;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;

import dev.hudedit.core.Modules;
import dev.hudedit.modules.WaypointStore;

import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/** Navigation: coordinates, waypoints, portals, tracked players and remembered chests. */
final class NavCommands {
	static void register(CommandDispatcher<FabricClientCommandSource> d) {
		CmdSupport.sub(d, literal("coords")
			.executes(c -> {
				Minecraft mc = Minecraft.getInstance();
				if (mc.player == null || mc.getConnection() == null) return 0;
				mc.getConnection().sendChat("My coordinates: " + Modules.COORDS.text(mc));
				return 1;
			})
			.then(literal("copy").executes(c -> {
				Modules.COORDS.copy(Minecraft.getInstance());
				return 1;
			})));

		CmdSupport.sub(d, literal("convert").executes(c -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null || mc.level == null) return 0;
			boolean nether = mc.level.dimension() == Level.NETHER;
			if (!nether && mc.level.dimension() != Level.OVERWORLD) {
				c.getSource().sendFeedback(Component.literal("Only works in the Overworld or Nether."));
				return 0;
			}
			double f = nether ? 8.0 : 0.125;
			c.getSource().sendFeedback(Component.literal(String.format(Locale.ROOT, "%s: %.0f / %.0f",
				nether ? "Overworld" : "Nether", mc.player.getX() * f, mc.player.getZ() * f)));
			return 1;
		}));

		CmdSupport.sub(d, literal("wp").then(literal("dist").then(argument("name", StringArgumentType.word()).executes(c -> {
			Minecraft mc = Minecraft.getInstance();
			String n = StringArgumentType.getString(c, "name");
			for (WaypointStore.Waypoint w : WaypointStore.here(mc)) {
				if (!w.name.equalsIgnoreCase(n)) continue;
				double dx = w.x - mc.player.getX(), dy = w.y - mc.player.getY(), dz = w.z - mc.player.getZ();
				c.getSource().sendFeedback(Component.literal(String.format(Locale.ROOT, "%s: %.0f blocks (%.0f horizontal)",
					w.name, Math.sqrt(dx * dx + dy * dy + dz * dz), Math.hypot(dx, dz))));
				return 1;
			}
			c.getSource().sendFeedback(Component.literal("No waypoint named " + n));
			return 0;
		}))));

		CmdSupport.sub(d, literal("portal")
			.executes(c -> {
				Minecraft mc = Minecraft.getInstance();
				c.getSource().sendFeedback(Component.literal(dev.hudedit.modules.PortalLinker.plan(mc, mc.player.getX(), mc.player.getY(), mc.player.getZ())));
				return 1;
			})
			.then(literal("plan").then(argument("x", DoubleArgumentType.doubleArg()).then(argument("z", DoubleArgumentType.doubleArg()).executes(c -> {
				Minecraft mc = Minecraft.getInstance();
				c.getSource().sendFeedback(Component.literal(dev.hudedit.modules.PortalLinker.plan(mc,
					DoubleArgumentType.getDouble(c, "x"), mc.player.getY(), DoubleArgumentType.getDouble(c, "z"))));
				return 1;
			}))))
			.then(literal("list").executes(c -> {
				Minecraft mc = Minecraft.getInstance();
				var l = dev.hudedit.modules.PortalLinker.here(mc);
				if (l.isEmpty()) {
					c.getSource().sendFeedback(Component.literal("No portal pairs saved on this server yet. Walk through a portal and it is recorded."));
					return 0;
				}
				for (int i = 0; i < l.size(); i++) {
					var p = l.get(i);
					c.getSource().sendFeedback(Component.literal((i + 1) + ": Overworld " + Math.round(p.ox) + " " + Math.round(p.oy) + " " + Math.round(p.oz)
						+ "  <->  Nether " + Math.round(p.nx) + " " + Math.round(p.ny) + " " + Math.round(p.nz)));
				}
				return 1;
			}))
			.then(literal("goto").then(argument("n", IntegerArgumentType.integer(1)).executes(c -> {
				Minecraft mc = Minecraft.getInstance();
				var l = dev.hudedit.modules.PortalLinker.here(mc);
				int n = IntegerArgumentType.getInteger(c, "n");
				if (n > l.size()) {
					c.getSource().sendFeedback(Component.literal("No such pair. Use /nexo portal list."));
					return 0;
				}
				var p = l.get(n - 1);
				int dim = dev.hudedit.modules.Navigator.dimOf(mc);
				if (dim > 1) {
					c.getSource().sendFeedback(Component.literal("Portals only link the Overworld and the Nether."));
					return 0;
				}
				if (dim == 0) dev.hudedit.modules.Navigator.set(mc, p.ox, p.oy, p.oz, 0, "Portal " + n);
				else dev.hudedit.modules.Navigator.set(mc, p.nx, p.ny, p.nz, 1, "Portal " + n);
				c.getSource().sendFeedback(Component.literal("Tracking portal " + n));
				return 1;
			})))
			.then(literal("del").then(argument("n", IntegerArgumentType.integer(1)).executes(c -> {
				boolean ok = dev.hudedit.modules.PortalLinker.delete(Minecraft.getInstance(), IntegerArgumentType.getInteger(c, "n"));
				c.getSource().sendFeedback(Component.literal(ok ? "Deleted." : "No such pair."));
				return ok ? 1 : 0;
			})))
			.then(literal("clear").executes(c -> {
				dev.hudedit.modules.PortalLinker.clearHere(Minecraft.getInstance());
				c.getSource().sendFeedback(Component.literal("Cleared this server's portal pairs."));
				return 1;
			})));

		CmdSupport.sub(d, literal("goto")
			.executes(c -> {
				if (!dev.hudedit.modules.Navigator.has()) {
					c.getSource().sendFeedback(Component.literal("No target. Use /nexo goto <x> <z>, /nexo goto <x> <y> <z>, /nexo goto paste or /nexo goto wp <name>."));
					return 0;
				}
				c.getSource().sendFeedback(Component.literal("Tracking " + dev.hudedit.modules.Navigator.describe()));
				return 1;
			})
			.then(literal("stop").executes(c -> {
				dev.hudedit.modules.Navigator.clear();
				c.getSource().sendFeedback(Component.literal("Coords tracker cleared."));
				return 1;
			}))
			.then(literal("paste").executes(c -> {
				Minecraft mc = Minecraft.getInstance();
				boolean ok = dev.hudedit.modules.Navigator.setFromText(mc, mc.keyboardHandler.getClipboard());
				c.getSource().sendFeedback(Component.literal(ok ? "Tracking " + dev.hudedit.modules.Navigator.describe() : "Clipboard has no coordinates."));
				return ok ? 1 : 0;
			}))
			.then(literal("wp").then(argument("name", StringArgumentType.greedyString()).executes(c -> {
				Minecraft mc = Minecraft.getInstance();
				String n = StringArgumentType.getString(c, "name").trim();
				for (WaypointStore.Waypoint w : WaypointStore.here(mc)) {
					if (!w.name.equalsIgnoreCase(n)) continue;
					dev.hudedit.modules.Navigator.set(mc, w.x, w.y, w.z, dev.hudedit.modules.Navigator.dimOf(mc), w.name);
					c.getSource().sendFeedback(Component.literal("Tracking waypoint " + w.name));
					return 1;
				}
				c.getSource().sendFeedback(Component.literal("No waypoint named " + n + " here."));
				return 0;
			})))
			.then(argument("x", DoubleArgumentType.doubleArg()).then(argument("a", DoubleArgumentType.doubleArg())
				.executes(c -> {
					Minecraft mc = Minecraft.getInstance();
					dev.hudedit.modules.Navigator.set(mc, DoubleArgumentType.getDouble(c, "x"), null,
						DoubleArgumentType.getDouble(c, "a"), dev.hudedit.modules.Navigator.dimOf(mc), "");
					c.getSource().sendFeedback(Component.literal("Tracking " + dev.hudedit.modules.Navigator.describe()));
					return 1;
				})
				.then(argument("b", DoubleArgumentType.doubleArg()).executes(c -> {
					Minecraft mc = Minecraft.getInstance();
					dev.hudedit.modules.Navigator.set(mc, DoubleArgumentType.getDouble(c, "x"), DoubleArgumentType.getDouble(c, "a"),
						DoubleArgumentType.getDouble(c, "b"), dev.hudedit.modules.Navigator.dimOf(mc), "");
					c.getSource().sendFeedback(Component.literal("Tracking " + dev.hudedit.modules.Navigator.describe()));
					return 1;
				})))));

		CmdSupport.sub(d, literal("death").executes(c -> {
			List<String> l = dev.hudedit.modules.DeathHud.lines(Minecraft.getInstance(), true);
			for (String s : l) c.getSource().sendFeedback(Component.literal(s));
			return l.size();
		}));

		CmdSupport.sub(d, literal("where").then(argument("name", StringArgumentType.word()).suggests((sc, b) -> {
			for (String n : dev.hudedit.modules.PlayerTags.names(Minecraft.getInstance())) b.suggest(n);
			return b.buildFuture();
		}).executes(c -> {
			c.getSource().sendFeedback(Component.literal(dev.hudedit.modules.PlayerTags.where(Minecraft.getInstance(), StringArgumentType.getString(c, "name"))));
			return 1;
		})));

		CmdSupport.sub(d, literal("seen").executes(c -> {
			for (String line : dev.hudedit.modules.PlayerTags.seenLines(Minecraft.getInstance())) c.getSource().sendFeedback(Component.literal(line));
			return 1;
		}));

		CmdSupport.sub(d, literal("tag")
			.then(literal("enemy").then(argument("name", StringArgumentType.word()).suggests((sc, b) -> {
				for (String n : dev.hudedit.modules.PlayerTags.names(Minecraft.getInstance())) b.suggest(n);
				return b.buildFuture();
			}).executes(c -> {
				String n = StringArgumentType.getString(c, "name");
				dev.hudedit.modules.PlayerTags.setTag(n, "enemy");
				c.getSource().sendFeedback(Component.literal("[E] " + n + " tagged as enemy."));
				return 1;
			})))
			.then(literal("friend").then(argument("name", StringArgumentType.word()).suggests((sc, b) -> {
				for (String n : dev.hudedit.modules.PlayerTags.names(Minecraft.getInstance())) b.suggest(n);
				return b.buildFuture();
			}).executes(c -> {
				String n = StringArgumentType.getString(c, "name");
				dev.hudedit.modules.PlayerTags.setTag(n, "friend");
				c.getSource().sendFeedback(Component.literal("[F] " + n + " tagged as friend."));
				return 1;
			})))
			.then(literal("remove").then(argument("name", StringArgumentType.word()).suggests((sc, b) -> {
				for (var t : dev.hudedit.modules.PlayerTags.tags()) b.suggest(t.name);
				return b.buildFuture();
			}).executes(c -> {
				String n = StringArgumentType.getString(c, "name");
				dev.hudedit.modules.PlayerTags.setTag(n, null);
				c.getSource().sendFeedback(Component.literal("Removed tag from " + n + "."));
				return 1;
			})))
			.then(literal("list").executes(c -> {
				var l = dev.hudedit.modules.PlayerTags.tags();
				if (l.isEmpty()) c.getSource().sendFeedback(Component.literal("No tags. /nexo tag enemy <name> or /nexo tag friend <name>."));
				for (var t : l) c.getSource().sendFeedback(Component.literal(("enemy".equals(t.type) ? "[E] " : "[F] ") + t.name));
				return 1;
			}))
			.then(literal("clear").executes(c -> {
				dev.hudedit.modules.PlayerTags.clearTags();
				c.getSource().sendFeedback(Component.literal("All tags removed."));
				return 1;
			})));

		CmdSupport.sub(d, literal("chests")
			.executes(c -> {
				Minecraft mc = Minecraft.getInstance();
				var l = dev.hudedit.modules.ChestMemory.here(mc);
				if (l.isEmpty()) {
					c.getSource().sendFeedback(Component.literal("No remembered containers on this server yet. Open a chest, barrel or shulker box."));
					return 0;
				}
				int n = 0;
				for (var r : l) {
					if (n++ >= 8) break;
					c.getSource().sendFeedback(Component.literal(r.label + " at " + Math.round(r.x) + " " + Math.round(r.y) + " " + Math.round(r.z)
						+ ": " + dev.hudedit.modules.ChestMemory.summary(r)));
				}
				c.getSource().sendFeedback(Component.literal(l.size() + " remembered. /nexo find <item> searches them."));
				return 1;
			})
			.then(literal("clear").executes(c -> {
				dev.hudedit.modules.ChestMemory.clearHere(Minecraft.getInstance());
				c.getSource().sendFeedback(Component.literal("Forgot this server's containers."));
				return 1;
			})));

		CmdSupport.sub(d, literal("find").then(argument("item", StringArgumentType.greedyString()).executes(c -> {
			Minecraft mc = Minecraft.getInstance();
			dev.hudedit.modules.ItemSearch.set(StringArgumentType.getString(c, "item"));
			var hits = dev.hudedit.modules.ChestMemory.find(mc, StringArgumentType.getString(c, "item"));
			if (hits.isEmpty()) {
				c.getSource().sendFeedback(Component.literal("No remembered container has that. Open chests and the mod learns where things are."));
				return 0;
			}
			int shown = 0;
			for (var h : hits) {
				if (shown++ >= 6) break;
				c.getSource().sendFeedback(Component.literal(h.describe(mc)));
			}
			boolean ok = dev.hudedit.modules.ChestMemory.track(mc, hits.get(0));
			c.getSource().sendFeedback(Component.literal(ok ? "Coords tracker set to the nearest one." : "The nearest one is in another dimension."));
			return 1;
		})));

		CmdSupport.sub(d, literal("search")
			.executes(c -> {
				dev.hudedit.modules.ItemSearch.set("");
				c.getSource().sendFeedback(Component.literal("Item search cleared."));
				return 1;
			})
			.then(argument("text", StringArgumentType.greedyString()).executes(c -> {
				dev.hudedit.modules.ItemSearch.set(StringArgumentType.getString(c, "text"));
				c.getSource().sendFeedback(Component.literal("Searching for \"" + dev.hudedit.modules.ItemSearch.get()
					+ "\": shulker and chest previews highlight it. /nexo search clears."));
				return 1;
			})));
	}



	private NavCommands() {}
}
