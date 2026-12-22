package dev.skyglass.garden;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.PageStore;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;

/**
 * Your farming weight and your ranks on Elite's leaderboards (6.12.2026, asked for) - <a href="https://eliteskyblock.com/">eliteskyblock.com</a>,
 * the farming community's site. Asked with your player and profile id, only for you, only while you farm with the card on or look at the
 * leaderboards, and seldom ({@link #WEIGHT_MS}, {@link #PLACE_MS}); in between SkyGlass counts on itself ({@link FarmWeight}).
 * <p>
 * Elite's terms (https://eliteskyblock.com/apiterms, as of 4.12.2026): a public project needs their permission first, every display that
 * uses their data links to them, an honest user agent, nobody's data but the one's who asks. So {@link #PERMITTED} stays false until they
 * have said yes: the public editions have none of this - no switch, no request. A build of one's own may use it for oneself.
 */
public final class EliteRanks {
	private EliteRanks() {
	}

	/** Elite has allowed SkyGlass as a public project. Not yet (docs/ELITE.md: how to ask). */
	static final boolean PERMITTED = false;
	public static final String SITE = "https://eliteskyblock.com/";
	private static final String API = "https://api.eliteskyblock.com/";
	static final String WEIGHT = "farmingweight", PESTS = "pests", MONTHLY = "-monthly";
	/** How often the total is asked for, how often a rank, how long a leaderboard is kept, and the quiet time after "too many" or "no". */
	private static final long WEIGHT_MS = 30 * 60_000, PLACE_MS = 10 * 60_000, TOP_MS = 5 * 60_000, QUIET_MS = 30 * 60_000;

	/** Somebody on a leaderboard. */
	record Entry(int rank, String name, double amount) {
	}

	/**
	 * Where you stand: your rank (below 1: not on it), what Elite has for you, what the leaderboard takes at least, and who is ahead - the
	 * nearest first. {@code had}: what SkyGlass itself had counted at that moment.
	 */
	record Place(int rank, double amount, double minimum, List<Entry> ahead, double had) {
	}

	/** Your farming weight as Elite worked it out, and what SkyGlass had counted then. */
	record Total(double weight, double had) {
	}

	private static final Map<String, Place> PLACES = new ConcurrentHashMap<>();
	private static final Map<String, List<Entry>> TOPS = new ConcurrentHashMap<>();
	private static final Map<String, Long> ASKED = new ConcurrentHashMap<>();
	private static volatile Total total;
	private static volatile long quietUntil;
	private static volatile String trouble = "";
	private static volatile String who = "";
	private static HttpClient client;

	// ------------------------------------------------------------------------------------------------ what the answers say (tested)

	/** Elite's name for a crop's leaderboard. */
	static String board(Crop c) {
		return switch (c) {
			case COCOA_BEANS -> "cocoa";
			default -> c.name().toLowerCase(java.util.Locale.ROOT).replace("_", "");
		};
	}

	static Place place(String json, double had) {
		JsonObject o = JsonParser.parseString(json).getAsJsonObject();
		List<Entry> ahead = new ArrayList<>(entries(o, "upcomingPlayers"));
		ahead.sort(Comparator.comparingDouble(Entry::amount));
		return new Place((int) num(o, "rank", -1), num(o, "amount", 0), num(o, "minAmount", 0), List.copyOf(ahead), had);
	}

	/** A leaderboard from its first place: each entry's rank is where it stands in the list. */
	static List<Entry> top(String json) {
		JsonObject o = JsonParser.parseString(json).getAsJsonObject();
		int offset = (int) num(o, "offset", 0);
		List<Entry> out = new ArrayList<>();
		for (Entry e : entries(o, "entries")) out.add(new Entry(offset + out.size() + 1, e.name(), e.amount()));
		return List.copyOf(out);
	}

	/** The farming weight in a profile's answer; -1 when it has none. */
	static double weight(String json) {
		JsonElement w = JsonParser.parseString(json).getAsJsonObject().get("farmingWeight");
		return w == null || !w.isJsonObject() ? -1 : num(w.getAsJsonObject(), "totalWeight", -1);
	}

	private static List<Entry> entries(JsonObject o, String key) {
		List<Entry> out = new ArrayList<>();
		JsonElement list = o.get(key);
		if (list == null || !list.isJsonArray()) return out;
		for (JsonElement e : list.getAsJsonArray()) {
			JsonObject p = e.getAsJsonObject();
			JsonElement name = p.get("ign");
			out.add(new Entry((int) num(p, "rank", -1), name == null || name.isJsonNull() ? "?" : name.getAsString(), num(p, "amount", 0)));
		}
		return out;
	}

	private static double num(JsonObject o, String key, double otherwise) {
		JsonElement e = o.get(key);
		return e == null || !e.isJsonPrimitive() ? otherwise : e.getAsDouble();
	}

	/** The next one you have not passed yet with {@code amount}; null when nobody (known) is ahead. */
	static Entry next(Place p, double amount) {
		for (Entry e : p.ahead()) if (e.amount() > amount) return e;
		return null;
	}

	/** Your rank with {@code amount}: one behind the next, else those you have passed come off the rank Elite gave; below 1: not on the leaderboard. */
	static int rank(Place p, double amount) {
		if (amount < p.minimum()) return -1;
		Entry next = next(p, amount);
		if (next != null && next.rank() > 0) return next.rank() + 1;
		return p.rank() < 1 ? p.rank() : Math.max(1, p.rank() - p.ahead().size());
	}

