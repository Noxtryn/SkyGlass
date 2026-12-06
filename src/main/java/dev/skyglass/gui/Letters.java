package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;

/**
 * The smooth letters of the Glassy theme (6.12.2026, asked for: more modern, more technical, higher quality): "Russo One" by Jovanny Lemonad
 * (SIL Open Font License 1.1, {@code assets/skyglass/font}) in place of the game's pixels - on SkyGlass's HUD, in its windows and in what it
 * draws into the game's menus (storage, wardrobe, the panels beside a menu), nowhere else. Signs it does not have (Hypixel's own, arrows) come from the game's font as before.
 * <p>
 * One place for measuring and drawing alike: while SkyGlass draws, the game's default font is this one (mixin/FontMixin). In Classic, and with
 * the switch off, it is the game's - or your resource pack's.
 */
public final class Letters {
	private Letters() {
	}

	private static final FontDescription OWN = new FontDescription.Resource(Identifier.fromNamespaceAndPath("skyglass", "ui"));
	/** One of SkyGlass's windows (or the tab list) is drawn right now; the HUD has {@link Theme#hud}. */
	private static boolean window;

	/** Whether what is drawn or measured right now is in SkyGlass's own letters. */
	public static boolean on() {
		return (Theme.hud || window) && !Theme.classic() && GlassConfig.get().ownLetters;
	}

	/** The font to take for the one asked for. */
	public static FontDescription of(FontDescription asked) {
		return FontDescription.DEFAULT.equals(asked) && on() ? OWN : asked;
	}

	/** SkyGlass draws from here on; give back what it returns to {@link #end}. */
	public static boolean begin() {
		boolean was = window;
		window = true;
		return was;
	}

	public static void end(boolean was) {
		window = was;
	}

	/** Every window of SkyGlass's own. */
	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!screen.getClass().getName().startsWith("dev.skyglass.")) return;
			ScreenEvents.beforeExtract(screen).register((s, g, mx, my, pt) -> window = true);
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, pt) -> window = false);
			ScreenEvents.remove(screen).register(s -> window = false);
		});
	}
}
