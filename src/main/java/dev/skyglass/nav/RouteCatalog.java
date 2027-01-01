package dev.skyglass.nav;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.mining.ShaftRoutes;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

/**
 * The public route catalog of waypointermod.com: search it, read one route, and the picks - one route per material
 * (data/route_picks.json, pointers only). Routes belong to their authors and are downloaded when the player asks, never shipped.
 */
public final class RouteCatalog {
	/**
	 * One route as the catalog lists it. material: what a pick is for, or "Update" ("" in a search). version and about (what its
	 * author wrote, one line) are 0 and "" for a pick - the mod ships only the pointer.
	 */
	public record Listing(String id, String title, String author, String zone, int points, int downloads, String material, int version, String about) {
		public Listing(String id, String title, String author, String zone, int points, int downloads, String material) {
			this(id, title, author, zone, points, downloads, material, 0, "");
		}
		/** "crystal_hollows" as "Crystal Hollows". */
		public String zoneName() {
			StringBuilder b = new StringBuilder();
			for (String w : zone.split("_")) if (!w.isEmpty()) b.append(b.isEmpty() ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
			return b.toString();
		}
	}

	private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{1,48}"), ZONE = Pattern.compile("[a-z0-9_]{1,40}");
	private static List<Listing> picks;

	private RouteCatalog() { }

	/** A catalog id from an id or a share link, or null. */
	public static String id(String text) {
		String t = text == null ? "" : text.strip();
		return ID.matcher(t).matches() ? t : shareId(t);
	}

	/** One route per material, as shipped with the mod. */
	public static synchronized List<Listing> picks() {
		if (picks != null) return picks;
		List<Listing> out = new ArrayList<>();
		try (var in = RouteCatalog.class.getResourceAsStream("/assets/skyglass/data/route_picks.json")) {
			if (in != null) for (var e : JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("picks")) {
				JsonObject o = e.getAsJsonObject();
				out.add(new Listing(o.get("id").getAsString(), o.get("title").getAsString(), o.get("author").getAsString(), o.get("zone").getAsString(),
						o.get("points").getAsInt(), -1, o.get("material").getAsString()));
			}
		} catch (IOException | RuntimeException e) {
			dev.skyglass.SkyGlass.LOGGER.warn("SkyGlass: the route picks could not be read", e);
		}
		return picks = List.copyOf(out);
	}

	/** The shelves of the library and the catalog. */
	public enum Shelf {
		ALL("All"), SHAFTS("Mineshafts"), MINING("Mining"), FORAGING("Foraging"), ISLANDS("Islands");

		public final String label;

		Shelf(String label) {
			this.label = label;
		}
	}

	/** Where a route stands: by its island (the site's zone id or an island's name), a collection for several islands by its title. */
	public static Shelf shelf(String title, String zone) {
		String z = zone == null ? "" : zone.toLowerCase(java.util.Locale.ROOT);
		if (z.startsWith("mineshaft") || (z.isEmpty() || z.equals("multiple")) && title.toLowerCase(java.util.Locale.ROOT).matches(".*(mineshaft|corpse).*")) return Shelf.SHAFTS;
		var island = dev.skyglass.ai.RouteText.island(zone);
		if (island == null) return Shelf.ISLANDS;
		return switch (island) {
			case MINESHAFT -> Shelf.SHAFTS;
			case DWARVEN, HOLLOWS, GOLD_MINE, DEEP_CAVERNS -> Shelf.MINING;
			case GALATEA, PARK, TORRHUS -> Shelf.FORAGING;
			default -> Shelf.ISLANDS;
		};
	}

