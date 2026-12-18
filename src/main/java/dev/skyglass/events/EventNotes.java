package dev.skyglass.events;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.BoardTracker;
import dev.skyglass.board.Island;
import dev.skyglass.board.Mayor;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import dev.skyglass.util.Rx;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

public final class EventNotes {
	private static final String CAKE = "You claimed a New Year Cake!";
	private static final Pattern BID = Pattern.compile("^Successfully (placed|increased) your Stonk bid (?:of|by) ([\\d,]+) Coins!$");
	private static final Pattern NEXT_ITEM = Pattern.compile("^\\[NPC] Sirius: (?:First|Next) up we have an? (.+), the starting bid is ([\\d,]+) Coins!$");
	private static final Pattern SOLD = Pattern.compile("^\\[NPC] Sirius: The highest bidder was (\\w+) with a bid of ([\\d,]+) Coins!$");
	private static final Pattern HIGH_BID = Pattern.compile("^(?:Current (?:highest )?bid|Highest bid):\\s*([\\d,]{1,19})(?: Coins?)?$", 2);
	private static final String NO_BIDS = "[NPC] Sirius: No one made any bids!";
	private static final long AGAIN_MS = 900000L;
	private static final long STONKS_LEAD = 300000L;
	private static final long AUCTION_MS = 120000L;
	private static final Pattern HIKER = Pattern.compile("^\\[NPC] Hungry Hiker: (?:The food I want is|I asked for food that is) (.+)\\.$");
	private static final long DAY_MS = 86400000L;
	private static long ticketsSaidAt;
	private static String item;
	private static String value;
	private static int valueColor;
	private static long auctionAt;
	private static long cakeSaidAt;
	private static Object auctionWorld;
	private static boolean resolved;
	private static long leadingBid;
	private static long previousLotQuote;
	private static int ticks;

	private EventNotes() {
	}

	static EventNotes.Bid bid(String plain) {
		Matcher m = BID.matcher(plain);
		return m.matches() ? new EventNotes.Bid(m.group(1).equals("increased"), Long.parseLong(m.group(2).replace(",", ""))) : null;
	}

	static String[] nextItem(String plain) {
		Matcher m = NEXT_ITEM.matcher(plain);
		return m.matches() ? new String[]{m.group(1), m.group(2)} : null;
	}

	static long stonksEnd(long at) {
		return 1560275700000L + (Math.floorDiv(at - 1560275700000L, 37200000L) + 1L) * 37200000L;
	}

	static int celebration(long now) {
		SbTime.Date d = SbTime.at(now);
		return d.month() == 12 && d.day() >= 29 ? d.year() : 0;
	}

	static String hiker(String plain) {
		Matcher m = HIKER.matcher(plain);
		if (!m.matches()) {
			return null;
		} else {
			String var2 = m.group(1);

			return switch (var2) {
				case "from a cow" -> "Steak";
				case "meat from a fowl" -> "Cooked Chicken";
				case "red on the inside, green on the outside" -> "Melon Slice";
				case "a cooked potato" -> "Baked Potato";
				case "a stew" -> "Rabbit Stew";
				case "a grilled meat" -> "Cooked Porkchop";
				case "red and crunchy" -> "Apple";
				case "made of wheat" -> "Bread";
				default -> null;
			};
		}
	}

	public static void onChat(String t) {
		GlassConfig c = GlassConfig.get();
		long now = System.currentTimeMillis();
		if (t.equals("You claimed a New Year Cake!")) {
			int year = celebration(now);
			if (year > 0) {
				c.cakeClaimed.put(profile(), year);
				GlassConfig.save();
			}
		} else if (t.startsWith("Successfully ")) {
			EventNotes.Bid b = bid(t);
			if (b == null) {
				return;
			}

			boolean sameRound = c.stonksBidAt > 0L && stonksEnd(c.stonksBidAt) == stonksEnd(now);
			c.stonksBid = b.coins() + (b.more() && sameRound ? c.stonksBid : 0L);
			c.stonksBidAt = now;
			GlassConfig.save();
		} else if (t.startsWith("You claimed Carnival Ticket") || t.startsWith("[NPC] Carnival Leader: You've already claimed your Carnival Tickets")) {
			c.carnivalDay.put(profile(), Math.floorDiv(now, 86400000L));
			GlassConfig.save();
		} else if (c.hungryHiker && t.startsWith("[NPC] Hungry Hiker: ")) {
			String food = hiker(t);
			if (food != null) {
				Titles.show("HUNGRY HIKER", "wants: " + food, 9167723);
			}
		} else if (t.startsWith("[NPC] Sirius: ") && BoardReader.island() == Island.DARK_AUCTION) {
			syncAuction(Minecraft.getInstance());
			String[] n = nextItem(t);
			if (n != null) {
				BoardState board = BoardReader.state();
				previousLotQuote = item != null && board != null ? highBid(board.lines) : 0L;
				item = n[0];
				resolved = false;
				leadingBid = 0L;
				value = "from " + n[1];
				valueColor = 15002356;
				auctionAt = now;
				return;
			}

			Matcher m = SOLD.matcher(t);
			if (item == null || !m.matches() && !t.startsWith("[NPC] Sirius: No one made any bids!")) {
				return;
			}

			resolved = true;
			value = m.matches() ? "sold " + m.group(2) : "no bids";
			valueColor = m.matches() ? 16766827 : 9344678;
			auctionAt = now;
		}
	}

