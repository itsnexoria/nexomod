package dev.hudedit.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;


import dev.hudedit.core.HudModule.Rect;
import dev.hudedit.modules.ArmorHud;
import dev.hudedit.modules.ChatTools;
import dev.hudedit.modules.Combat;
import dev.hudedit.modules.CompassBar;
import dev.hudedit.modules.CoordTools;
import dev.hudedit.modules.CooldownHud;
import dev.hudedit.modules.Cps;
import dev.hudedit.modules.Crosshair;
import dev.hudedit.modules.ExtraWidgets;
import dev.hudedit.modules.InventoryHud;
import dev.hudedit.modules.InventoryTools;
import dev.hudedit.modules.LowHealth;
import dev.hudedit.modules.Macros;
import dev.hudedit.modules.DamageNumbers;
import dev.hudedit.modules.Toasts;
import dev.hudedit.modules.NearbyPlayers;
import dev.hudedit.modules.NotifyHud;
import dev.hudedit.modules.ScoreboardHud;
import dev.hudedit.modules.ScreenshotTools;
import dev.hudedit.modules.StatsTracker;
import dev.hudedit.modules.StatsHud;
import dev.hudedit.modules.VisualTweaks;
import dev.hudedit.modules.Freelook;
import dev.hudedit.modules.Fullbright;
import dev.hudedit.modules.InfoWidgets;
import dev.hudedit.modules.Keystrokes;
import dev.hudedit.modules.Minimap;
import dev.hudedit.modules.ToggleMove;
import dev.hudedit.modules.WaypointsModule;
import dev.hudedit.modules.Zoom;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;

public final class Modules {
	public static boolean panic;
	public static Crosshair CROSSHAIR;
	public static LowHealth LOW_HEALTH;
	public static dev.hudedit.modules.DamageDirection DAMAGE_DIR;
	public static dev.hudedit.modules.ChestPreview CHEST_PREVIEW;
	public static dev.hudedit.modules.FightRecap FIGHT_RECAP;
	public static NotifyHud NOTIFY;
	public static DamageNumbers DAMAGE;
	public static Macros MACROS;
	public static CoordTools COORDS;
	public static ScreenshotTools SHOTS;
	public static InventoryTools INV;
	public static ChatTools CHAT;
	public static ScoreboardHud SB;
	public static dev.hudedit.modules.HitboxView HITBOX;
	public static final Map<String, net.minecraft.client.KeyMapping> KEYS = new HashMap<>();
	public static dev.hudedit.modules.EntityCull CULL;
	public static final java.util.Set<String> LOCKED = new java.util.HashSet<>();
	/** Module ids the player pinned; the menu lists them at the top of every tab. */
	public static final java.util.Set<String> FAVORITES = new java.util.LinkedHashSet<>();
	public static final Map<String, Integer> AUTO = new HashMap<>();
	public static final List<Module> ALL = new ArrayList<>();
	public static final List<HudModule> HUD = new ArrayList<>();
	public static final List<VanillaHud> VANILLA = new ArrayList<>();


