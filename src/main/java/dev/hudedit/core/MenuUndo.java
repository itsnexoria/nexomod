package dev.hudedit.core;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.JsonObject;

/**
 * Undo / redo for changes made in the menu (switches, sliders, choices, colours). Every change is recorded as the state of all
 * modules before it; Ctrl+Z puts that state back. Layout edits have their own undo in the HUD editor.
 */
public final class MenuUndo {
	private static final int MAX = 40;
	private static final ArrayDeque<Map<String, JsonObject>> UNDO = new ArrayDeque<>();
	private static final ArrayDeque<Map<String, JsonObject>> REDO = new ArrayDeque<>();
	private static Map<String, JsonObject> pre;

	private MenuUndo() {
	}

	static Map<String, JsonObject> capture() {
		Map<String, JsonObject> m = new LinkedHashMap<>();
		for (Module mod : Modules.ALL) {
			JsonObject o = new JsonObject();
			mod.save(o);
			m.put(mod.id, o);
		}
		return m;
	}

	/** Call before a click or key press that may change something. */
	public static void begin() {
		pre = capture();
	}

	/** Call when that click / key press is finished: keeps the old state only if something really changed. */
	public static void end() {
		if (pre == null) return;
		if (!pre.equals(capture())) {
			UNDO.push(pre);
			while (UNDO.size() > MAX) UNDO.removeLast();
			REDO.clear();
		}
		pre = null;
	}

	public static boolean canUndo() {
		return !UNDO.isEmpty();
	}

	public static boolean canRedo() {
		return !REDO.isEmpty();
	}

	/** @return true when something was put back */
	public static boolean undo() {
		if (UNDO.isEmpty()) return false;
		REDO.push(capture());
		restore(UNDO.pop());
		return true;
	}

	public static boolean redo() {
		if (REDO.isEmpty()) return false;
		UNDO.push(capture());
		restore(REDO.pop());
		return true;
	}

	private static void restore(Map<String, JsonObject> state) {
		pre = null;
		for (Module m : Modules.ALL) {
			JsonObject o = state.get(m.id);
			if (o == null) continue;
			boolean was = m.enabled;
			m.load(o);
			boolean want = m.enabled;
			if (was != want) { // go through setEnabled so onEnable / onDisable run
				m.enabled = was;
				m.setEnabled(want);
			}
		}
		Modules.save();
	}
}
