package dev.skyglass.world;

/** Store edition: nothing of SkyGlass glows. */
public final class Glows {
	static final String STUB = "skyglass-store-stub";

	private Glows() {
	}

	public static int which;

	public static int color(net.minecraft.world.entity.Entity e) {
		return -1;
	}
}