	public static void init() {
		Combat.init();
		dev.hudedit.modules.WeaponSwap.init();
		dev.hudedit.modules.ShulkerPreview.init();
		dev.hudedit.modules.PhotoCamera.init();
		dev.hudedit.modules.WorldSeed.init();
		dev.hudedit.modules.ShieldHud.init();
		dev.hudedit.modules.AfkMode.init();
		vanilla("hotbar", "Hotbar", VanillaHudElements.HOTBAR, (w, h) -> new Rect(w / 2 - 91, h - 22, 182, 22));
		vanilla("xp_bar", "XP bar", VanillaHudElements.INFO_BAR, (w, h) -> new Rect(w / 2 - 91, h - 29, 182, 5));
		vanilla("xp_level", "XP level", VanillaHudElements.EXPERIENCE_LEVEL, (w, h) -> new Rect(w / 2 - 10, h - 35, 20, 9));
		vanilla("armor", "Armor bar", VanillaHudElements.ARMOR_BAR, (w, h) -> new Rect(w / 2 - 91, h - 49, 81, 9));
		vanilla("health", "Health", VanillaHudElements.HEALTH_BAR, (w, h) -> new Rect(w / 2 - 91, h - 39, 81, 9));
		vanilla("food", "Food", VanillaHudElements.FOOD_BAR, (w, h) -> new Rect(w / 2 + 10, h - 39, 81, 9));
		vanilla("air", "Air", VanillaHudElements.AIR_BAR, (w, h) -> new Rect(w / 2 + 10, h - 49, 81, 9));
		vanilla("held_item", "Held item name", VanillaHudElements.HELD_ITEM_TOOLTIP, (w, h) -> new Rect(w / 2 - 60, h - 59, 120, 10));
		vanilla("effects", "Status effects", VanillaHudElements.STATUS_EFFECTS, (w, h) -> new Rect(w - 52, 1, 51, 25));
		vanilla("boss_bar", "Boss bar", VanillaHudElements.BOSS_BAR, (w, h) -> new Rect(w / 2 - 91, 12, 182, 19));
		vanilla("titles", "Titles & subtitles", VanillaHudElements.TITLE_AND_SUBTITLE, (w, h) -> new Rect(w / 2 - 100, h / 2 - 50, 200, 50));
		vanilla("actionbar", "Action bar text", VanillaHudElements.OVERLAY_MESSAGE, (w, h) -> new Rect(w / 2 - 100, h - 72, 200, 12));
		vanilla("tablist", "Tab list", VanillaHudElements.PLAYER_LIST, (w, h) -> new Rect(w / 2 - 120, 10, 240, 100));
		vanilla("sound_subtitles", "Sound subtitles", VanillaHudElements.SUBTITLES, (w, h) -> new Rect(w - 150, h - 70, 140, 50));
		vanilla("scoreboard", "Scoreboard", VanillaHudElements.SCOREBOARD, (w, h) -> new Rect(w - 120, h / 2 - 40, 118, 80));

		hud(new Keystrokes());
		hud(Cps.widget());
		hud(new ArmorHud());
		hud(new Minimap());
		for (HudModule m : InfoWidgets.create()) hud(m);
		hud(new dev.hudedit.modules.StatusStrip());
		for (HudModule m : ExtraWidgets.create()) hud(m);
		hud(new InventoryHud());
		CROSSHAIR = new Crosshair();
		LOW_HEALTH = new LowHealth();
		ALL.add(CROSSHAIR);
		ALL.add(LOW_HEALTH);
		NOTIFY = new NotifyHud();
		hud(NOTIFY);
		hud(new StatsHud());
		SB = new ScoreboardHud();
		hud(SB);
		hud(new NearbyPlayers());
		hud(new CooldownHud());
		hud(new CompassBar());
		hud(dev.hudedit.modules.PerfHud.create());
		hud(new dev.hudedit.modules.EnemyHud());
		for (int i = 1; i <= dev.hudedit.modules.CustomText.COUNT; i++) hud(new dev.hudedit.modules.CustomText(i));
		hud(new dev.hudedit.modules.DeathHud());
		hud(dev.hudedit.modules.FrameStats.widget());
		hud(dev.hudedit.modules.LagDoctor.widget());
		hud(dev.hudedit.modules.MusicHud.widget());
		hud(new dev.hudedit.modules.NearbyLoot());
		hud(dev.hudedit.modules.WorldSeed.widget());
		hud(new dev.hudedit.modules.AttackBar());
		for (HudModule m : dev.hudedit.modules.MoreWidgets.create()) hud(m);
		for (HudModule m : dev.hudedit.modules.PvpWidgets.create()) hud(m);
		hud(new dev.hudedit.modules.Navigator());
		hud(new dev.hudedit.modules.EnemyCooldowns());
		hud(new dev.hudedit.modules.ShieldHud());
		hud(new dev.hudedit.modules.PearlPredictor());
		hud(new dev.hudedit.modules.ConsumeHud());
		hud(new dev.hudedit.modules.Timers());
		hud(new dev.hudedit.modules.Notes());
		hud(new dev.hudedit.modules.FpsGraph());
		hud(dev.hudedit.modules.InventoryAlert.widget());
		DAMAGE = new DamageNumbers();
		ALL.add(DAMAGE);

		DAMAGE_DIR = new dev.hudedit.modules.DamageDirection();
		ALL.add(DAMAGE_DIR);
		CHEST_PREVIEW = new dev.hudedit.modules.ChestPreview();
		ALL.add(CHEST_PREVIEW);
		FIGHT_RECAP = new dev.hudedit.modules.FightRecap();
		ALL.add(FIGHT_RECAP);
		ALL.add(new dev.hudedit.modules.SafetyAlerts());
		ALL.add(new dev.hudedit.modules.EffectAlarm());
		ALL.add(new dev.hudedit.modules.BlockOutline());
		ALL.add(new dev.hudedit.modules.DimensionDistance());
		ALL.add(new dev.hudedit.modules.BatterySaver());
		ALL.add(new dev.hudedit.modules.HudBudget());
		ALL.add(new dev.hudedit.modules.QualityPresets());
		ALL.add(new dev.hudedit.modules.ThemeTuning());
		ALL.add(new dev.hudedit.modules.HotbarLock());
		ALL.add(new dev.hudedit.modules.MotionSaver());
		ALL.add(new Zoom());
		ALL.add(new Fullbright());
		ALL.add(new Freelook());
		ALL.add(new ToggleMove());
		ALL.add(new WaypointsModule());
		ALL.add(new VisualTweaks());
		MACROS = new Macros();
		ALL.add(MACROS);
		COORDS = new CoordTools();
		SHOTS = new ScreenshotTools();
		INV = new InventoryTools();
		CHAT = new ChatTools();
		ALL.add(COORDS);
		ALL.add(SHOTS);
		ALL.add(INV);
		ALL.add(CHAT);
		ALL.add(new dev.hudedit.modules.FpsBoost());
		CULL = new dev.hudedit.modules.EntityCull();
		ALL.add(CULL);
		ALL.add(new dev.hudedit.modules.PvpMode());
		ALL.add(new dev.hudedit.modules.PvpAlerts());
		ALL.add(new dev.hudedit.modules.GearAlerts());
		ALL.add(new dev.hudedit.modules.WeaponSwap());
		ALL.add(new dev.hudedit.modules.SprintReset());
		HITBOX = new dev.hudedit.modules.HitboxView();
		ALL.add(HITBOX);
		ALL.add(new dev.hudedit.modules.ParticleLimiter());
		ALL.add(new dev.hudedit.modules.LazyHud());
		ALL.add(new dev.hudedit.modules.PortalLinker());
		ALL.add(new dev.hudedit.modules.AfkMode());
		ALL.add(new dev.hudedit.modules.ChestMemory());
		ALL.add(new dev.hudedit.modules.PlayerTags());
		ALL.add(new dev.hudedit.modules.HotbarRestack());
		ALL.add(new dev.hudedit.modules.AutoTool());
		ALL.add(new dev.hudedit.modules.AdaptiveQuality());
		ALL.add(new dev.hudedit.modules.ArmorSwap());
		ALL.add(new dev.hudedit.modules.HeatWarning());
		ALL.add(new dev.hudedit.modules.ModeAuto());
		ALL.add(new dev.hudedit.modules.ShulkerPreview());
		ALL.add(new dev.hudedit.modules.PhotoCamera());
		ALL.add(new dev.hudedit.modules.CustomMenu());
		ALL.add(new dev.hudedit.modules.HudAnim());
		ALL.add(new dev.hudedit.modules.ChatTabs());
		ALL.add(new dev.hudedit.modules.CustomWeather());
		ALL.add(new dev.hudedit.modules.TimeChanger());
		ALL.add(new dev.hudedit.modules.ChatEditor());
		ALL.add(new dev.hudedit.modules.QoL());
		load();
	}

