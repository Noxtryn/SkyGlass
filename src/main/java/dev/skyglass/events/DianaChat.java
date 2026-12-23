package dev.skyglass.events;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.data.Rarity;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Show each burrow and each server-confirmed reward on its own line. */
public final class DianaChat {
	static final Pattern BURROW = Pattern.compile("^You (dug out a Griffin Burrow!|finished the Griffin burrow chain!)(?: \\((\\d+)/(\\d+)\\))?");
	static final Pattern MOB = Pattern.compile("^(?:Oh|Uh oh|Yikes|Oi|Good Grief|Danger|Woah)! You dug out (?:an? )?([\\w\\s]+)!$");
	private static final int GOLD = 0xFFAA00, COIN = 0xFFC93A, MOB_RGB = 0xFF8A80, LOOT = 0x6BE68A;
	public static final Component HIDE = Component.empty();

	private DianaChat() {
	}

	public static Component rewrite(String plain) {
		if (DianaParty.swallow(plain)) return HIDE; // Hypixel's answer to a line SkyGlass sent by itself while you are in no party
		GlassConfig cfg = GlassConfig.get();
		if (plain == null || !cfg.diana || !cfg.dianaChat) return null;
		PartyTalk.Line line = PartyTalk.line(plain);
		if (line != null) return line.channel() == PartyTalk.PUBLIC ? null : said(line);
		if (plain.equals("Follow the arrows to find the treasure!")) return HIDE;
		Matcher b = BURROW.matcher(plain);
		if (b.find()) {
			boolean done = b.group(1).startsWith("finished");
			MutableComponent out = head().append(Component.literal("Burrow opened").withStyle(ChatFormatting.BOLD));
			if (b.group(2) != null) out.append(Component.literal("  ·  chain " + b.group(2) + "/" + b.group(3) + (done ? " complete" : ""))
					.withStyle(done ? ChatFormatting.GOLD : ChatFormatting.GRAY));
			return out;
		}
		Matcher m = MOB.matcher(plain);
		if (m.matches()) {
			String mob = DianaFacts.plainMob(m.group(1).strip());
			return head().append(Component.literal("Spawned ").withStyle(ChatFormatting.GRAY)).append(reward(mob, Diana.rare(mob) ? DianaColors.of(mob).text() : MOB_RGB));
		}
		double coins = DianaRewards.coins(plain);
		if (coins > 0) return head().append(reward("+" + NumberFormat.getNumberInstance(Locale.ROOT).format(coins) + " coins", COIN));
		DianaRewards.Item item = DianaRewards.treasure(plain);
		if (item == null && Diana.trackingLoot(System.currentTimeMillis())) item = DianaRewards.mobDrop(plain);
		if (item == null) return null;
		int rgb = Rarity.rgbOf(Icons.tier(item.key()), LOOT);
		MutableComponent out = head().append(reward("+" + String.format(Locale.ROOT, "%,d", item.amount()) + " " + item.name(), rgb));
		if (item.magicFind() >= 0) out.append(Component.literal("  ·  +" + item.magicFind() + " Magic Find").withStyle(ChatFormatting.GRAY));
		return out;
	}

	private static final Pattern TAG = Pattern.compile(" ~[a-z0-9]{4,}$");

	/**
	 * What a mod wrote in your party or co-op chat - yours, or SBO's or SkyGlass's of somebody else -, in SkyGlass's own words (6.4): a
	 * shared mob in its colour, a mob that is down, the answers to the "!" commands. Null: a player's own words stay as they are.
	 */
	private static Component said(PartyTalk.Line line) {
		String text = TAG.matcher(line.text()).replaceFirst(""); // what lets the same words through twice is for Hypixel only
		PartyTalk.Down down = PartyTalk.down(text);
		if (down != null) {
			if (down.quiet()) return HIDE; // "died": for the mods, their waypoints go
			if (!down.took().isEmpty()) return from(line).append(reward(down.mob() + " down", DianaColors.of(down.mob()).text())).append(more("in " + down.took()));
			return down.at() == null ? null : from(line).append(reward(down.mob() + " down", DianaColors.of(down.mob()).text()))
					.append(more(down.owner() == null ? "" : down.owner() + "'s"));
		}
		PartyTalk.Share share = PartyTalk.share(text);
		if (share != null && share.mob() != null && SHARED.matcher(text).find()) return from(line).append(reward(share.mob() + (share.health().isEmpty() ? "" : " " + share.health()), DianaColors.of(share.mob()).text()))
				.append(more(share.x() + " " + share.y() + " " + share.z()));
		String stats = SboBridge.readStats(text);
		if (stats != null) return from(line).append(Component.literal(stats).withColor(ANSWER));
		if (text.startsWith("[SBO] ") && text.length() > 6) return from(line).append(Component.literal(text.substring(6).strip()).withColor(ANSWER));
		return null;
	}

	/** A place written by a mod: with its letters, and the mob before or behind it. */
	private static final Pattern SHARED = Pattern.compile("^(?:\\[\\w+] )?(?:[^|]{3,60} \\| )?x: -?\\d+, y: -?\\d+, z: -?\\d+");
	private static final int ANSWER = 0xCFE3FF;

	private static MutableComponent from(PartyTalk.Line line) {
		return head().append(Component.literal(line.who() + "  ").withStyle(ChatFormatting.GRAY));
	}

	private static Component more(String text) {
		return Component.literal(text.isEmpty() ? "" : "  ·  " + text).withStyle(ChatFormatting.GRAY);
	}

	/** The original confirmation stays visible when Diana's chat formatting is disabled. */
	public static boolean ownsLoot(String plain) {
		return GlassConfig.get().diana && (DianaRewards.treasure(plain) != null
				|| Diana.trackingLoot(System.currentTimeMillis()) && DianaRewards.mobDrop(plain) != null);
	}

	private static MutableComponent head() {
		return Component.literal("◆ ").withColor(GOLD).append(reward("Diana", GOLD)).append(Component.literal("  "));
	}

	private static MutableComponent reward(String text, int rgb) {
		return Component.literal(text).withStyle(s -> s.withColor(rgb).withBold(true));
	}
}
