package dev.skyglass.combat;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * The chat lines of ghost drops (3.2, asked for: "wie beim Powder-Overlay, schön farbig und bold"): in the Mist a drop is no longer
 * "RARE DROP! Volta (+114 ✯ Magic Find)" but one line in the look of the powder chest line -
 * <b>◆ Ghosts</b>  <b>Volta</b> x3 • <b>Plasma</b> • <b>Fine Jade</b> • <b>1,000,000 coins</b> · MF 114 - every drop bold in its own colour
 * (its rarity's, a gemstone's, coins gold). Common drops join the line while it is still in the chat and not older than two minutes:
 * the counts add up instead of the chat filling with the same line. A Sorrow or Ghostly Boots always gets a line of its own, with
 * after how many kills it came. Only rewrites what the server said - {@link Ghosts} does the counting.
 */
public final class GhostChat {
	private GhostChat() {
	}

	/** What becomes of a line: {@code line} is shown; with {@code replace} it takes the place of the ghost line before it; {@code group}: later drops may join it. */
	public record Out(Component line, boolean replace, boolean group) {
	}

	private static final Pattern DROP = Pattern.compile("^RARE DROP! (.+?)(?: \\(\\+(\\d+)%? ?\\S* Magic Find\\))?$");
	private static final Pattern CASH = Pattern.compile("^The ghost's death materialized ([\\d,]+) coins from the mists!");
	private static final long JOIN_MS = 120_000;
	private static final int ICE = 0x9FE7FF, GOLD = 0xFFC93A;

	/** The drops of the line that is being added to, by name, in the order they came. */
	private static final Map<String, Long> GROUP = new LinkedHashMap<>();
	private static long coins, bags, groupAt;
	private static String magicFind = "";

	/** Whether {@code item} is a drop that gets a line of its own. */
	static boolean big(String item) {
		return item.equalsIgnoreCase("Sorrow") || item.equalsIgnoreCase("Ghostly Boots");
	}

	/** A gemstone without the word at its end: "Fine Jade Gemstone" → "Fine Jade". */
	static String shortName(String item) {
		return item.replaceFirst("(?i) Gemstones?$", "");
	}

	/**
	 * The line for a chat line of a ghost drop, or null when it is none (or the switch is off, or you are not in the Mist).
	 * {@code lineShown}: the ghost line added last is still in the chat.
	 */
	public static Out rewrite(String plain, boolean lineShown) {
		if (plain == null || plain.length() < 12 || !GlassConfig.get().ghostChat || !Ghosts.inMist()) return null;
		char first = plain.charAt(0);
		if (first != 'R' && first != 'T') return null; // most lines end here
		long now = System.currentTimeMillis();
		Matcher c = CASH.matcher(plain);
		String item = null;
		long cash = 0;
		if (c.find()) {
			try {
				cash = Long.parseLong(c.group(1).replace(",", ""));
			} catch (NumberFormatException e) {
				return null;
			}
		} else {
			Matcher m = DROP.matcher(plain);
			if (!m.matches()) return null;
			item = Icons.clean(m.group(1));
			if (item.isEmpty() || item.startsWith("You ")) return null;
			if (m.group(2) != null) magicFind = m.group(2);
		}
		MutableComponent out = Component.empty().append(Component.literal("◆ ").withColor(ICE))
				.append(Component.literal("Ghosts").withStyle(s -> s.withColor(ICE).withBold(true))).append(Component.literal("  "));
		if (item != null && big(item)) { // a rare one: its own line, and the group ends
			GROUP.clear();
			coins = bags = 0;
			int rgb = Ghosts.colorOfName(item);
			out.append(Component.literal(item).withStyle(s -> s.withColor(rgb).withBold(true)));
			if (item.equalsIgnoreCase("Sorrow")) {
				long after = Ghosts.sorrowAfter();
				if (after > 0) {
					out.append(Component.literal("  after " + String.format(Locale.ROOT, "%,d", after) + " kills").withStyle(ChatFormatting.GRAY));
					if (Ghosts.fastestSorrow(after)) out.append(Component.literal("  fastest ever!").withStyle(s -> s.withColor(GOLD).withBold(true)));
				}
			}
			if (!magicFind.isEmpty()) out.append(Component.literal("  ·  MF " + magicFind).withStyle(ChatFormatting.DARK_GRAY));
			return new Out(out, false, false);
		}
		boolean join = lineShown && now - groupAt < JOIN_MS && (!GROUP.isEmpty() || coins > 0);
		if (!join) {
			GROUP.clear();
			coins = bags = 0;
		}
		if (item != null) GROUP.merge(shortName(item), 1L, Long::sum);
		else {
			coins += cash;
			bags++;
		}
		groupAt = now;
		boolean any = false;
		for (Map.Entry<String, Long> e : GROUP.entrySet()) {
			if (any) out.append(Component.literal(" • ").withStyle(ChatFormatting.DARK_GRAY));
			any = true;
			int rgb = Ghosts.colorOfName(e.getKey().matches("(?i)(rough|flawed|fine|flawless|perfect) \\w+") ? e.getKey() + " Gemstone" : e.getKey());
			out.append(Component.literal(e.getKey()).withStyle(s -> s.withColor(rgb).withBold(true)));
			if (e.getValue() > 1) out.append(Component.literal(" x" + e.getValue()).withStyle(ChatFormatting.GRAY));
		}
		if (coins > 0) {
			if (any) out.append(Component.literal(" • ").withStyle(ChatFormatting.DARK_GRAY));
			out.append(Component.literal(String.format(Locale.ROOT, "%,d", coins) + " coins").withStyle(s -> s.withColor(GOLD).withBold(true)));
			if (bags > 1) out.append(Component.literal(" (" + bags + " bags)").withStyle(ChatFormatting.GRAY));
		}
		if (!magicFind.isEmpty()) out.append(Component.literal("  ·  MF " + magicFind).withStyle(ChatFormatting.DARK_GRAY));
		return new Out(out, join, true);
	}
}