	// ------------------------------------------------------------------------------------------------ in the game

	/** Whether this build may ask Elite at all. */
	public static boolean available() {
		return PERMITTED || dev.skyglass.Addons.owner();
	}

	/** Whether the card is on (and may be). */
	public static boolean on() {
		return GlassConfig.get().weightHud && available();
	}

	/** "ironman" for the ranks among Ironman players, "" for everybody. */
	static String mode() {
		return GlassConfig.get().ranksOwnMode && GlassConfig.get().ironman() ? "ironman" : "";
	}

	/** Your farming weight right now: Elite's total and what you farmed since; -1 while it is not known. */
	static double weightNow() {
		Total t = total;
		return t == null ? -1 : t.weight() + FarmWeight.session() - t.had();
	}

	/** Your amount on a leaderboard right now (a crop's collection, the weight, else as Elite had it). */
	static double now(Place p, String board, Crop c) {
		if (board.startsWith(WEIGHT)) {
			double since = p.amount() + FarmWeight.session() - p.had();
			return board.equals(WEIGHT) ? Math.max(weightNow(), since) : since; // the month's leaderboard counts the month
		}
		return c == null ? p.amount() : p.amount() + FarmWeight.farmed(c) - p.had();
	}

	static Place place(String board) {
		return PLACES.get(key(board));
	}

	static List<Entry> top(String board, boolean ask) {
		if (ask) askTop(board);
		return TOPS.get(key(board));
	}

	private static String key(String board) {
		return board + "|" + mode();
	}

	/** Why there is nothing to show (yet). */
	static String state() {
		return !trouble.isEmpty() ? trouble : ids() == null ? "Waiting for your profile (enter SkyBlock once)" : "Asking eliteskyblock.com …";
	}

	/** {player, profile} without dashes, or null while Hypixel has not named the profile. */
	private static String[] ids() {
		String profile = PageStore.get().profileId();
		var user = Minecraft.getInstance().getUser();
		if (profile == null || user == null || user.getProfileId() == null) return null;
		String[] ids = {user.getProfileId().toString().replace("-", ""), profile};
		String now = ids[0] + "/" + ids[1];
		if (!now.equals(who)) { // another profile: nothing of the one before
			who = now;
			total = null;
			PLACES.clear();
			ASKED.clear();
			trouble = "";
		}
		return ids;
	}

	/** Called while you farm with the card on: the total and your ranks, when they are old enough. */
	static void refresh(Crop c) {
		if (!on()) return;
		String[] id = ids();
		if (id == null) return;
		ask("profile/" + id[0] + "/" + id[1], WEIGHT_MS, body -> {
			double w = weight(body);
			if (w >= 0) total = new Total(w, FarmWeight.session());
		});
		askPlace(WEIGHT, null, PLACE_MS);
		if (c != null) askPlace(board(c), c, PLACE_MS);
	}

	/** Your place on a leaderboard, the eight ahead of you with it. */
	static void askPlace(String board, Crop c, long every) {
		String[] id = available() ? ids() : null;
		if (id == null) return;
		String mode = mode(), key = key(board);
		ask("leaderboard/" + board + "/" + id[0] + "/" + id[1] + "?upcoming=8" + (mode.isEmpty() ? "" : "&mode=" + mode), every,
				body -> PLACES.put(key, place(body, board.startsWith(WEIGHT) ? FarmWeight.session() : c == null ? 0 : FarmWeight.farmed(c))));
	}

	private static void askTop(String board) {
		if (!available()) return;
		String mode = mode(), key = key(board);
		ask("leaderboard/" + board + "?limit=50" + (mode.isEmpty() ? "" : "&mode=" + mode), TOP_MS, body -> TOPS.put(key, top(body)));
	}

	private static synchronized void ask(String path, long every, Consumer<String> answer) {
		long now = System.currentTimeMillis();
		if (now < quietUntil || now - ASKED.getOrDefault(path, 0L) < every) return;
		ASKED.put(path, now);
		if (client == null) client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
		HttpRequest req = HttpRequest.newBuilder(URI.create(API + path)).timeout(Duration.ofSeconds(15)).header("Accept", "application/json")
				// their rule: who asks, and where to reach us
				.header("User-Agent", "SkyGlass/" + dev.skyglass.SkyGlass.version() + " (+https://github.com/Noxtryn/skyglass" + (PERMITTED ? ")" : "; a personal build)")).GET().build();
		client.sendAsync(req, HttpResponse.BodyHandlers.ofString()).whenComplete((res, e) -> {
			try {
				if (e != null) trouble = "eliteskyblock.com does not answer";
				else if (res.statusCode() == 200) {
					answer.accept(res.body());
					trouble = "";
				} else if (res.statusCode() == 404 && path.startsWith("profile/")) trouble = "eliteskyblock.com does not know this profile yet";
				else {
					if (res.statusCode() == 429 || res.statusCode() == 403) quietUntil = System.currentTimeMillis() + QUIET_MS; // they want to be left alone: so they are
					trouble = "eliteskyblock.com answered " + res.statusCode();
				}
			} catch (RuntimeException x) {
				trouble = "eliteskyblock.com answered something new";
				dev.skyglass.debug.DebugLog.error("garden.EliteRanks", x);
			}
		});
	}

	/** Elite's own page in the browser. */
	public static void openSite() {
		dev.skyglass.util.Mc.openUri(SITE);
	}
}
