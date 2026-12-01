package dev.skyglass.events;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class DianaEspTest {
	private static DianaEsp.Point project(double x, double y, double z) {
		return DianaEsp.project(x, y, z, 90, 800, 450, 70);
	}

	@Test void sameDirectionProjectsIdenticallyAtAnyDistance() {
		var near = project(10, 5, 30);
		var far = project(1000, 500, 3000);
		assertFalse(far.edge());
		assertEquals(near.x(), far.x(), 0.0001);
		assertEquals(near.y(), far.y(), 0.0001);
	}

	@Test void outsideRightAndLeftHaveVisibleDirectionalLabels() {
		var right = project(500, 0, 10);
		var left = project(-500, 0, 10);
		assertTrue(right.edge()); assertTrue(left.edge());
		assertEquals("→", right.arrow()); assertEquals("←", left.arrow());
		assertEquals(730.0, right.x(), 0.0001);
		assertEquals(70.0, left.x(), 0.0001);
	}

	@Test void directlyBehindRemainsVisibleAtBottom() {
		var p = project(0, 0, -500);
		assertTrue(p.edge());
		assertEquals("↓", p.arrow());
		assertEquals(436.0, p.y(), 0.0001);
	}

	@Test void targetAboveStaysOnScreen() {
		var p = project(0, 300, 5);
		assertTrue(p.edge());
		assertEquals("↑", p.arrow());
		assertEquals(14.0, p.y(), 0.0001);
	}

	@Test void overlappingLabelsUseDifferentRows() {
		assertEquals(100, DianaEsp.freeY(100, 100, 100, 450, List.of()));
		assertEquals(114, DianaEsp.freeY(100, 100, 100, 450, List.of(new int[] {98,98,202,110})));
		assertEquals(100, DianaEsp.freeY(300, 100, 100, 450, List.of(new int[] {98,98,202,110})));
	}
}
