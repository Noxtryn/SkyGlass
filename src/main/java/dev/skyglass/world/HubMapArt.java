package dev.skyglass.world;

import dev.skyglass.util.PictureFile;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** Lays a picture over a board of frames: how it fits, and in which sizes it is needed (6.4). Pure, tested. */
final class HubMapArt {
	private HubMapArt() {
	}

	static final int FILL = 0, WHOLE = 1, STRETCH = 2;
	/** The most pixels a frame gets, the least, and the longest side of it all (of the graphics card's memory: 16 MB at most). */
	private static final int MOST = 256, LEAST = 16, LONGEST = 2048;

	/**
	 * Which part of a picture is taken and where it goes, as {taken x, y, w, h, placed x, y, w, h}.
	 * Fill takes the middle of the picture in the board's shape, whole leaves the wall free at two sides, stretch bends it.
	 */
	static int[] fit(int pw, int ph, int w, int h, int how) {
		double wide = pw / (double) ph, board = w / (double) h;
		if (how == FILL) {
			int tw = wide > board ? Math.max(1, (int) Math.round(ph * board)) : pw, th = wide > board ? ph : Math.max(1, (int) Math.round(pw / board));
			return new int[] {(pw - tw) / 2, (ph - th) / 2, tw, th, 0, 0, w, h};
		}
		if (how == WHOLE) {
			int iw = wide > board ? w : Math.max(1, (int) Math.round(h * wide)), ih = wide > board ? Math.max(1, (int) Math.round(w / wide)) : h;
			return new int[] {0, 0, pw, ph, (w - iw) / 2, (h - ih) / 2, iw, ih};
		}
		return new int[] {0, 0, pw, ph, 0, 0, w, h};
	}

	/** The picture as it hangs, w x h pixels; what it leaves free stays see-through. */
	static BufferedImage lay(BufferedImage picture, int w, int h, int how) {
		int[] f = fit(picture.getWidth(), picture.getHeight(), w, h, how);
		BufferedImage part = PictureFile.scaled(picture, new Rectangle(f[0], f[1], f[2], f[3]), f[6], f[7]);
		if (f[6] == w && f[7] == h) return part;
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.drawImage(part, f[4], f[5], null);
		g.dispose();
		return out;
	}

	/** Pixels per frame of the sharpest size: as many as the picture has to give, a power of two. */
	static int sharpest(int pw, int ph, int cols, int rows, int how) {
		int[] f = fit(pw, ph, cols * MOST, rows * MOST, how);
		double has = Math.max(f[2] / (f[6] / (double) MOST), f[3] / (f[7] / (double) MOST));
		int s = LEAST;
		while (s < MOST && s < has && Math.max(cols, rows) * s * 2 <= LONGEST) s *= 2;
		return s;
	}

	/** The picture in all sizes, each half as big as the one before it; the last has about 16 pixels per frame. */
	static List<BufferedImage> sizes(BufferedImage picture, int cols, int rows, int how) {
		List<BufferedImage> out = new ArrayList<>();
		int s = sharpest(picture.getWidth(), picture.getHeight(), cols, rows, how);
		BufferedImage now = lay(picture, cols * s, rows * s, how);
		out.add(now);
		while (s > LEAST) {
			s /= 2;
			now = PictureFile.scaled(now, new Rectangle(0, 0, now.getWidth(), now.getHeight()), cols * s, rows * s);
			out.add(now);
		}
		return out;
	}

	/** Which size to draw when a frame is so many pixels tall on the screen (0 is the sharpest): never much coarser than the screen. */
	static int size(int sharpest, int count, double onScreen) {
		int at = 0;
		for (int s = sharpest / 2; at < count - 1 && s >= onScreen * 0.8; s /= 2) at++;
		return at;
	}
}
