package dev.skyglass.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Reward blocks that become one line. SkyBlock frames them with separator lines, a heading and an indented "REWARDS" list:
 * powder chests ("CHEST LOCKPICKED"), structure loot chests ("LOOT CHEST COLLECTED"), Galatea tree gifts (a heading with "TREE GIFT"),
 * commissions ("COMMISSION COMPLETE"). The compact line names the block and lists the rewards in their own colours. A frozen corpse's
 * loot ("UMBER CORPSE LOOT!") and the Crystal Nucleus' bundle ("CRYSTAL NUCLEUS LOOT BUNDLE") say what they were worth instead (1.57.1).
 */
final class ChatBlocks {
	private ChatBlocks() {
	}

	static boolean wants(String heading) {
		String h = heading.toUpperCase(Locale.ROOT);
		return h.contains("CHEST LOCKPICKED") || h.contains("LOOT CHEST COLLECTED") || h.contains("TREE GIFT") || h.contains("COMMISSION COMPLETE") || h.contains("BESTIARY")
				|| h.contains("CORPSE LOOT") || h.contains("CRYSTAL NUCLEUS LOOT BUNDLE") || h.contains("EXCAVATION COMPLETE");
	}

	/** One line for the block, or null to show it unchanged. */
	static Component compact(String heading, List<Component> lines) {
		Component bestiary = bestiary(lines);
		if (bestiary != null) return bestiary;
		if (heading == null || !wants(heading)) return null;
		String h = heading.toUpperCase(Locale.ROOT);
		if (h.contains("CORPSE LOOT") || h.contains("CRYSTAL NUCLEUS LOOT BUNDLE")) return loot(heading, h, lines);
		if (h.contains("EXCAVATION COMPLETE")) return excavation(heading, lines);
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
		// 1.59.35: every reward in its colour, and a chest without a drop joins the last powder chest line ("(2x)")
		if (h.contains("CHEST LOCKPICKED")) return dev.skyglass.mining.PowderLoot.chatLine(plainRewards, ChatPipeline.powderLineShown());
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
	 * (1.57.1) A frozen corpse's loot or the Crystal Nucleus' bundle as one line with what it was worth - "◆ Umber corpse · 7 items · +412k"
	 * (the whole block on hover). A corpse's value is the corpse profit's: loot minus its key, on Ironman at NPC prices; it was worked out
	 * by the time the block's closing line arrives (the chat event comes before the line is added), so it shows while "Corpse profit" is
	 * on. The Nucleus bundle's value is its items at the same prices. Without a value the line only counts the items.
	 */
	private static Component loot(String heading, String h, List<Component> lines) {
		List<String> rewards = new ArrayList<>();
		boolean afterHeading = false;
		for (Component c : lines) {
			String p = ChatPipeline.plain(c);
			if (!afterHeading) {
				if (p.equalsIgnoreCase(heading.strip())) afterHeading = true;
				continue;
			}
			if (p.isEmpty() || p.equalsIgnoreCase("REWARDS")) continue;
			rewards.add(p);
		}
		if (rewards.isEmpty()) return null;
		String title;
		int colour;
		int n = rewards.size();
		double value = Double.NaN;
		String kind = h.contains("CORPSE LOOT") ? dev.skyglass.mining.CorpseProfit.kindOf(heading) : null;
		if (kind != null) {
			title = dev.skyglass.mining.CorpseProfit.nice(kind) + " corpse";
			colour = dev.skyglass.mining.CorpseProfit.color(kind);
			dev.skyglass.mining.CorpseProfit.Last l = dev.skyglass.mining.CorpseProfit.last();
			if (l != null && l.kind().equals(kind) && System.currentTimeMillis() - l.at() < 5000) {
				value = l.net();
				n = l.items();
			}
		} else if (h.contains("CORPSE LOOT")) {
			return null; // a heading SkyGlass does not know the corpse of: the block as it came
		} else {
			title = "Nucleus loot";
			colour = 0xFF6BD8; // the Nucleus card's pink
			double sum = 0;
			for (String r : rewards) sum += dev.skyglass.mining.CorpseProfit.lineValue(r);
			if (sum >= 1) value = sum;
		}
		MutableComponent out = Component.literal("◆ ").withColor(colour)
				.append(Component.literal(title).withStyle(s -> s.withColor(colour).withBold(true)));
		out.append(Component.literal(" · " + n + (n == 1 ? " item" : " items")).withStyle(ChatFormatting.GRAY));
		if (!Double.isNaN(value) && Math.abs(value) >= 1) {
			out.append(Component.literal(" · ").withStyle(ChatFormatting.GRAY))
					.append(Component.literal((value >= 0 ? "+" : "-") + dev.skyglass.data.Prices.fmt(Math.abs(value))).withStyle(value >= 0 ? ChatFormatting.GOLD : ChatFormatting.RED));
		}
		return out;
	}

	/**
	 * (5.2, phase 12) A Fossil Excavator dig as one line: its rewards in their colours, what they are worth minus the scrap, and the digs
	 * since the game started with their net - "◆ Excavation  Ugly Fossil • Flawed Citrine Gemstone x20 · +45k · 5 digs +210k".
	 */
	private static Component excavation(String heading, List<Component> lines) {
		List<Component> shown = new ArrayList<>();
		List<String> rewards = new ArrayList<>();
		boolean afterHeading = false;
		for (Component c : lines) {
			String p = ChatPipeline.plain(c);
			if (!afterHeading) {
				if (p.equalsIgnoreCase(heading.strip())) afterHeading = true;
				continue;
			}
			if (p.isEmpty() || p.equalsIgnoreCase("REWARDS")) continue;
			rewards.add(p);
			shown.add(ChatPipeline.trimmed(c));
		}
		if (rewards.isEmpty()) return null;
		double[] r = dev.skyglass.mining.Excavations.add(rewards);
		int colour = 0x6F8CFF;
		MutableComponent out = Component.literal("◆ ").withColor(colour).append(Component.literal("Excavation").withStyle(s -> s.withColor(colour).withBold(true)))
				.append(Component.literal("  ").withStyle(ChatFormatting.DARK_GRAY));
		for (int i = 0; i < shown.size(); i++) {
			if (i > 0) out.append(Component.literal(" • ").withStyle(ChatFormatting.DARK_GRAY));
			out.append(shown.get(i));
		}
		if (Math.abs(r[0]) >= 1) out.append(Component.literal(" · ").withStyle(ChatFormatting.GRAY))
				.append(Component.literal((r[0] >= 0 ? "+" : "-") + dev.skyglass.data.Prices.fmt(Math.abs(r[0]))).withStyle(r[0] >= 0 ? ChatFormatting.GOLD : ChatFormatting.RED));
		if (r[1] > 1) out.append(Component.literal(" · " + (int) r[1] + " digs " + (r[2] >= 0 ? "+" : "-") + dev.skyglass.data.Prices.fmt(Math.abs(r[2]))).withStyle(ChatFormatting.GRAY));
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
			String p = ChatPipeline.plain(c);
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