	private static void vanilla(String id, String name, net.minecraft.resources.Identifier el, VanillaHud.Bounds b) {
		VanillaHud v = new VanillaHud(id, name, el, b);
		VANILLA.add(v);
		ALL.add(v);
	}

	private static void hud(HudModule m) {
		m.captureAppearance();
		HUD.add(m);
		ALL.add(m);
	}

	private static int saveTicks;

	static final java.util.Set<String> GUARD_FAILED = new java.util.HashSet<>();

	/** Runs a piece of per-tick code; if it throws, the error is logged once and the game keeps running. */
	private static void guard(String name, Runnable r) {
		try {
			r.run();
		} catch (Throwable t) {
			if (GUARD_FAILED.add(name)) {
				Log.error(name + " failed", t);
			}
		}
	}

	private static final java.util.List<Object[]> LATER = new java.util.ArrayList<>();

	/**
	 * Runs something a few ticks from now. Commands typed in chat use this to open screens: the chat screen closes
	 * itself right after running the command, which would also close a screen opened during it.
	 */
	public static void later(int ticks, Runnable r) {
		LATER.add(new Object[] {ticks, r});
	}

	private static void runLater() {
		for (int i = 0; i < LATER.size(); i++) {
			Object[] e = LATER.get(i);
			int left = (Integer) e[0] - 1;
			if (left > 0) {
				e[0] = left;
				continue;
			}
			LATER.remove(i--);
			try {
				((Runnable) e[1]).run();
			} catch (RuntimeException ex) {
				// a failing deferred action must never break the tick
				dev.hudedit.core.Log.debug("Modules.runLater", ex);
			}
		}
	}