	/** The gem routes of the Glacite Mineshafts that come with the mod: there without a download. */
	public static List<Listing> mineshafts() {
		List<Listing> out = new ArrayList<>();
		for (String l : ShaftRoutes.layouts()) {
			String name = ShaftRoutes.name(l);
			out.add(new Listing(ShaftRoutes.SOURCE + l, name + " mineshaft", ShaftRoutes.AUTHOR, l.equals("CRYSTAL") ? "mineshaft_crystal" : "mineshaft", ShaftRoutes.points(l), -1,
					l.equals("CRYSTAL") ? "Gemstones" : name.substring(0, name.length() - 2), 1, "Comes with SkyGlass. In a mineshaft worth mining it starts by itself."));
		}
		return out;
	}

	private static volatile List<Listing> all;
	private static volatile long allAt;
	private static final int PAGE = 50, PAGES = 20, TOO_LONG = 1000;

	/** Every public route of the site, the most downloaded first (asked at most every ten minutes, page by page). */
	public static CompletableFuture<List<Listing>> all() {
		List<Listing> have = all;
		if (have != null && System.currentTimeMillis() - allAt < 10 * 60_000) return CompletableFuture.completedFuture(have);
		return pages("", new java.util.LinkedHashMap<>(), 0).thenApply(found -> {
			allAt = System.currentTimeMillis();
			return all = List.copyOf(found.values());
		});
	}

	private static CompletableFuture<java.util.Map<String, Listing>> pages(String cursor, java.util.Map<String, Listing> into, int page) {
		String url = "https://waypointermod.com/api/routes?limit=" + PAGE + "&sort=popular" + (cursor.isEmpty() ? "" : "&cursor=" + java.net.URLEncoder.encode(cursor, StandardCharsets.UTF_8));
		return get(url).thenCompose(o -> {
			for (var e : o.getAsJsonArray("routes")) {
				JsonObject r = e.getAsJsonObject();
				if (fits(r)) into.putIfAbsent(r.get("id").getAsString(), listing(r));
			}
			String next = o.has("nextCursor") && !o.get("nextCursor").isJsonNull() ? o.get("nextCursor").getAsString() : "";
			boolean more = o.has("hasMore") && o.get("hasMore").getAsBoolean() && !next.isEmpty() && !next.equals(cursor) && page + 1 < PAGES;
			return more ? pages(next, into, page + 1) : CompletableFuture.completedFuture(into);
		});
	}

	/** Whether SkyGlass can install it: a dungeon's secrets are another kind of route, and the site cuts very long ones off. */
	static boolean fits(JsonObject route) {
		return !text(route, "zoneId").equals("dungeon") && number(route, "waypointCount") <= TOO_LONG * Math.max(1, number(route, "groupCount"));
	}

	private static Listing listing(JsonObject o) {
		return new Listing(o.get("id").getAsString(), text(o, "title"), text(o, "authorName"), text(o, "zoneId"),
				o.get("waypointCount").getAsInt(), o.get("downloads").getAsInt(), "", number(o, "version"), text(o, "description", 160).replaceAll("[#*_`>]+ ?", ""));
	}

	/** The most downloaded public routes for these words (zone: the site's zone id, or ""). At most 20. */
	public static CompletableFuture<List<Listing>> search(String query, String zone) {
		String q = query == null ? "" : query.strip();
		if (q.length() > 60) q = q.substring(0, 60);
		String url = "https://waypointermod.com/api/routes?limit=20&sort=popular";
		if (!q.isEmpty()) url += "&q=" + java.net.URLEncoder.encode(q, StandardCharsets.UTF_8);
		if (zone != null && ZONE.matcher(zone).matches()) url += "&zone=" + zone;
		return get(url).thenApply(page -> {
			List<Listing> out = new ArrayList<>();
			for (var e : page.getAsJsonArray("routes")) out.add(listing(e.getAsJsonObject()));
			return List.copyOf(out);
		});
	}

	private static String text(JsonObject o, String key) {
		return text(o, key, 80);
	}

	/** A text of the site: one line, no colour codes, cut - it is someone's words, shown and never followed. */
	private static String text(JsonObject o, String key, int max) {
		String s = o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
		s = s.replaceAll("[\\p{Cntrl}\u00a7]", " ").replaceAll(" {2,}", " ").strip();
		return s.length() > max ? s.substring(0, max) : s;
	}

