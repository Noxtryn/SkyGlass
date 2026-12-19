package dev.skyglass.rift;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.skyglass.config.GlassConfig;
import java.net.URI;
import java.net.http.*;
import java.nio.file.Files;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

/** Public leaderboard only. No account data, API key, chat or session is sent. */
public final class RiftWeight {
	private RiftWeight() {}
	public record Row(int rank, String name, String score) {}
	private static final Pattern PLAYER = Pattern.compile("[a-zA-Z0-9_]{1,16}");
	private static final String URL = "https://api.skyblockcollections.com/v3/riftweight/lb";
	private static final int LIMIT = 2_000_000;
	private static volatile List<Row> rows = List.of();
	private static volatile String status = "Load public ranks or import rift-weight.json";
	private static volatile boolean loading;
	private static long next;
	public static List<Row> rows() { return rows; }
	public static String status() { return status; }

	static List<Row> parse(String json) {
		JsonElement root = JsonParser.parseString(json);
		if (root.isJsonObject()) root = root.getAsJsonObject().get("entries");
		if (root == null || !root.isJsonArray()) return List.of();
		List<Row> result = new ArrayList<>();
		Set<String> names = new HashSet<>();
		int position = 0;
		for (var value : root.getAsJsonArray()) {
			if (++position > 1000) break;
			if (!value.isJsonObject()) continue;
			var o = value.getAsJsonObject();
			var id = o.get("username");
			if (id == null || !id.isJsonPrimitive()) continue;
			String name = id.getAsString();
			if (!PLAYER.matcher(name).matches() || !names.add(name.toLowerCase(Locale.ROOT))) continue;
			int rank = position;
			if (o.has("rank") && o.get("rank").isJsonPrimitive() && o.get("rank").getAsJsonPrimitive().isNumber()) {
				int r = o.get("rank").getAsInt();
				if (r > 0) rank = r;
			}
			String score = "";
			if (o.has("weight") && o.get("weight").isJsonPrimitive() && o.getAsJsonPrimitive("weight").isNumber()) {
				double n = o.get("weight").getAsDouble();
				if (Double.isFinite(n) && n >= 0 && n < 1e15) score = String.format(Locale.ROOT, "%,.2f", n);
			}
			result.add(new Row(rank, name, score));
		}
		result.sort(Comparator.comparingInt(Row::rank));
		return List.copyOf(result);
	}

	public static void load(boolean local) {
		if (loading) return;
		long now = System.currentTimeMillis();
		if (!local && now < next) { status = "Retry in " + ((next - now + 999) / 1000) + "s"; return; }
		if (!local) next = now + 60000;
		var file = GlassConfig.dir().resolve("rift-weight.json");
		loading = true;
		status = "Loading…";
		CompletableFuture.runAsync(() -> {
			try {
				String json;
				if (local) {
					if (!Files.isRegularFile(file)) { status = "Missing config/skyglass/rift-weight.json"; return; }
					if (Files.size(file) > LIMIT) { status = "File exceeds 2 MB"; return; }
					json = Files.readString(file);
				} else {
					try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build()) {
						var request = HttpRequest.newBuilder(URI.create(URL)).timeout(Duration.ofSeconds(12))
								.header("User-Agent","SkyGlass/5.8").GET().build();
						var response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
						try (var input = response.body()) {
							if (response.statusCode() != 200) { status = "HTTP " + response.statusCode() + " · local import available"; return; }
							byte[] data = input.readNBytes(LIMIT + 1);
							if (data.length > LIMIT) { status = "Response exceeds 2 MB"; return; }
							json = new String(data, java.nio.charset.StandardCharsets.UTF_8);
						}
					}
				}
				List<Row> parsed = parse(json);
				if (parsed.isEmpty()) { status = "No valid leaderboard entries"; return; }
				rows = parsed;
				status = (local ? "Local file" : "SkyBlock Collections") + " · " + rows.size() + " entries";
			} catch (Exception ex) {
				status = local ? "Cannot read rift-weight.json" : "Service unavailable · import a local list";
			} finally { loading = false; }
		});
	}
}
