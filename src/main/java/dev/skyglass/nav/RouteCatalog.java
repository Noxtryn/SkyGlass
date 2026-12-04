package dev.skyglass.nav;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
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
	/** One route as the catalog lists it. material: what a pick is for ("" in a search). */
	public record Listing(String id, String title, String author, String zone, int points, int downloads, String material) {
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

	/** The most downloaded public routes for these words (zone: the site's zone id, or ""). At most 20. */
	public static CompletableFuture<List<Listing>> search(String query, String zone) {
		String q = query == null ? "" : query.strip();
		if (q.length() > 60) q = q.substring(0, 60);
		String url = "https://waypointermod.com/api/routes?limit=20&sort=popular";
		if (!q.isEmpty()) url += "&q=" + java.net.URLEncoder.encode(q, StandardCharsets.UTF_8);
		if (zone != null && ZONE.matcher(zone).matches()) url += "&zone=" + zone;
		return get(url).thenApply(page -> {
			List<Listing> out = new ArrayList<>();
			for (var e : page.getAsJsonArray("routes")) {
				JsonObject o = e.getAsJsonObject();
				out.add(new Listing(o.get("id").getAsString(), text(o, "title"), text(o, "authorName"), text(o, "zoneId"),
						o.get("waypointCount").getAsInt(), o.get("downloads").getAsInt(), ""));
			}
			return List.copyOf(out);
		});
	}

	private static String text(JsonObject o, String key) {
		String s = o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
		s = s.replaceAll("[\\p{Cntrl}\u00a7]", " ").strip();
		return s.length() > 80 ? s.substring(0, 80) : s;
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
			String zone = route.get("zoneId").getAsString();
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
				result.addAll(RouteImport.read(data.toString(), zone));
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
