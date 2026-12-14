package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import dev.hudedit.core.Modules;
import dev.hudedit.core.TextHud;

/** Notes / to-do list on screen. /note add|done|del|clear. */
public final class Notes extends TextHud {
	public static final List<String> ITEMS = new ArrayList<>();

	public Notes() {
		super("notes", "Notes / to-do", "/nexo note add <text>, /nexo note done <n>, /nexo note del <n>.", Anchor.TL, 4, 220, false,
			"[ ] your note", mc -> {
				List<String> out = new ArrayList<>();
				for (int i = 0; i < ITEMS.size(); i++) {
					String s = ITEMS.get(i);
					out.add(s.startsWith("x ") ? "§7§m" + (i + 1) + ". " + s.substring(2) : (i + 1) + ". " + s);
				}
				return out;
			});
	}

	public static void add(String text) {
		ITEMS.add(text);
		Modules.byId("notes").setEnabled(true);
	}

	public static boolean done(int n) {
		if (n < 1 || n > ITEMS.size()) return false;
		String s = ITEMS.get(n - 1);
		ITEMS.set(n - 1, s.startsWith("x ") ? s.substring(2) : "x " + s);
		return true;
	}

	public static boolean del(int n) {
		if (n < 1 || n > ITEMS.size()) return false;
		ITEMS.remove(n - 1);
		return true;
	}

	@Override
	public void load(JsonObject o) {
		super.load(o);
		if (o.has("items")) {
			ITEMS.clear();
			for (var e : o.getAsJsonArray("items")) ITEMS.add(e.getAsString());
		}
	}

	@Override
	public void save(JsonObject o) {
		super.save(o);
		JsonArray a = new JsonArray();
		for (String s : ITEMS) a.add(s);
		o.add("items", a);
	}
}