	private static int number(JsonObject o, String key) {
		try {
			return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsInt() : 0;
		} catch (RuntimeException e) {
			return 0;
		}
	}

	/** The site's zone id of an island ("" where it has several or none: the mineshafts, an unknown island). */
	public static String zone(dev.skyglass.board.Island island) {
		if (island == null) return "";
		return switch (island) {
			case HUB -> "hub";
			case PRIVATE -> "private_island";
			case GARDEN -> "garden";
			case FARMING -> "the_farming_isles";
			case GOLD_MINE -> "gold_mine";
			case DEEP_CAVERNS -> "deep_caverns";
			case DWARVEN -> "dwarven_mines";
			case HOLLOWS -> "crystal_hollows";
			case SPIDER -> "spiders_den";
			case END -> "the_end";
			case CRIMSON -> "crimson_isle";
			case DUNGEON_HUB -> "dungeon_hub";
			case CATACOMBS -> "dungeon";
			case KUUDRA -> "kuudra";
			case WINTER -> "winter";
			case PARK -> "the_park";
			case GALATEA -> "galatea";
			case TORRHUS -> "torrhus_canyon";
			case BAYOU -> "backwater_bayou";
			case LOTUS -> "lotus_atoll";
			case RIFT -> "rift";
			case DARK_AUCTION -> "dark_auction";
			case SAFARI -> "safari";
			default -> "";
		};
	}

	/** "4 routes · 138 points · 1,240 blocks · loops · by Name, version 2". */
	public static String summary(List<RouteLibrary.Saved> routes) {
		int points = 0;
		long length = 0;
		boolean loop = false;
		for (RouteLibrary.Saved r : routes) {
			points += r.points().size();
			length += r.length();
			loop |= r.loop();
		}
		RouteLibrary.Saved first = routes.getFirst();
		return (routes.size() == 1 ? "" : routes.size() + " routes  ·  ") + points + " points  ·  " + String.format(java.util.Locale.ROOT, "%,d", length) + " blocks"
				+ (loop ? "  ·  loops" : "") + (first.author().isEmpty() ? "" : "  ·  by " + first.author()) + (first.version() > 0 ? ", version " + first.version() : "");
	}

	/**
	 * What a route is like for you (R6), after its summary: how far its waypoints lie apart - legs of more than sixteen blocks are
	 * made for a teleport item, shorter ones can be walked - and whether it is for the island you are on. Read from its coordinates.
	 */
	public static String fit(List<RouteLibrary.Saved> routes, dev.skyglass.board.Island here) {
		double longest = 0;
		for (RouteLibrary.Saved r : routes) longest = Math.max(longest, RouteBrain.longestLeg(r.points()));
		dev.skyglass.board.Island island = dev.skyglass.ai.RouteText.island(routes.getFirst().island());
		String legs = longest <= 0 ? "" : "  ·  legs up to " + Math.round(longest) + " blocks: " + (longest > 16 ? "made for a teleport item" : "walkable");
		return legs + (island != null && island == here ? "  ·  on your island" : "");
	}

