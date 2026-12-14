# Nexo Mod 4.27 (Fabric, Minecraft 1.21.11, client-side)

Modular HUD + utility suite with a tabbed config menu and a snap-to-grid layout editor.

## Controls (all rebindable in Controls > Nexo Mod)
| Key | Action |
|---|---|
| Right Shift | Open menu |
| H | Layout editor (in world) |
| End | Panic: hide/show all HUD |
| C (hold) | Zoom |
| Left Alt (hold) | Freelook |
| B | Save waypoint here |
| unbound | Per-module toggle keys |

## Menu
Draggable panels: **HUD**, **Utility**, **Vanilla HUD**.
- Left-click a module: toggle. Right-click: open its settings (colors, opacity, background, corner radius, shadow, scale, ...).
- Scroll over a panel to scroll it.
- Search bar, accent color swatches (top right), Anim/Sound toggles (top left).
- Auto-load: at the bottom, pick a profile to load automatically when you join the current server.
- Profiles: 3 slots (bottom of the menu) to save/load your whole setup.

## Layout editor
Drag to move (snaps to screen edges/center and other widgets), scroll to scale, right-click to hide, **R** reset hovered, **G** toggle 8px grid.
Widgets are anchored to the nearest screen zone, so layouts survive window/GUI-scale changes.
2.5 editor tools: **Shift-click** multi-select (group drag), **arrow keys** nudge 1px (Shift = 8px), **Ctrl+Z / Ctrl+Y** undo/redo, **Ctrl+A** select all, **L** lock/unlock (locked widgets can't be moved/scaled), **Ctrl+C / Ctrl+V** copy/paste style (colors, background, text style, animation) or the Copy/Paste style buttons, align buttons (Left/Right/Top/Bottom/Mid X/Mid Y; with one widget it aligns to the screen) and Space H/V (distribute 3+).

## Modules
- HUD: Keystrokes, CPS, Armor & durability (+ totem/gapple/pearl/arrow counts), Potion timers, Combo/Reach, Minimap (waypoint dots), Compass, Coordinates, FPS, Ping, Speed, Clock, Memory, Waypoints list.
- More HUD: Inventory, Light level, Chunk, Session timer, Target info (entity name/health or block), Custom crosshair (replaces vanilla incl. attack indicator), Low-health red warning.
- 2.2 HUD: Session stats (kills/deaths/K-D/streak/totem pops est.), Notifications (toasts for toggles, low hunger/durability, waypoint reached), Damage numbers (yellow dealt / red taken near the crosshair).
- 2.3 HUD: Nearby players, Cooldown timers (pearl/shield/chorus/wind charge/goat horn + attack), Compass bar (waypoint markers), Portal coords (Nether/Overworld converter).
- 2.3 Per-widget settings: Show when (always/in combat/sneaking/sprinting/moving/low health/holding item), Text style (normal/outline/rainbow/gradient), Show/hide animation (fade/slide), Text scale (text widgets). "Style" button (menu + editor) applies presets: Classic, Minimal, Glass, Neon.
- 2.3 Tools: Coordinate tools (key to copy; `/nexo coords`, `/nexo coords copy`, `/nexo convert`, `/nexo wp dist <name>`), Screenshot tools (F9 clean shot, `/nexo shot [seconds]`, `/nexo screenshots`), Inventory tools (`/nexo sort`, `/nexo loadout save|apply <1-3>`, unbound keys; may be flagged by server anti-cheat, raise the click delay if kicked), Chat tools (timestamps, mention highlight + sound, hide join/leave, click-to-copy coords; `/nexo chattools highlight|filter add|remove|list <word>`).
- Scoreboard cutter: enable **Custom scoreboard** (HUD panel) to replace the server sidebar. It hides empty lines, links/IPs, the red numbers, optionally the title, and any lines matching your filters. `/nexo sb list` shows numbered lines, `/nexo sb hide <n>` hides a line (digits are ignored so changing numbers still match), `/nexo sb filter add|remove|list <text>`, `/nexo sb reset`. It is movable/scalable/stylable like other widgets.
- Hide server UI: in the Vanilla HUD panel you can now turn off Titles & subtitles, Action bar text, Tab list, Sound subtitles, Boss bar and the vanilla Scoreboard (or move/scale them in the layout editor).
- Utility: Zoom (smooth, scroll wheel adjusts, can go below FOV 30), Fullbright, Freelook, Toggle Sprint/Sneak, Visual tweaks (no hurt shake / nausea wobble / FOV change, clear weather), Macros (8 slots: `/nexo macro set <1-8> <text>`, `/nexo macro list`, bind keys in Controls; text starting with `/` runs a command), Waypoints + death marker (`/nexo wp add <name>`, `/nexo wp del <name>`, `/nexo wp list`).
- Vanilla HUD: move/scale/hide hotbar, XP, health, armor, food, air, held-item name, effects, boss bar, scoreboard.

- 2.5 HUD: **Custom text 1-4** (`/nexo widget set <1-4> FPS: {fps} | {x} {y} {z}`, `\n` = new line, `/nexo widget list|clear|help`; placeholders: fps x y z dir health food ping speed biome dim item dur time kills deaths), **Enemy info** (target name, ping, distance, health bar, armor + held items), **Death recap** (time since death, arrow + distance back, lost items; `/nexo death` lists everything), **Performance meter** (frame-time cost per widget).
- 2.5 Crash protection: if a widget/module throws, it is disabled with a notification (details in `logs/latest.log`) instead of crashing the game; vanilla wrappers fall back to the normal vanilla element. Re-enable it in the menu.

- 3.0 Performance: **FPS boost** (Balanced/Max: lowers render/sim distance, particles, clouds, shadows, AO, biome blend; uncaps FPS, 30 FPS when unfocused, auto memory cleanup; your options are restored when turned off), **Frame stats** widget (avg, 1% low, worst), `/nexo optimize` (boost + free memory), `/nexo gc`.
- 3.0 PvP: **PvP mode** (`/nexo pvp` or bind a key: turns on keystrokes, CPS, armor, enemy info, combo/reach, attack cooldown, potion timers + FPS boost + visual tweaks, restores your previous state when off), **Attack cooldown** bar.
- Renamed to Nexo Mod (internal id stays `hudedit`, so your config carries over). Jar is now `nexomod-4.15.3.jar`.

- 3.1: **PvP alerts** (hit confirm sound, low-health warning), widgets **Biome**, **Hunger/Saturation**, **Held count**. Config is backed up to `hudedit.json.bak` on every save and auto-recovered if the file is corrupt.

- 3.2: **Entity culling** (mixin: stops drawing mobs/items/decor/players beyond a distance you set; never hides your target; if the mixin does not apply it just does nothing). **Minimap** upgrade: slope shading, circle shape, entity dots (players/hostile/all), facing indicator, coordinates. **Menu**: hover tooltips, per-panel on/off counts, search also matches descriptions, auto-focused search box, crash markers.

- 3.3: **Consume timers** widget (time since last gapple/potion/chorus/food), **Chat log** (Chat tools keeps 1000 lines: `/nexo chatlog search <text>`, `/nexo chatlog copy <n>`, `/nexo chatlog export` -> `config/nexo_chat.txt`, `/nexo chatlog clear`; optional repeated-message filter), **Keybind manager** (right-click a module in the menu, click "Toggle key", press a key; Backspace/right-click unbinds, Esc cancels), **Menu themes** (Dark, Midnight, Light, Crimson, Forest, Glass; button top-left).

- 4.0: **Timers & stopwatch** (`/nexo timer <sec> [label]`, `/nexo timer clear`, `/nexo stopwatch start|stop|reset`), **Notes/to-do** (`/nexo note add|done|del|clear`), **Share codes** (`/nexo layout export` copies your whole setup; `/nexo layout import <code>`), **FPS graph**, **Server info**, **Quality of life** (no pause on unfocus, auto respawn, auto-walk key), **Totem pop sound** (PvP alerts), `/nexo status|reload|reset|toggle <id>`.

Config: `config/hudedit.json`. Waypoints: `config/hudedit_waypoints.json`.

## Build on Windows 11
```powershell
winget install EclipseAdoptium.Temurin.21.JDK
# reopen PowerShell, then in this session:
$env:JAVA_HOME = (Get-ChildItem "C:\Program Files\Eclipse Adoptium\jdk-21*").FullName
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
cd path\to\hudedit
.\gradlew build
```
(If there is no `gradlew.bat`, generate it once with a downloaded Gradle 9.2.1: `C:\gradle\gradle-9.2.1\bin\gradle.bat wrapper --gradle-version 9.2.1`.)

Jar: `build\libs\nexomod-4.15.3.jar`. Put it and Fabric API for 1.21.11 in `%appdata%\.minecraft\mods`.

## Troubleshooting
- Compile error on a Minecraft class/method name: send me the error.
- Fullbright/Freelook use mixins; if one misbehaves it fails silently and the rest keeps working (check `logs\latest.log`).


## 4.2.0

New (all off by default, toggle in the menu, Utility tab unless noted):
- **Weapon / attribute swap**: key (default R) swaps to a hotbar slot, hits your crosshair target, swaps back. Optional auto swap on every hit.
- **Gear alerts**: armor durability warning, low-totem warning, "no totem in offhand" while in combat.
- **Sprint reset (W-tap)**: releases forward for 1-3 ticks after a hit so you re-sprint for knockback.
- **Hitbox customizer**: screen-space outline on your target / visible players / visible mobs, colored by reach, never through walls. Not the F3+B 3D box.
- **Particle limiter** (mixin) and **Entity culling** "max mobs drawn" nearest-N cap.
- **Lazy HUD updates**: text widgets refresh every N ms. Text widgets also share lines within a frame now.
- **Crit indicator** widget.

Upgraded:
- **Enemy info**: armor points, blocking, last damage + hit count, potion effects.
- **Crosshair**: 7 shapes, opacity, dynamic gap, sprint color, hit marker, cooldown bar, live preview in the menu (open Crosshair settings).
- **Widget conditions** (every HUD widget): 17 conditions, a second condition with AND/OR, and invert.
- **Layout editor**: search box (Enter selects all matches) and Show filter (All / Enabled / Hidden / Custom / Vanilla).
- **Freelook / Zoom**: hold or toggle mode, sensitivity, invert Y, animation speed, scroll step, remember level.
- **Chat tools**: mention color, copy button on messages, hide death/advancement messages, auto-save chat to `config/nexo_chat_auto.txt`, `/nexo chattools ignore add|remove|list <player>`.

Anti-cheat: weapon swap, sprint reset and fast slot changes are input automation. Use them in singleplayer or where allowed.

## 4.3.0

- **New menu layout** (Right Shift): sidebar tabs (HUD / Utility / Vanilla HUD, plus Keybinds and Edit HUD layout), module list in the middle, settings pane on the right. Click a module name to open its settings, click its switch (or right-click it) to toggle. Search works across all tabs. Theme / Anim / Sound sit at the bottom of the sidebar, profiles and Reset all in the footer.
- **Keybinds screen** (sidebar > Keybinds): every Nexo key (menu, editor, panic, zoom, freelook, weapon swap, loadouts, macros, every module toggle) in one searchable list. Click a row, then press a key or a mouse button. Right-click or Backspace clears. A "!" marks keys used twice. Reset all / Clear all buttons.
- The module settings pane also has a "Toggle key" row for quick rebinding.
- Fixed: a menu key row could crash the menu if it was ever reached (rewritten).

## 4.4.0

- **Keybind profiles** (sidebar > Keybinds & profiles): PVP, Grinding, PVE and Default are created from your current keys on first run. A profile covers EVERY key in the game, vanilla and other mods too, so switching replaces them all at once. Use the < > buttons, or the Next / Previous profile keys (unbound by default), or `/nexo keyprofile use <name>`, `next`, `prev`, `new <name>`, `save`, `delete <name>`.
  - The active profile mirrors your live keys: rebinding in the Nexo screen updates it, and switching saves the profile you leave first.
  - Rename, New and Delete are in the profile bar. "Showing: ALL keys" lists vanilla keys too.
  - Stored in `config/nexo_keyprofiles.json`.
- **Info & commands** (sidebar): searchable list of every command and default key with explanations.

## 4.4.1

- **HUD editor toolbar no longer blocks widgets.** It used to sit in the middle of the screen. Now it is a docked panel at the bottom that is hidden by default: press **B** or click **Tools (B)** at the top to show it. It also hides itself while you drag a widget and comes back when you let go.
- The help text moved to the top of the screen and hides while dragging.
- Fixed: deleting a keybind profile could overwrite another profile with the deleted profile's keys.

## 4.5.0

- **Auto-switch rules** (sidebar > Auto-switch rules, or `/nexo autoswitch`):
  - Per server: which keybind profile and which layout (1-3) load when you join.
  - Per mod state: while PvP mode is on, the PVP keybind profile is used (default rule). Any module id works via `/nexo autoswitch state <id> <profile>`.
  - When a rule ends (you leave the server, PvP mode goes off) your previous keybind profile comes back. Layouts: edits you make on a server are saved into that server's layout slot and your own layout is restored on leave.
- **Coords tracker** widget: `/nexo goto <x> <z>`, `/nexo goto <x> <y> <z>`, `/nexo goto paste` (reads F3+C or any text with numbers), `/nexo goto wp <name>`, `/nexo goto stop`. Shows an arrow, distance, compass direction and up/down, converts Overworld <-> Nether coordinates, shows a marker on the Compass bar, tells you when you arrive. Target is remembered between sessions. Optional paste / clear keys in Controls.
- **Settings never reset on update:**
  - Autosave every 30 s (only when something changed), on leaving a world and on game exit, plus a safety save when the JVM exits.
  - Atomic writes (temp file then move) and a `.bak` of the last good file.
  - First start on a new version keeps a copy: `config/hudedit.json.from-<old version>.bak`.
  - One bad or renamed setting can no longer wipe the rest: every module and setting loads on its own.
- **Fixed:** loading a layout profile used to overwrite your per-server rules with the ones stored in that profile.

## 4.6.0

- **Portal linker** (on by default): walking through a nether portal saves the pair (Overworld spot <-> Nether spot) per server. `/nexo portal` says where to build the matching portal or which known one it will link to (Nether side searches 16 blocks, Overworld side 128). Also `/nexo portal plan <x> <z>`, `list`, `goto <n>` (points the coords tracker at it), `del <n>`, `clear`, and an unbound Portal plan key.
- **Enemy cooldowns** widget: ender pearl cooldown, golden apple eating / last eaten, totem pops and "no totem" for nearby players. Pearl cooldown is configurable for servers that change it.
- **Shield & axe** widget: your shield ready/disabled with time left (plus an alert), target blocking, an estimated shield-down timer after you axe a blocking target, and an axe warning.
- **AFK mode** (`/nexo afk` or its toggle key): FPS cap (10-60) and mute while away. Wakes you with an alarm when a player is near, you get hurt or someone says your name, then restores FPS and volume. Never saved as "on", and your original FPS/volume are backed up so a crash can't leave them changed.

## 4.7.0 - robustness pass

New:
- **Safe mode**: `/nexo safe` or the Safe mode key (unbound by default) turns every Nexo module off at once; again to restore. Closing the game in safe mode still keeps your saved module states.
- **`/nexo doctor`**: version, crashed modules, config/backup status, whether the particle and entity-cull hooks are actually being called, memory and FPS.
- **`/nexo whatsnew`** and a one-time notice after an update.
- **Reset settings to defaults** row in every module's settings pane.
- **Auto FPS level** (FPS boost setting): switches to Max FPS when your average FPS stays low, back to Balanced when it is high.
- **GitHub Actions workflow** (`.github/workflows/build.yml`): every push builds the jar and uploads it as an artifact; pushing a tag like `v4.7.0` also makes a GitHub release with the jar.

Fixed:
- **PvP mode could stick after a restart** (the modules it forced on were remembered as "on" forever). PvP mode now stores what to restore.
- **Crash safety for vanilla options**: FPS boost, Fullbright and Visual tweaks back up your original options to disk; after a crash or kill the next start restores them before anything else runs.
- **Internal per-tick tasks** (combat, stats, coords tracker, auto-switch, AFK alarm, notifications, death recap) can no longer crash the game: an error is logged once and the game carries on.
- Combat state, notifications and the shield timer no longer carry over between worlds.
- Text widgets can no longer report a negative height when empty.

## 4.8.0

- **Command palette** (key K, rebindable): type a few letters, Up/Down + Enter. Toggle any module, switch keybind profile or layout, open Nexo screens, go to a waypoint or tagged player, search remembered chests, track coordinates, or start with `/` to run a command. `tag Steve` offers enemy / friend / remove.
- **Chest memory** (on by default): chests, barrels, shulker boxes, hoppers and dispensers you open are remembered per server (contents + position). `/nexo find <item>` lists matches and points the coords tracker at the nearest; `/nexo chests` shows what is near you; `/nexo chests clear` forgets. Double chests are merged, broken containers are forgotten when you walk past. Stored in `config/nexo_chests.json`.
- **Player tags** (on by default): `/nexo tag enemy|friend <name>`, `/nexo tag remove`, `/nexo tag list`, `/nexo tag clear`. Tagged players show `[E]` / `[F]` in the Nearby players widget, get their own hitbox color (enemy pink, friend blue) and enemies trigger an alert when they come in range. Last-seen position of tagged players is remembered per server: `/nexo where <name>` (live if they are near) points the coords tracker there, `/nexo seen` lists them. Stored in `config/nexo_tags.json`.
- **Pearl landing predictor** widget: simulates every ender pearl in flight with the game's physics (gravity, drag, block collisions) and shows where and when it lands, with direction relative to you and a warning when an enemy pearl lands within a configurable radius. Optional: point the coords tracker at enemy pearls.

## 4.8.1 - bug-fix pass
- Per-server layouts no longer overwrite your own layout in `hudedit.json` while you are on that server (edits go to the server's layout slot; yours comes back on leave).
- `/nexo reload` no longer stacks extra shutdown hooks.
- Layout import codes are size-capped.
- Entity culling never hides bosses / very large mobs (Ender Dragon, Wither...) or your vehicle.
- Chest memory: only real container blocks are recorded (no more wrong entries from chest minecarts), and the final contents are captured when you close right after moving items.
- Player tags: last-seen no longer stops recording once 600 players are stored.
- AFK mode: chat-mention wake matches whole names only, ignores your own messages, and still works while Chat tools is on.
- Freelook turns itself off (with a toast) if the camera hook does not apply, instead of freezing your view; `/nexo doctor` reports it.
- Weapon swap / macros no longer fire queued key presses made while the module was off.
- Inventory sort/loadouts wait until your cursor is empty.

## 4.9.0
- **HUD modes (Normal / PvP / Grind).** Every HUD widget has three "Show in ... mode" switches (also in the HUD editor), so each mode only shows the widgets you want. Switch with the new *Next HUD mode* key (Controls, unbound), `/nexo mode normal|pvp|grind|next`, the command palette, or the **Mode** button / **Tab** in the HUD editor. In the editor press **M** to show/hide the selected widget in the mode you are editing (orange boxes are hidden in it), **P** to apply a preset (obvious PvP widgets PvP-only, obvious grinding widgets Grind-only), and use the "This mode" filter. PvP mode now switches to the PvP HUD by itself and back again when turned off. By default every widget shows in every mode, so nothing changes until you set it up.
- **Hotbar restack** (on by default): when the last item in a hotbar slot is used up or a tool breaks, the same item (or a similar tool) is pulled from your inventory into that slot.
- **Auto tool** (off by default): while you hold attack, switches to the fastest hotbar tool that actually drops the block you mine, or the best sword/axe for the mob you hit, then switches back. Some servers' anti-cheat flags slot switching.
- **All commands now live under `/nexo`** (for example `/nexo goto`, `/nexo pvp`, `/nexo afk`, `/nexo tag`) so they can never shadow a server command. `/nx` is a short alias for `/nexo`.
- **Crash-safe options:** Zoom (FOV and sensitivity), Quality of life (pause on unfocus) and the FPS-boost idle cap are now restored after a crash.
- **`/nexo doctor`** reports all six mixin hooks (camera, mouse turn, entity render, particles, scroll) so a hook that did not apply on a game version is easy to spot.

## 4.10.0 - FPS tools
- **Lag doctor.** Every frame over 60 ms is recorded with its cause: garbage-collection pause, system RAM / swap pressure, CPU throttling (heat or power saving, read from Linux sysfs) or world loading. `/nexo lag` prints the last 10 s of frame stats, the spike history, your RAM / CPU state and concrete advice; `/nexo lag clear` resets it. New widget: **Lag cause** shows the last spike live.
- **`/nexo jvm`** checks the Java heap, garbage collector and launcher flags against your RAM and prints launcher arguments to try.
- **Adaptive quality** (module, off by default): keeps FPS near a target by lowering render distance (then simulation distance) one step at a time and raising it back when there is headroom. Originals are restored when off and after a crash.
- **FPS boost:** new *Frame cap* setting (default 120 instead of 260 = unlimited, less heat on laptops), new *60 FPS cap while a menu / inventory is open*, and the old Auto-GC is now **off by default** (key reset) and only triggers above 92% heap: a forced full GC freezes the game for a moment and was a likely source of random 20 FPS dips.
- **Nearby players** rebuilt and sorted its list four times per frame; it now refreshes every third frame. **Hitbox customizer** ray-cast line of sight to every mob in range each frame; it now tests only the 24 nearest.

## 4.10.1
- Lag doctor: spikes are only blamed on RAM / swap when the system is really low on RAM or actively swapping (measured from /proc/vmstat). Old pages sitting in swap used to trigger a false "swap pressure" label.

## 4.11.0
- **Armor swap** (module, off by default): a key (unbound, see Controls: "Swap elytra / chestplate") swaps elytra and chestplate. It also refills a totem into your offhand after one pops, equips armor into an empty slot when a piece breaks, and can swap in better armor from your inventory (off by default). Uses normal inventory clicks.
- **Auto tool aim pre-select:** Auto tool can now switch to the best tool as soon as you aim at a block (after a short delay), so mining progress is not reset on the first tick. It only pre-selects when you are already holding a tool, so it never swaps away from blocks you are placing.
- **Mode auto-switch** (module, off by default): changes the HUD mode by held item (weapon = PvP, tool = Grind), by dimension (per-dimension setting) and per server (`/nexo mode server pvp|grind|normal|off`, saved in `config/nexo_modeauto.json`). It only reacts to changes, so a mode you pick by hand stays until the next change.
- **`/nexo mods`:** lists the FPS mods Fabric found and warns when they overlap with Nexo modules (Entity Culling, Dynamic FPS, Sodium Extra, Exordium, Iris). `/nexo doctor` shows a one-line summary.
- **`/nexo lag export`:** saves the lag report, doctor output, mod check and every recorded spike to `config/nexo_lag_report.txt`.
- **Heat warning** (module, on by default): toast when the hottest CPU sensor passes a temperature you set (default 92 C) or the clock drops under 65% (Linux).

## 4.12.0
- **Shulker preview** (on by default): hover a shulker box in any inventory or container screen to see its contents as a grid with item totals, without opening it.
- **Now playing** widget (off by default; turn it on in the HUD editor): shows the current song from Spotify or any MPRIS media player (YouTube Music in the browser works too). Linux only, needs `sudo apt install playerctl`; it polls on a background thread. `/nexo music toggle|next|prev` controls playback, also in the command palette.
- **Screenshot camera** (key F8, `/nexo photo`, on by default): a free-flying camera while your player stays put. WASD / Space / Shift fly, Sprint is fast, the mouse wheel changes the speed, the HUD is hidden and your player model shown. It exits if you take damage and is capped to a distance from you (default 64 blocks). Rotation reuses the Freelook camera hook, position has its own; if a hook does not apply on a game version it switches itself off and `/nexo doctor` shows the hook counter. Only use it somewhere safe: your player cannot move or act while it is on.
- **Custom main menu** (off by default): replaces the vanilla title screen with the Nexo menu (background art, logo and artwork buttons: Singleplayer, Multiplayer, Options, Nexo settings, Vanilla menu, Quit game; no extra text). Turn it on in the Nexo menu; hold Shift at startup for the vanilla one. If drawing it ever fails it turns itself off and shows the vanilla title screen.
- **HUD layout presets:** `/nexo preset pvp|survival|building|minimal` shows only the widgets that fit that kind of play and hides the rest (positions and styles are untouched); `/nexo preset undo` restores the previous state. Also in the command palette.

## 4.12.1
- Custom main menu now uses the Nexo artwork: background (cropped to fit any window, never stretched), logo and the six artwork buttons with normal / hover / pressed states and a click sound. All the text I had added (what's new, system info, version) is gone, so it is just the art. Textures live in `assets/hudedit/textures/gui/menu/` if you want to swap them (bg 1600x900, logo 720x255, buttons atlas 408x1206 = 6 buttons x 3 states of 408x67).

## 4.12.2
- **Animated main menu background:** it drifts slowly, follows the mouse a little (parallax) and has floating red embers. Turn it off with the "Animate the background" setting of the Custom main menu module if you want it still.
- **Nexo-styled buttons and sliders in every menu** (Options, pause menu, world list, everything that uses the game's own buttons): the dark / red-glow look from your button sheet, with a hover glow, a greyed disabled look and a matching slider. This is done with texture overrides in `assets/minecraft/textures/gui/sprites/widget/`, so it works whether or not the custom main menu is on. To go back to vanilla buttons, delete that folder from the project (or from the jar) and rebuild. Button text stays the game's normal white text.

## 4.12.3
- `/nexo doctor` shows which resource pack the button textures are loaded from, to check that the Nexo button override is applied (it should say a mod / fabric pack, not "vanilla").

## 4.13.0
- **Nearby loot** HUD widget (on by default, only shows when there is loot): dropped items around you grouped by type, with count, distance to the nearest one and a direction hint (^ ahead, > right, v behind, < left). Radius, max rows and a valuable-only filter in its settings. Also part of the Survival layout preset.
- **Screenshot gallery** (`/nexo gallery`, command palette): a screen with thumbnails of your screenshots folder (decoded on a background thread, so it never hitches). Click one to view it large; arrow keys or the mouse wheel browse; Favorite (stored in `config/nexo_gallery.json`), Copy path, Delete (asks twice), Open folder, favorites filter.
- **Chat tabs** (on by default): a tab bar above the chat while it is open with All, Chat, System and Mentions, plus up to four keyword tabs of your own (`/nexo tabs add Trade buy sell`, `/nexo tabs remove Trade`, `/nexo tabs`). Click a tab or bind "Next chat tab" in Controls. Other tabs show an unread counter. Switching tabs clears the chat window and replays that tab's recent messages. The tab bar sits above the chat window; it is registered before Chat tools so tabs see every message first.
- **Animated HUD engine:** every HUD widget has new settings: entrance animation (fade, slide, fade + slide, pop, zoom in, drop), animation speed, easing (smooth, linear, bounce), entrance delay, widget opacity, an effect (pulse, float, breathe, glow with its own color) and a background style (solid, frosted glass, gradient). The new *HUD animations* module has the global speed, a "stagger widgets when the HUD mode changes" option and reduce motion; switch it off and widgets appear instantly. Note: real background blur needs a shader pass that is not available per widget, so "Frosted glass" is a glass-look approximation (light top edge, soft veil), not a true blur. Widget opacity applies to text and backgrounds; item icons are not faded.
- **Item icons in the Nexo menu:** every module, category and sidebar entry now has a matching item icon (a clock for FPS, a compass for coordinates, a shulker box for Shulker preview, and so on).
- `/nexo anim fade|slide|fadeslide|pop|zoom|drop|none` sets the entrance animation of every HUD widget at once (all widgets start on "None", so run this once to turn animations on). Per-widget settings still override it.

## 4.13.1
- Fixes a compile error in chat tabs (the chat window size is now read from the game options).

## 4.20.0 - menu redesign

- **New default look "Nexo":** dark stone with a red glow, matching the logo (accent colour: Nexo red). If your menu was still on the old default (Dark, blue accent) it moves to the new look once when you update; any style you chose yourself is kept. The theme button in the menu cycles through all styles.
- **Bigger text, less cramped:** in windows large enough the menu text is drawn 25% bigger with taller rows, wider columns and more padding. In small windows (high GUI scale) it falls back to the compact layout. Toggles, sliders, choices and colour swatches are redrawn as larger controls.
- **Keyboard:** Up / Down move through the module list and Enter toggles the selected module (while the search box is not focused).
- **HUD editor:**
  - Snap guides are drawn on the edge or centre that is really aligned (before, the line always went through the middle of the widget).
  - A live readout shows `x / y / size` while dragging.
  - Selected widgets are highlighted; the help is a card you can hide with `H`.
  - Hold **Alt** while dragging to place a widget freely, without snapping.

## 4.19.0

- **Share-safe codes:** `/nexo settings copy` (and the menu / palette buttons) now leave out your server list (per-server layouts, auto-switch and mode rules), so the code is safe to post. `/nexo settings copy full` keeps everything for moving to your own other PC. File exports (`/nexo settings export`) are always complete.
- **Tab-completion** for module ids (`/nexo modpreset ...`), preset names, and export names (`/nexo settings import|diff|pick`).
- Module presets (`nexo_modpresets.json`) are part of the modules section of an export, so they travel with it.
- The import picker shows how many values each section would change.

## 4.18.0

- **Daily backups:** a minute into the first world of each day Nexo writes `auto-YYYY-MM-DD` to `config/nexo-exports` and keeps the newest 7. Restore with `/nexo settings import auto-2026-12-08` or `/nexo settings pick auto-2026-12-08`. Exports with other names are never deleted.
- **`/nexo settings diff [name]`** lists which settings an export (or the clipboard code) would change before you import it. The import picker also shows how many values differ.
- **Per-module presets:** `/nexo modpreset save|load|delete <module> <name>` and `/nexo modpreset list <module>`. A preset holds one module's settings (a "pvp" and a "building" look for the same widget). Loading never switches the module on or off. Stored in `config/nexo_modpresets.json`, 20 per module.
- **Damaged config:** if `hudedit.json` is unreadable or has no modules section, the `.bak` copy is used and you get a toast.
- **Command palette:** new entries for settings export, copy code and import. "Reset widget positions and scales" now saves `before-last-reset` first.
- New unit tests for backup rotation, config diff and the preset store (44 in total). `docs/settings-format.md` describes the export format; `CONTRIBUTING.md` explains building, testing and renaming modules safely.

## 4.17.1

- Lag doctor: RAM and swap numbers now also work on Windows and macOS (swap activity, CPU frequency and temperature stay Linux only).
- `/nexo doctor` shows the config schema, how many exports you have, and settings kept for modules this version does not have.
- README: a table of features some servers ban. `.gitattributes` keeps `build-linux.sh` and `gradlew` on LF line endings. Dependabot watches the GitHub Actions and Gradle versions.
- 14 unused imports removed; one more unit test file (`AtomicIO`).

## Server rules: what to switch off

Nexo is client side only, but many servers ban some client features. The usual suspects, so you can check the server rules before using them:

| Feature (module id) | Why a server may ban it |
|---|---|
| Freelook (`freelook`) | looks around without turning your character |
| Fullbright (`fullbright`) | removes darkness, helps with ore / mob finding |
| Hitbox customizer (`hitbox_view`) | shows hitboxes; banned on some PvP servers |
| Auto tool, armor swap (`auto_tool`, `armor_swap`) | acts for you in combat / mining |
| Pearl predictor, enemy info and cooldowns (`pearl_predictor`, `enemy`, `enemy_cd`) | combat information some servers class as an advantage |
| Chest memory, player tags, coords tracker (`chest_memory`, `player_tags`, `nav`) | stores information about other players' bases / positions |
| Macros (`macros`) | sends chat or commands for you |
| Time / weather changer (`time_changer`, `custom_weather`) | purely visual, but some servers still list them |

When in doubt turn the module off (`/nexo safe` switches everything off at once) or ask the server staff. Per-server layouts (`/nexo layout`) can switch such modules off automatically on a given server.

## 4.17.0

- **Selective import:** `/nexo settings pick [name]` (or the hopper button in the menu) opens a screen where you tick what to import: modules and HUD layout, theme, keybind profiles, chat rules and tabs, auto-switch rules, macros (off by default).
- **Reset safety:** `/nexo reset` now asks first (`/nexo reset confirm` within 30 s) and the menu's reset button needs two clicks. Both save your setup as `before-last-reset`.
- **Per-setting reset:** a small arrow appears at the right of any setting that is not at its default; click it to reset just that one.
- **Config schema + migration:** `hudedit.json` carries a schema number. Renamed modules and settings are migrated, and settings of modules this version does not know are kept in the file instead of being dropped. Renames go in `ConfigMigrate`.
- **Logging:** everything goes through SLF4J (`[hudedit]` in latest.log) with proper levels.
- **Hook watch:** after 60 s in a world, hooks that never fired are logged, and the important ones show a toast. `/nexo doctor` shows the counters.
- **Title screen:** a NullPointerException in a module's tick while no world is loaded no longer disables the module.
- **Chat auto-log:** written by a background thread, skips private messages by default (vanilla `/msg` plus common server formats; other formats cannot be detected), and the settings say it is plain text.
- Config writes use `AtomicIO`. Unit tests (`./gradlew test`) cover `Setting`, `ColorRule`, `Codec`, `ConfigMigrate`, `BundleFilter`.
- Mod metadata: icon and Mod Menu badge.

## 4.16.0 - settings export / import

- `/nexo settings export [name]` writes `config/nexo-exports/<name>.nexo.json`; `/nexo settings import <name>` loads it; `/nexo settings list` shows your exports.
- `/nexo settings copy` puts the same bundle on the clipboard as a `NEXO2:` code; `/nexo settings paste` imports the code from the clipboard (chat input is limited to 256 characters, so codes are never typed).
- The bundle holds: every module and its settings, HUD positions / scales / appearance, menu theme, locked widgets, per-server layout rules, HUD mode, keybind profiles (the active one is applied), chat editor rules, chat tabs, auto-switch rules and mode auto-switch rules.
- Never exported: waypoints, chest memory, player tags, seeds, logs, screenshots.
- Macros are skipped on import (a stranger's code could otherwise plant commands on a key). Add the word `macros` to import them: `/nexo settings import <name> macros`.
- Before every import your current setup is saved as `before-last-import` so you can undo it.
- Menu: three new icon buttons in the footer (export to file, copy code, import from clipboard).
- `/nexo layout import` with nothing after it now reads the code from the clipboard (a typed code never fit in chat).
- Audit fixes: config saves are serialized, chat auto-log rotates at 2 MB, `/nexo report` blanks home folder / account name / IPs, gallery copy-image no longer trusts file names, dead time mixins removed.

## 4.15.3
- Build fix: two key constants that do not exist in this Minecraft version (hotbar lock hold key, `+` in the chat editor).

## 4.15.2
- `dump-api.sh` now takes class names: `./dump-api.sh ChatComponent Window` writes `api-dump.txt` with those classes, and with no arguments it dumps a default set (chat, environment attributes, containers, damage source, window, sky/weather).

## 4.15.1
- **Setup presets** (`/nexo setup` or the command palette): PvP, Survival, Builder and Low-end PC. One click switches the right set of modules on and the clutter off; your settings are kept and everything can still be changed in the menu.
- **Fight recap:** after a fight a card shows how long it lasted, hits landed, best combo, damage taken and who you fought.
- **`/nexo report`:** bundles version info, the doctor report, module states, your config and the end of the game log into `nexo-report.zip` in the game folder, for bug reports.

## 4.15.0
**Fixed:** `/nexo chatedit` (and `/nexo shots`) did nothing: the command runs while the chat screen is open, and chat closes itself right after, which also closed the editor. Screens opened from commands now open a moment later. The chat editor also crashed on open when you had no rules, and `+` / `N` now add a rule as the screen says.

**HUD**
- **Widget groups:** every widget has a "Group" setting (0-4). Widgets with the same number move together when you drag one in the HUD editor, and scrolling scales the whole group, keeping the layout.
- **Colour rules:** per-widget "Colour by value" (Off / higher is better / lower is better) with orange and red thresholds. FPS, ping, health and armor durability ship with sensible defaults (FPS orange under 60 / red under 30, health orange at 12 / red at 6).
- **Status strip:** new widget: ping, FPS, clock, memory (and optional speed) in one line of icons.
- **Pixel icons:** speed, light, biome, health and armor durability, plus new **Health (number)** and **Armor durability** widgets. Icon colour (original / match text or rule colour) and icon outline are settings per widget.
- **Refresh rate** per widget (clock 1 Hz, ping 2 Hz, memory 1 Hz, FPS 4 Hz, speed 10 Hz, coordinates every frame).
- **Crosshair:** new Diamond and Chevron shapes, and a centre dot that flashes or pulses when you hit something.
- **Enemy info:** the health bar flashes and shows a fading red ghost of the health that was just lost.
- **Damage direction:** new module, a red arrow on a ring around the crosshair pointing at what hurt you (nearest attacker, approximate).

**PvP / safety**
- **Swap profile editor** (`/nexo swapedit`, or the command palette): per-weapon-type (sword, axe, mace, trident, spear, other) swap slot, swap-back delay and on/off, with a live hotbar preview (hover a row: gold = swap slot, green = slots holding that weapon type).
- **Hotbar slot lock:** while your locked slot is selected the scroll wheel cannot move you off it. Hold the "scroll anyway" key (Left Ctrl by default) to override. Number keys still work.
- **Safety alerts:** alarm + notification for low health, big health loss within 2 s, a totem used up, armor about to break and low food. Works with AFK mode off.
- **AFK mode** also wakes on low health and on hostile mobs getting close.

**Performance / QoL**
- **Chunk rebuild limiter:** while sprinting, gliding or flying, chunk rebuilds are only scheduled on every N-th frame (default 2). `/nexo doctor` shows whether the hook fires.
- **Death waypoint expires** (default 30 minutes, 0 = never) and disappears when you get back to it.
- **Chest preview:** look at a chest you opened before and see what was in it. **Item search** (`/nexo search <item>`, also set by `/nexo find`) highlights matches in the chest preview and in shulker previews and dims the rest.

## 4.14.5
- Widgets now default to **icon + short value** instead of long text: `[ping bars] 42ms`, `[fps bars] 144`, `[pin] 123 64 -45`, `[memory chip] 512/2048M`. Ping bars turn green / yellow / red with latency. Pixel icons for ping, FPS, coordinates, clock, memory and CPS; item icons for the rest. The old "Icon + text" and "Off" choices are still in each widget's "Icon" setting (it is a new setting, so it starts at the new default).

## 4.14.4
- **Icons on the HUD:** text widgets (FPS, coordinates, ping, speed, memory, clock, CPS, combo, ...) now show a small item icon next to the text. Potion timers show the real potion-effect icon on every line. Each widget has an "Icon" setting: Off / Icon + text / Icon only (drops the label, so FPS just shows `144`, ping `42 ms`, coords `x / y / z`).

## 4.14.3
- **Crash-safe saves:** every state file (config, chest memory, tags, waypoints, loadouts, keybind profiles, ...) is written to a temp file and swapped in, so a crash mid-save can no longer corrupt it (`core/AtomicIO`).
- **Icons instead of text:** the menu's bottom bar and the sidebar toggles are now icon buttons (profile slot, save, load, style, per-server layout, reset, done; theme / animations / sound) with a hover tooltip.
- **Controls screen:** the ~100 "toggle <module>" keys moved to their own "Nexo Mod - module toggles" section. Existing bindings are kept.
- **Less per-frame work:** widget size is measured once per frame (was 4x), hidden widgets are skipped before any wrapper runs, per-module cost tracking no longer allocates, the tick loop no longer copies the module list.
- **Screenshot camera:** movement keys are read from the real key state, which removes the pulse-then-pause when holding W.
- **Cleanup:** `Modules.java` split into `Modules` (registry + tick), `ConfigStore` (load/save/profiles/import/export) and `Doctor` (/nexo doctor). Public API unchanged.
- If an old `LevelTimeMixin` / `ClientLevelDataTimeMixin` is still in your source tree, delete both (and their entries in `hudedit.mixins.json`); the time changer now works through the sky renderer. (As of 4.16.0 the no-op `TimeChanger.dayTime/timeOfDay` stubs are gone, so those two files must be deleted or the build fails.)

## 4.14.2
- Time changer rewritten for 1.21.11 using the API dump: the old hooks (`Level.getTimeOfDay`) no longer exist in this version. It now shifts the sun/moon/star angles and blends sky colour, star brightness and sunrise glow. Terrain lighting and fog still follow the real time. Overworld only. If the sun moves backwards, turn on "Flip sky direction" in its settings.

## 4.14.1 (audit)
- AFK mode and FPS boost no longer fight over the FPS cap (AFK started from the palette or a command used to get undone; leaving AFK while tabbed out could leave you stuck at 10 FPS).
- Chest memory: a double chest next to another double chest no longer wipes its neighbour; instantly closing a chest before the server sent its contents no longer records it as empty; containers replaced by other blocks are forgotten.
- Auto-walk no longer keeps walking after a disconnect. Macros are clamped to 256 characters (longer lines get you kicked).
- Player tags / last seen now really save every minute (it only saved on disconnect before).
- Now playing no longer freezes if playerctl hangs; gallery copy-image can no longer stall the loader.
- Armor swap understands copper armor and can refill again right after a successful swap. Hotbar restack ignores the offhand-swap key. Sort respects stack sizes. Kills no longer count targets that just despawned. Safe mode now really turns everything off. AFK no longer wakes for friends. Removing a chat tab keeps the selected tab valid.

## 4.14.0
- **Chat editor** (`/nexo chatedit`, command palette): rules that change how chat looks. A rule matches text (plain, or a regex) and can recolor it, make it bold / italic / underlined, replace it with other text, add a prefix before the whole message, or hide the message. Live preview, up to 12 rules, stored in `config/nexo_chatrules.json`. It works on player chat and server messages, keeps click / hover events, and chat tabs replay messages with your rules applied. On by default but does nothing until you add a rule.
- **World seed** widget (on, shows only when the seed is known) and `/nexo seed [ask | copy | set <n>]`: in singleplayer the seed is read directly; on a server the client is never sent it, so run `/seed` (or `/nexo seed ask`) once and it is remembered for that server in `config/nexo_seeds.json`. When the seed is known the widget also tells you whether the chunk you stand in is a slime chunk (overworld).
- **Custom weather** (module, off by default): always clear, always rain, always thunder, or weaker rain / snow and thunder, for you only.
- **Time changer** (module, off by default): a fixed time of day or a faster day cycle, for you only. Weather and time work by hooking the places the game reads them from. `/nexo doctor` lists how often each hook was called; a hook that stays at 0 in a world is not used by your game version. This game version changed how time works, so if the Time changer does nothing, run `./dump-api.sh`, send me `api-dump.txt`, and I will match it exactly.
- **Loadouts** can now rearrange items that are already in the hotbar (they used to only pull from the main inventory).
- **`/nexo goto paste`** understands more formats: F3+C teleport commands, the F3 "XYZ: x / y / z" line, labelled values ("x: 1 y: 2 z: 3"), plain triples and pairs.
- **Gallery:** slideshow (4 seconds per picture), Copy image (puts the picture on the clipboard via xclip / wl-copy on Linux, osascript on macOS) and Open file.
- **Icons** in the HUD editor (a small item icon above every widget box) and in the command palette.
- **Block outline customizer** is not in this version yet: it needs the exact render method names of your game version. `./dump-api.sh` collects them (run it after a build and send me `api-dump.txt`).

## 4.21.0

- **HUD editor:** while dragging, the distance to the nearest widget or screen edge is shown on all four sides. Dropping a widget evenly between two others (or leaving the same gap as an existing pair) snaps and draws the equal gaps in green.
- **Pinned modules:** click the star in the module list; pinned modules are listed first in every tab.
- **Mod Menu:** Nexo Mod now has a Configure button there (Mod Menu is optional).
- **New modules:** Effect alarm (warns before potions end, and when you leave a beacon), Inventory full alert widget (also names the item you cannot pick up), Block outline (colour, opacity, thickness, rainbow).
- **Waypoints:** `/nexo wp import xaero|journeymap [folder]` brings waypoints from those mods in (per dimension); `/nexo wp all` lists every dimension of the server.
- **Music widget (Linux):** album art next to the song and a progress bar. The picture comes from the URL your player reports and is fetched once per song; switch the download off in the widget settings.
- **Chat log:** one file per day in `config/nexo-chatlogs`, old files deleted after N days (default 30), "Pause chat logging" key, option to keep private messages out of the searchable log.
- **Saves are batched** (one write about a second after the last change).
- **Under the hood:** commands split into one class per group, data classes renamed (`WaypointStore`, `Toasts`, `StatsTracker`), no more `String.format` in per-frame code, every broad catch logs at debug level, `gradlew.bat` added, `.editorconfig`, Spotless and Checkstyle (advisory), `/nexo lang` writes a translation template, menu texts go through language keys.

## 4.22.0

- **Competitive mode:** `/nexo competitive` turns off only the modules listed in the server-rules table (not everything like `/nexo safe`) and restores them when you run it again.
- **Menu warning:** modules from that table get an orange `!` in the list and a warning line in their header.
- **Session summary:** `/nexo session` shows time in this world, blocks walked, kills and deaths, plus the summary of the world you left last. It is also written to the log on disconnect.

## 4.23.0

- **Frosted glass theme:** pick "Frosted" with the theme button in the menu (it is the default on a fresh setup). The game's menu blur shows behind the menu (strength: Options > Video Settings > Menu Background Blur), panels are smoky translucent glass with a bright rim, a light veil fading from the top and a soft shadow. Used by the main menu, command palette, info, keybinds and auto-switch screens.
- **Widgets:** set a widget's background style to "frosted" for the same glass finish on the HUD (the HUD itself cannot blur what is behind it, so it is tint + rim + veil).

## 4.24.0

- **Frosted style everywhere:** the import, gallery, chat editor, setup and swap-profile screens now blur the game behind them and get a glass title bar; the HUD editor's bottom bar and the chest / shulker previews are glass too.
- **Accent glow:** panels, the selected module row, hovered or active icon buttons and the title bars glow in the menu's accent colour (change it with the colour swatches at the top of the menu).
- **Music widget (Linux):**
  - colour of the progress bar, the glow behind the cover and the bouncing bars is taken from the album art (switch off to use the menu accent);
  - long titles and artists scroll; text width is a setting;
  - optional player name (Spotify, Firefox, VLC...); bouncing bars on the cover while playing.

## 4.25.0

- **Undo in the menu:** Ctrl+Z undoes the last change you made in the menu (switch, slider, choice, colour), Ctrl+Y or Ctrl+Shift+Z redoes it. Up to 40 steps while the game is open. Layout moves keep their own undo in the HUD editor.
- **Frosted tuning:** `/nexo theme glass <30-150>` sets how see-through the glass is, `/nexo theme glow <0-200>` the strength of the accent glow; `/nexo theme` shows the current values.
- **Translations:** the menu's own labels (search hint, side buttons, undo messages) read from the language file; `/nexo lang` exports every module and setting text.

## 4.26.0

- **Per-dimension view distance** (Utility): own render distance for the Nether and the End (and optionally the Overworld). It only lowers your distance and puts your value back elsewhere.
- **Battery saver (Linux)** (Utility): while the laptop runs on battery the FPS is capped (and the render distance lowered), with a stronger cap under a chosen charge; back to normal when plugged in. Reads `/sys/class/power_supply`, so it does nothing on desktops.
- **HUD budget** (Utility): watches the per-widget cost shown by the Performance meter; a widget over the limit for several seconds is reported or switched off (choose which). Widgets it switched off come back when the module is turned off.
- **Quality presets** (Utility): Potato / Balanced / Pretty plus your own sets of the costly video options. Cycle them with a key (Controls > Nexo Mod) or use `/nexo quality list|save <name>|load <name>|delete <name>`. Stored in `config/nexo-quality.json`.
- **Frosted style tuning** (Utility): sliders for glass opacity and accent glow in the menu itself. `/nexo theme glass|glow` set the same sliders.
- **Music keys:** previous / play-pause / next keybinds (Controls > Nexo Mod). The Now playing widget has to be switched on for them to work.

## 4.27.0

- **Widgets are frosted by default:** a new widget (or any widget you never changed) now starts with the "Frosted glass" background style. Widgets you already saved keep their own style; change it per widget under Background style.
- **Safer option changes:** Per-dimension view distance and Battery saver only put a value back if it is still the one they set, so they no longer fight with you, Adaptive quality or each other.
- **Code:** `ClickGuiScreen` and `HudEditorScreen` lost their settings-row drawing, icon bar, undo history, align tool and guide-line drawing to small classes of their own (`SettingsRows`, `IconBar`, `EditorHistory`, `AlignTool`, `GuideLines`).
