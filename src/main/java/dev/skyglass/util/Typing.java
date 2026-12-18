package dev.skyglass.util;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.gui.screens.Screen;

/**
 * Letters for the text fields SkyGlass draws itself (the search of the settings, the AI chat, the storage search ...). From Minecraft 26.3 on typed letters only
 * arrive while somebody asks for them; the game stops that with every window it opens and asks again only for its own fields. So this asks while one of SkyGlass's
 * windows is open, or while a field of SkyGlass inside one of the game's menus has the focus ({@link #field}). (Found on 8.12.2026, in 26.3 since the beginning:
 * such a field showed its cursor and took no letter.) Not all the time: on a keyboard for Chinese or Japanese a hotkey would then begin a word. 26.2 sends
 * every letter anyway.
 */
public final class Typing {
	private Typing() {
	}

	private static final List<Predicate<Screen>> FIELDS = new ArrayList<>();

	/** A text field of ours inside the game's menus: whether it has the focus in this one. Every {@code allowCharType} needs one of these (TypingTest looks). */
	public static void field(Predicate<Screen> focused) {
		FIELDS.add(focused);
	}

	/** Whether letters are meant for SkyGlass in this window (null: none is open). */
	static boolean wanted(Screen s) {
		if (s == null) return false;
		if (s.getClass().getName().startsWith("dev.skyglass.")) return true;
		for (int i = 0; i < FIELDS.size(); i++) if (FIELDS.get(i).test(s)) return true;
		return false;
	}

	public static void init() {
		/* #mc26.3
		net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			asked = null; // the game has just stopped the letters
			ask(mc, screen);
		});
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> ask(mc, mc.gui.screen()));
		#end */
	}

	/* #mc26.3
	// the window the letters are asked for right now, null: none
	private static Screen asked;

	private static void ask(net.minecraft.client.Minecraft mc, Screen s) {
		boolean want = wanted(s);
		// 5.8: asked again every tick while wanted - a field of the game or of another mod that takes the focus and lets it go stops the letters for us too
		// (it becomes their owner, and its stop ends them); asking is cheap while they are on
		if (want) mc.textInputManager().startTextInput(Typing.class);
		else if (asked != null) mc.textInputManager().stopTextInput(Typing.class); // only if nobody else asked since
		asked = want ? s : null;
	}
	#end */
}