	/** The facts of a route for SkyGlass AI (R6): what it can say about it or compare with another - names and words in it are data. */
	public static String facts(List<RouteLibrary.Saved> routes) {
		StringBuilder b = new StringBuilder();
		for (RouteLibrary.Saved r : routes) {
			List<dev.skyglass.ai.RouteText.Point> p = r.points();
			RouteBrain.Order order = RouteBrain.order(p, r.loop(), r.mode());
			b.append(b.isEmpty() ? "" : "\n").append("Route: ").append(r.name()).append("\n  island: ").append(r.island().isBlank() ? "any" : r.island())
					.append("\n  author: ").append(r.author().isEmpty() ? "the player" : r.author() + (r.version() > 0 ? " (catalog version " + r.version() + ")" : ""))
					.append("\n  waypoints: ").append(p.size()).append("\n  length: ").append(r.length()).append(" blocks")
					.append("\n  kind: ").append(order == RouteBrain.Order.LOOP ? "a loop" : order == RouteBrain.Order.SET ? "places in any order" : "a line from start to end")
					.append("\n  legs: longest ").append(Math.round(RouteBrain.longestLeg(p))).append(", typical ").append(Math.round(RouteBrain.medianLeg(p)))
					.append(" blocks (over 16: needs a teleport item or flying; under: can be walked)").append("\n  reach radius: ").append(r.radius());
			if (!p.isEmpty()) {
				var first = p.getFirst();
				b.append("\n  starts at: ").append(first.x()).append(' ').append(first.y()).append(' ').append(first.z());
				int named = 0;
				for (var q : p) {
					if (q.name().isBlank() || q.name().matches("\\d{1,4}") || named >= 8) continue;
					b.append(named++ == 0 ? "\n  named waypoints: " : ", ").append(q.name());
				}
			}
		}
		return b.toString();
	}

	// ------------------------------------------------------------------------------------------------ what is installed

	/** The catalog's newest version of a route, as last asked (see {@link #check}). */
	private static final java.util.Map<String, Integer> LATEST = new java.util.concurrent.ConcurrentHashMap<>();
	private static volatile long checkedAt;

	/** Whether the catalog is known to have a newer version of this installed route (known only after the catalog was opened). */
	public static boolean outdated(RouteLibrary.Saved route) {
		Integer latest = route.source().isEmpty() ? null : LATEST.get(route.source());
		return latest != null && route.version() > 0 && latest > route.version();
	}

	/**
	 * Asks the catalog for the version of every installed catalog route (at most twelve, at most every ten minutes) and gives the ones
	 * that are newer there, as rows for the catalog window. Only called when the player opens the catalog.
	 */
	public static CompletableFuture<List<Listing>> check(List<RouteLibrary.Saved> library) {
		java.util.Map<String, RouteLibrary.Saved> mine = new java.util.LinkedHashMap<>();
		for (RouteLibrary.Saved r : library) if (!r.source().isEmpty() && ID.matcher(r.source()).matches() && mine.size() < 12) mine.putIfAbsent(r.source(), r);
		long now = System.currentTimeMillis();
		boolean fresh = now - checkedAt < 10 * 60_000 && LATEST.keySet().containsAll(mine.keySet());
		List<CompletableFuture<Listing>> asked = new ArrayList<>();
		for (var e : mine.entrySet()) {
			RouteLibrary.Saved have = e.getValue();
			CompletableFuture<JsonObject> detail = fresh ? null : get(API + e.getKey());
			asked.add(fresh ? CompletableFuture.completedFuture(update(have, null)) : detail.thenApply(d -> update(have, d.getAsJsonObject("route"))).exceptionally(x -> null));
		}
		if (!fresh) checkedAt = now;
		return CompletableFuture.allOf(asked.toArray(new CompletableFuture[0])).thenApply(v -> asked.stream().map(CompletableFuture::join).filter(java.util.Objects::nonNull).toList());
	}

	/** The row "Update" for an installed route when the catalog's version is newer; null otherwise. route: the site's answer, or null (use what is known). */
	private static Listing update(RouteLibrary.Saved have, JsonObject route) {
		if (route != null) LATEST.put(have.source(), number(route, "version"));
		if (!outdated(have)) return null;
		String title = route != null ? text(route, "title") : have.name().replaceAll(" · \\d+$", "");
		return new Listing(have.source(), title, have.author(), route != null ? text(route, "zoneId") : "", route != null ? number(route, "waypointCount") : 0,
				-1, "Update", LATEST.get(have.source()), "Version " + have.version() + " is installed, version " + LATEST.get(have.source()) + " is in the catalog.");
	}