	private static String profile() {
		String p = BoardTracker.profileName();
		return p == null ? "" : p.toLowerCase(Locale.ROOT);
	}

	public static String[] auction() {
		syncAuction(Minecraft.getInstance());
		return GlassConfig.get().darkAuctionRow && item != null && System.currentTimeMillis() - auctionAt <= 120000L ? new String[]{item, value} : null;
	}

	static long highBid(List<String> lines) {
		for (String raw : lines) {
			Matcher m = HIGH_BID.matcher(Rx.noCodes(raw).strip());
			if (m.matches()) {
				try {
					return Long.parseLong(m.group(1).replace(",", ""));
				} catch (NumberFormatException var5) {
					return 0L;
				}
			}
		}

		return 0L;
	}

	private static void syncAuction(Minecraft mc) {
		if (auctionWorld != mc.level || BoardReader.island() != Island.DARK_AUCTION) {
			auctionWorld = mc.level;
			item = null;
			value = null;
			auctionAt = 0L;
			leadingBid = 0L;
			previousLotQuote = 0L;
			resolved = false;
		}
	}

	static boolean stonksReminderDue(long bidAt, long warnedRound, long now) {
		if (bidAt <= 0L) {
			return false;
		} else {
			long end = stonksEnd(bidAt);
			return end != warnedRound && now < end && end - now <= 300000L;
		}
	}

	public static int auctionColor() {
		return valueColor;
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(EventNotes::tick);
	}

	private static void tick(Minecraft mc) {
		if (++ticks % 20 == 0) {
			syncAuction(mc);
			BoardState st = BoardReader.state();
			if (mc.player != null && BoardReader.onHypixel() && st != null && st.skyblock) {
				if (item != null && !resolved) {
					long bid = highBid(st.lines);
					if (bid != previousLotQuote) {
						previousLotQuote = 0L;
					}

					if (bid > leadingBid && previousLotQuote == 0L) {
						leadingBid = bid;
						value = "highest " + String.format(Locale.ROOT, "%,d", bid);
						valueColor = 16766827;
						auctionAt = System.currentTimeMillis();
					}
				}

				if (!Titles.busy()) {
					GlassConfig c = GlassConfig.get();
					long now = System.currentTimeMillis();
					if (c.stonksBidAt > 0L) {
						long end = stonksEnd(c.stonksBidAt);
						long left = end - now;
						if (left <= 0L) {
							c.stonksBidAt = 0L;
							c.stonksBid = 0L;
							GlassConfig.save();
						} else if (c.stonksReminder && stonksReminderDue(c.stonksBidAt, c.stonksWarnedRound, now)) {
							c.stonksWarnedRound = end;
							GlassConfig.save();
							Titles.show(
								"STONKS AUCTION", "ends in " + Math.max(1L, (left + 59999L) / 60000L) + " min - your bid: " + String.format(Locale.ROOT, "%,d", c.stonksBid), 16766827
							);
							return;
						}
					}

					if (c.carnivalTickets
						&& now - ticketsSaidAt > 900000L
						&& !profile().isEmpty()
						&& BoardReader.island() == Island.HUB
						&& Mayor.hasPerk("Chivalrous Carnival")
						&& c.carnivalDay.getOrDefault(profile(), 0L) != Math.floorDiv(now, 86400000L)) {
						ticketsSaidAt = now;
						Titles.show("CARNIVAL TICKETS", "Today's are free at the Carnival Leader", 16751467);
					} else {
						int year = c.cakeReminder ? celebration(now) : 0;
						if (year != 0 && now - cakeSaidAt >= 900000L && !profile().isEmpty() && c.cakeClaimed.getOrDefault(profile(), 0) != year) {
							cakeSaidAt = now;
							Titles.show("NEW YEAR CAKE", "Yours is free at the Baker in the Hub", 16743129);
						}
					}
				}
			}
		}
	}

	record Bid(boolean more, long coins) {
	}
}