	public static void tick(Minecraft mc) {
		runLater();
		guard("option backup", () -> OptionBackup.checkOnStart(mc));
		guard("coords tracker", () -> dev.hudedit.modules.Navigator.poll(mc));
		guard("afk alarm", () -> dev.hudedit.modules.AfkMode.alarmTick(mc));
		guard("auto-switch", () -> AutoSwitch.tick(mc));
		guard("whats new", () -> whatsNew(mc));
		guard("debounced save", ConfigStore::tickDirty);
		if (++saveTicks >= 600) {
			saveTicks = 0;
			autosave();
		}
		guard("combat", () -> Combat.tick(mc));
		guard("stats", () -> StatsTracker.tick(mc));
		guard("death recap", () -> dev.hudedit.modules.DeathHud.tick(mc));
		guard("notifications", () -> Toasts.tick(mc));
		guard("hook watch", () -> HookWatch.tick(mc));
		guard("daily backup", () -> SettingsBundle.autoBackupTick(mc));
		guard("config health", () -> {
			if (ConfigStore.takeRecovered()) Toasts.push(mc, "Nexo: your config file was damaged, the backup was loaded instead");
		});
		for (int i = 0; i < ALL.size(); i++) {
			Module m = ALL.get(i);
			if (m.enabled) Safe.run(m, "tick", m::tick);
		}
	}

	// ---- version / what's new

	public static String version() {
		return ConfigStore.VERSION;
	}

	private static boolean whatsChecked;

	private static void whatsNew(Minecraft mc) {
		if (whatsChecked || mc.player == null) return;
		whatsChecked = true;
		if (ConfigStore.VERSION.equals(ConfigStore.seenVersion)) return;
		boolean first = ConfigStore.seenVersion.isEmpty();
		ConfigStore.seenVersion = ConfigStore.VERSION;
		save();
		Toasts.push(mc, first ? "Nexo Mod " + ConfigStore.VERSION + " ready. Right Shift opens the menu, /nexo setup picks a starting setup."
			: "Nexo Mod updated to " + ConfigStore.VERSION + ". Type /nexo whatsnew");
	}

	// ---- safe mode

	public static boolean safeMode;
	static final Map<String, Boolean> SAFE_SAVED = new HashMap<>();

