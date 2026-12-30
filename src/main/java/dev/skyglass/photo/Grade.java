package dev.skyglass.photo;

import java.util.stream.IntStream;

/** The light of a photo: a look (colours, contrast) and how bright it is. Only numbers, so it can be checked without the game. */
final class Grade {
	private Grade() {
	}

	static final String[] LOOKS = {"Natural", "Vivid", "Golden", "Frost", "Film", "Noir"};

	/** Saturation, contrast, warmth (red up, blue down), lifted blacks. */
	private static final float[][] HOW = {{1, 1, 0, 0}, {1.28f, 1.10f, 0.01f, 0}, {1.10f, 1.04f, 0.075f, 0.01f}, {0.94f, 1.05f, -0.075f, 0.01f}, {0.82f, 0.92f, 0.03f, 0.055f}, {0, 1.18f, 0, 0}};

	/** ARGB pixels, each on its own; {@code light}: -1 dark .. 1 bright, 0 as it was. The picture that comes in stays. */
	static int[] apply(int[] in, int w, int h, int look, float light) {
		float[] how = HOW[Math.max(0, Math.min(HOW.length - 1, look))];
		int[] out = new int[in.length];
		if (look == 0 && light == 0) {
			for (int i = 0; i < in.length; i++) out[i] = in[i] | 0xFF000000;
			return out;
		}
		float[] r = curve(how, light, how[2]), g = curve(how, light, how[2] * 0.15f), b = curve(how, light, -how[2]);
		float s = how[0];
		IntStream.range(0, h).parallel().forEach(y -> {
			for (int i = y * w, end = i + w; i < end; i++) {
				int c = in[i];
				float cr = r[c >> 16 & 255], cg = g[c >> 8 & 255], cb = b[c & 255], grey = 0.2126f * cr + 0.7152f * cg + 0.0722f * cb;
				out[i] = 0xFF000000 | to(grey + (cr - grey) * s) << 16 | to(grey + (cg - grey) * s) << 8 | to(grey + (cb - grey) * s);
			}
		});
		return out;
	}

	private static float[] curve(float[] how, float light, float warm) {
		float[] out = new float[256];
		float gamma = (float) Math.pow(2, -light * 0.9f); // brighter without burning out the white
		for (int i = 0; i < 256; i++) {
			float v = (float) Math.pow(i / 255f, gamma);
			v = (v - 0.5f) * how[1] + 0.5f + warm * (0.35f + 0.65f * v);
			out[i] = (how[3] + v * (1 - how[3])) * 255f;
		}
		return out;
	}

	private static int to(float v) {
		return v <= 0 ? 0 : v >= 255 ? 255 : (int) (v + 0.5f);
	}

	/** Smaller, each pixel the mean of the ones it stands for. */
	static int[] small(int[] in, int w, int h, int tw, int th) {
		if (tw >= w && th >= h) return in;
		int[] out = new int[tw * th];
		IntStream.range(0, th).parallel().forEach(y -> {
			int y0 = y * h / th, y1 = Math.max(y0 + 1, (y + 1) * h / th);
			for (int x = 0; x < tw; x++) {
				int x0 = x * w / tw, x1 = Math.max(x0 + 1, (x + 1) * w / tw), r = 0, g = 0, b = 0, n = (x1 - x0) * (y1 - y0);
				for (int yy = y0; yy < y1; yy++) for (int xx = x0; xx < x1; xx++) {
					int c = in[yy * w + xx];
					r += c >> 16 & 255;
					g += c >> 8 & 255;
					b += c & 255;
				}
				out[y * tw + x] = 0xFF000000 | r / n << 16 | g / n << 8 | b / n;
			}
		});
		return out;
	}
}