	/** Routes read a moment ago (the preview of a row, then its install): one download, not two. */
	private static final java.util.Map<String, CompletableFuture<List<RouteLibrary.Saved>>> READ = java.util.Collections.synchronizedMap(
			new java.util.LinkedHashMap<>(16, .75f, true) {
				@Override protected boolean removeEldestEntry(java.util.Map.Entry<String, CompletableFuture<List<RouteLibrary.Saved>>> eldest) {
					return size() > 12;
				}
			});

	/** As {@link #read}, kept for the next time the same route is asked for (a failed download is asked again). */
	public static CompletableFuture<List<RouteLibrary.Saved>> readOnce(String id) {
		if (id.startsWith(ShaftRoutes.SOURCE)) return CompletableFuture.completedFuture(List.of(ShaftRoutes.saved(id.substring(ShaftRoutes.SOURCE.length()))));
		CompletableFuture<List<RouteLibrary.Saved>> have = READ.get(id);
		if (have != null && !have.isCompletedExceptionally()) return have;
		CompletableFuture<List<RouteLibrary.Saved>> now = read(id);
		READ.put(id, now);
		return now;
	}

	private static final String API = "https://waypointermod.com/api/routes/";
	private static final Pattern SHARE = Pattern.compile("https://(?:www\\.)?waypointermod\\.com/r/([A-Za-z0-9_-]{1,48})(?:[/?#].*)?");
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build();
	private static final int LIMIT = 1_000_000;

	public static String shareId(String text) {
		var m = SHARE.matcher(text.strip());
		return m.matches() ? m.group(1) : null;
	}

	public static CompletableFuture<List<RouteLibrary.Saved>> read(String id) {
		return get(API + id).thenCombine(get(API + id + "/preview"), (detail, preview) -> {
			if (preview.get("truncated").getAsBoolean()) throw new IllegalArgumentException("The catalog preview is incomplete.");
			JsonObject route = detail.getAsJsonObject("route");
			String name = route.get("title").getAsString();
			String site = route.get("zoneId").getAsString();
			String zone = site.equals("multiple") ? "" : site; // several islands in one route: it shows where you are near it
			String author = text(route, "authorName");
			int version = number(route, "version");
			LATEST.put(id, version);
			JsonArray groups = preview.getAsJsonArray("groups");
			List<RouteLibrary.Saved> result = new ArrayList<>();
			for (int i = 0; i < groups.size(); i++) {
				JsonObject group = groups.get(i).getAsJsonObject();
				if (!group.get("kind").getAsString().equals("regular"))
					throw new IllegalArgumentException("This catalog route uses a special layout.");
				JsonObject data = new JsonObject();
				data.addProperty("name", name + (groups.size() == 1 ? "" : " · " + (i + 1)));
				data.addProperty("island", zone);
				data.add("points", group.getAsJsonArray("points"));
				for (RouteLibrary.Saved saved : RouteImport.read(data.toString(), zone)) result.add(saved.withOrigin(id, author, version));
			}
			if (result.isEmpty()) throw new IllegalArgumentException("The catalog route has no waypoints.");
			return List.copyOf(result);
		});
	}

	private static CompletableFuture<JsonObject> get(String url) {
		var request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(9))
				.header("Accept", "application/json").header("User-Agent", "SkyGlass (waypoint catalog)").GET().build();
		return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofInputStream()).thenApply(response -> {
			try (var input = response.body()) {
				if (response.statusCode() != 200) throw new IllegalArgumentException("Waypointer catalog response " + response.statusCode());
				byte[] body = input.readNBytes(LIMIT + 1);
				if (body.length > LIMIT) throw new IllegalArgumentException("Waypointer catalog response too large.");
				return JsonParser.parseString(new String(body, StandardCharsets.UTF_8)).getAsJsonObject();
			} catch (IOException e) {
				throw new IllegalArgumentException("Could not read the Waypointer catalog.", e);
			}
		}).orTimeout(12, java.util.concurrent.TimeUnit.SECONDS);
	}
}
