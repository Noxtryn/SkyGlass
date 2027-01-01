package dev.skyglass.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * The Ghost look of the Mist (4.8): part of the SkyGlass Pack since 1.1.2027, with a switch among the pack's options. Whether it is on is the player's
 * choice - never the island's.
 */
public final class GhostAreaPack {
	private GhostAreaPack() {
	}

	/** A picture only the Ghost look brings. Never a file of the mod itself: the gauntlet's own model lies in the jar, so asking for that was always true (2.1.2027). */
	static final Identifier SIGN = Identifier.fromNamespaceAndPath("minecraft", "textures/entity/creeper/creeper_armor3_e.png");

	/** The answer of {@link #selected} and when it was worked out. */
	private static boolean selected;
	private static long selectedAt;

	/** The same look as a file of its own. */
	public static boolean matches(String id) {
		return id.equals("file/SkyGlass Ghost Overlay.zip");
	}

	/** Whether a pack in use brings it: asked for every item drawn, looked up at most once a second. */
	public static boolean selected() {
		long now = System.currentTimeMillis();
		if (now - selectedAt >= 1000 || now < selectedAt) {
			selectedAt = now;
			Minecraft mc = Minecraft.getInstance();
			selected = mc != null && mc.getResourceManager() != null && mc.getResourceManager().getResource(SIGN).isPresent();
		}
		return selected;
	}
}
