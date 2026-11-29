package dev.skyglass.board;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Current mayor and minister, from Hypixel's public election endpoint (no API key). Fetched in the background, cached for 20 minutes. */
public final class Mayor {
	private Mayor() {
	}

	public record Info(String name, List<String> perks, String minister, String ministerPerk) {
	}

	private static final String URL = "https://api.hypixel.net/v2/resources/skyblock/election";
	private static final long TTL_MS = 20 * 60_000L;
	private static final long RETRY_MS = 5 * 60_000L;
	private static volatile Info info;
	private static volatile long fetchedAt;
	private static volatile long failedAt;
	private static volatile boolean busy;
	private static volatile Info demo;

	public static void setDemo(Info d) {
		demo = d;
	}

	/** The cached mayor; starts a refresh in the background when {@code allowFetch} and the cache is old. */
	public static Info get(boolean allowFetch) {
		if (demo != null) return demo;
		long now = System.currentTimeMillis();
		if (allowFetch && !busy && (info == null || now - fetchedAt > TTL_MS) && now - failedAt > RETRY_MS) {
			busy = true;
			Thread t = new Thread(Mayor::fetch, "SkyGlass-Mayor");
			t.setDaemon(true);
			t.start();
		}
		return info;
	}

	/**
	 * Whether the mayor or the minister has this perk now, by its name as the election endpoint writes it ("Fishing Festival"); false while
	 * the election is not known (1.57.2). Looked up on Hypixel only, with the same cache as the board's mayor line.
	 */
	public static boolean hasPerk(String perk) {
		Info i = get(BoardReader.onHypixel());
		if (i == null) return false;
		if (perk.equalsIgnoreCase(i.ministerPerk())) return true;
		for (String p : i.perks()) if (perk.equalsIgnoreCase(p)) return true;
		return false;
	}

	private static void fetch() {
		try {
			HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
			HttpRequest req = HttpRequest.newBuilder(URI.create(URL)).timeout(Duration.ofSeconds(10)).header("User-Agent", "SkyGlass").GET().build();
			HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
			if (res.statusCode() != 200) throw new IllegalStateException("HTTP " + res.statusCode());
			info = parse(res.body());
			fetchedAt = System.currentTimeMillis();
		} catch (Exception e) {
			failedAt = System.currentTimeMillis();
			SkyGlass.LOGGER.debug("Mayor lookup failed: {}", e.toString());
		} finally {
			busy = false;
		}
	}

	/** Reads {"mayor": {"name", "perks": [{"name"}], "minister": {"name", "perk": {"name"}}}}. */
	static Info parse(String json) {
		JsonObject root = JsonParser.parseString(json).getAsJsonObject();
		JsonObject m = root.getAsJsonObject("mayor");
		if (m == null || !m.has("name")) throw new IllegalStateException("no mayor in answer");
		List<String> perks = new ArrayList<>();
		if (m.has("perks") && m.get("perks").isJsonArray()) {
			JsonArray a = m.getAsJsonArray("perks");
			for (JsonElement e : a) if (e.isJsonObject() && e.getAsJsonObject().has("name")) perks.add(e.getAsJsonObject().get("name").getAsString());
		}
		String minister = "";
		String ministerPerk = "";
		if (m.has("minister") && m.get("minister").isJsonObject()) {
			JsonObject mi = m.getAsJsonObject("minister");
			if (mi.has("name")) minister = mi.get("name").getAsString();
			if (mi.has("perk") && mi.get("perk").isJsonObject() && mi.getAsJsonObject("perk").has("name")) ministerPerk = mi.getAsJsonObject("perk").get("name").getAsString();
		}
		return new Info(m.get("name").getAsString(), perks, minister, ministerPerk);
	}
}
