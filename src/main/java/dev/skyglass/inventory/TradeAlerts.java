package dev.skyglass.inventory;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Bazaar and auction house (1.53): when one of your orders fills or something of yours sells, a short title says so - you see it even
 * in the middle of a fight, without reading the chat. SkyBlock's own chat line stays as it is; nothing is added to the chat.
 */
public final class TradeAlerts {
	private TradeAlerts() {
	}

	private static final Pattern FILLED = Pattern.compile("^\\[Bazaar] Your (Buy Order|Sell Offer) for ([\\d,]+)x (.+) was filled!$");
	private static final Pattern SOLD = Pattern.compile("^\\[Auction] (.+?) bought (.+) for ([\\d,]+) coins");

	/** A chat line (without colours). */
	public static void onChat(String t) {
		if (!GlassConfig.get().tradeTitles || !(t.startsWith("[Bazaar]") || t.startsWith("[Auction]"))) return;
		Matcher m = FILLED.matcher(t);
		if (m.find()) {
			Titles.show(m.group(1) + " filled", m.group(2) + "x " + m.group(3), m.group(1).startsWith("Buy") ? 0x6BE68A : 0xFFC94A);
			return;
		}
		m = SOLD.matcher(t);
		if (m.find()) Titles.show("Sold: " + m.group(2), m.group(3) + " coins from " + m.group(1), 0xFFC94A);
	}
}
