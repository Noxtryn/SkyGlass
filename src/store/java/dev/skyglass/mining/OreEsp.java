package dev.skyglass.mining;

/** Store edition: no ore or gemstone ESP. */
public final class OreEsp {
	static final String STUB = "skyglass-store-stub";

	private OreEsp() {
	}

	public static final int HOLLOWS = 0, TUNNELS = 1, DWARVEN = 2, DEEP = 3;

	public record Kind(String key, String name, java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState> blocks, int color, int area) {
	}

	public static final java.util.List<Kind> KINDS = new java.util.ArrayList<>();

	public static void init() {
	}

	public static boolean belongs(Kind k, dev.skyglass.board.Island is, int z) {
		return false;
	}

	public static void changed(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState now) {
	}

	public static void emit() {
	}
}
