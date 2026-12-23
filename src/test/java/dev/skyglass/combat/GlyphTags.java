package dev.skyglass.combat;

import net.minecraft.network.chat.Component;

/** Lets the test of the signs ask the health bars. */
public final class GlyphTags {
	private GlyphTags() {
	}

	public static double[] hp(String tag) {
		return MobBars.hp(tag);
	}

	public static String strip(String tag) {
		return MobBars.strip(Component.literal(tag)).getString();
	}
}
