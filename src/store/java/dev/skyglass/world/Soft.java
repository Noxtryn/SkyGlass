package dev.skyglass.world;

/** Store edition: there are no soft cheats in it; nothing is ever drawn through walls (mixin/GizmoInstanceMixin). */
public final class Soft {
	static final String STUB = "skyglass-store-stub";

	private Soft() {
	}

	public static boolean inSightScope;

	public static boolean on() {
		return false;
	}

	public static boolean sightOnly() {
		return true;
	}

	public static boolean toggle() {
		return false;
	}

	public static boolean sees(net.minecraft.world.entity.Entity e) {
		return false;
	}
}
