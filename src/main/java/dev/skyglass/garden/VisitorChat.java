package dev.skyglass.garden;

import dev.skyglass.util.Rx;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * A visitor's thanks in one line (5.2, phase 7 of {@code docs/PHASES-5X.md}). Hypixel answers an accepted offer with a block - the wording
 * as it stands in the owner's logs:
 * <pre>
 * OFFER ACCEPTED with Xalx (UNCOMMON)
 *   REWARDS
 *     +15 Garden Experience
 *     +15k Farming XP
 *     +30 Copper
 *     +9 Bits
 *     Mysterious Crop
 * </pre>
 * It becomes one line - "✔ Xalx  +15 Garden XP · +15k Farming XP · +30 Copper · +9 Bits · Mysterious Crop", the visitor in its rarity's
 * colour - and hovering it shows the block as it came. The chat pipeline holds the block ({@link dev.skyglass.chat.ChatPipeline}); what
 * a line is and what the one line says is decided here, without the game (tested).
 */
public final class VisitorChat {
	private VisitorChat() {
	}

	private static final Pattern ACCEPTED = Pattern.compile("^OFFER ACCEPTED with (.+) \\(([A-Z ]+)\\)$");
	private static final Pattern REWARD = Pattern.compile("^\\+([\\d.,]+[kKmMbB]?) (.+)$");
	/** The longest block that is still one visitor's thanks (the rewards are a handful of lines). */
	public static final int MAX_LINES = 14;

	/** The block's first line: {name, rarity}, or null for any other line. */
	public static String[] accepted(String plain) {
		Matcher m = ACCEPTED.matcher(plain);
		return m.matches() ? new String[] {m.group(1).strip(), m.group(2).strip()} : null;
	}

	/**
	 * Whether a line belongs to the block once it has begun: an empty line, "REWARDS", and after it every indented line (a reward).
	 * {@code indent}: the spaces in front of the line as it came.
	 */
	public static boolean part(String plain, int indent, boolean rewardsSeen) {
		if (plain.isEmpty() || plain.equals("REWARDS")) return true;
		return rewardsSeen && indent >= 2;
	}

	/** The spaces in front of a line as it came (colour codes do not count). */
	public static int indent(String raw) {
		String s = Rx.noCodes(raw);
		int n = 0;
		while (n < s.length() && (s.charAt(n) == ' ' || s.charAt(n) == ' ')) n++;
		return n;
	}

	static int rarityColor(String rarity) {
		return switch (rarity) {
			case "UNCOMMON" -> 0x55FF55;
			case "RARE" -> 0x5555FF;
			case "EPIC" -> 0xAA00AA;
			case "LEGENDARY" -> 0xFFAA00;
			case "MYTHIC" -> 0xFF55FF;
			case "SPECIAL", "VERY SPECIAL" -> 0xFF5555;
			default -> 0xFFFFFF;
		};
	}

	/** A reward line in short, in SkyBlock's colour for it: {text, rgb} - null for any other line (an item keeps its own look). */
	static Object[] reward(String plain) {
		Matcher m = REWARD.matcher(plain);
		if (!m.matches()) return null;
		String n = "+" + m.group(1);
		return switch (m.group(2)) {
			case "Garden Experience" -> new Object[] {n + " Garden XP", 0x00AA00};
			case "Farming XP" -> new Object[] {n + " Farming XP", 0x00AAAA};
			case "Copper" -> new Object[] {n + " Copper", 0xFF5555};
			case "Bits" -> new Object[] {n + " Bits", 0x55FFFF};
			default -> null;
		};
	}

	/** The one line for a block as it came (its first line the OFFER ACCEPTED one); null when it is no such block. */
	public static Component line(List<Component> block) {
		if (block.isEmpty()) return null;
		String[] who = accepted(dev.skyglass.chat.ChatPipeline.plain(block.get(0)));
		if (who == null) return null;
		MutableComponent out = Component.literal("✔ ").withStyle(ChatFormatting.GOLD)
				.append(Component.literal(who[0]).withStyle(Style.EMPTY.withColor(rarityColor(who[1])).withBold(true)));
		boolean first = true;
		for (int i = 1; i < block.size(); i++) {
			Component c = block.get(i);
			String plain = dev.skyglass.chat.ChatPipeline.plain(c);
			if (plain.isEmpty() || plain.equals("REWARDS")) continue;
			out.append(Component.literal(first ? "  " : " · ").withStyle(ChatFormatting.DARK_GRAY));
			first = false;
			Object[] r = reward(plain);
			if (r != null) out.append(Component.literal((String) r[0]).withStyle(Style.EMPTY.withColor((Integer) r[1])));
			else out.append(dev.skyglass.chat.ChatPipeline.trimmed(c));
		}
		return out;
	}
}
