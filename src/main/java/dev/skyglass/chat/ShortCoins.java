package dev.skyglass.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * Long coin numbers short (5.2, phase 11): "You sold 64x Enchanted Emerald for 123,456,789 coins!" shows "123M coins". Only numbers of a
 * million and more that stand before "coins"; the line keeps every colour, hover and click of its pieces. No Minecraft beyond the text
 * pieces - tested.
 */
public final class ShortCoins {
	private ShortCoins() {
	}

	/** A number of a million or more (two commas at least), then "coins" - colour codes may stand in between. */
	private static final Pattern COINS = Pattern.compile("(?<![\\d,.])(\\d{1,3}(?:,\\d{3}){2,})(?:\\.\\d+)?(?=(?:§.)* ?(?:§.)*[Cc]oins)");

	/** 5.2: whether the chat peek key (Keys: "Chat peek") is held with no screen open - the chat then shows as when it is open. */
	public static boolean peek() {
		Integer k = dev.skyglass.config.GlassConfig.get().keybinds.get("@chatPeek");
		return k != null && k >= 0 && net.minecraft.client.Minecraft.getInstance().gui.screen() == null && dev.skyglass.util.Mc.keyDown(k);
	}

	/** The line with its long coin numbers short, or null when it has none. */
	public static Component shorten(Component c) {
		String all = LinePictures.drawn(c); // character for character what is walked through below
		Matcher m = COINS.matcher(all);
		List<Object[]> reps = new ArrayList<>(); // {start, end, new text}
		while (m.find()) {
			double v = Double.parseDouble(m.group().replace(",", ""));
			reps.add(new Object[] {m.start(), m.end(), dev.skyglass.data.Prices.fmt(v)});
		}
		if (reps.isEmpty()) return null;
		MutableComponent out = Component.empty();
		int[] pos = {0};
		c.visit((style, text) -> {
			StringBuilder sb = new StringBuilder(text.length());
			for (int i = 0; i < text.length(); i++) {
				int p = pos[0] + i;
				Object[] in = null;
				for (Object[] r : reps) if (p >= (Integer) r[0] && p < (Integer) r[1]) in = r;
				if (in == null) sb.append(text.charAt(i));
				else if (p == (Integer) in[0]) sb.append((String) in[2]); // the short number where the long one began
			}
			pos[0] += text.length();
			if (sb.length() > 0) out.append(Component.literal(sb.toString()).withStyle(style));
			return Optional.empty();
		}, Style.EMPTY);
		return out;
	}
}
