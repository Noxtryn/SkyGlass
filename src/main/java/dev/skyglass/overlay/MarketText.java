package dev.skyglass.overlay;

import dev.skyglass.util.Rx;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the market views read out of an offer's lore (4.11): the price it is listed at, and how that stands against the lowest BIN
 * SkyGlass knows. Pure text - no Minecraft, tested.
 */
public final class MarketText {
	private MarketText() {
	}

	/** Which kind of price a lore line names; the order is the order of preference when an offer names several. */
	public enum Kind {
		BIN("BIN", "Buy it now"), BID("Bid", "Top bid"), START("Start", "Starting bid"), SOLD("Sold", "Sold for"),
		BUY("Buy", "Buy price"), SELL("Sell", "Sell price"), PRICE("", "Price");

		/** A few letters for under the item. */
		public final String tag;
		/** The words for the card beside the market. */
		public final String label;

		Kind(String tag, String label) {
			this.tag = tag;
			this.label = label;
		}
	}

	public record Price(Kind kind, double coins) {
	}

	private static final Pattern LINE = Pattern.compile(
			"^\\s*(buy it now|top bid|starting bid|sold for|buy price|sell price|price per unit|unit price|price):\\s*([0-9][0-9,]*(?:\\.[0-9]+)?)\\b", Pattern.CASE_INSENSITIVE);
	private static final Pattern CREATE = Pattern.compile(".*(?:creat|list).*auction.*|auction creation");

	/** The price an offer is listed at, or null when its lore names none. */
	public static Price price(List<String> lore) {
		Price best = null;
		for (String raw : lore) {
			String line = Rx.noCodes(raw); // Hypixel may write colour codes into the text itself
			if (line.indexOf(':') < 0) continue;
			Matcher m = LINE.matcher(line);
			if (!m.find()) continue;
			Kind k = switch (m.group(1).toLowerCase(Locale.ROOT)) {
				case "buy it now" -> Kind.BIN;
				case "top bid" -> Kind.BID;
				case "starting bid" -> Kind.START;
				case "sold for" -> Kind.SOLD;
				case "buy price" -> Kind.BUY;
				case "sell price" -> Kind.SELL;
				default -> Kind.PRICE;
			};
			double coins;
			try {
				coins = Double.parseDouble(m.group(2).replace(",", ""));
			} catch (NumberFormatException e) {
				continue;
			}
			if (coins <= 0) continue;
			if (best == null || k.ordinal() < best.kind.ordinal()) best = new Price(k, coins);
		}
		return best;
	}

	/**
	 * How far a price for {@code count} items lies from the lowest BIN of one, in percent (-12 = twelve percent under it). Null when
	 * there is nothing to compare with.
	 */
	public static Integer deal(double listed, int count, Double lowestBin) {
		if (lowestBin == null || lowestBin <= 0 || listed <= 0) return null;
		double each = listed / Math.max(1, count);
		return (int) Math.round((each - lowestBin) / lowestBin * 100);
	}

	/** Green for a clearly cheaper offer, red for a clearly dearer one, quiet otherwise (0xRRGGBB). */
	public static int dealColor(Integer percent) {
		if (percent == null) return 0xC9D3E3;
		if (percent <= -5) return 0x6BE68A;
		return percent >= 15 ? 0xFF8A80 : 0xC9D3E3;
	}

	/** "12% under lowest BIN" / "at lowest BIN" / "30% over lowest BIN". */
	public static String dealWords(int percent) {
		if (percent == 0) return "at lowest BIN";
		return Math.abs(percent) + "% " + (percent < 0 ? "under" : "over") + " lowest BIN";
	}

	/** One of your Bazaar orders, as its item in "Manage Orders" tells it. */
	public record Order(boolean buy, String product, double unit, int percent) {
	}

	private static final Pattern FILLED = Pattern.compile("^\\s*filled:.*?(\\d{1,3})(?:\\.\\d+)?%", Pattern.CASE_INSENSITIVE);
	private static final Pattern UNIT = Pattern.compile("^\\s*price per unit:\\s*([0-9][0-9,]*(?:\\.[0-9]+)?)", Pattern.CASE_INSENSITIVE);

	/** An order from its item ("BUY Enchanted Coal" / "SELL ..."), or null when the item is none. Not filled at all is 0 percent. */
	public static Order order(String name, List<String> lore) {
		String n = name == null ? "" : Rx.noCodes(name).strip();
		boolean buy = n.startsWith("BUY "), sell = n.startsWith("SELL ");
		if (!buy && !sell) return null;
		double unit = 0;
		int percent = 0;
		for (String raw : lore) {
			String line = Rx.noCodes(raw);
			Matcher u = UNIT.matcher(line);
			if (u.find()) {
				try {
					unit = Double.parseDouble(u.group(1).replace(",", ""));
				} catch (NumberFormatException ignored) {
					// not a number: the order still shows, without the comparison
				}
				continue;
			}
			Matcher f = FILLED.matcher(line);
			if (f.find()) percent = Math.min(100, Integer.parseInt(f.group(1)));
		}
		return new Order(buy, n.substring(buy ? 4 : 5).strip(), unit, percent);
	}

	/** How an order stands. {@code bazaar}: {instant buy price, instant sell price} of its product, or null when unknown. */
	public enum OrderState {
		FILLED("filled", 0x6BE68A), OUTBID("outbid", 0xFF8A80), UNDERCUT("undercut", 0xFF8A80), OPEN("", 0xC9D3E3);

		public final String word;
		public final int color;

		OrderState(String word, int color) {
			this.word = word;
			this.color = color;
		}
	}

	/**
	 * Filled when all of it is; outbid when someone's buy order pays more than yours; undercut when someone sells for less than your
	 * offer (a hundredth of a percent of slack, the price lists round).
	 */
	public static OrderState state(Order o, double[] bazaar) {
		if (o.percent >= 100) return OrderState.FILLED;
		if (bazaar == null || bazaar.length < 2 || o.unit <= 0) return OrderState.OPEN;
		if (o.buy && bazaar[1] > o.unit * 1.0001) return OrderState.OUTBID;
		if (!o.buy && bazaar[0] > 0 && bazaar[0] < o.unit * 0.9999) return OrderState.UNDERCUT;
		return OrderState.OPEN;
	}

	/** Whether a lore marks its item as the chosen one of a row of choices (a category, a sort order). */
	public static boolean selected(List<String> lore) {
		for (String line : lore) {
			String l = Rx.noCodes(line).strip().toLowerCase(Locale.ROOT);
			// "Currently browsing!" is what the auction browser writes under the open category (seen 4.12.2026)
			if (l.equals("selected") || l.equals("currently selected") || l.startsWith("currently selected!") || l.startsWith("currently browsing")) return true;
		}
		return false;
	}

	/** 1 for an item that says yes ("Confirm", "Confirm Purchase" ...), -1 for one that says no ("Cancel", "Deny"), 0 for any other. */
	public static int answer(String name) {
		String n = name == null ? "" : Rx.noCodes(name).strip().toLowerCase(Locale.ROOT);
		if (n.equals("confirm") || n.startsWith("confirm ") || n.equals("accept")) return 1;
		return n.equals("cancel") || n.startsWith("cancel ") || n.equals("deny") || n.equals("decline") ? -1 : 0;
	}

	/** Whether a menu title (any case) is one where you put an item up for auction: there the inventory is where you pick. */
	public static boolean creatingAuction(String title) {
		return title != null && CREATE.matcher(title.strip().toLowerCase(Locale.ROOT)).matches();
	}
}
