package dev.hudedit.gui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Geometry for the layout editor's helper lines, kept free of Minecraft types so it can be unit tested:
 * equal-spacing snap candidates and the live distances from the dragged widget to its neighbours.
 */
public final class EditorGuides {
	private EditorGuides() {
	}

	public record R(int x, int y, int w, int h) {
		int right() {
			return x + w;
		}

		int bottom() {
			return y + h;
		}
	}

	/** A line segment to draw: from (x1,y1) to (x2,y2), labelled with its length in pixels. */
	public record Seg(int x1, int y1, int x2, int y2, int len) {}

	/** A position the dragged widget can snap to on one axis, with the gaps that make it "equal spacing". */
	public record Cand(int pos, List<Seg> segs) {}

	private static int start(R r, boolean horizontal) {
		return horizontal ? r.x() : r.y();
	}

	private static int end(R r, boolean horizontal) {
		return horizontal ? r.right() : r.bottom();
	}

	private static int crossStart(R r, boolean horizontal) {
		return horizontal ? r.y() : r.x();
	}

	private static int crossEnd(R r, boolean horizontal) {
		return horizontal ? r.bottom() : r.right();
	}

	private static Seg seg(boolean horizontal, int from, int to, int cross) {
		return horizontal ? new Seg(from, cross, to, cross, to - from) : new Seg(cross, from, cross, to, to - from);
	}

	/**
	 * Snap positions that keep the gaps even: centred between the two neighbours, or leaving the same gap as an
	 * existing pair of widgets in the same row (horizontal) or column (vertical).
	 *
	 * @param v          where the dragged widget starts on this axis right now
	 * @param size       its size on this axis
	 * @param cross      where it starts on the other axis
	 * @param crossSize  its size on the other axis
	 * @param others     the widgets it can line up with (not the dragged ones)
	 */
	public static List<Cand> spacing(boolean horizontal, int v, int size, int cross, int crossSize, List<R> others) {
		List<R> row = new ArrayList<>();
		for (R o : others) {
			if (crossStart(o, horizontal) < cross + crossSize && crossEnd(o, horizontal) > cross) row.add(o);
		}
		List<Cand> out = new ArrayList<>();
		if (row.isEmpty()) return out;
		row.sort(Comparator.comparingInt(o -> start(o, horizontal)));
		int mid = cross + crossSize / 2;
		R left = null, right = null;
		for (R o : row) {
			if (end(o, horizontal) <= v && (left == null || end(o, horizontal) > end(left, horizontal))) left = o;
			if (start(o, horizontal) >= v + size && (right == null || start(o, horizontal) < start(right, horizontal))) right = o;
		}
		if (left != null && right != null) {
			int free = start(right, horizontal) - end(left, horizontal) - size;
			if (free >= 0) {
				int pos = end(left, horizontal) + free / 2;
				out.add(new Cand(pos, List.of(
					seg(horizontal, end(left, horizontal), pos, mid),
					seg(horizontal, pos + size, start(right, horizontal), mid))));
			}
		}
		// gaps that already exist between neighbouring widgets in this row
		List<Seg> gaps = new ArrayList<>();
		for (int i = 0; i + 1 < row.size() && gaps.size() < 6; i++) {
			R a = row.get(i), b = row.get(i + 1);
			int gap = start(b, horizontal) - end(a, horizontal);
			if (gap < 2) continue;
			int lo = Math.max(crossStart(a, horizontal), crossStart(b, horizontal));
			int hi = Math.min(crossEnd(a, horizontal), crossEnd(b, horizontal));
			int cc = hi > lo ? (lo + hi) / 2 : (crossStart(a, horizontal) + crossEnd(a, horizontal)) / 2;
			gaps.add(seg(horizontal, end(a, horizontal), start(b, horizontal), cc));
		}
		for (Seg g : gaps) {
			if (left != null) {
				int pos = end(left, horizontal) + g.len();
				out.add(new Cand(pos, List.of(seg(horizontal, end(left, horizontal), pos, mid), g)));
			}
			if (right != null) {
				int pos = start(right, horizontal) - g.len() - size;
				out.add(new Cand(pos, List.of(seg(horizontal, pos + size, start(right, horizontal), mid), g)));
			}
		}
		return out;
	}

	/** Distances from the dragged widget to the nearest widget (or the screen edge) on each of its four sides. */
	public static List<Seg> distances(R d, List<R> others, int screenW, int screenH) {
		List<Seg> out = new ArrayList<>();
		R l = null, r = null, u = null, dn = null;
		for (R o : others) {
			boolean vOverlap = o.y() < d.bottom() && o.bottom() > d.y();
			boolean hOverlap = o.x() < d.right() && o.right() > d.x();
			if (vOverlap && o.right() <= d.x() && (l == null || o.right() > l.right())) l = o;
			if (vOverlap && o.x() >= d.right() && (r == null || o.x() < r.x())) r = o;
			if (hOverlap && o.bottom() <= d.y() && (u == null || o.bottom() > u.bottom())) u = o;
			if (hOverlap && o.y() >= d.bottom() && (dn == null || o.y() < dn.y())) dn = o;
		}
		int cy = d.y() + d.h() / 2, cx = d.x() + d.w() / 2;
		int from = l != null ? l.right() : 0;
		if (d.x() - from > 0) out.add(new Seg(from, l != null ? overlapMid(d.y(), d.bottom(), l.y(), l.bottom()) : cy, d.x(), l != null ? overlapMid(d.y(), d.bottom(), l.y(), l.bottom()) : cy, d.x() - from));
		int to = r != null ? r.x() : screenW;
		if (to - d.right() > 0) out.add(new Seg(d.right(), r != null ? overlapMid(d.y(), d.bottom(), r.y(), r.bottom()) : cy, to, r != null ? overlapMid(d.y(), d.bottom(), r.y(), r.bottom()) : cy, to - d.right()));
		int top = u != null ? u.bottom() : 0;
		if (d.y() - top > 0) out.add(new Seg(u != null ? overlapMid(d.x(), d.right(), u.x(), u.right()) : cx, top, u != null ? overlapMid(d.x(), d.right(), u.x(), u.right()) : cx, d.y(), d.y() - top));
		int bot = dn != null ? dn.y() : screenH;
		if (bot - d.bottom() > 0) out.add(new Seg(dn != null ? overlapMid(d.x(), d.right(), dn.x(), dn.right()) : cx, d.bottom(), dn != null ? overlapMid(d.x(), d.right(), dn.x(), dn.right()) : cx, bot, bot - d.bottom()));
		return out;
	}

	private static int overlapMid(int a1, int a2, int b1, int b2) {
		return (Math.max(a1, b1) + Math.min(a2, b2)) / 2;
	}
}
