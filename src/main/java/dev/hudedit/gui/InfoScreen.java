package dev.hudedit.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.hudedit.core.Draw;
import dev.hudedit.core.Theme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Info tab: what every command and default key does. Searchable and scrollable. */
public final class InfoScreen extends Screen {
	private record Entry(String section, String usage, String text) {}

	private static final List<Entry> ENTRIES = new ArrayList<>();

	private static void add(String sec, String usage, String text) {
		ENTRIES.add(new Entry(sec, usage, text));
	}

	static {
		String G = "Keys & menus";
		add(G, "Right Shift", "Opens the Nexo menu. Left-click a module name to see its settings, click its switch to toggle it.");
		add(G, "H", "Opens the HUD layout editor: drag widgets, scroll to resize, right-click to hide, search box at the top (Enter selects all matches).");
		add(G, "End", "Panic key: hides or shows every widget instantly.");
		add(G, "/nexo mode normal | pvp | grind | next | preset", "HUD modes: every HUD widget can be shown only in some modes (Normal, PvP, Grind). PvP mode switches to the PvP HUD by itself and back when you turn it off. 'preset' hides the obvious PvP / grinding widgets outside their mode. There is an unbound Next HUD mode key in Controls.");
		add(G, "HUD editor: Tab / M / P / Mode button", "Tab or the Mode button changes the mode you are editing. M shows or hides the selected widget in that mode (orange boxes are hidden in it). P applies the PvP / Grind preset.");
		add(G, "C (hold)", "Zoom. Scroll while holding to change the level. Zoom can run in hold or toggle mode.");
		add(G, "Left Alt (hold)", "Freelook: look around without turning your character.");
		add(G, "R", "Weapon / attribute swap: swaps to your chosen slot, hits your target, swaps back (turn the module on first).");
		add(G, "Sidebar > Keybinds", "Rebind any key, including vanilla ones. Profiles (PVP, Grinding, PVE...) replace every key at once.");
		add(G, "Keybind profile keys", "Next / previous keybind profile keys exist in Controls and in the Keybinds screen. They are unbound by default.");

		String K = "Keybind profiles";
		add(K, "/nexo keyprofile", "Shows your profiles and which one is active.");
		add(K, "/nexo keyprofile use <name>", "Switches to that profile. Every key (vanilla and mods) is replaced with the profile's keys.");
		add(K, "/nexo keyprofile next | prev", "Cycles through your profiles.");
		add(K, "/nexo keyprofile new <name>", "Creates a profile from your current keys and switches to it.");
		add(K, "/nexo keyprofile save", "Saves your current keys into the active profile (rebinding in the Nexo screen does this for you).");
		add(K, "/nexo keyprofile delete <name>", "Deletes a profile (you always keep at least one).");

		String A = "Auto-switch & navigation";
		add(A, "Sidebar > Auto-switch rules", "Per server: which keybind profile and which layout (1-3) load when you join. Per mod state: PvP mode on -> PVP keys. Your previous keys / layout come back when the rule ends.");
		add(A, "/nexo autoswitch server keys <profile|off>", "Keybind profile to use on the server you are on. Also /nexo autoswitch server layout <0-3>.");
		add(A, "/nexo autoswitch state <module id> <profile|off>", "Use a keybind profile while any module is on (e.g. pvp_mode, zoom).");
		add(A, "/nexo goto <x> <z>   or   /nexo goto <x> <y> <z>", "Coords tracker: shows an arrow, the distance and the direction to those coordinates until you arrive.");
		add(A, "/nexo goto paste", "Takes coordinates from your clipboard (works with F3+C, chat coords, \"100 64 -200\"). Also /nexo goto wp <name>, /nexo goto stop.");
		add(A, "Nether <-> Overworld", "The tracker converts coordinates when you are in the other dimension and says so on the widget.");
		add(A, "Paste / clear target keys", "Unbound keys in Controls (Coords tracker paste / clear). Bind them to set a target from your clipboard in one press.");

		String C = "Combat helpers & AFK";
		add(C, "Enemy cooldowns widget", "Shows nearby players' ender pearl cooldown, golden apple eating / last eaten, totem pops and when they are out of totems. Turn it on in the menu.");
		add(C, "Shield & axe widget", "Your shield: ready / disabled with time left. Target: blocking, an estimated shield-down timer after you axe a blocking target (an estimate: the game does not send other players' cooldowns), and a warning when the target holds an axe.");
		add(C, "/nexo afk   or AFK mode toggle key", "Caps FPS and mutes the game while you are away. It wakes you with an alarm when a player comes near, you get hurt or someone says your name, then restores your FPS and volume.");
		add(C, "Portal linker", "Walk through a nether portal and the pair (Overworld spot <-> Nether spot) is saved per server. /nexo portal tells you where to build the matching portal (or which known one it will link to).");
		add(C, "/nexo portal [plan <x> <z>] | list | goto <n> | del <n> | clear", "Plan the link from here or from coordinates, list saved pairs, point the coords tracker at pair n, delete or clear pairs. There is also an unbound Portal plan key in Controls.");

		String Q = "Palette, chests, players, pearls";
		add(Q, "K  (Command palette)", "Type a few letters and press Enter: toggle any module, switch keybind profile or layout, open screens, go to a waypoint or a tagged player, search chests, track coordinates, or start with / to run a command. Type \"tag Steve\" to tag a player.");
		add(Q, "Chest memory + /nexo find <item>", "Every chest, barrel, shulker box, hopper and dispenser you open is remembered per server. /nexo find diamond lists the containers that have it and points the coords tracker at the nearest. /nexo chests shows what is near you, /nexo chests clear forgets this server. Broken containers are forgotten when you walk past.");
		add(Q, "/nexo tag enemy|friend <name>", "Marks a player. Tagged players show [E]/[F] in the nearby list, get their own hitbox color, and enemies trigger an alert when they come in range. /nexo tag remove <name>, /nexo tag list, /nexo tag clear.");
		add(Q, "/nexo where <name>   /nexo seen", "Last seen position of a player (live if they are near): points the coords tracker there. Tagged players are remembered per server. /nexo seen lists them all.");
		add(Q, "Pearl landing predictor", "Widget (turn it on in the menu) that simulates every ender pearl in flight, yours or other players', and shows where and when it lands, with a warning if an enemy pearl lands close to you.");

		String M = "Mod control";
		add(M, "/nexo safe   or   Safe mode key", "Panic button for problems: turns every Nexo module off at once, press again to restore them. Closing the game in safe mode keeps your saved module states.");
		add(M, "/nexo doctor", "Health report: version, crashed modules, config / backup status, whether the particle and entity-cull hooks are being called, memory and FPS.");
		add(M, "/nexo lag", "Lag doctor: why your FPS dropped. Every frame over 60 ms is recorded with its cause (garbage-collection pause, RAM / swap pressure, CPU throttling, loading) and you get advice. '/nexo lag clear' resets it. The Lag cause widget shows the last spike live.");
		add(M, "/nexo jvm", "Checks your Java memory setup (heap size, garbage collector, launcher flags) against your RAM and prints launcher arguments to try.");
		add(M, "/nexo lag export", "Saves the lag report, doctor output, mod check and every recorded spike to config/nexo_lag_report.txt so you can compare before and after changes.");
		add(M, "/nexo mods", "Lists the FPS mods Fabric found (Sodium, Lithium, ...) and warns about overlaps with Nexo modules (Entity Culling, Dynamic FPS, ...).");
		add(M, "Heat warning (module)", "Toast when the CPU gets close to throttling or its clock drops (Linux). Set the temperature in the module settings.");
		add(M, "Adaptive quality (module)", "Keeps FPS near your target: lowers render distance (then simulation distance) when FPS stays low and raises it back when there is room. Restores your values when off.");
		add(M, "/nexo whatsnew", "Shows what changed in the current version. A short notice also appears the first time you join a world after updating.");
		add(M, "Reset settings (menu)", "Every module's settings pane ends with Reset settings to defaults. Position / scale have their own reset row.");
		add(M, "/nexo status", "Lists enabled modules and any module that crashed and was disabled.");
		add(M, "/nexo reload", "Reloads the config file from disk.");
		add(M, "/nexo reset", "Resets every widget position and scale.");
		add(M, "/nexo toggle <id>", "Turns a module on or off by its id (tab completes).");
		add(M, "/nexo layout export | import", "Layout-only code: export copies it, import reads the code from your clipboard.");
		add(M, "/nexo settings export|import <name> | list", "Whole setup (modules, HUD, theme, keybind profiles, chat rules, auto-switch) to / from a file in config/nexo-exports.");
		add(M, "Menu keys", "Up / Down: previous / next module. Enter: toggle it. Click the coloured squares in the header to change the accent colour, the dye button (bottom left) to change the style.");
		add(M, "/nexo settings diff [name]", "Shows which settings an export (or the clipboard code) would change, before you import it.");
		add(M, "/nexo modpreset save|load|delete <module> <name>  |  list <module>", "Named presets for ONE module's settings (a pvp and a building look for the same widget). Loading never turns the module on or off. Module ids are the toggle key names, e.g. fps, zoom, coords.");
		add(M, "Daily backups", "Once a day Nexo writes auto-YYYY-MM-DD to config/nexo-exports (newest 7 kept). Restore one with /nexo settings import auto-YYYY-MM-DD or /nexo settings pick.");
		add(M, "/nexo settings pick [name]", "Opens a screen where you tick which parts of an export (or the clipboard code) to import: theme only, keybinds only, ...");
		add(M, "/nexo settings copy | paste [macros]", "Same thing as a clipboard code. Copy leaves out your server list (copy full keeps it); paste skips macros unless you add the word macros.");
		add(M, "/nexo pvp", "Toggles PvP mode: PvP widgets, FPS boost and calm visuals; everything is restored when you turn it off.");
		add(M, "/nexo optimize", "Turns FPS boost on and frees memory.");
		add(M, "/nexo gc", "Frees memory right now.");
		add(M, "/nexo death", "Death recap: where and when you died and what you lost.");

		String W = "Widgets & text";
		add(W, "/nexo widget set <1-4> <text>", "Fills a custom text widget. Use \\n for new lines and placeholders like {fps} {x} {y} {z} {health} {ping}.");
		add(W, "/nexo widget clear <n> | list | help", "Clears a custom widget, lists them, or shows all placeholders.");
		add(W, "/nexo timer <seconds> [label]", "Starts a countdown widget. /nexo timer clear removes all timers.");
		add(W, "/nexo stopwatch start | stop | reset", "Controls the stopwatch widget.");
		add(W, "/nexo note add <text> | done <n> | del <n> | clear", "Notes / to-do list widget.");

		String P = "Navigation";
		add(P, "/nexo wp add <name>", "Saves a waypoint at your position. Also: /nexo wp del <name>, /nexo wp list, /nexo wp dist <name>.");
		add(P, "/nexo coords", "Sends your coordinates to chat. /nexo coords copy copies them instead.");
		add(P, "/nexo convert", "Overworld <-> Nether coordinate conversion for portals.");

		String I = "Inventory, chat & screenshots";
		add(I, "/nexo sort", "Sorts your inventory.");
		add(I, "Hotbar restack (module)", "When the last item of a hotbar slot is used up or a tool breaks, the same item (or a similar tool) is pulled from your inventory into that slot. Skips when you drop the item on purpose.");
		add(I, "Auto tool (module)", "While you hold attack: switches to the fastest hotbar tool that drops the block you are mining, or the best sword / axe for the mob you hit, then back to your slot. Off by default.");
		add(I, "Armor swap (module)", "Key (unbound by default, see Controls) swaps chestplate and elytra. Also refills a totem into your offhand after one pops, equips armor into an empty slot when a piece breaks, and can swap in better armor from your inventory.");
		add(I, "Mode auto-switch (module)", "Changes the HUD mode by itself: by held item (weapon = PvP, tool = Grind), by dimension, and per server with /nexo mode server pvp|grind|normal|off. It only reacts to changes, so your manual choice stays until the next change.");
		add(I, "Shulker preview (module)", "Hover a shulker box in any inventory or container to see its contents in a small grid, without opening it. On by default.");
		add(I, "Nearby loot (HUD widget)", "Dropped items around you grouped by type with the count, the distance to the nearest one and which way it is (^ ahead, > right, v behind, < left). Radius, rows and a valuable-only filter are in its settings.");
		add(G, "/nexo gallery", "Screenshot gallery: thumbnails of your screenshots folder. Click one to view it large, then arrow keys / scroll to browse, Favorite, Copy path, Delete (asks twice) or open the folder.");
		add(G, "/nexo chatedit (Chat editor)", "Your own rules for how chat looks: match text (plain or regex) and recolor it, make it bold / italic / underlined, replace it, add a prefix, or hide the message. Live preview, up to 12 rules, saved in config/nexo_chatrules.json. Works on player chat and server messages.");
		add(G, "/nexo seed [ask | copy | set <n>] + World seed widget", "Shows the world seed: read directly in singleplayer, and on servers picked up when you run /seed (or /nexo seed ask) and remembered per server. When it is known the widget also says whether your chunk is a slime chunk.");
		add(I, "Custom weather (module)", "Changes rain, snow and thunder for you only: always clear, always rain, always thunder, or weaker rain and thunder. Hooks the game's weather level; /nexo doctor shows if the hook fires on your version.");
		add(I, "Time changer (module)", "Changes the time of day you see (the server's time is not touched): a fixed time, or a faster day cycle. It hooks the places the game reads the time from; /nexo doctor shows which ones your version uses.");
		add(G, "Chat tabs + /nexo tabs add <name> <keywords...>", "Tabs above the chat while it is open: All, Chat, System, Mentions plus up to 4 keyword tabs of your own. Click a tab (or bind 'Next chat tab' in Controls). Other tabs show an unread counter. /nexo tabs remove <name> deletes one.");
		add(G, "HUD animations (module + per-widget settings)", "/nexo anim fade|slide|fadeslide|pop|zoom|drop|none sets the entrance animation of every widget at once. Every HUD widget has its own entrance animation (fade, slide, pop, zoom, drop), speed, easing, delay, opacity, effect (pulse, float, breathe, glow) and background style (solid, frosted glass, gradient) in its settings. The HUD animations module has the global speed, stagger and reduce-motion switches; turn it off and widgets appear instantly.");
		add(G, "/nexo preset pvp | survival | building | minimal | undo", "Ready-made HUD layouts: shows only the widgets that fit that kind of play and hides the rest. Positions and styles are not touched. 'undo' restores the previous state. Also in the command palette (K).");
		add(G, "Music widget + /nexo music toggle | next | prev", "Now playing (Linux): shows the song from Spotify or any MPRIS player, needs 'sudo apt install playerctl'. Turn on the 'Now playing' widget in the HUD editor.");
		add(G, "Screenshot camera (F8, /nexo photo)", "Free-flying camera, your player stays put. WASD move, Space up, Shift down, Sprint fast, mouse wheel changes speed, press the key again to exit. Hides the HUD by default. Only use it somewhere safe; it exits if you take damage.");
		add(G, "Custom main menu (module)", "Replaces the vanilla title screen with the Nexo menu. Off by default: turn it on in the Nexo menu. Hold Shift at startup for the vanilla one; it falls back to vanilla by itself if it ever errors.");
		add(I, "/nexo loadout save <1-3> | apply <1-3>", "Saves your hotbar as a loadout, or restores one.");
		add(I, "/nexo macro set <1-8> <text>", "Chat macro on a key; text starting with / runs a command. Also /nexo macro clear <n>, /nexo macro list. Bind the keys in Keybinds.");
		add(I, "/nexo chattools highlight|filter|ignore add|remove|list <word>", "Highlight words, hide messages containing words, or hide messages from a player.");
		add(I, "/nexo chatlog search <text> | copy <n> | export | clear", "Search or export the chat log (needs Chat tools enabled).");
		add(I, "/nexo sb list | hide <n> | filter add|remove|list | reset", "Hide unwanted scoreboard lines.");
		add(I, "/nexo shot [seconds]", "Takes a screenshot, optionally after a delay. /nexo screenshots opens the folder.");

		String T = "Good to know";
		add(T, "Widget conditions", "Every HUD widget has Show when + a second condition (AND/OR) + Invert in its settings.");
		add(T, "Crash protection", "A module that throws is turned off with a notification instead of crashing the game. Re-enable it in the menu.");
		add(T, "Anti-cheat", "Weapon swap, sprint reset and fast slot changes are input automation and can get you banned on some servers.");
		add(T, "Mixins", "Entity culling, particle limiter and zoom/freelook hooks silently do nothing if a Minecraft update changes the code they hook.");
	}

