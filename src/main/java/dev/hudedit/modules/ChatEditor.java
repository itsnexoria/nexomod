package dev.hudedit.modules;

import dev.hudedit.core.AtomicIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.hudedit.core.Module;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

/**
 * Chat message editor: your own rules decide how chat looks. Each rule matches text (plain or regex) and can recolor it,
 * make it bold / italic / underlined, replace it, add a prefix to the whole message, or hide the message. Edit the rules
 * with /nexo chatedit. Works on player chat and server messages; click and hover events of the original are kept.
 */
public final class ChatEditor extends Module {
	public static final class Rule {
		public String name = "New rule", match = "", replace = "", prefix = "";
		public boolean regex, enabled = true, bold, italic, underline, hide;
		/** 0xRRGGBB or -1 for "keep the original color". */
		public int color = -1;
	}

	public static final int[] PALETTE = {-1, 0xFF5555, 0xFFAA00, 0xFFFF55, 0x55FF55, 0x55FFFF, 0x5555FF, 0xFF55FF, 0xFFFFFF, 0xAAAAAA};
	public static final String[] PALETTE_NAMES = {"Original", "Red", "Gold", "Yellow", "Green", "Aqua", "Blue", "Pink", "White", "Gray"};
	public static final int MAX_RULES = 12;
	public static final List<Rule> RULES = new ArrayList<>();

	private static ChatEditor INSTANCE;

	public ChatEditor() {
		super("chat_editor", "Chat editor", "Your own rules recolor, replace, prefix or hide chat messages (/nexo chatedit).", Category.UTILITY, true);
		INSTANCE = this;
	}

	public static void init() {
		load();
		ClientReceiveMessageEvents.ALLOW_GAME.register((msg, overlay) -> overlay || !hides(msg));
		ClientReceiveMessageEvents.MODIFY_GAME.register((msg, overlay) -> overlay ? msg : apply(msg));
		ClientReceiveMessageEvents.ALLOW_CHAT.register((msg, signed, sender, params, ts) -> {
			if (hides(msg)) return false;
			Component out = apply(msg);
			if (out == msg) return true;
			Minecraft mc = Minecraft.getInstance();
			AfkMode.onChat(msg.getString()); // swallowed and re-added below, so the normal chat event will not fire
			mc.execute(() -> mc.gui.getChat().addMessage(out));
			return false;
		});
	}

	// ---- matching and styling

	private static List<int[]> find(Rule r, String text) {
		List<int[]> out = new ArrayList<>();
		if (r.match.isEmpty()) return out;
		if (r.regex) {
			try {
				Matcher m = Pattern.compile(r.match, Pattern.CASE_INSENSITIVE).matcher(text);
				while (m.find() && out.size() < 50) {
					if (m.end() > m.start()) out.add(new int[] {m.start(), m.end()});
				}
			} catch (Exception quiet) {
				// invalid regex: the rule simply does not match
				dev.hudedit.core.Log.debug("ChatEditor.find", quiet);
			}
		} else {
			String low = text.toLowerCase(Locale.ROOT), k = r.match.toLowerCase(Locale.ROOT);
			int i = 0;
			while ((i = low.indexOf(k, i)) >= 0 && out.size() < 50) {
				out.add(new int[] {i, i + k.length()});
				i += k.length();
			}
		}
		return out;
	}

	private static Style mod(Style s, Rule r) {
		if (r.color >= 0) s = s.withColor(TextColor.fromRgb(r.color));
		if (r.bold) s = s.withBold(true);
		if (r.italic) s = s.withItalic(true);
		if (r.underline) s = s.withUnderlined(true);
		return s;
	}

	public static boolean hides(Component msg) {
		ChatEditor m = INSTANCE;
		if (m == null || !m.enabled) return false;
		String t = msg.getString();
		for (Rule r : RULES) if (r.enabled && r.hide && !find(r, t).isEmpty()) return true;
		return false;
	}

	/** The message with every enabled rule applied. Returns the same object when nothing changed. */
	public static Component apply(Component msg) {
		ChatEditor m = INSTANCE;
		if (m == null || !m.enabled || RULES.isEmpty()) return msg;
		return applyRules(msg, RULES, false);
	}

