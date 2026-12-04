package dev.skyglass.mining;

/** Store edition: no blocks outlined through walls. */
public final class BlockGlow {
	static final String STUB = "skyglass-store-stub";

	private BlockGlow() {
	}

	public static void init() {
	}

	public static boolean stale(net.minecraft.world.entity.Entity e) {
		return false;
	}

	public static void prune() {
	}

	public static net.minecraft.core.BlockPos blockOf(net.minecraft.world.entity.Entity e) {
		return null;
	}

	public static boolean owns(net.minecraft.world.entity.Entity e) {
		return false;
	}

	public static void show(String source, java.util.Map<net.minecraft.core.BlockPos, Integer> want) {
	}

	public static void clear(String source) {
	}

	public static int count() {
		return 0;
	}
}