	private final Screen parent;
	private EditBox search;
	private String query = "";
	private int scroll, px, py, pw, ph;

	public InfoScreen(Screen parent) {
		super(Component.literal("Nexo Info"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		pw = Math.min(width - 20, 500);
		ph = Math.min(height - 16, 340);
		px = (width - pw) / 2;
		py = (height - ph) / 2;
		search = new EditBox(font, px + pw - 156, py + 5, 150, 16, Component.literal("Search"));
		search.setHint(Component.literal("Search commands..."));
		search.setValue(query);
		search.setResponder(s -> {
			query = s.toLowerCase(Locale.ROOT).trim();
			scroll = 0;
		});
		addRenderableWidget(search);
		setInitialFocus(search);
		addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose())
			.bounds(px + pw - 108, py + ph - 24, 100, 20).build());
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}

	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
		if (Theme.frosted()) {
			super.renderBackground(g, mx, my, pt);
			g.fill(0, 0, width, height, Theme.dim());
		} else {
			g.fill(0, 0, width, height, Theme.dim());
		}
		Draw.panel(g, px, py, px + pw, py + ph);
		g.fill(px, py, px + pw, py + 26, Theme.head());
		g.fill(px, py + 25, px + pw, py + 26, Theme.accent());
		g.drawString(font, "Info & commands", px + 8, py + 9, Theme.headText(), true);
	}

	private List<String> wrap(String s, int w) {
		List<String> out = new ArrayList<>();
		StringBuilder cur = new StringBuilder();
		for (String word : s.split(" ")) {
			if (cur.length() > 0 && font.width(cur + " " + word) > w) {
				out.add(cur.toString());
				cur.setLength(0);
			}
			if (cur.length() > 0) cur.append(' ');
			cur.append(word);
		}
		if (cur.length() > 0) out.add(cur.toString());
		return out;
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		int x = px + 10, w = pw - 20, top = py + 30, bottom = py + ph - 30;
		List<Object[]> lines = new ArrayList<>(); // {text, color, height}
		String lastSec = "";
		for (Entry e : ENTRIES) {
			if (!query.isEmpty() && !(e.usage().toLowerCase(Locale.ROOT).contains(query)
				|| e.text().toLowerCase(Locale.ROOT).contains(query) || e.section().toLowerCase(Locale.ROOT).contains(query))) continue;
			if (!e.section().equals(lastSec)) {
				lastSec = e.section();
				lines.add(new Object[] {"", 0, 4});
				lines.add(new Object[] {e.section(), Theme.accent(), 12});
			}
			lines.add(new Object[] {e.usage(), 0xFFFFFFFF, 10});
			for (String l : wrap(e.text(), w - 8)) lines.add(new Object[] {"  " + l, Theme.textOff(), 10});
			lines.add(new Object[] {"", 0, 3});
		}
		int total = 0;
		for (Object[] l : lines) total += (Integer) l[2];
		scroll = Math.max(0, Math.min(Math.max(0, total - (bottom - top)), scroll));
		g.enableScissor(px, top, px + pw, bottom);
		int y = top - scroll;
		for (Object[] l : lines) {
			int h = (Integer) l[2];
			String s = (String) l[0];
			if (!s.isEmpty() && y + h >= top && y <= bottom) g.drawString(font, s, x, y, (Integer) l[1], false);
			y += h;
		}
		g.disableScissor();
		if (lines.isEmpty()) g.drawString(font, "Nothing matches", x, top + 4, Theme.textOff(), false);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		scroll = Math.max(0, scroll - (int) (sy * 24));
		return true;
	}
}
