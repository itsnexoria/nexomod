package dev.hudedit.gui;

import java.util.List;
import java.util.function.Function;

import dev.hudedit.core.HudModule.Rect;
import dev.hudedit.core.Module;

/** Align / distribute for the layout editor. Modes 0-5 align (left, right, top, bottom, centre across, centre down), 6 / 7 space evenly across / down. */
final class AlignTool {
	private AlignTool() {
	}

	interface Mover {
		void moveTo(Module m, int x, int y);
	}

	static boolean needsThree(int mode) {
		return mode >= 6;
	}

	/**
	 * @param l       the widgets (3 or more for the spacing modes; a single widget aligns to the screen)
	 * @return status text
	 */
	static String apply(int mode, List<Module> l, Function<Module, Rect> rect, Mover mover, int width, int height) {
		boolean horiz = mode == 6;
		if (mode >= 6) {
			l.sort((a, b) -> horiz ? rect.apply(a).x() - rect.apply(b).x() : rect.apply(a).y() - rect.apply(b).y());
			Rect first = rect.apply(l.get(0)), last = rect.apply(l.get(l.size() - 1));
			int total = 0;
			for (Module m : l) total += horiz ? rect.apply(m).w() : rect.apply(m).h();
			int span = horiz ? last.x() + last.w() - first.x() : last.y() + last.h() - first.y();
			int gap = (span - total) / (l.size() - 1);
			int pos = horiz ? first.x() : first.y();
			for (Module m : l) {
				Rect r = rect.apply(m);
				if (horiz) mover.moveTo(m, pos, r.y()); else mover.moveTo(m, r.x(), pos);
				pos += (horiz ? r.w() : r.h()) + gap;
			}
			return "Spaced evenly";
		}
		int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = 0, maxY = 0;
		for (Module m : l) {
			Rect r = rect.apply(m);
			minX = Math.min(minX, r.x());
			minY = Math.min(minY, r.y());
			maxX = Math.max(maxX, r.x() + r.w());
			maxY = Math.max(maxY, r.y() + r.h());
		}
		if (l.size() == 1) {
			minX = minY = 0;
			maxX = width;
			maxY = height;
		}
		for (Module m : l) {
			Rect r = rect.apply(m);
			switch (mode) {
				case 0 -> mover.moveTo(m, minX, r.y());
				case 1 -> mover.moveTo(m, maxX - r.w(), r.y());
				case 2 -> mover.moveTo(m, r.x(), minY);
				case 3 -> mover.moveTo(m, r.x(), maxY - r.h());
				case 4 -> mover.moveTo(m, (minX + maxX - r.w()) / 2, r.y());
				default -> mover.moveTo(m, r.x(), (minY + maxY - r.h()) / 2);
			}
		}
		return "Aligned " + l.size();
	}
}
