package dev.skyglass.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Big pictures made of framed maps: which frames hang side by side on one wall (6.4, for the map in the Hub). Pure, tested. */
public final class MapBoards {
	private MapBoards() {
	}

	/** A frame with a map in it: the side it looks to, and its block. */
	public record Frame(Direction facing, BlockPos pos) {
	}

	/**
	 * Frames side by side on one wall, as somebody standing in front of them sees it: {@code along} is where it begins at the left (it
	 * counts to the viewer's right), {@code y} its lowest row, {@code plane} how far out the wall is.
	 */
	public record Board(Direction facing, int plane, int along, int y, int cols, int rows) {
		public int area() {
			return cols * rows;
		}

		/** The column (from the left) and the row (from the top) of a block, or -1 when it is not on this board. */
		public int col(Direction side, BlockPos pos) {
			if (side != facing || MapBoards.plane(side, pos) != plane) return -1;
			int c = MapBoards.along(side, pos) - along;
			return c >= 0 && c < cols && row(pos) >= 0 ? c : -1;
		}

		public int row(BlockPos pos) {
			int r = y + rows - 1 - pos.getY();
			return r >= 0 && r < rows ? r : -1;
		}

		/** Both on one wall and touching: two halves of one board of which not all was in sight. */
		boolean touches(Board o) {
			return o.facing == facing && o.plane == plane && o.along <= along + cols && along <= o.along + o.cols && o.y <= y + rows && y <= o.y + o.rows;
		}

		Board with(Board o) {
			int a = Math.min(along, o.along), b = Math.min(y, o.y);
			return new Board(facing, plane, a, b, Math.max(along + cols, o.along + o.cols) - a, Math.max(y + rows, o.y + o.rows) - b);
		}

		/** Its middle in the world: x, y, z. */
		double[] middle() {
			Direction right = facing.getCounterClockWise();
			double a = along + (cols - 1) / 2.0;
			return new double[] {right.getStepX() * a + facing.getStepX() * plane + 0.5, y + rows / 2.0, right.getStepZ() * a + facing.getStepZ() * plane + 0.5};
		}

		/** As the config keeps it. */
		public String key() {
			return facing.name().toLowerCase(Locale.ROOT) + ":" + plane + ":" + along + ":" + y + ":" + cols + ":" + rows;
		}
	}

	/** A board as the config kept it, or null. */
	public static Board parse(String key) {
		String[] p = key == null ? new String[0] : key.split(":");
		if (p.length != 6) return null;
		try {
			Direction d = Direction.valueOf(p[0].toUpperCase(Locale.ROOT));
			int cols = Integer.parseInt(p[4]), rows = Integer.parseInt(p[5]);
			if (d.getAxis() == Direction.Axis.Y || cols < 1 || rows < 1 || cols > 64 || rows > 64) return null;
			return new Board(d, Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]), cols, rows);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	/** How far to the right a block lies for somebody who looks at that side of the wall. */
	static int along(Direction facing, BlockPos p) {
		Direction right = facing.getCounterClockWise();
		return p.getX() * right.getStepX() + p.getZ() * right.getStepZ();
	}

	/** How far out a block lies on the side it looks to. */
	static int plane(Direction facing, BlockPos p) {
		return p.getX() * facing.getStepX() + p.getZ() * facing.getStepZ();
	}

	private record Spot(Direction facing, int plane, int along, int y) {
	}

	/** The boards these frames make, the biggest first. Frames on the floor or the ceiling are none. */
	public static List<Board> find(Collection<Frame> frames) {
		Map<Spot, Boolean> free = new HashMap<>();
		for (Frame f : frames) if (f.facing().getAxis() != Direction.Axis.Y) free.put(new Spot(f.facing(), plane(f.facing(), f.pos()), along(f.facing(), f.pos()), f.pos().getY()), true);
		List<Board> out = new ArrayList<>();
		ArrayDeque<Spot> next = new ArrayDeque<>();
		for (Spot start : new ArrayList<>(free.keySet())) {
			if (free.remove(start) == null) continue;
			int a0 = start.along(), a1 = a0, y0 = start.y(), y1 = y0;
			next.add(start);
			while (!next.isEmpty()) {
				Spot s = next.poll();
				a0 = Math.min(a0, s.along());
				a1 = Math.max(a1, s.along());
				y0 = Math.min(y0, s.y());
				y1 = Math.max(y1, s.y());
				for (int i = 0; i < 4; i++) {
					Spot n = new Spot(s.facing(), s.plane(), s.along() + (i == 0 ? 1 : i == 1 ? -1 : 0), s.y() + (i == 2 ? 1 : i == 3 ? -1 : 0));
					if (free.remove(n) != null) next.add(n);
				}
			}
			out.add(new Board(start.facing(), start.plane(), a0, y0, a1 - a0 + 1, y1 - y0 + 1));
		}
		out.sort(BIGGEST);
		return out;
	}

	/** The biggest first; of two of one size always the same one. */
	static final java.util.Comparator<Board> BIGGEST = java.util.Comparator.comparingInt(Board::area).reversed().thenComparing(Board::key);

	/** The board that gets the picture: the one chosen (as it is known by now), else the biggest - no sign of two or three frames. */
	static Board pick(List<Board> known, Board chosen) {
		if (chosen != null) {
			for (Board b : known) if (b.touches(chosen)) return b;
			return chosen;
		}
		for (Board b : known) if (b.cols() > 1 && b.rows() > 1 && b.area() >= 6) return b;
		return null;
	}

	/** The nearest board on the line from an eye, or null. One is hit from its front only. */
	static Board at(List<Board> known, double[] eye, double[] to, double most) {
		Board best = null;
		double near = most;
		for (Board b : known) {
			double[] m = b.middle();
			int nx = b.facing().getStepX(), nz = b.facing().getStepZ();
			double toward = to[0] * nx + to[2] * nz;
			if (toward >= -1e-4) continue; // looks along the wall or at its back
			double t = ((m[0] - eye[0]) * nx + (m[2] - eye[2]) * nz) / toward;
			if (t < 0 || t > near) continue;
			double side = Math.abs((eye[0] + to[0] * t - m[0]) * nz) + Math.abs((eye[2] + to[2] * t - m[2]) * nx), up = Math.abs(eye[1] + to[1] * t - m[1]);
			if (side > b.cols() / 2.0 + 0.25 || up > b.rows() / 2.0 + 0.25) continue;
			best = b;
			near = t;
		}
		return best;
	}

	/** Adds what is in sight to what is known: a board seen in parts grows together and never shrinks. */
	static void learn(List<Board> known, List<Board> seen) {
		for (Board b : seen) {
			Board all = b;
			boolean grew = true;
			while (grew) { // grown together with one it may now touch the next
				grew = false;
				for (int i = known.size() - 1; i >= 0; i--) {
					if (!known.get(i).touches(all)) continue;
					all = all.with(known.remove(i));
					grew = true;
				}
			}
			known.add(all);
		}
		known.sort(BIGGEST);
	}
}
