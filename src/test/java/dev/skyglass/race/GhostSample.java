package dev.skyglass.race;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The ghost's number ahead and behind, for the pictures of the themes. */
public final class GhostSample {
	private GhostSample() {
	}

	public static void draw(GuiGraphicsExtractor g, Font f) throws ReflectiveOperationException {
		var m = Ghost.class.getDeclaredMethod("draw", GuiGraphicsExtractor.class, Font.class, int.class, int.class, int.class, int.class, int.class, long.class);
		m.setAccessible(true);
		var place = Ghost.class.getDeclaredField("place");
		place.setAccessible(true);
		place.setInt(null, 60_000);
		m.invoke(null, g, f, 10, 14, 58_800, 100_000, -1200, 1000L);
		m.invoke(null, g, f, 110, 14, 60_400, 100_000, 400, 1100L);
		m.invoke(null, g, f, 210, 14, 12_000, 0, 0, 1200L);
		place.setInt(null, 0);
	}
}