	/** Applies a single rule even if it is switched off. Used by the editor's preview. */
	public static Component preview(Component msg, Rule r) {
		List<Rule> one = new ArrayList<>();
		one.add(r);
		return applyRules(msg, one, true);
	}

	private static Component applyRules(Component msg, List<Rule> rules, boolean ignoreEnabled) {
		StringBuilder sb = new StringBuilder();
		List<Style> st = new ArrayList<>();
		msg.visit((style, text) -> {
			for (int i = 0; i < text.length(); i++) {
				sb.append(text.charAt(i));
				st.add(style);
			}
			return Optional.empty();
		}, Style.EMPTY);
		boolean changed = false;
		for (Rule r : rules) {
			if ((!r.enabled && !ignoreEnabled) || r.hide) continue;
			List<int[]> ms = find(r, sb.toString());
			if (ms.isEmpty()) continue;
			changed = true;
			for (int k = ms.size() - 1; k >= 0; k--) { // from the end, so earlier positions stay valid
				int s = ms.get(k)[0], e = ms.get(k)[1];
				if (!r.replace.isEmpty()) {
					Style first = mod(st.get(s), r);
					sb.replace(s, e, r.replace);
					for (int i = e - 1; i >= s; i--) st.remove(i);
					for (int i = 0; i < r.replace.length(); i++) st.add(s + i, first);
				} else {
					for (int i = s; i < e; i++) st.set(i, mod(st.get(i), r));
				}
			}
			if (!r.prefix.isEmpty()) {
				Style ps = mod(Style.EMPTY, r);
				sb.insert(0, r.prefix);
				for (int i = 0; i < r.prefix.length(); i++) st.add(0, ps);
			}
		}
		if (!changed) return msg;
		MutableComponent out = Component.empty();
		int i = 0, n = sb.length();
		while (i < n) {
			int j = i + 1;
			while (j < n && st.get(j).equals(st.get(i))) j++;
			out.append(Component.literal(sb.substring(i, j)).setStyle(st.get(i)));
			i = j;
		}
		return out;
	}

	// ---- storage

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("nexo_chatrules.json");
	}

	private static void load() {
		try {
			if (!Files.exists(file())) return;
			JsonObject o = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
			for (var e : o.getAsJsonArray("rules")) {
				JsonObject j = e.getAsJsonObject();
				Rule r = new Rule();
				r.name = j.get("name").getAsString();
				r.match = j.get("match").getAsString();
				r.replace = j.get("replace").getAsString();
				r.prefix = j.get("prefix").getAsString();
				r.regex = j.get("regex").getAsBoolean();
				r.enabled = j.get("enabled").getAsBoolean();
				r.bold = j.get("bold").getAsBoolean();
				r.italic = j.get("italic").getAsBoolean();
				r.underline = j.get("underline").getAsBoolean();
				r.hide = j.get("hide").getAsBoolean();
				r.color = j.get("color").getAsInt();
				if (RULES.size() < MAX_RULES) RULES.add(r);
			}
		} catch (Throwable t) {
			dev.hudedit.core.Log.warn("chat rules load: " + t);
		}
	}

	/** Re-reads the rules file (after an import). */
	public static void reloadFromDisk() {
		RULES.clear();
		load();
	}

	public static void save() {
		try {
			JsonArray arr = new JsonArray();
			for (Rule r : RULES) {
				JsonObject j = new JsonObject();
				j.addProperty("name", r.name);
				j.addProperty("match", r.match);
				j.addProperty("replace", r.replace);
				j.addProperty("prefix", r.prefix);
				j.addProperty("regex", r.regex);
				j.addProperty("enabled", r.enabled);
				j.addProperty("bold", r.bold);
				j.addProperty("italic", r.italic);
				j.addProperty("underline", r.underline);
				j.addProperty("hide", r.hide);
				j.addProperty("color", r.color);
				arr.add(j);
			}
			JsonObject o = new JsonObject();
			o.add("rules", arr);
			AtomicIO.writeString(file(), o.toString());
		} catch (Throwable t) {
			dev.hudedit.core.Log.warn("chat rules save: " + t);
		}
	}
}
