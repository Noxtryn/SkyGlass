package dev.skyglass.data;
import dev.skyglass.inventory.Accessories;
import dev.skyglass.util.Rx;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.Map.Entry;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.world.item.ItemStack;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import java.io.Reader;
import java.io.Writer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

/**
 * Item prices, loaded in the background while you play on Hypixel, from the same price service Skyblocker uses (hysky.de): the Bazaar
 * (every 2 minutes), the lowest BIN of every auction item (every 3 minutes), the average lowest BIN of the last day and of the last three days
 * (every 30 minutes), NPC sell prices and Rift motes prices (every 6 hours). Names and museum data of all items come from Hypixel's public
 * item list (every 6 hours). If hysky.de does not answer, the Bazaar falls back to Hypixel's own API and the lowest BINs to moulberry.codes.
 * The last values are kept in config/skyglass/prices.json, so tooltips have prices right after a start. Nothing is sent but the requests
 * themselves; switch it off with Inventory > Item info &amp; prices.
 */
public final class Prices {
	private Prices() {
	}

	private static final String HYSKY = "https://hysky.de/api/";
	private static final String ITEMS_URL = "https://api.hypixel.net/v2/resources/skyblock/items";

	/** Bazaar: id -> {instant buy price, instant sell price}. */
	private static volatile Map<String, double[]> bazaar = Map.of();
	private static volatile Map<String, Double> bin = Map.of();
	private static volatile Map<String, Double> avg1 = Map.of();
	private static volatile Map<String, Double> avg3 = Map.of();
	private static volatile Map<String, Double> npc = Map.of();
	private static volatile Map<String, Double> motes = Map.of();
	/** SkyBlock id -> item name (for the auction / bazaar search suggestions). */
	private static volatile Map<String, String> names = Map.of();
	/** Museum items from the item list: id -> category, donation xp, armor set (empty for single items). */
	public record MuseumItem(String id, String name, String category, int xp, String set) {
	}

	private static volatile Map<String, MuseumItem> museum = Map.of();

	/** One cost of a star or what salvaging gives: an essence ("WITHER") or an item id, and how many. */
	public record Cost(String essence, String item, int amount) {
	}

	/** From Hypixel's item list: the cost of each star (id -> star 1, 2, …) and what salvaging the item gives. */
	private static volatile Map<String, List<List<Cost>>> stars = Map.of();
	private static volatile Map<String, List<Cost>> salvages = Map.of();

	public static List<List<Cost>> stars(String id) {
		return id == null ? null : stars.get(id);
	}

	public static List<Cost> salvage(String id) {
		return id == null ? null : salvages.get(id);
	}

	/** A gemstone slot of an item (1.55.3): its kind ("AMBER", "COMBAT") and what unlocking it costs (nothing: open from the start). */
	public record GemSlot(String type, long coins, List<Cost> costs) {
		public boolean free() {
			return coins <= 0 && costs.isEmpty();
		}
	}

	private static volatile Map<String, List<GemSlot>> gemSlots = Map.of();

	public static List<GemSlot> gemSlots(String id) {
		return id == null ? null : gemSlots.get(id);
	}

	private static void cost(JsonElement ce, List<Cost> out) {
		if (ce == null || !ce.isJsonObject()) return;
		JsonObject c = ce.getAsJsonObject();
		String type = c.has("type") ? c.get("type").getAsString() : "";
		int amount = c.has("amount") ? c.get("amount").getAsInt() : 0;
		if (amount <= 0) return;
		if ("ESSENCE".equals(type) && c.has("essence_type")) out.add(new Cost(c.get("essence_type").getAsString(), null, amount));
		else if ("ITEM".equals(type) && c.has("item_id")) out.add(new Cost(null, c.get("item_id").getAsString(), amount));
	}

	/** One thing to load: its addresses (the first, then the next one after a failure), how to read it and how often. */
	private static final class Feed {
		final String[] urls;
		final Reader2 reader;
		final long every;
		volatile long next;
		volatile int source;

		Feed(long every, Reader2 reader, String... urls) {
			this.urls = urls;
			this.reader = reader;
			this.every = every;
		}
	}

