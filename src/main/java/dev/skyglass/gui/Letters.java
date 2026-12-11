package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;

/**
 * The smooth letters of the Glassy theme (6.12.2026, asked for: more modern, more technical, higher quality): "Russo One" by Jovanny Lemonad
 * (SIL Open Font License 1.1, {@code assets/skyglass/font}) in place of the game's pixels - on SkyGlass's HUD, in its windows and in what it
 * draws into the game's menus (storage, wardrobe, the panels beside a menu), nowhere else. Classic has them in its windows too, its HUD keeps the
 * game's. Signs it does not have (Hypixel's own, arrows) come from the game's font as before.
 * <p>
 * One place for measuring and drawing alike: while SkyGlass draws, the game's default font is this one (mixin/FontMixin). With the switch off
 * it is the game's everywhere - or your resource pack's.
 */
public final class Letters {
	private Letters() {
	}

	private static final FontDescription OWN = new FontDescription.Resource(Identifier.fromNamespaceAndPath("skyglass", "ui"));
	/** What is drawn right now: nothing of SkyGlass (or its HUD, which has {@link Theme#hud}), one of its windows, or a card in the game's letters. */
	private static final int NONE = 0, WINDOW = 1, GAME = 2;
	private static int mode;

	/** Whether what is drawn or measured right now is in SkyGlass's own letters. */
	public static boolean on() {
		if (mode == GAME || !GlassConfig.get().ownLetters) return false;
		return mode == WINDOW || Theme.hud && !Theme.classic();
	}

	/** Whether one of SkyGlass's own windows is being drawn. */
	static boolean window() {
		return mode == WINDOW;
	}

	/** The font to take for the one asked for. */
	public static FontDescription of(FontDescription asked) {
		return FontDescription.DEFAULT.equals(asked) && on() ? OWN : asked;
	}

	/** A window of SkyGlass is drawn (or measured) from here on; give back what it returns to {@link #end}. */
	public static int begin() {
		int was = mode;
		mode = WINDOW;
		return was;
	}

	/** Something that stands in the game's own letters is drawn from here on: Classic's cards, also where a window shows one. */
	public static int beginGame() {
		int was = mode;
		mode = GAME;
		return was;
	}

	public static void end(int was) {
		mode = was;
	}

	/** Every window of SkyGlass's own. */
	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!screen.getClass().getName().startsWith("dev.skyglass.")) return;
			ScreenEvents.beforeExtract(screen).register((s, g, mx, my, pt) -> mode = WINDOW);
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, pt) -> mode = NONE);
			ScreenEvents.remove(screen).register(s -> mode = NONE);
		});
	}
}
