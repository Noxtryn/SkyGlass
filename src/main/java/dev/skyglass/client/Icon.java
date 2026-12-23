package dev.skyglass.client;

import dev.skyglass.gui.Glass;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The menus' small signs, drawn as fine lines in a field of 24 x 24: sharp at every GUI scale, one hand for all of them. Each number row is a line
 * through its points; a row that starts with {@link #O} is an arc {@code O, x, y, radius, from, to} in degrees.
 */
public enum Icon {
	PLAY(new float[] {8, 5, 19, 12, 8, 19, 8, 5}),
	PERSON(new float[] {-1, 12, 8, 4, 0, 360}, new float[] {-1, 12, 21, 7.5f, 180, 360}),
	PEOPLE(new float[] {-1, 9, 8.5f, 3.6f, 0, 360}, new float[] {-1, 9, 20.5f, 6.8f, 180, 360}, new float[] {-1, 16, 8.5f, 3.6f, -80, 80}, new float[] {-1, 15.5f, 20.5f, 6.8f, 290, 360}),
	GEM(new float[] {6, 4, 18, 4, 22, 9.5f, 12, 21, 2, 9.5f, 6, 4}, new float[] {2, 9.5f, 22, 9.5f}, new float[] {8.5f, 9.5f, 12, 21, 15.5f, 9.5f, 12, 4, 8.5f, 9.5f}),
	SLIDERS(new float[] {3, 7, 11, 7}, new float[] {17, 7, 21, 7}, new float[] {-1, 14, 7, 2.8f, 0, 360}, new float[] {3, 17, 7, 17}, new float[] {13, 17, 21, 17}, new float[] {-1, 10, 17, 2.8f, 0, 360}),
	GRID(new float[] {4, 4, 10, 4, 10, 10, 4, 10, 4, 4}, new float[] {14, 4, 20, 4, 20, 10, 14, 10, 14, 4}, new float[] {4, 14, 10, 14, 10, 20, 4, 20, 4, 14}, new float[] {17, 14, 17, 20}, new float[] {14, 17, 20, 17}),
	REALM(new float[] {3, 20, 21, 20}, new float[] {5, 20, 5, 9, 8, 12, 12, 5, 16, 12, 19, 9, 19, 20}),
	POWER(new float[] {12, 3, 12, 11}, new float[] {-1, 12, 13, 8, -52, 232}),
	SHIELD(new float[] {12, 3, 20, 6, 20, 12, 17.5f, 17, 12, 21, 6.5f, 17, 4, 12, 4, 6, 12, 3}, new float[] {8.5f, 12, 11, 14.5f, 15.5f, 9.5f}),
	SUN(new float[] {-1, 12, 12, 4, 0, 360}, new float[] {12, 2.5f, 12, 5}, new float[] {12, 19, 12, 21.5f}, new float[] {2.5f, 12, 5, 12}, new float[] {19, 12, 21.5f, 12},
			new float[] {5.3f, 5.3f, 7, 7}, new float[] {17, 17, 18.7f, 18.7f}, new float[] {18.7f, 5.3f, 17, 7}, new float[] {7, 17, 5.3f, 18.7f}),
	MOON(new float[] {-1, 12, 12, 8.5f, 12, 258}, new float[] {-1, 16.6f, 7.4f, 7.4f, 58, 212}),
	GLOBE(new float[] {-1, 12, 12, 9, 0, 360}, new float[] {3, 12, 21, 12}, new float[] {12, 3, 15, 6.5f, 16.2f, 12, 15, 17.5f, 12, 21, 9, 17.5f, 7.8f, 12, 9, 6.5f, 12, 3}),
	ACCESS(new float[] {-1, 12, 12, 9.5f, 0, 360}, new float[] {-1, 12, 7.2f, 0.9f, 0, 360}, new float[] {7, 10.2f, 12, 11.3f, 17, 10.2f}, new float[] {12, 11.3f, 12, 14, 9.2f, 18.3f}, new float[] {12, 14, 14.8f, 18.3f}),
	EYE(new float[] {2, 12, 6, 7.5f, 12, 5.5f, 18, 7.5f, 22, 12, 18, 16.5f, 12, 18.5f, 6, 16.5f, 2, 12}, new float[] {-1, 12, 12, 3, 0, 360}),
	PLUS(new float[] {12, 5, 12, 19}, new float[] {5, 12, 19, 12}),
	CLOSE(new float[] {6, 6, 18, 18}, new float[] {18, 6, 6, 18}),
	TROPHY(new float[] {7, 4, 17, 4, 17, 9, 15, 13, 12, 14.5f, 9, 13, 7, 9, 7, 4}, new float[] {12, 14.5f, 12, 20}, new float[] {8, 20, 16, 20}, new float[] {7, 6, 3.5f, 6, 4, 9.5f, 7.6f, 11}, new float[] {17, 6, 20.5f, 6, 20, 9.5f, 16.4f, 11}),
	CHART(new float[] {4, 20, 20, 20}, new float[] {7, 16, 7, 11}, new float[] {12, 16, 12, 5}, new float[] {17, 16, 17, 8}),
	LAYERS(new float[] {12, 3, 21, 8, 12, 13, 3, 8, 12, 3}, new float[] {3, 12, 12, 17, 21, 12}, new float[] {3, 16, 12, 21, 21, 16}),
	DOOR(new float[] {14, 4, 5, 4, 5, 20, 14, 20}, new float[] {10, 12, 21, 12}, new float[] {17, 8, 21, 12, 17, 16});

	/** Marks an arc. */
	static final float O = -1;
	private final float[][] lines;

	Icon(float[]... parts) {
		lines = new float[parts.length][];
		for (int i = 0; i < parts.length; i++) {
			float[] p = parts[i];
			if (p[0] != O) {
				lines[i] = p;
				continue;
			}
			int n = Math.max(4, Math.round(Math.abs(p[5] - p[4]) / 15));
			float[] out = new float[(n + 1) * 2];
			for (int k = 0; k <= n; k++) {
				double a = Math.toRadians(p[4] + (p[5] - p[4]) * k / n);
				// "power" opens at the top, everything else is counted from the right, downwards
				out[2 * k] = p[1] + (float) Math.cos(a) * p[3];
				out[2 * k + 1] = p[2] + (float) Math.sin(a) * p[3];
			}
			lines[i] = out;
		}
	}

	/** The sign with its top left corner at (x, y), {@code size} GUI pixels wide. */
	public void draw(GuiGraphicsExtractor g, float x, float y, float size, int argb) {
		if (argb >>> 24 == 0) return;
		float k = size / 24f, t = Math.max(Glass.hp() * 1.4f, 1.9f * k);
		Glass.begin();
		try {
			for (float[] l : lines) for (int i = 0; i + 3 < l.length; i += 2) Glass.line(g, x + l[i] * k, y + l[i + 1] * k, x + l[i + 2] * k, y + l[i + 3] * k, t, argb);
		} finally {
			Glass.end(g);
		}
	}
}
