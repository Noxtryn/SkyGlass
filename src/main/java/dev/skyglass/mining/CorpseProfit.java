package dev.skyglass.mining;

import dev.skyglass.pace.Beat;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.garden.Visitors;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;

/**
 * What a frozen corpse was worth: the loot it gave (lowest BIN, else Bazaar, else NPC - on Ironman what the NPC pays) minus the key it
 * cost - Tungsten, Umber and Skeleton keys; a Lapis corpse needs none, and a key the Resourceful perk saved costs nothing. After the loot
 * list a short line floats up from the crosshair (no chat line; a moment, so it follows Notifications > Moments), and the keys of the
 * session go to the profit tracker.
 * <p>
 * 1.57.1: every kind is counted for the session - how many, what their loot was worth, what their keys cost - as rows of the profit card
 * ({@link #rows}), and the corpse's loot block in the chat becomes one line with its value (chat/ChatBlocks reads {@link #last}).
 */
public final class CorpseProfit {
	private CorpseProfit() {
	}

	private static final Pattern START = Pattern.compile("^(\\w+) CORPSE LOOT!$");
	// a number starts with a digit (1.56.29: "[\d,]+" took a lone "," too, and Long.parseLong threw in the chat listener)
	private static final Pattern TIMES = Pattern.compile("^(.+?) x(\\d[\\d,]*)$");
	private static final Pattern PLUS = Pattern.compile("^\\+?(\\d[\\d,]*)x? (.+)$");
	/** The symbols in front of a loot name (compiled once, 1.57.1: a regular expression was compiled for every loot line). */
	private static final Pattern LEAD = Pattern.compile("^[^\\p{L}\\d]+");

	/**
	 * (1.57.1) The kinds in the order the profit card lists them, and their colours: the corpse ESP's (Lapis blue, Tungsten grey, Umber
	 * orange, Vanguard gold), a little lighter so they read on the glass.
	 */
	private static final String[] KINDS = {"LAPIS", "TUNGSTEN", "UMBER", "VANGUARD"};
	private static final int[] KIND_COLORS = {0x6B8CFF, 0xC8CDD6, 0xFFA24A, 0xFFD76B};

	private static String kind;
	private static double loot;
	private static int items;
	private static long startedAt;
	private static boolean keySaved;
	private static long savedAt;
	/**
	 * (1.57.1) This session by kind: {corpses, what their loot was worth, what their keys cost, keys used}. Only the keys come off the
	 * profit: the loot itself is already counted by the tracker as it enters your inventory and sacks. A kind Hypixel adds later is listed
	 * behind the four known ones.
	 */
	private static final Map<String, double[]> SESSION = new LinkedHashMap<>();

	/** The corpse whose loot list ended last (1.57.1): its kind, its loot lines, loot minus key, and when. */
	public record Last(String kind, int items, double net, long at) {
	}