	private static final List<Prices.Feed> FEEDS = List.of(
		new Prices.Feed(21600000L, Prices::readItems, "https://api.hypixel.net/v2/resources/skyblock/items"),
		new Prices.Feed(120000L, Prices::readBazaar, "https://hysky.de/api/bazaar", "https://api.hypixel.net/v2/skyblock/bazaar"),
		new Prices.Feed(180000L, Prices::readBin, "https://hysky.de/api/auctions/lowestbins", "https://moulberry.codes/lowestbin.json"),
		new Prices.Feed(1800000L, j -> avg1 = flat(j, avg1), "https://hysky.de/api/auctions/lowestbins/average?days=1"),
		new Prices.Feed(1800000L, j -> avg3 = flat(j, avg3), "https://hysky.de/api/auctions/lowestbins/average?days=3"),
		new Prices.Feed(21600000L, j -> npc = merge(flat(j, Map.of()), npc), "https://hysky.de/api/npcprice"),
		new Prices.Feed(21600000L, j -> motes = flat(j, motes), "https://hysky.de/api/motesprice"),
		new Prices.Feed(86400000L, Enchants::read, "https://raw.githubusercontent.com/hannibal002/SkyHanni-REPO/main/constants/Enchants.json")
	);

	private static long lastSave;
	private static final AtomicBoolean BUSY = new AtomicBoolean();
	private static HttpClient http;
	private static Path cache;

	public static void init() {
		cache = GlassConfig.dir().resolve("prices.json");
		load();
		ClientTickEvents.END_CLIENT_TICK.register(Prices::tick);
	}

	/** For {@code /sg status}: how many prices are loaded and how old the saved file is. */
	public static String status() {
		String age = "no file";
		try {
			if (cache != null && java.nio.file.Files.exists(cache)) {
				long min = (System.currentTimeMillis() - java.nio.file.Files.getLastModifiedTime(cache).toMillis()) / 60_000;
				age = min < 60 ? min + " min old" : min / 60 + " h old";
			}
		} catch (java.io.IOException ignored) {
			age = "file unreadable";
		}
		return "Bazaar " + bazaar.size() + ", BIN " + bin.size() + ", NPC " + npc.size() + " (" + age + ")";
	}

	public static double[] bazaar(String id) {
		return id == null ? null : bazaar.get(id);
	}

	public static Double bin(String key) {
		return key == null ? null : bin.get(key);
	}

	/** Average lowest BIN over the last day ({@code days} 1) or the last three days (3). */
	public static Double avg(String key, int days) {
		return key == null ? null : (days == 1 ? avg1 : avg3).get(key);
	}

	public static Double npc(String id) {
		return id == null ? null : npc.get(id);
	}

	public static Double motes(String id) {
		return id == null ? null : motes.get(id);
	}

	public static Map<String, String> names() {
		return names;
	}

	public static Map<String, MuseumItem> museum() {
		return museum;
	}

	private static boolean onHypixel(Minecraft mc) {
		var server = mc.getCurrentServer();
		return server != null && server.ip != null && server.ip.toLowerCase(Locale.ROOT).contains("hypixel");
	}

	private static void tick(Minecraft mc) {
		if (!GlassConfig.get().prices || !onHypixel(mc) || BUSY.get()) return;
		long now = System.currentTimeMillis();
		for (Feed f : FEEDS) {
			if (now < f.next) continue;
			f.next = now + f.every;
			fetch(f);
			return; // one request at a time
		}
	}

	private interface Reader2 {
		void read(JsonElement json);
	}

