package dev.skyglass.events;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 3.2, Diana: the block the spade's trail points at, from the first few particles of the trail. */
class SpadeCurveTest {
	/** The particles the game would send for a burrow on a block, seen from an eye with a look. */
	private static List<double[]> trail(double[] eye, float yaw, float pitch, int bx, int by, int bz, int count) {
		double[] look = SpadeCurve.look(yaw, pitch);
		double[] p0 = {eye[0] + look[0], eye[1] + look[1], eye[2] + look[2]};
		SpadeCurve c = new SpadeCurve(p0, look);
		double ex = bx + 0.5, ey = by + 1, ez = bz + 0.5, n = c.steps(ex, ey, ez);
		List<double[]> out = new ArrayList<>();
		for (int i = 0; i < count && i <= n; i++) {
			double[] q = new double[3];
			c.point(i / n, ex, ey, ez, q);
			out.add(new double[] {(float) q[0], (float) q[1], (float) q[2]}); // the server sends floats
		}
		return out;
	}

	private static SpadeCurve.Result solve(double[] eye, float yaw, float pitch, List<double[]> pts) {
		return new SpadeCurve(pts.get(0), SpadeCurve.look(yaw, pitch)).solve(pts, (x, y, z) -> true);
	}

	@Test
	void findsTheBlockFromAFewParticles() {
		double[] eye = {-12.3, 72.62, 40.7};
		int[][] burrows = {{-150, 71, 120}, {60, 68, -90}, {-20, 80, 45}, {140, 90, 30}, {-240, 60, -180}};
		float[][] looks = {{35f, -10f}, {-120f, 20f}, {170f, 0f}, {-60f, -45f}, {90f, 60f}};
		for (int[] b : burrows) {
			for (float[] l : looks) {
				for (int count : new int[] {3, 5, 9}) {
					List<double[]> pts = trail(eye, l[0], l[1], b[0], b[1], b[2], count);
					SpadeCurve.Result r = solve(eye, l[0], l[1], pts);
					String what = b[0] + " " + b[1] + " " + b[2] + " with " + pts.size() + " particles, look " + l[0] + " " + l[1];
					assertNotNull(r, what);
					assertEquals(b[0], r.x(), what);
					assertEquals(b[1], r.y(), what);
					assertEquals(b[2], r.z(), what);
					assertTrue(r.exact(), what + ": error " + r.error());
				}
			}
		}
	}

	@Test
	void prefersABlockABurrowCanBeOn() {
		double[] eye = {0, 70.62, 0};
		List<double[]> pts = trail(eye, 20f, 5f, -80, 70, 60, 6);
		// the right block is allowed: it wins
		SpadeCurve.Result r = new SpadeCurve(pts.get(0), SpadeCurve.look(20f, 5f)).solve(pts, (x, y, z) -> y == 70);
		assertEquals(-80, r.x());
		assertEquals(60, r.z());
		// the right block is said to be impossible: it still wins, as only it fits the trail exactly
		SpadeCurve.Result forced = new SpadeCurve(pts.get(0), SpadeCurve.look(20f, 5f)).solve(pts, (x, y, z) -> y != 70);
		assertEquals(70, forced.y());
		assertTrue(forced.exact());
	}

	@Test
	void tooLittleIsNoAnswer() {
		List<double[]> one = List.of(new double[] {1, 2, 3});
		assertNull(new SpadeCurve(one.get(0), SpadeCurve.look(0, 0)).solve(one, (x, y, z) -> true));
	}

	@Test
	void theLook() {
		double[] south = SpadeCurve.look(0, 0);
		assertEquals(0, south[0], 1e-9);
		assertEquals(1, south[2], 1e-9);
		double[] up = SpadeCurve.look(0, -90);
		assertEquals(1, up[1], 1e-9);
	}
    @Test void oppositeHubEdgesBeyondOldStepLimit() {
        double[] eye = {-270, 75.62, 150};
        int x = 143, y = 75, z = -128;
        assertTrue(DianaHubTerrain.inside(x,y,z));
        List<double[]> pts = trail(eye, 35f, -10f, x,y,z,9);
        var r = new SpadeCurve(pts.get(0), SpadeCurve.look(35f,-10f)).solve(pts, DianaHubTerrain::inside);
        assertNotNull(r);
        assertEquals(x,r.x()); assertEquals(y,r.y()); assertEquals(z,r.z()); assertTrue(r.exact());
    }
}
