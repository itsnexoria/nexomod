package dev.hudedit.modules;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import dev.hudedit.core.Safe;
import dev.hudedit.core.TextHud;

/** Shows which widgets cost the most frame time, plus any that crashed. */
public final class PerfHud {
	public static TextHud create() {
		return new TextHud("perf", "Performance meter", "Frame-time cost per widget (microseconds), crashed widgets.",
			dev.hudedit.core.HudModule.Anchor.TL, 4, 120, false, "perf: ...", mc -> {
				List<Map.Entry<String, Float>> l = new ArrayList<>(Safe.costs().entrySet());
				l.sort((a, b) -> Float.compare(b.getValue(), a.getValue()));
				List<String> out = new ArrayList<>();
				float total = 0f;
				for (var e : l) total += e.getValue();
				out.add("HUD cost: " + dev.hudedit.core.Fmt.f0(total) + " us");
				for (int i = 0; i < Math.min(5, l.size()); i++) {
					out.add(" " + l.get(i).getKey() + " " + dev.hudedit.core.Fmt.f0(l.get(i).getValue()));
				}
				for (var e : Safe.ERRORS.entrySet()) out.add("§c! " + e.getKey() + " crashed");
				return out;
			});
	}

	private PerfHud() {}
}
