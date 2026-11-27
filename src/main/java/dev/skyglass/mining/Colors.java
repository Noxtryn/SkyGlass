package dev.skyglass.mining;

/** Colour helpers of the ESPs: the border of a highlight is a little darker and stronger (more saturated) than its fill. */
public final class Colors {
	private Colors() {
	}

	public static int argb(int alpha, int rgb) {
		return (alpha << 24) | (rgb & 0xFFFFFF);
	}

	/** Darker and more saturated: the same hue, 20 % more saturation, 72 % of the brightness. */
	public static int border(int rgb) {
		float r = ((rgb >> 16) & 255) / 255f;
		float g = ((rgb >> 8) & 255) / 255f;
		float b = (rgb & 255) / 255f;
		float max = Math.max(r, Math.max(g, b));
		float min = Math.min(r, Math.min(g, b));
		float d = max - min;
		float h;
		if (d == 0) h = 0;
		else if (max == r) h = ((g - b) / d + 6) % 6;
		else if (max == g) h = (b - r) / d + 2;
		else h = (r - g) / d + 4;
		float s = max == 0 ? 0 : d / max;
		float v = max;
		s = Math.min(1f, s * 1.2f + 0.04f);
		v = v * 0.72f;
		float c = v * s;
		float x = c * (1 - Math.abs(h % 2 - 1));
		float m = v - c;
		float rr, gg, bb;
		int hi = (int) h;
		switch (hi) {
			case 0 -> { rr = c; gg = x; bb = 0; }
			case 1 -> { rr = x; gg = c; bb = 0; }
			case 2 -> { rr = 0; gg = c; bb = x; }
			case 3 -> { rr = 0; gg = x; bb = c; }
			case 4 -> { rr = x; gg = 0; bb = c; }
			default -> { rr = c; gg = 0; bb = x; }
		}
		int R = Math.round((rr + m) * 255);
		int G = Math.round((gg + m) * 255);
		int B = Math.round((bb + m) * 255);
		return (R << 16) | (G << 8) | B;
	}
}
