package dev.skyglass.board;

import java.util.regex.Pattern;

/** Only clean display strings. Tracking keys and server data stay untouched. */
final class BoardTypography {
	private BoardTypography() {}

	private static final Pattern ICONS = Pattern.compile("[\\p{So}\\p{Co}\\uFE0F\\u200D•]+");
	private static final Pattern SPACES = Pattern.compile(" {2,}");

	static String clean(String s) {
		return SPACES.matcher(ICONS.matcher(s).replaceAll(" ")).replaceAll(" ").strip();
	}

	static BoardLayout.Row clean(BoardLayout.Row r) {
		String label = r.kind() == BoardLayout.Kind.LOC ? r.b() : r.a();
		return new BoardLayout.Row(r.kind(), r.key(), clean(label), clean(r.b()), r.color(), r.frac(), r.num(), clean(r.gain()));
	}

	static final int GAP = 7;
	static final float HINT = 0.84f;

	record Columns(int label, int value, boolean below) {}

	static Columns fit(int width, int label, int hint, int value) {
		int available = Math.max(0, width - GAP);
		int right = Math.min(value, Math.max(available - label, available * 2 / 3));
		int left = Math.min(label, available - right);
		boolean below = hint > 0 && left + right + Math.ceil(hint * HINT) + GAP * 2 > width;
		return new Columns(left, right, below);
	}

	/** Keep the fewest columns that fit and find their shortest common height without reordering. */
	static int balance(int[] heights, int limit, int maxColumns, int pad, int under, int gap) {
		int count = count(heights, limit, pad, under, gap);
		if (count <= 1 || count > maxColumns) return limit;
		int low = 0, high = limit;
		while (low < high) {
			int mid = (low + high) / 2;
			if (count(heights, mid, pad, under, gap) <= count) high = mid;
			else low = mid + 1;
		}
		return high;
	}

	private static int count(int[] heights, int limit, int pad, int under, int gap) {
		int n = 1, y = pad;
		for (int i = 0; i < heights.length; i++) {
			if (i > 0) y += gap;
			if (i > 0 && y + heights[i] + pad > limit) {
				n++;
				y = under;
			}
			y += heights[i];
			if (y + pad > limit) return Integer.MAX_VALUE;
		}
		return n;
	}
}
