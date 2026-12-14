package dev.hudedit.gui;

import java.util.HashMap;
import java.util.Map;

import dev.hudedit.core.Module;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Small item icons for the Nexo menus: every module gets an icon that hints at what it does. */
public final class Icons {
	private static final Map<String, Item> MAP = new HashMap<>();
	private static final Map<Item, ItemStack> STACKS = new HashMap<>();

	private static void put(Item item, String... ids) {
		for (String id : ids) MAP.put(id, item);
	}

	static {
		put(Items.CLOCK, "fps", "clock", "timers", "session");
		put(Items.COMPARATOR, "fps_graph", "frame_stats", "perf");
		put(Items.COMPASS, "coords", "compass");
		put(Items.RECOVERY_COMPASS, "compass_bar");
		put(Items.FILLED_MAP, "minimap");
		put(Items.SPYGLASS, "nav", "zoom");
		put(Items.LODESTONE, "waypoints_list", "waypoints");
		put(Items.OBSIDIAN, "portal");
		put(Items.TORCH, "light");
		put(Items.GRASS_BLOCK, "chunk");
		put(Items.OAK_SAPLING, "biome");
		put(Items.SUGAR, "speed");
		put(Items.LEVER, "keystrokes");
		put(Items.STONE_BUTTON, "cps");
		put(Items.DIAMOND_SWORD, "combo", "weapon_swap");
		put(Items.IRON_SWORD, "atk_bar");
		put(Items.GOLDEN_SWORD, "crit");
		put(Items.SKELETON_SKULL, "enemy");
		put(Items.WITHER_SKELETON_SKULL, "death_recap");
		put(Items.ENDER_PEARL, "enemy_cd", "pearl_predictor");
		put(Items.BOW, "target");
		put(Items.SHIELD, "shield_hud");
		put(Items.SNOWBALL, "cooldowns");
		put(Items.DIAMOND_CHESTPLATE, "armor_hud");
		put(Items.POTION, "effects_list");
		put(Items.COOKED_BEEF, "consume");
		put(Items.BREAD, "hunger");
		put(Items.CHEST, "inventory_hud");
		put(Items.HOPPER, "held_count", "restack");
		put(Items.PLAYER_HEAD, "nearby_players");
		put(Items.DIAMOND, "nearby_loot");
		put(Items.ANVIL, "gear_alerts");
		put(Items.BELL, "pvp_alerts", "notifications");
		put(Items.REDSTONE, "damage_numbers");
		put(Items.WRITABLE_BOOK, "notes");
		put(Items.BOOK, "stats");
		put(Items.REDSTONE_LAMP, "memory");
		put(Items.TNT, "lag_cause");
		put(Items.NOTE_BLOCK, "music");
		put(Items.OAK_SIGN, "sb_custom");
		put(Items.NAME_TAG, "custom_1", "custom_2", "custom_3", "custom_4", "player_tags");
		put(Items.FIREWORK_ROCKET, "fps_boost");
		put(Items.LANTERN, "fullbright");
		put(Items.ENDER_EYE, "freelook");
		put(Items.LEATHER_BOOTS, "sprint_reset", "toggle_move");
		put(Items.COMMAND_BLOCK, "macros");
		put(Items.PAPER, "chattools");
		put(Items.BOOKSHELF, "chat_tabs");
		put(Items.RED_BED, "afk");
		put(Items.DIAMOND_PICKAXE, "auto_tool");
		put(Items.EXPERIENCE_BOTTLE, "adaptive_quality");
		put(Items.ELYTRA, "armor_swap");
		put(Items.LAVA_BUCKET, "heat_warning");
		put(Items.REPEATER, "mode_auto");
		put(Items.SHULKER_BOX, "shulker_preview");
		put(Items.PAINTING, "photo_camera", "screenshot_tools");
		put(Items.ITEM_FRAME, "custom_menu");
		put(Items.FIREWORK_STAR, "hud_anim");
		put(Items.GLASS, "entity_cull");
		put(Items.GUNPOWDER, "particle_limit");
		put(Items.EMERALD, "qol");
		put(Items.NETHERITE_SWORD, "pvp_mode");
		put(Items.ENDER_CHEST, "chest_memory");
		put(Items.WATER_BUCKET, "custom_weather");
		put(Items.CLOCK, "time_changer");
		put(Items.FEATHER, "chat_editor");
		put(Items.WHEAT_SEEDS, "world_seed");
		put(Items.REDSTONE_TORCH, "fps");
		put(Items.ITEM_FRAME, "status_strip");
		put(Items.WRITTEN_BOOK, "fight_recap");
		put(Items.ARROW, "damage_dir");
		put(Items.SPYGLASS, "chest_preview");
		put(Items.BELL, "safety_alerts");
		put(Items.TRIPWIRE_HOOK, "hotbar_lock");
		put(Items.ELYTRA, "motion_saver");
		put(Items.GLISTERING_MELON_SLICE, "health_text");
		put(Items.IRON_CHESTPLATE, "armor_dur");
		put(Items.LEAD, "ping");
		put(Items.RECOVERY_COMPASS, "compass");
	}

	private static ItemStack stack(Item i) {
		return STACKS.computeIfAbsent(i, ItemStack::new);
	}

	public static ItemStack of(Module m) {
		Item i = MAP.get(m.id);
		if (i == null) i = m.category == Module.Category.HUD ? Items.PAPER : m.category == Module.Category.VANILLA ? Items.GLASS_PANE : Items.REDSTONE;
		return stack(i);
	}

	/** The module's own icon, or null when it has none (HUD widgets use this so unmapped ones stay icon-less). */
	public static ItemStack own(Module m) {
		Item i = MAP.get(m.id);
		return i == null ? null : stack(i);
	}

	public static ItemStack ofCategory(Module.Category c) {
		return stack(c == Module.Category.HUD ? Items.COMPASS : c == Module.Category.VANILLA ? Items.GLASS_PANE : Items.REDSTONE);
	}

	/** Icons for the extra rows of the menu sidebar, picked by their label. */
	public static ItemStack ofLabel(String label) {
		String l = label.toLowerCase();
		if (l.contains("keybind")) return stack(Items.TRIPWIRE_HOOK);
		if (l.contains("layout")) return stack(Items.PAINTING);
		if (l.contains("auto")) return stack(Items.REPEATER);
		if (l.contains("info")) return stack(Items.BOOK);
		return stack(Items.PAPER);
	}

	/** Icon for a command palette row: module rows use the module's icon, others are picked by their hint or label. */
	public static ItemStack ofEntry(String label, String hint) {
		for (Module m : dev.hudedit.core.Modules.ALL) if (m.name.equals(label)) return of(m);
		switch (hint) {
			case "layout", "photo" -> {
				return stack(Items.PAINTING);
			}
			case "music" -> {
				return stack(Items.NOTE_BLOCK);
			}
			case "chat" -> {
				return stack(Items.BOOKSHELF);
			}
			case "mode" -> {
				return stack(Items.REPEATER);
			}
			case "screen" -> {
				return stack(Items.BOOK);
			}
			default -> {
				return stack(label.startsWith("/") ? Items.COMMAND_BLOCK : Items.PAPER);
			}
		}
	}

	public static void draw(GuiGraphics g, ItemStack st, int x, int y, float scale) {
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(x, y);
		pose.scale(scale, scale);
		g.renderItem(st, 0, 0);
		pose.popMatrix();
	}

	private Icons() {}
}
