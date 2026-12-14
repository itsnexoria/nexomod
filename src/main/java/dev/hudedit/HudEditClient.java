package dev.hudedit;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;

import dev.hudedit.core.HudModule;
import dev.hudedit.core.Module;
import dev.hudedit.core.Modules;
import dev.hudedit.core.Safe;
import dev.hudedit.core.VanillaHud;
import dev.hudedit.gui.ClickGuiScreen;
import dev.hudedit.gui.HudEditorScreen;
import dev.hudedit.modules.ChatTools;
import dev.hudedit.modules.Toasts;
import dev.hudedit.modules.WaypointStore;
import dev.hudedit.modules.Zoom;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class HudEditClient implements ClientModInitializer {
	public static final String ID = "hudedit";
	public static KeyMapping.Category CATEGORY;

	@Override
	public void onInitializeClient() {
		WaypointStore.load();
		Modules.init();

		KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "main"));
		CATEGORY = cat;
		KeyMapping.Category togglesCat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "toggles"));
		KeyMapping menuKey = key("key.hudedit.menu", InputConstants.KEY_RSHIFT, cat);
		KeyMapping editorKey = key("key.hudedit.editor", InputConstants.KEY_H, cat);
		KeyMapping panicKey = key("key.hudedit.panic", InputConstants.KEY_END, cat);
		KeyMapping profNext = key("key.hudedit.profile_next", -1, cat);
		KeyMapping profPrev = key("key.hudedit.profile_prev", -1, cat);
		KeyMapping safeKey = key("key.hudedit.safe_mode", -1, cat);
		KeyMapping paletteKey = key("key.hudedit.palette", InputConstants.KEY_K, cat);
		KeyMapping modeKey = key("key.hudedit.mode_next", -1, cat);

		List<KeyMapping> toggleKeys = new ArrayList<>();
		List<Module> toggleTargets = new ArrayList<>();
		for (Module m : Modules.ALL) {
			m.registerKeys(cat);
			if (m.category == Module.Category.VANILLA) continue;
			KeyMapping tk = key("key.hudedit.toggle." + m.id, -1, togglesCat);
			Modules.KEYS.put(m.id, tk);
			toggleKeys.add(tk);
			toggleTargets.add(m);
		}

		for (VanillaHud v : Modules.VANILLA) {
			HudElementRegistry.replaceElement(v.element, original -> (g, dt) -> Safe.vanilla(v, () -> v.render(original, g, dt), () -> original.render(g, dt)));
		}
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (g, dt) -> {
			if (Modules.panic) return;
			if (Modules.CROSSHAIR.enabled) Safe.run(Modules.CROSSHAIR, "render", () -> Modules.CROSSHAIR.render(g)); else original.render(g, dt);
		});
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(ID, "lowhealth"),
			(g, dt) -> {
				if (Modules.LOW_HEALTH.enabled && !Modules.panic) Safe.run(Modules.LOW_HEALTH, "render", () -> Modules.LOW_HEALTH.render(g));
			});
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(ID, "damage"),
			(g, dt) -> {
				if (Modules.DAMAGE.enabled && !Modules.panic) Safe.run(Modules.DAMAGE, "render", () -> Modules.DAMAGE.render(g));
			});
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(ID, "damagedir"),
			(g, dt) -> {
				if (Modules.DAMAGE_DIR.enabled && !Modules.panic) Safe.run(Modules.DAMAGE_DIR, "render", () -> Modules.DAMAGE_DIR.render(g));
			});
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(ID, "fightrecap"),
			(g, dt) -> {
				if (Modules.FIGHT_RECAP.enabled && !Modules.panic) Safe.run(Modules.FIGHT_RECAP, "render", () -> Modules.FIGHT_RECAP.render(g));
			});
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(ID, "chestpreview"),
			(g, dt) -> {
				if (Modules.CHEST_PREVIEW.enabled && !Modules.panic) Safe.run(Modules.CHEST_PREVIEW, "render", () -> Modules.CHEST_PREVIEW.render(g));
			});
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(ID, "zoomframe"),
			(g, dt) -> {
				dev.hudedit.modules.LazyHud.frame++;
				dev.hudedit.modules.FrameStats.frame();
				Zoom.INSTANCE.frame();
			});
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(ID, "hitbox"),
			(g, dt) -> {
				if (Modules.HITBOX.enabled && !Modules.panic) {
					Safe.run(Modules.HITBOX, "render", () -> Modules.HITBOX.render(g, dt.getGameTimeDeltaPartialTick(false)));
				}
			});
		for (HudModule m : Modules.HUD) {
			HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
				Identifier.fromNamespaceAndPath(ID, m.id), (g, dt) -> {
					if (!m.idle()) Safe.run(m, "render", () -> m.render(g));
				});
		}

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (menuKey.consumeClick()) {
				if (mc.screen == null) mc.setScreen(new ClickGuiScreen());
			}
			while (editorKey.consumeClick()) {
				if (mc.screen == null && mc.level != null) mc.setScreen(new HudEditorScreen());
			}
			while (profNext.consumeClick()) dev.hudedit.core.KeyProfiles.cycle(mc, 1);
			while (profPrev.consumeClick()) dev.hudedit.core.KeyProfiles.cycle(mc, -1);
			while (paletteKey.consumeClick()) {
				if (mc.screen == null && mc.level != null) mc.setScreen(new dev.hudedit.gui.PaletteScreen());
			}
			while (modeKey.consumeClick()) dev.hudedit.core.Modes.cycle(mc);
			while (safeKey.consumeClick()) {
				boolean on = Modules.toggleSafeMode();
				toast(mc, on ? "Safe mode ON: all modules off (press again to restore)" : "Safe mode OFF: modules restored");
			}
			while (panicKey.consumeClick()) {
				Modules.panic = !Modules.panic;
				toast(mc, "HUD " + (Modules.panic ? "hidden" : "shown"));
			}
			for (int i = 0; i < toggleKeys.size(); i++) {
				while (toggleKeys.get(i).consumeClick()) {
					Module m = toggleTargets.get(i);
					m.toggle();
					toast(mc, m.name + ": " + (m.enabled ? "ON" : "OFF"));
				}
			}
			Modules.tick(mc);
		});

		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> Modules.shutdown());
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
			dev.hudedit.modules.StatsTracker.newSession();
			dev.hudedit.modules.Combat.reset();
			Toasts.reset();
			dev.hudedit.modules.ChatTabs.reset();
			dev.hudedit.modules.ShieldHud.clear();
			Modules.autoProfile(client);
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			dev.hudedit.modules.StatsTracker.lastSession = dev.hudedit.modules.StatsTracker.summary();
			dev.hudedit.core.Log.info(dev.hudedit.modules.StatsTracker.lastSession);
			dev.hudedit.modules.Combat.reset();
			Toasts.reset();
			dev.hudedit.modules.ChatTabs.reset();
			dev.hudedit.modules.ShieldHud.clear();
			dev.hudedit.modules.PlayerTags.flush();
			Modules.leaveServer();
		});
		registerCommands();
		registerMacroCommands();
		dev.hudedit.modules.ChatTabs.init(); // before the others, so tabs see messages first
		dev.hudedit.modules.ChatEditor.init();
		ChatTools.init();
		ToolCommands.register();
	}

	private static KeyMapping key(String name, int code, KeyMapping.Category cat) {
		return KeyBindingHelper.registerKeyBinding(new KeyMapping(name, InputConstants.Type.KEYSYM, code, cat));
	}

	private static void toast(Minecraft mc, String msg) {
		Toasts.push(mc, msg);
	}

	private static void registerMacroCommands() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> CmdSupport.sub(dispatcher, 
			ClientCommandManager.literal("macro")
				.then(ClientCommandManager.literal("set")
					.then(ClientCommandManager.argument("n", IntegerArgumentType.integer(1, 8))
						.then(ClientCommandManager.argument("text", StringArgumentType.greedyString()).executes(c -> {
							int n = IntegerArgumentType.getInteger(c, "n");
							Modules.MACROS.texts[n - 1] = StringArgumentType.getString(c, "text");
							Modules.save();
							c.getSource().sendFeedback(Component.literal("Macro " + n + " set. Bind its key in Controls."));
							return 1;
						}))))
				.then(ClientCommandManager.literal("clear")
					.then(ClientCommandManager.argument("n", IntegerArgumentType.integer(1, 8)).executes(c -> {
						Modules.MACROS.texts[IntegerArgumentType.getInteger(c, "n") - 1] = "";
						Modules.save();
						return 1;
					})))
				.then(ClientCommandManager.literal("list").executes(c -> {
					for (int i = 0; i < 8; i++) {
						String t = Modules.MACROS.texts[i];
						c.getSource().sendFeedback(Component.literal((i + 1) + ": " + (t.isEmpty() ? "(empty)" : t)));
					}
					return 8;
				}))));
	}

	private static void registerCommands() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> CmdSupport.sub(dispatcher, 
			ClientCommandManager.literal("wp")
				.then(ClientCommandManager.literal("add")
					.then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(c -> {
						Minecraft mc = Minecraft.getInstance();
						String n = StringArgumentType.getString(c, "name");
						WaypointStore.add(mc, n, mc.player.getX(), mc.player.getY(), mc.player.getZ());
						c.getSource().sendFeedback(Component.literal("Waypoint saved: " + n));
						return 1;
					})))
				.then(ClientCommandManager.literal("del")
					.then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(c -> {
						String n = StringArgumentType.getString(c, "name");
						boolean ok = WaypointStore.remove(Minecraft.getInstance(), n);
						c.getSource().sendFeedback(Component.literal(ok ? "Removed: " + n : "No waypoint named " + n));
						return ok ? 1 : 0;
					})))
				.then(ClientCommandManager.literal("import")
					.then(importFrom("xaero", true))
					.then(importFrom("journeymap", false)))
				.then(ClientCommandManager.literal("all").executes(c -> {
					var list = WaypointStore.onThisServer(Minecraft.getInstance());
					if (list.isEmpty()) c.getSource().sendFeedback(Component.literal("No waypoints on this server."));
					for (WaypointStore.Waypoint w : list) {
						String dim = w.dim == null ? "?" : w.dim.substring(w.dim.lastIndexOf(' ') + 1).replace("]", "");
						c.getSource().sendFeedback(Component.literal(w.name + " [" + dim + "]: " + (int) w.x + " " + (int) w.y + " " + (int) w.z));
					}
					return list.size();
				}))
				.then(ClientCommandManager.literal("list").executes(c -> {
					Minecraft mc = Minecraft.getInstance();
					var list = WaypointStore.here(mc);
					if (list.isEmpty()) c.getSource().sendFeedback(Component.literal("No waypoints here."));
					for (WaypointStore.Waypoint w : list) {
						c.getSource().sendFeedback(Component.literal(String.format(java.util.Locale.ROOT,
							"%s: %.0f %.0f %.0f", w.name, w.x, w.y, w.z)));
					}
					return list.size();
				}))));
	}

	/** /nexo wp import xaero|journeymap [folder]: without a folder it picks the one that matches this server, or lists the choices. */
	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> importFrom(String name, boolean xaero) {
		return ClientCommandManager.literal(name)
			.executes(c -> {
				Minecraft mc = Minecraft.getInstance();
				String g = dev.hudedit.modules.WaypointImport.guess(mc, xaero);
				if (g != null) {
					c.getSource().sendFeedback(Component.literal(dev.hudedit.modules.WaypointImport.run(mc, xaero, g).message()));
					return 1;
				}
				var all = dev.hudedit.modules.WaypointImport.folders(xaero);
				c.getSource().sendFeedback(Component.literal(all.isEmpty() ? "No " + name + " waypoint folders found in the game folder."
					: "Pick one: /nexo wp import " + name + " <folder>   (" + String.join(", ", all) + ")"));
				return 0;
			})
			.then(ClientCommandManager.argument("folder", StringArgumentType.greedyString())
				.suggests((c, b) -> CmdSupport.suggest(b, dev.hudedit.modules.WaypointImport.folders(xaero)))
				.executes(c -> {
					var r = dev.hudedit.modules.WaypointImport.run(Minecraft.getInstance(), xaero, StringArgumentType.getString(c, "folder"));
					c.getSource().sendFeedback(Component.literal(r.message()));
					return r.added();
				}));
	}
}
