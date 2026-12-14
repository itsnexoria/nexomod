package dev.hudedit.gui;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.JsonObject;

import dev.hudedit.core.Module;

/** Undo / redo for the layout editor: each step is the saved state (position, scale, settings) of every widget. */
final class EditorHistory {
	private static final int MAX = 60;
	private final Deque<Map<String, JsonObject>> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();

	static Map<String, JsonObject> snapshot(Collection<Module> targets) {
		Map<String, JsonObject> m = new LinkedHashMap<>();
		for (Module t : targets) {
			JsonObject o = new JsonObject();
			t.save(o);
			m.put(t.id, o);
		}
		return m;
	}

	private static void restore(Collection<Module> targets, Map<String, JsonObject> m) {
		for (Module t : targets) {
			JsonObject o = m.get(t.id);
			if (o != null) t.load(o);
		}
	}

	/** Records the current state as an undo step (call before changing something). */
	void remember(Collection<Module> targets) {
		commit(snapshot(targets));
	}

	/** Records an earlier state as an undo step. */
	void commit(Map<String, JsonObject> before) {
		undo.push(before);
		while (undo.size() > MAX) undo.removeLast();
		redo.clear();
	}

	/** @return text for the status line */
	String undo(Collection<Module> targets) {
		if (undo.isEmpty()) return "Nothing to undo";
		redo.push(snapshot(targets));
		restore(targets, undo.pop());
		return "Undo";
	}

	String redo(Collection<Module> targets) {
		if (redo.isEmpty()) return "Nothing to redo";
		undo.push(snapshot(targets));
		restore(targets, redo.pop());
		return "Redo";
	}
}
