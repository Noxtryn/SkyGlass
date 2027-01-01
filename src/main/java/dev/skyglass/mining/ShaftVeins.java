package dev.skyglass.mining;

import dev.skyglass.ai.RouteText.Point;
import dev.skyglass.board.Island;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Which waypoints of a mineshaft's route have nothing left to mine (1.1.2027, asked for): the route goes past them. Looked at are only blocks
 * the client knows; a place that is not loaded is never called empty.
 */
final class ShaftVeins {
	private ShaftVeins() {
	}

	/**
	 * So far around a waypoint, measured a block above it, its vein reaches: a waypoint can be a block of the vein or the floor you mine it
	 * from. Rather a little far - going to an empty place costs less than passing a full one. And fewer blocks than this are not worth the way.
	 */
	private static final int REACH = 6;
	static final int WORTH = 3;

	/** What is mined in this mineshaft: its metal, or any gemstone. */
	static Predicate<BlockState> wanted(String layout) {
		if (layout.startsWith("UMBE")) return CommissionGuide::umber;
		if (layout.startsWith("TUNG")) return CommissionGuide::tungsten;
		return s -> PityBlock.gemstone(s, Island.MINESHAFT, 0);
	}

	/** Blocks there around {@code p}, counted up to {@link #WORTH}. */
	private static int left(ClientLevel level, Predicate<BlockState> wanted, Point p) {
		int n = 0;
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		for (int y = -REACH; y <= REACH; y++) for (int x = -REACH; x <= REACH; x++) for (int z = -REACH; z <= REACH; z++) {
			if (x * x + y * y + z * z > REACH * REACH) continue;
			if (wanted.test(level.getBlockState(at.set(p.x() + x, p.y() + 1 + y, p.z() + z))) && ++n >= WORTH) return n;
		}
		return n;
	}

	static boolean empty(ClientLevel level, Predicate<BlockState> wanted, Point p) {
		if (level == null) return false;
		for (int x = -REACH; x <= REACH; x += 2 * REACH) for (int z = -REACH; z <= REACH; z += 2 * REACH)
			if (!level.hasChunk(p.x() + x >> 4, p.z() + z >> 4)) return false;
		return left(level, wanted, p) < WORTH;
	}

	/** The empty ones of a whole route; null when they are so many that the route does not fit this mineshaft - then nothing is passed over. */
	static boolean[] look(ClientLevel level, Predicate<BlockState> wanted, List<Point> points) {
		boolean[] out = new boolean[points.size()];
		for (int i = 0; i < out.length; i++) out[i] = empty(level, wanted, points.get(i));
		return fits(out) ? out : null;
	}

	static boolean fits(boolean[] empty) {
		int full = 0;
		for (boolean e : empty) if (!e) full++;
		return full * 4 >= empty.length;
	}
}
