package dev.skyglass.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class ClearSkyTest {
	/** The far land only melts into the sky while the fog has the colour of the sky's foot. */
	@Test
	void theFogHasTheColourOfTheSkysFoot() throws Exception {
		String shader;
		try (var in = ClearSky.class.getResourceAsStream("/assets/skyglass/shaders/core/clear_sky.fsh")) {
			shader = new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
		var m = Pattern.compile("FOOT = vec3\\(([\\d.]+), ([\\d.]+), ([\\d.]+)\\)").matcher(shader);
		for (int depth = 0; depth < ClearSky.HORIZON.length; depth++) {
			assertTrue(m.find());
			int c = 0;
			for (int i = 1; i <= 3; i++) c = c << 8 | Math.round(Float.parseFloat(m.group(i)) * 255);
			assertEquals(Integer.toHexString(ClearSky.HORIZON[depth]), Integer.toHexString(c));
		}
	}

	/** Twelve triangles that close around you: every corner is one of the box's, and together they cover its six sides. */
	@Test
	void theBoxIsClosed() {
		var b = ClearSky.box(100).asFloatBuffer();
		assertEquals(36 * 3, b.remaining());
		double area = 0;
		for (int t = 0; t < 12; t++) {
			float[] p = new float[9];
			b.get(p);
			for (float v : p) assertEquals(100, Math.abs(v));
			float ax = p[3] - p[0], ay = p[4] - p[1], az = p[5] - p[2], bx = p[6] - p[0], by = p[7] - p[1], bz = p[8] - p[2];
			area += Math.sqrt(Math.pow(ay * bz - az * by, 2) + Math.pow(az * bx - ax * bz, 2) + Math.pow(ax * by - ay * bx, 2)) / 2;
		}
		assertEquals(6 * 200 * 200, area, 1);
	}
}
