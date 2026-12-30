package dev.skyglass.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.look.Easel;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** SkyGlass 7, phase 3: one movement for windows and cards. */
class FlowTest {
	private static int effects;
	private static String theme;

	@BeforeAll static void game() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		effects = GlassConfig.get().effects;
		theme = GlassConfig.get().theme;
		GlassConfig.get().theme = "glassy";
	}

	@AfterAll static void back() {
		GlassConfig.get().effects = effects;
		GlassConfig.get().theme = theme;
		Easel.leave();
	}

	@Test void itOnlyGoesForwardAndEndsStill() {
		float was = Flow.in(0);
		assertEquals(0f, was, 0.001f);
		for (int t = 1; t <= Flow.MS; t++) {
			float p = Flow.in(t);
			assertTrue(p >= was && p <= 1f, t + ": " + p);
			was = p;
		}
		assertTrue(1f - Flow.in(Flow.MS - 1) < 0.01f, "no jump at the end");
		assertEquals(1f, Flow.in(Long.MAX_VALUE));
		assertEquals(1f, Flow.in(-5), "the clock was set back");
	}

	@Test void aCardComesFromItsOwnSideAndNothingStaysBehind() throws Exception {
		GlassConfig.get().effects = 1;
		Easel e = Easel.of(480, 270);
		for (float[] at : new float[][] {{6, -1, 0}, {380, 1, 0}, {190, 0, -1}}) {
			e.pose().pushMatrix();
			Flow.card(e, 10, at[0], 100, 94, 60, 480);
			var p = e.pose().transformPosition(at[0] + 47, 130, new org.joml.Vector2f());
			assertEquals(at[1], Math.signum(Math.round(p.x - at[0] - 47)), "sideways");
			assertEquals(at[2], Math.signum(Math.round(p.y - 130)), "from above");
			e.pose().popMatrix();
		}
		GlassConfig.get().effects = 0;
		assertTrue(!Flow.begin(e, 10L), "with Effects off it is there");
		GlassConfig.get().effects = 1;
		assertTrue(!Flow.begin(e, Flow.MS));
		boolean b = Flow.begin(e, 10L);
		assertTrue(b);
		Flow.end(e, b);
		var p = e.pose().transformPosition(5, 5, new org.joml.Vector2f());
		assertEquals(5f, p.x, 0.001f);
	}

	@Test void onlyWindowsOfItsOwn() {
		assertTrue(!Flow.own(null));
	}
}
