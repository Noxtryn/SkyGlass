package dev.skyglass.chat;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.ObjectContents;

/**
 * The pictures inside a chat line (23.12.2026): the player's head Chat Heads puts in front of a name, a sprite of the game. {@code getString()}
 * reads such a picture out as a text of its own ("[Alex head]"), and with that in front of the name no step knew a player's line any more. So a
 * line is read without its pictures ({@link #text}), and one that SkyGlass writes anew gets them back as they came ({@link #back}).
 */
final class LinePictures {
	private LinePictures() {
	}

	/** What stands in a line's text where a picture is drawn. */
	static final char SIGN = '\uFFFC';

	/** A line's text as it is drawn: Hypixel's old § codes in it, and {@link #SIGN} for each picture. */
	static String drawn(Component c) {
		StringBuilder b = new StringBuilder();
		c.visit((style, text) -> {
			b.append(text);
			return Optional.empty();
		}, Style.EMPTY);
		return b.toString();
	}

	/** A line's text without the pictures in it. */
	static String text(Component c) {
		String s = drawn(c);
		return s.indexOf(SIGN) < 0 ? s : s.replace(String.valueOf(SIGN), "");
	}

	/** The pictures in a line, in the order they are drawn. */
	static Iterator<ComponentContents> of(Component c) {
		List<ComponentContents> out = new ArrayList<>(2);
		collect(c, out);
		return out.iterator();
	}

	private static void collect(Component c, List<ComponentContents> out) {
		if (c.getContents() instanceof ObjectContents) out.add(c.getContents());
		for (Component s : c.getSiblings()) collect(s, out);
	}

	/** Appends a stretch of a line's text - and where a picture's sign stands in it, the next picture itself. */
	static void append(MutableComponent out, String text, Style style, Iterator<ComponentContents> pictures) {
		int from = 0;
		for (int i = text.indexOf(SIGN); i >= 0 && pictures.hasNext(); i = text.indexOf(SIGN, from)) {
			if (i > from) out.append(Component.literal(text.substring(from, i)).withStyle(style));
			out.append(MutableComponent.create(pictures.next()).withStyle(style));
			from = i + 1;
		}
		if (from < text.length()) out.append(Component.literal(text.substring(from)).withStyle(style));
	}

	/**
	 * A line written anew out of its text, with the pictures of the line as it {@code came}. As a mere sign a picture is drawn alike, but the mod
	 * that put it there would not find it again: Chat Heads leaves a line alone only when it sees its head in it.
	 */
	static Component back(Component line, Component came) {
		Iterator<ComponentContents> pictures = of(came);
		if (!pictures.hasNext()) return line;
		MutableComponent out = Component.empty();
		line.visit((style, text) -> {
			append(out, text, style, pictures);
			return Optional.empty();
		}, Style.EMPTY);
		return out;
	}
}
