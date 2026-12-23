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
		// an SBO-style command answer (yours, or from a player on SBO or SkyGlass) in party or co-op chat, shown in SkyGlass's own style
		DianaParty.Channelled sbo = DianaParty.lineOf(plain);
		if (sbo != null && sbo.text().startsWith("[SBO] ")) {
			String body = sbo.text().substring(6).strip();
			if (!body.isEmpty()) return head().append(Component.literal(sbo.who() + "  ").withStyle(ChatFormatting.GRAY))
					.append(Component.literal(body).withColor(0xCFE3FF));
		}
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
			int rgb = MOB_RGB;
			for (String rare : Diana.RARE) if (rare.equals(mob)) rgb = GOLD;
			return head().append(Component.literal("Spawned ").withStyle(ChatFormatting.GRAY)).append(reward(mob, rgb));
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