	private static void fetch(Feed f) {
		if (!BUSY.compareAndSet(false, true)) return;
		String url = f.urls[f.source % f.urls.length];
		if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build();
		HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30)).header("User-Agent", "SkyGlass").GET().build();
		http.sendAsync(req, HttpResponse.BodyHandlers.ofInputStream()).whenComplete((res, err) -> {
			try {
				if (err != null) throw err;
				if (res.statusCode() != 200) throw new IllegalStateException("HTTP " + res.statusCode());
				try (Reader r = new java.io.InputStreamReader(res.body(), StandardCharsets.UTF_8)) {
					f.reader.read(JsonParser.parseReader(r));
				}
				if (System.currentTimeMillis() - lastSave > 5 * 60_000L) save();
			} catch (Throwable t) {
				SkyGlass.LOGGER.warn("Could not load {}: {}", url, t.toString());
				f.source++; // next time the other address, and soon
				f.next = System.currentTimeMillis() + 30_000L;
			} finally {
				BUSY.set(false);
			}
		});
	}

	/** {"ID": number, ...} -> map; keeps {@code old} when the answer has nothing in it. */
	static Map<String, Double> flat(JsonElement json, Map<String, Double> old) {
		Map<String, Double> out = new HashMap<>();
		for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
			JsonElement v = e.getValue();
			if (v != null && v.isJsonPrimitive() && v.getAsJsonPrimitive().isNumber()) out.put(e.getKey(), v.getAsDouble());
		}
		return out.isEmpty() ? old : out;
	}

	private static Map<String, Double> merge(Map<String, Double> first, Map<String, Double> rest) {
		Map<String, Double> out = new HashMap<>(rest);
		out.putAll(first);
		return out;
	}

	/** hysky.de: {"ID": {"buyPrice": .., "sellPrice": ..}}; Hypixel: {"products": {"ID": {"quick_status": {...}}}}. */
	static void readBazaar(JsonElement json) {
		JsonObject root = json.getAsJsonObject();
		JsonObject products = root.has("products") ? root.getAsJsonObject("products") : root;
		Map<String, double[]> out = new HashMap<>();
		for (Map.Entry<String, JsonElement> e : products.entrySet()) {
			if (!e.getValue().isJsonObject()) continue;
			JsonObject o = e.getValue().getAsJsonObject();
			JsonObject q = o.has("quick_status") ? o.getAsJsonObject("quick_status") : o;
			JsonElement buy = q.get("buyPrice"), sell = q.get("sellPrice");
			if (buy == null || sell == null || buy.isJsonNull() || sell.isJsonNull()) continue;
			out.put(e.getKey(), new double[] {buy.getAsDouble(), sell.getAsDouble()});
		}
		if (!out.isEmpty()) bazaar = out;
	}

	/** The picture of a SkyBlock item (see {@link Icons}). */
	public static net.minecraft.world.item.ItemStack icon(String id) {
		return Icons.of(id);
	}

	static void readItems(JsonElement json) {
		Map<String, Double> np = new HashMap<>();
		Map<String, String> nm = new HashMap<>();
		Map<String, MuseumItem> mu = new HashMap<>();
		Map<String, String> acc = new HashMap<>();
		Map<String, List<List<Cost>>> st = new HashMap<>();
		Map<String, List<Cost>> sv = new HashMap<>();
		Map<String, List<GemSlot>> gs = new HashMap<>();
		for (JsonElement el : json.getAsJsonObject().getAsJsonArray("items")) {
			JsonObject o = el.getAsJsonObject();
			if (!o.has("id")) continue;
			String id = o.get("id").getAsString();
			// stars and salvage (dungeon items, …): what each star costs, what salvaging gives
			if (o.has("upgrade_costs") && o.get("upgrade_costs").isJsonArray()) {
				List<List<Cost>> tiers = new java.util.ArrayList<>();
				for (JsonElement tier : o.getAsJsonArray("upgrade_costs")) {
					if (!tier.isJsonArray()) continue;
					List<Cost> cs = new java.util.ArrayList<>();
					for (JsonElement ce : tier.getAsJsonArray()) cost(ce, cs);
					tiers.add(List.copyOf(cs));
				}
				if (!tiers.isEmpty()) st.put(id, List.copyOf(tiers));
			}
			if (o.has("salvages") && o.get("salvages").isJsonArray()) {
				List<Cost> cs = new java.util.ArrayList<>();
				for (JsonElement ce : o.getAsJsonArray("salvages")) cost(ce, cs);
				if (!cs.isEmpty()) sv.put(id, List.copyOf(cs));
			}
			// gemstone slots and what unlocking them costs (coins and gemstones)
			if (o.has("gemstone_slots") && o.get("gemstone_slots").isJsonArray()) {
				List<GemSlot> slots = new java.util.ArrayList<>();
				for (JsonElement se : o.getAsJsonArray("gemstone_slots")) {
					if (!se.isJsonObject() || !se.getAsJsonObject().has("slot_type")) continue;
					JsonObject so = se.getAsJsonObject();
					long coins = 0;
					List<Cost> cs = new java.util.ArrayList<>();
					if (so.has("costs") && so.get("costs").isJsonArray()) {
						for (JsonElement ce : so.getAsJsonArray("costs")) {
							if (ce.isJsonObject() && ce.getAsJsonObject().has("coins")) coins += ce.getAsJsonObject().get("coins").getAsLong();
							else cost(ce, cs);
						}
					}
					slots.add(new GemSlot(so.get("slot_type").getAsString(), coins, List.copyOf(cs)));
				}
				if (!slots.isEmpty()) gs.put(id, List.copyOf(slots));
			}
			if (o.has("npc_sell_price")) np.put(id, o.get("npc_sell_price").getAsDouble());
			// accessories and their rarity: new ones join the accessory helper's table
			if (o.has("category") && "ACCESSORY".equals(o.get("category").getAsString()) && o.has("tier")) acc.put(id, o.get("tier").getAsString());
			// what the item looks like: its vanilla material (and damage value), for heads the skin, glint and leather colour
			String mat = o.has("material") ? o.get("material").getAsString() : "";
			String skin = "";
			if (o.has("skin") && o.get("skin").isJsonObject() && o.getAsJsonObject("skin").has("value")) skin = o.getAsJsonObject("skin").get("value").getAsString();
			else if (o.has("skin") && o.get("skin").isJsonPrimitive()) skin = o.get("skin").getAsString();
			if (!mat.isEmpty()) {
				Icons.learn(id, mat, o.has("durability") ? o.get("durability").getAsInt() : 0, skin, o.has("glowing") && o.get("glowing").getAsBoolean(),
						o.has("color") ? o.get("color").getAsString() : null, o.has("tier") ? o.get("tier").getAsString() : "", o.has("name") ? o.get("name").getAsString().replaceAll("\u00a7.", "") : "",
						o.has("item_model") && o.get("item_model").isJsonPrimitive() ? o.get("item_model").getAsString() : null);
			}
			if (o.has("name")) nm.put(id, dev.skyglass.util.Rx.noCodes(o.get("name").getAsString()));
			if (o.has("museum_data") && o.get("museum_data").isJsonObject()) {
				JsonObject m = o.getAsJsonObject("museum_data");
				String cat = m.has("category") ? m.get("category").getAsString() : m.has("type") ? m.get("type").getAsString() : "";
				int xp = m.has("donation_xp") ? m.get("donation_xp").getAsInt() : 0;
				String set = "";
				if (m.has("armor_set_donation_xp") && m.get("armor_set_donation_xp").isJsonObject()) {
					for (Map.Entry<String, JsonElement> se : m.getAsJsonObject("armor_set_donation_xp").entrySet()) {
						set = se.getKey();
						xp = se.getValue().getAsInt();
					}
				}
				String name = o.has("name") ? dev.skyglass.util.Rx.noCodes(o.get("name").getAsString()) : id;
				mu.put(id, new MuseumItem(id, name, cat, xp, set));
			}
		}
		if (!mu.isEmpty()) museum = mu;
		if (!np.isEmpty()) npc = merge(npc, np);
		if (!nm.isEmpty()) names = nm;
		if (!st.isEmpty()) stars = st;
		if (!sv.isEmpty()) salvages = sv;
		if (!gs.isEmpty()) gemSlots = gs;
		dev.skyglass.inventory.Accessories.learn(acc);
	}

	private record Cache(Map<String, double[]> bazaar, Map<String, Double> bin, Map<String, Double> npc, Map<String, String> names, Map<String, MuseumItem> museum,
			Map<String, Double> avg1, Map<String, Double> avg3, Map<String, Double> motes) {
	}

	private static void save() {
		lastSave = System.currentTimeMillis();
		try (Writer w = Files.newBufferedWriter(cache, StandardCharsets.UTF_8)) {
			new Gson().toJson(new Cache(bazaar, bin, npc, names, museum, avg1, avg3, motes), w);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not save the price cache: {}", e.toString());
		}
	}

	private static void load() {
		if (cache == null || !Files.exists(cache)) return;
		try (Reader r = Files.newBufferedReader(cache, StandardCharsets.UTF_8)) {
			Cache c = new Gson().fromJson(r, Cache.class);
			if (c == null) return;
			if (c.bazaar() != null) bazaar = c.bazaar();
			if (c.bin() != null) bin = c.bin();
			if (c.npc() != null) npc = c.npc();
			if (c.names() != null) names = c.names();
			if (c.museum() != null) museum = c.museum();
			if (c.avg1() != null) avg1 = c.avg1();
			if (c.avg3() != null) avg3 = c.avg3();
			if (c.motes() != null) motes = c.motes();
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not read the price cache: {}", e.toString());
		}
	}

	/** 1,234 / 12.3k / 4.56M / 1.2B. */
	public static String fmt(double v) {
		double a = Math.abs(v);
		if (a >= 1e9) return trim(v / 1e9) + "B";
		if (a >= 1e6) return trim(v / 1e6) + "M";
		if (a >= 1e4) return trim(v / 1e3) + "k";
		if (a >= 100) return String.format(Locale.ROOT, "%,d", Math.round(v));
		return trim(v);
	}

	private static String trim(double v) {
		String s = String.format(Locale.ROOT, v >= 100 ? "%.0f" : v >= 10 ? "%.1f" : "%.2f", v);
		if (s.contains(".")) s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
		return s;
	}

	private static volatile long binUpdatedAt;

	public static Double freshBin(String id) {
		return freshBinAt(binUpdatedAt, System.currentTimeMillis()) ? bin(id) : null;
	}

	static boolean freshBinAt(long updated, long now) {
		return updated > 0L && now >= updated && now - updated <= 360000L;
	}

	private static void readBin(JsonElement payload) {
		Map<String, Double> snapshot = flat(payload, Map.of());
		if (!snapshot.isEmpty()) {
			bin = snapshot;
			binUpdatedAt = System.currentTimeMillis();
		}
	}
}
