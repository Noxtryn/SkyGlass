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

final class RouteCatalog {
	private static final String API = "https://waypointermod.com/api/routes/";
	private static final Pattern SHARE = Pattern.compile("https://(?:www\\.)?waypointermod\\.com/r/([A-Za-z0-9_-]{1,48})(?:[/?#].*)?");
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build();
	private static final int LIMIT = 1_000_000;

	static String shareId(String text) {
		var m = SHARE.matcher(text.strip());
		return m.matches() ? m.group(1) : null;
	}

	static CompletableFuture<List<RouteLibrary.Saved>> read(String id) {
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
