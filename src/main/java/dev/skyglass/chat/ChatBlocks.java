package dev.skyglass.chat;

import dev.skyglass.mining.PowderChests;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Reward blocks that become one line. SkyBlock frames them with separator lines, a heading and an indented "REWARDS" list:
 * powder chests ("CHEST LOCKPICKED"), structure loot chests ("LOOT CHEST COLLECTED"), Galatea tree gifts (a heading with "TREE GIFT"),
 * commissions ("COMMISSION COMPLETE"). The compact line names the block and lists the rewards in their own colours.
 */
final class ChatBlocks {
	private ChatBlocks() {
	}

	static boolean wants(String heading) {
		String h = heading.toUpperCase(Locale.ROOT);
		return h.contains("CHEST LOCKPICKED") || h.contains("LOOT CHEST COLLECTED") || h.contains("TREE GIFT") || h.contains("COMMISSION COMPLETE") || h.contains("BESTIARY");
	}

	/** One line for the block, or null to show it unchanged. */
	static Component compact(String heading, List<Component> lines) {
		Component bestiary = bestiary(lines);
		if (bestiary != null) return bestiary;
		if (heading == null || !wants(heading)) return null;
		String h = heading.toUpperCase(Locale.ROOT);
		String title;
		ChatFormatting colour;
		if (h.contains("CHEST LOCKPICKED")) {
			title = "Powder chest";
			colour = ChatFormatting.LIGHT_PURPLE;
		} else if (h.contains("LOOT CHEST")) {
			title = "Loot chest";
			colour = ChatFormatting.GOLD;
		} else if (h.contains("BESTIARY")) {
			// "BESTIARY Zealot II➜III" / "BESTIARY MILESTONE 12➜13": what levelled stays, the frame and the REWARDS line go
			String rest = heading.strip().replaceFirst("(?i)^bestiary\\s*", "").replaceFirst("(?i)^level up\\s*", "").trim();
			title = "Bestiary" + (rest.isEmpty() ? "" : " " + rest);
			colour = ChatFormatting.GOLD;
		} else if (h.contains("TREE GIFT")) {
			title = titleCase(heading.strip());
			colour = ChatFormatting.GREEN;
		} else {
			title = "Commission";
			colour = ChatFormatting.AQUA;
		}
		List<Component> rewards = new ArrayList<>();
		List<String> plainRewards = new ArrayList<>();
		Component subject = null; // "BESTIARY" alone on its line: the next line says what levelled ("Lava Leech II ➜ III")
		boolean bareBestiary = h.strip().equals("BESTIARY");
		boolean afterHeading = false;
		for (Component c : lines) {
			String p = c.getString().strip();
			if (!afterHeading) {
				if (p.equalsIgnoreCase(heading.strip())) afterHeading = true;
				continue;
			}
			if (p.isEmpty() || p.equalsIgnoreCase("REWARDS")) continue;
			if (bareBestiary && subject == null) {
				subject = ChatPipeline.trimmed(c);
				continue;
			}
			rewards.add(ChatPipeline.trimmed(c));
			plainRewards.add(p);
		}
		if (rewards.isEmpty()) return null;
		if (h.contains("CHEST LOCKPICKED") || h.contains("LOOT CHEST")) PowderChests.onRewards(plainRewards);
		MutableComponent out = Component.literal("\u25c6 ").withStyle(colour).append(Component.literal(title).withStyle(colour, ChatFormatting.BOLD));
		if (subject != null) out.append(Component.literal(" ")).append(subject);
		out.append(Component.literal("  ").withStyle(ChatFormatting.DARK_GRAY));
		for (int i = 0; i < rewards.size(); i++) {
			if (i > 0) out.append(Component.literal(" \u2022 ").withStyle(ChatFormatting.DARK_GRAY));
			out.append(rewards.get(i));
		}
		return out;
	}

	/**
	 * A bestiary block. Hypixel centres its lines with spaces: "BESTIARY", below it the mob with its levels, the rewards, and sometimes
	 * "BESTIARY MILESTONE" with the levels below. It becomes "BESTIARY <mob> <levels>" and, on a line of its own, "BESTIARY MILESTONE
	 * <levels>"; the rewards are in the hover text (the whole block).
	 */
	private static Component bestiary(List<Component> lines) {
		Component mob = null, milestone = null;
		int mode = 0; // 1: the next line with text is the mob, 2: the milestone levels
		for (Component c : lines) {
			String p = c.getString().replaceAll("\u00a7.", "").strip();
			if (p.isEmpty()) continue;
			String up = p.toUpperCase(Locale.ROOT);
			if (up.equals("BESTIARY")) mode = 1;
			else if (up.startsWith("BESTIARY MILESTONE")) {
				String rest = p.substring(18).strip();
				if (!rest.isEmpty()) milestone = Component.literal(rest).withStyle(ChatFormatting.YELLOW);
				else mode = 2;
			} else if (up.startsWith("BESTIARY ") && mob == null) {
				mob = Component.literal(p.substring(9).strip()).withStyle(ChatFormatting.AQUA);
			} else if (mode == 1) {
				mob = clean(c);
				mode = 0;
			} else if (mode == 2) {
				milestone = clean(c);
				mode = 0;
			}
		}
		if (mob == null && milestone == null) return null;
		MutableComponent out = Component.empty();
		if (mob != null) out.append(Component.literal("BESTIARY ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)).append(mob);
		if (milestone != null) {
			if (mob != null) out.append("\n");
			out.append(Component.literal("BESTIARY MILESTONE ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)).append(milestone);
		}
		return out;
	}

	/** A line without the spaces Hypixel centres it with (they sit in parts of their own in front of the text), styles kept. */
	private static final java.util.regex.Pattern LEAD = java.util.regex.Pattern.compile("^(?:\\s|\u00a7.)*?((?:\u00a7.)*)(?=[^\\s\u00a7]|$)");

	static Component clean(Component c) {
		MutableComponent out = Component.empty();
		boolean[] started = {false};
		c.visit((style, text) -> {
			String t = text;
			if (!started[0]) {
				// leading spaces and the colour codes between them go; the codes right in front of the text stay
				java.util.regex.Matcher m = LEAD.matcher(t);
				m.find();
				String codes = m.group(1) == null ? "" : m.group(1);
				t = t.substring(m.end());
				if (t.isEmpty()) return java.util.Optional.empty();
				t = codes + t;
				started[0] = true;
			}
			out.append(Component.literal(t).withStyle(style));
			return java.util.Optional.empty();
		}, net.minecraft.network.chat.Style.EMPTY);
		return out;
	}

	private static String titleCase(String s) {
		StringBuilder b = new StringBuilder();
		for (String w : s.toLowerCase(Locale.ROOT).split(" +")) {
			if (w.isEmpty()) continue;
			if (b.length() > 0) b.append(' ');
			b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
		}
		return b.toString();
	}
}