	private static Last last;

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay || !GlassConfig.get().corpseProfit) return;
			try {
				onLine(message.getString());
			} catch (RuntimeException dbgEx) {
				dev.skyglass.debug.DebugLog.error("mining.CorpseProfit:68", dbgEx);
				// an odd loot line (a number too big for a long) must never break the chat
			}
		});
		Beat.end("mining.CorpseProfit", mc -> {
			if (kind != null && System.currentTimeMillis() - startedAt > 2500) finish(); // the closing line did not come
		});
	}

	/** One chat line: the start of a corpse's loot list, a line of it, or its closing line. */
	private static void onLine(String raw) {
		String t = raw.trim();
		if (t.startsWith("LUCKY! Your Resourceful perk saved your key")) {
			savedAt = System.currentTimeMillis();
			if (kind != null) keySaved = true;
			return;
		}
		Matcher m = START.matcher(t);
		if (m.matches()) {
			kind = m.group(1).toUpperCase(Locale.ROOT);
			loot = 0;
			items = 0;
			startedAt = System.currentTimeMillis();
			keySaved = startedAt - savedAt < 3000;
			return;
		}
		if (kind == null) return;
		if (t.startsWith("▬▬▬")) { // the closing line
			finish();
			return;
		}
		if (t.isEmpty() || !raw.startsWith("  ")) return;
		double v = lineValue(t);
		loot += v;
		Finds.add(t, v); // 15.12.2026: the best of the session
		items++;
	}

	/**
	 * What one loot line is worth to you (1.57.1, also for the compact Nucleus line in the chat): "Name x2", "+1,500 Name" or just "Name",
	 * at {@link Visitors#price} - on an Ironman profile what the NPC pays. 0 for what is no item (powder, XP) or not known.
	 */
	public static double lineValue(String trimmed) {
		String name = trimmed;
		long count = 1;
		try {
			Matcher x = TIMES.matcher(trimmed);
			Matcher p = PLUS.matcher(trimmed);
			if (x.matches()) {
				name = x.group(1);
				count = Long.parseLong(x.group(2).replace(",", ""));
			} else if (p.matches()) {
				name = p.group(2);
				count = Long.parseLong(p.group(1).replace(",", ""));
			}
		} catch (NumberFormatException e) {
			return 0; // a count too big for a long: no value rather than a broken chat line
		}
		name = LEAD.matcher(name).replaceFirst("").trim(); // symbols in front of the name
		double price = Visitors.price(name);
		return price > 0 ? price * count : 0;
	}

	/** The key a corpse of this kind needs, by its SkyBlock id; null for a Lapis corpse (or a kind not known), which needs none. */
	private static String keyOf(String k) {
		return switch (k) {
			case "TUNGSTEN" -> "TUNGSTEN_KEY";
			case "UMBER" -> "UMBER_KEY";
			case "VANGUARD" -> "SKELETON_KEY";
			default -> null;
		};
	}

	private static void finish() {
		String k = kind;
		kind = null;
		if (k == null || items == 0) return;
		String keyId = keyOf(k);
		// the key: what it is worth to you (1.57.0: on Ironman what the NPC pays, not the Bazaar)
		double key = keyId != null && !keySaved ? dev.skyglass.data.ItemValue.unit(keyId) : 0;
		double net = loot - key;
		double[] s = SESSION.computeIfAbsent(k, x -> new double[4]);
		s[0]++;
		s[1] += loot;
		s[2] += key;
		if (key > 0) s[3]++;
		if (key > 0) ShaftHunt.gain(keyId, -key);
		last = new Last(k, items, net, System.currentTimeMillis());
		// no chat line (asked for): what the corpse brought floats up from the crosshair instead - a moment, not an answer to a key of
		// yours, so the archived Moments switch hides it (1.56.29: it always showed)
		dev.skyglass.gui.LuckShow.pop(nice(k) + " corpse " + (net >= 0 ? "+" : "-") + Prices.fmt(Math.abs(net)), net >= 0 ? 0x6BE68A : 0xFF6A5C, null);
	}

	// ------------------------------------------------------------------------------------------------ for others (1.57.1)

	/** The corpse that was looted last, or null. */
	public static Last last() {
		return last;
	}

	/** "UMBER CORPSE LOOT!" -> "UMBER"; null when the line is no corpse's heading. */
	public static String kindOf(String heading) {
		Matcher m = START.matcher(heading.strip());
		return m.matches() ? m.group(1).toUpperCase(Locale.ROOT) : null;
	}

	/** "UMBER" -> "Umber". */
	public static String nice(String k) {
		return k.isEmpty() ? k : k.charAt(0) + k.substring(1).toLowerCase(Locale.ROOT);
	}

	/** A kind's colour (0xRRGGBB): the corpse ESP's, lighter; a kind not known is white. */
	public static int color(String k) {
		for (int i = 0; i < KINDS.length; i++) if (KINDS[i].equals(k)) return KIND_COLORS[i];
		return 0xE4EAF4;
	}

	/** How many corpses were looted this session. */
	public static int looted() {
		int n = 0;
		for (double[] s : SESSION.values()) n += (int) s[0];
		return n;
	}

	/** A new session (/skyglass profit reset): the keys and the kinds start at nothing. */
	public static void reset() {
		SESSION.clear();
	}

	/**
	 * The corpse rows of the mining card, one per kind looted this session: "Umber ×3", the keys it cost in grey and what its loot was
	 * worth (the loot is in the card's item list already).
	 */
	public static void rows(dev.skyglass.ui.Widget w) {
		for (String k : KINDS) row(w, k, SESSION.get(k));
		for (Map.Entry<String, double[]> e : SESSION.entrySet()) {
			boolean known = false;
			for (String k : KINDS) known |= k.equals(e.getKey());
			if (!known) row(w, e.getKey(), e.getValue());
		}
	}

	/** All kinds in one row, for a card that has other things to say. */
	public static void sum(dev.skyglass.ui.Widget w) {
		double[] all = new double[4];
		for (double[] s : SESSION.values()) for (int i = 0; i < 4; i++) all[i] += s[i];
		if (all[0] <= 0) return;
		w.row(null, "Corpses ×" + (int) all[0], dev.skyglass.ui.Ui.FIELD, all[1] >= 1 ? "+" + Prices.fmt(all[1]) : "-", all[2] >= 1 ? "-" + Prices.fmt(all[2]) + " keys" : "").sign(dev.skyglass.ui.Signs.SKULL);
	}

	private static void row(dev.skyglass.ui.Widget w, String k, double[] s) {
		if (s == null || s[0] <= 0) return;
		String value = s[1] >= 1 ? "+" + Prices.fmt(s[1]) : "-";
		String keys = s[2] >= 1 ? "-" + Prices.fmt(s[2]) + (s[3] > 1 ? " keys" : " key") : "";
		w.row(null, nice(k) + " ×" + (int) s[0], 0xFF000000 | color(k), value, keys).sign(dev.skyglass.ui.Signs.SKULL);
	}
}
