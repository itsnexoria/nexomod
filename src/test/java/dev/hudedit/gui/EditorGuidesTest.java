package dev.hudedit.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.hudedit.gui.EditorGuides.R;

class EditorGuidesTest {
	@Test
	void centresBetweenTwoNeighbours() {
		List<R> others = List.of(new R(0, 0, 50, 20), new R(250, 0, 50, 20));
		var c = EditorGuides.spacing(true, 120, 100, 0, 20, others);
		assertEquals(100, c.get(0).pos()); // gap 50..250 is 200 wide, 100 for the widget leaves 50 on both sides
		assertEquals(50, c.get(0).segs().get(0).len());
		assertEquals(50, c.get(0).segs().get(1).len());
	}

	@Test
	void copiesAnExistingGap() {
		List<R> others = List.of(new R(0, 0, 40, 20), new R(60, 0, 40, 20), new R(300, 0, 40, 20));
		var c = EditorGuides.spacing(true, 130, 50, 0, 20, others);
		assertTrue(c.stream().anyMatch(x -> x.pos() == 120), "20 px after the widget ending at 100");
	}

	@Test
	void ignoresWidgetsInOtherRows() {
		List<R> others = List.of(new R(0, 200, 50, 20), new R(250, 200, 50, 20));
		assertTrue(EditorGuides.spacing(true, 120, 100, 0, 20, others).isEmpty());
	}

	@Test
	void distancesReachTheScreenEdgeWhenAlone() {
		var d = EditorGuides.distances(new R(100, 80, 40, 20), List.of(), 400, 300);
		assertEquals(4, d.size());
		assertEquals(100, d.get(0).len());
		assertEquals(260, d.get(1).len());
		assertEquals(80, d.get(2).len());
		assertEquals(200, d.get(3).len());
	}

	@Test
	void distancesStopAtTheNearestNeighbour() {
		var d = EditorGuides.distances(new R(100, 80, 40, 20), List.of(new R(10, 70, 50, 40)), 400, 300);
		assertEquals(40, d.get(0).len()); // neighbour's right edge at 60, dragged starts at 100
	}
}