	/** Turns every non-vanilla module off (or restores them). Closing the game in safe mode keeps your saved states. */
	public static boolean toggleSafeMode() {
		if (!safeMode) {
			SAFE_SAVED.clear();
			for (Module m : new ArrayList<>(ALL)) {
				if (m.category == Module.Category.VANILLA) continue;
				SAFE_SAVED.put(m.id, m.enabled);
				if (m.enabled) m.setEnabled(false);
			}
			for (Module m : new ArrayList<>(ALL)) { // PvP mode restores its saved states when it turns off, so sweep once more
				if (m.category != Module.Category.VANILLA && m.enabled) m.setEnabled(false);
			}
			safeMode = true;
		} else {
			for (Module m : new ArrayList<>(ALL)) {
				if (Boolean.TRUE.equals(SAFE_SAVED.get(m.id)) && !m.enabled) m.setEnabled(true);
			}
			SAFE_SAVED.clear();
			safeMode = false;
		}
		return safeMode;
	}

	private static boolean competitive;
	private static final Map<String, Boolean> COMP_SAVED = new java.util.HashMap<>();

	public static boolean isCompetitive() {
		return competitive;
	}

	/** Turns off only the modules in {@link Risky} (or puts them back as they were). Returns true while competitive mode is on. */
	public static boolean toggleCompetitive() {
		if (!competitive) {
			COMP_SAVED.clear();
			for (Module m : new ArrayList<>(ALL)) {
				if (!Risky.is(m)) continue;
				COMP_SAVED.put(m.id, m.enabled);
				if (m.enabled) m.setEnabled(false);
			}
			competitive = true;
		} else {
			for (Module m : new ArrayList<>(ALL)) {
				if (Boolean.TRUE.equals(COMP_SAVED.get(m.id)) && !m.enabled) m.setEnabled(true);
			}
			COMP_SAVED.clear();
			competitive = false;
		}
		return competitive;
	}

	/** Multi-line health report for /nexo doctor. */
	public static List<String> doctor(Minecraft mc) {
		return Doctor.report(mc);
	}

	public static Module byId(String id) {
		for (Module m : ALL) if (m.id.equals(id)) return m;
		return null;
	}

	public static void resetAll() {
		for (Module m : ALL) m.resetToDefaults();
	}

	public static void shutdown() {
		try {
			dev.hudedit.modules.PlayerTags.flush();
		} catch (Throwable quiet) {
			dev.hudedit.core.Log.debug("Modules.shutdown", quiet);
		}
		try {
			dev.hudedit.modules.ChatTools.flushLog();
		} catch (Throwable quiet) {
			dev.hudedit.core.Log.debug("Modules.shutdown", quiet);
		}
		leaveServer();
		for (Module m : ALL) if (m.enabled) m.onDisable();
		Freelook.active = false;
	}

	public static String serverKey(Minecraft mc) {
		return mc.getCurrentServer() != null ? mc.getCurrentServer().ip : "singleplayer";
	}

	// ---- config (implemented in ConfigStore)

	public static boolean hasProfile(int n) {
		return ConfigStore.hasProfile(n);
	}

	public static void saveProfile(int n) {
		ConfigStore.saveProfile(n);
	}

	public static boolean loadProfile(int n) {
		return ConfigStore.loadProfile(n);
	}

	public static void load() {
		ConfigStore.load();
	}

	/** Marks the config as changed; it is written about a second later (one write for a burst of changes). */
	public static void save() {
		ConfigStore.markDirty();
	}

	/** Writes the config right away. */
	public static void saveNow() {
		ConfigStore.save();
	}

	public static void flushSave() {
		ConfigStore.flushDirty();
	}

	public static void autosave() {
		ConfigStore.autosave();
	}

	public static void autoProfile(Minecraft mc) {
		ConfigStore.autoProfile(mc);
	}

	public static void leaveServer() {
		ConfigStore.leaveServer();
	}

	public static String exportCode() {
		return ConfigStore.exportCode();
	}

	public static boolean importCode(String code) {
		return ConfigStore.importCode(code);
	}

	public static void reload() {
		ConfigStore.reload();
	}

	private Modules() {}
}
