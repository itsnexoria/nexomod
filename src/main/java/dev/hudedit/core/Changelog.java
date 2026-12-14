package dev.hudedit.core;

/** Short "what's new" text shown by /nexo whatsnew and after an update. */
public final class Changelog {
	public static final String[] LINES = {
		"4.27.0: HUD widgets default to the Frosted glass background, menu screens split into smaller classes (settings rows, icon bar, editor history, align tool), per-dimension distance and battery saver only undo their own changes.",
		"4.26.0: FPS tools (per-dimension view distance, battery saver for Linux laptops, HUD budget, quality presets with a cycle key and /nexo quality), glass / glow sliders in the menu (Utility > Frosted style tuning, replaces the theme commands' values), music keybinds for previous / play-pause / next.",
		"4.25.0: Ctrl+Z / Ctrl+Y undo and redo for changes made in the menu, /nexo theme glass|glow to tune the frosted style, menu text helpers split out of ClickGuiScreen, menu labels use language keys.",
		"4.24.0: Frosted style on every screen (blurred backdrop, glass header bars, accent-coloured glow around panels, selected rows and buttons, chest / shulker previews, editor bar); music widget takes its colour from the album art (progress bar, glow, bouncing bars), scrolls long titles and can show the player name.",
		"4.23.0: new Frosted glass theme (default for new setups): the game background blurs behind the menu, panels are translucent with a light rim and a soft veil; widget plates with the frosted background style get the same finish.",
		"4.22.0: /nexo competitive switches off only the modules servers commonly ban (and restores them), a ! marker and warning in the menu for those modules, /nexo session shows time, distance, kills and deaths of this and the last world.",
		"4.21.0: HUD editor distance lines and equal-spacing snap, pinned modules, Mod Menu config button, effect alarm, inventory-full alert, block outline colour / thickness, Xaero / JourneyMap waypoint import, album art in the music widget, chat log retention + pause key, debounced saves, command / class cleanup.",
		"4.20.0: menu redesign in the red / stone Nexo look with bigger text and roomier rows, arrow keys + Enter in the module list, HUD editor with exact snap guides, live position readout, selection highlight, Alt-drag to skip snapping and a hideable help card.",
		"4.19.0: tab-completion for module ids, preset names and export names, share-safe settings codes (no server list), module presets travel with exports, per-section change counts in the import picker.",
		"4.18.0: daily settings backups, /nexo settings diff, per-module presets (/nexo modpreset), damaged-config recovery toast, palette entries for export / import, reset from the palette now backs up first.",
		"4.17.1: Lag doctor shows RAM / swap on Windows and macOS, doctor shows config schema, server-rules table in the README, cleanups.",
		"4.17.0: settings import picker, reset confirmations and per-setting reset, config schema + migration, async chat log, hook watch, unit tests.",
		"4.16.0: full settings export / import (/nexo settings ..., menu buttons), layout import now reads the clipboard, audit fixes.",
		"4.15.3: build fix (key constants).",
		"4.15.2: dump-api.sh takes class names.",
		"4.15.1: setup presets (/nexo setup), fight recap card, /nexo report bundle.",
		"4.15.0: widget groups, colour rules, status strip, more pixel icons + icon tint/outline, crosshair hit dot + 2 shapes, enemy bar hit flash, damage direction, swap profile editor, hotbar lock, safety alerts, chunk rebuild limiter, expiring death waypoint, chest preview + item search; chat editor fixed.",
		"4.14.5: HUD widgets default to icon + short value (ping bars that change colour, FPS bars, coordinate pin, clock, memory chip, mouse for CPS); coords drop decimals.",
		"4.14.4: HUD widgets can show icons (FPS, coords, ping, clock, potion timers with the real effect icons...). New per-widget setting: Icon off / icon + text / icon only.",
		"4.14.3: crash-safe saves, icon buttons in the menu, module toggle keys in their own Controls section, less per-frame work, smoother screenshot camera, Modules.java split up.",
		"4.14.2: Time changer rebuilt for 1.21.11 (hooks the sky renderer: sun, moon, stars, sky colour).",
		"4.14.1: audit pass: AFK + FPS boost no longer fight over the FPS cap, chest memory double-chest fix, auto-walk / macro / music / tag-save fixes, copper armor support.",
		"4.14: Chat editor, World seed, Custom weather, Time changer, loadouts that rearrange the hotbar, smarter goto paste, gallery slideshow / copy image, more icons.",
		"4.13.1: fixes the build error in chat tabs.",
		"4.13: Nearby loot HUD, screenshot gallery (/nexo gallery), chat tabs, animated HUD engine (per-widget animations, effects, opacity), item icons in the menu.",
		"4.12.3: /nexo doctor now shows which resource pack the button textures come from.",
		"4.12.2: Animated main menu background (drift, mouse parallax, embers) and Nexo-styled buttons and sliders in every menu.",
		"4.12.1: Custom main menu now uses the Nexo artwork (background, logo, buttons) and shows no text.",
		"4.12: Shulker preview, Now playing (Spotify / MPRIS), Screenshot camera (F8), Custom main menu, HUD layout presets (/nexo preset).",
		"4.11: Armor swap, Auto tool aim pre-select, HUD mode auto-switch, mod conflict checker (/nexo mods), lag export, Heat warning.",
		"4.10.1: Lag doctor no longer blames swap just because old pages sit in swap; it now measures real swap activity.",
		"4.10: Lag doctor (/nexo lag, /nexo jvm), Adaptive quality, FPS boost frame cap + menu cap, forced GC off by default, faster Nearby players / Hitbox view.",
		"4.9: HUD modes (Normal / PvP / Grind), Hotbar restack, Auto tool, all commands now under /nexo (or /nx), crash-safe zoom / QoL, full mixin doctor.",
		"4.8.1: bug-fix pass (layouts, chest memory, boss culling, freelook safety, AFK chat wake).",
		"4.8: Command palette (K), Chest memory + /nexo find, Player tags + /nexo where, Pearl landing predictor.",
		"Portal linker, Enemy cooldowns, Shield & axe, AFK mode (4.6)",
		"Auto-switch rules (keys + layouts per server / mod state), coords tracker /nexo goto (4.5)",
		"Keybind profiles that cover every key, Info tab, new menu layout (4.3 - 4.4)",
		"4.7: Safe mode key, /nexo doctor, per-module settings reset, crash-proof vanilla options,",
		"     auto FPS level, PvP mode no longer sticks after a restart, many robustness fixes.",
	};

	private Changelog() {}
}
