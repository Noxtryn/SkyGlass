package dev.skyglass.ui;

/**
 * The clickable places of one frame (filled while drawing, asked on a click). The last one added wins, so what is drawn on top
 * (an open menu, a dialog) takes the click. Arrays are kept between frames: nothing is allocated per frame.
 */
public final class Hits {
	private int[] box = new int[4 * 128];
	private int[] kinds = new int[128], idx = new int[128];
	private Object[] refs = new Object[128];
	private int n;
	/** While true nothing that is drawn can be pressed (a page on its way in or out). */
	public boolean asleep;

	public void clear() {
		java.util.Arrays.fill(refs, 0, n, null);
		n = 0;
	}

	public void add(int x, int y, int w, int h, int kind, int index, Object ref) {
		if (asleep || w <= 0 || h <= 0) return;
		if (n == kinds.length) {
			int m = n * 2;
			box = java.util.Arrays.copyOf(box, m * 4);
			kinds = java.util.Arrays.copyOf(kinds, m);
			idx = java.util.Arrays.copyOf(idx, m);
			refs = java.util.Arrays.copyOf(refs, m);
		}
		box[n * 4] = x;
		box[n * 4 + 1] = y;
		box[n * 4 + 2] = w;
		box[n * 4 + 3] = h;
		kinds[n] = kind;
		idx[n] = index;
		refs[n] = ref;
		n++;
	}

	/** The hit under the point, or -1. */
	public int find(double mx, double my) {
		for (int i = n - 1; i >= 0; i--) {
			int x = box[i * 4], y = box[i * 4 + 1];
			if (mx >= x && my >= y && mx < x + box[i * 4 + 2] && my < y + box[i * 4 + 3]) return i;
		}
		return -1;
	}

	public int kind(int i) {
		return kinds[i];
	}

	public int index(int i) {
		return idx[i];
	}

	public Object ref(int i) {
		return refs[i];
	}

	public int x(int i) {
		return box[i * 4];
	}

	public int y(int i) {
		return box[i * 4 + 1];
	}

	public int w(int i) {
		return box[i * 4 + 2];
	}

	public int h(int i) {
		return box[i * 4 + 3];
	}
}
