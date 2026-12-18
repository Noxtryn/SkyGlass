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

	/** Location check for the Pity HUD, independent of ore highlighting. */
	public static boolean inTunnelMiningArea(dev.skyglass.board.Island island, int z) {
		return island == dev.skyglass.board.Island.MINESHAFT
				|| island == dev.skyglass.board.Island.DWARVEN && z >= CommissionGuide.TUNNELS_MIN_Z;
	}

	private static long titaniumAt;

	/** A block changed: Titanium that turned up right next to you gets its short pop, as in the GitHub edition. */
	public static void changed(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState now) {
		if (!now.is(net.minecraft.world.level.block.Blocks.POLISHED_DIORITE) || !dev.skyglass.config.GlassConfig.get().titaniumAlert) return;
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		dev.skyglass.board.Island is = dev.skyglass.board.BoardReader.island();
		if (mc.player == null || is != dev.skyglass.board.Island.DWARVEN && is != dev.skyglass.board.Island.HOLLOWS) return;
		if (mc.player.blockPosition().distSqr(pos) > 7 * 7) return;
		long t = System.currentTimeMillis();
		if (t - titaniumAt < 1500) return;
		titaniumAt = t;
		dev.skyglass.gui.LuckShow.alert("TITANIUM", "right next to you", 0xE8ECF0);
	}

	public static void emit() {
	}
}
