package dev.skyglass.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

/**
 * Your SkyBlock profile from the Hypixel API (14.12.2026, asked for), with your own API key ({@code /sg apikey <key>}, from
 * developer.hypixel.net). The key stays on your PC in config/skyglass/hypixel-api-key.txt - never in config.json, never sent anywhere but
 * to api.hypixel.net. Without a key nothing is asked.
 * <p>
 * Read every 90 seconds while you are in SkyBlock, from the profile you play (by its name on the board, else the selected one):
 * <ul>
 * <li>what is in all your sacks - also the ones you never opened ({@link Sacks#fromApi}; what the game told in the last minutes wins);</li>
 * <li>your Heart of the Mountain EXP, when it is more than SkyGlass knew.</li>
 * </ul>
 */
public final class HypixelApi {
	private HypixelApi() {
	}

	private static final String URL = "https://api.hypixel.net/v2/skyblock/profiles?uuid=";
	private static final long EVERY = 90_000;
	private static HttpClient http;
	private static String key;
	private static volatile boolean busy;
	private static long fetchedAt, triedAt, waitUntil;
	private static String state = "no key";
	private static String profileRead = "";
	private static int sackItems;

	private static Path file() {
		return GlassConfig.dir().resolve("hypixel-api-key.txt");
	}

	public static void init() {
		try {
			if (Files.isRegularFile(file())) {
				String k = Files.readString(file(), StandardCharsets.UTF_8).strip();
				if (!k.isEmpty()) {
					key = k;
					state = "key set, not asked yet";
				}
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Hypixel API key could not be read: {}", e.toString());
		}
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (key == null || busy || mc.player == null) return;
			long now = System.currentTimeMillis();
			if (now < waitUntil || now - triedAt < EVERY) return;
			dev.skyglass.board.BoardState st = dev.skyglass.board.BoardReader.state();
			if (!(st != null && st.skyblock) && !dev.skyglass.board.ModApi.skyblock()) return;
			fetch(mc, null);
		});
	}

	public static boolean hasKey() {
		return key != null;
	}

	/** Sets the key (empty: removes it) and asks the API at once; {@code say} gets one line about how it went. */
	public static void setKey(String k, Consumer<String> say) {
		k = k == null ? "" : k.strip();
		try {
			if (k.isEmpty()) {
				Files.deleteIfExists(file());
				key = null;
				dev.skyglass.rift.RiftGallery.clear();
				state = "no key";
				say.accept("API key removed.");
				return;
			}
			if (!k.matches("[0-9a-fA-F-]{32,40}")) {
				say.accept("That does not look like an API key (it looks like 1a2b3c4d-....). Get one at developer.hypixel.net.");
				return;
			}
			Files.createDirectories(file().getParent());
			Files.writeString(file(), k, StandardCharsets.UTF_8);
			key = k;
			waitUntil = 0;
		} catch (Exception e) {
			say.accept("The key could not be saved: " + e.getMessage());
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			state = "key set, not asked yet";
			say.accept("API key saved. It is used once you are in SkyBlock.");
			return;
		}
		say.accept("API key saved. Asking Hypixel ...");
		fetch(mc, say);
	}

	/** For {@code /sg apikey} and {@code /sg status}. */
	public static String status() {
		if (key == null) return "no key (/sg apikey <key>)";
		String age = fetchedAt == 0 ? "" : ", read " + (System.currentTimeMillis() - fetchedAt) / 1000 + " s ago";
		return state + age + (profileRead.isEmpty() ? "" : ", profile " + profileRead + ", " + sackItems + " sack items");
	}

	private static void fetch(Minecraft mc, Consumer<String> say) {
		String k = key;
		if (k == null || mc.player == null) return;
		String uuid = mc.player.getUUID().toString().replace("-", "");
		busy = true;
		triedAt = System.currentTimeMillis();
		if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
		HttpRequest req = HttpRequest.newBuilder(URI.create(URL + uuid)).timeout(Duration.ofSeconds(15))
				.header("API-Key", k).header("User-Agent", "SkyGlass").GET().build();
		http.sendAsync(req, HttpResponse.BodyHandlers.ofString()).whenComplete((res, err) -> mc.execute(() -> {
			busy = false;
			String said;
			try {
				if (err != null) said = fail("Hypixel could not be reached: " + err.getClass().getSimpleName(), 60_000);
				else if (res.statusCode() == 403) said = fail("Hypixel says the key is not valid (developer keys run out after 3 days - make a new one).", 30 * 60_000);
				else if (res.statusCode() == 429) said = fail("Too many requests for this key - waiting a few minutes.", 5 * 60_000);
				else if (res.statusCode() != 200) said = fail("Hypixel answered with HTTP " + res.statusCode() + ".", 3 * 60_000);
				else said = read(res.body(), uuid);
			} catch (RuntimeException e) {
				said = fail("The answer could not be read: " + e.getMessage(), 3 * 60_000);
			}
			if (say != null) say.accept(said);
		}));
	}

	private static String fail(String why, long wait) {
		state = why;
		waitUntil = System.currentTimeMillis() + wait;
		return why;
	}

	/** The profile you play: by the name on the board, else the one Hypixel marks as selected. */
	private static String read(String body, String uuid) {
		JsonObject root = JsonParser.parseString(body).getAsJsonObject();
		if (!root.has("profiles") || !root.get("profiles").isJsonArray()) return fail("No SkyBlock profiles for this account.", 10 * 60_000);
		String playing = dev.skyglass.board.BoardTracker.profileName();
		JsonObject pick = null, selected = null;
		for (JsonElement e : root.getAsJsonArray("profiles")) {
			if (!e.isJsonObject()) continue;
			JsonObject p = e.getAsJsonObject();
			String name = p.has("cute_name") ? p.get("cute_name").getAsString() : "";
			if (playing != null && !playing.isEmpty() && name.equalsIgnoreCase(playing)) pick = p;
			if (p.has("selected") && p.get("selected").getAsBoolean()) selected = p;
		}
		if (pick == null) pick = selected;
		if (pick == null) return fail("No profile found to read.", 10 * 60_000);
		JsonObject members = pick.getAsJsonObject("members");
		JsonObject me = members == null ? null : members.getAsJsonObject(uuid);
		if (me == null) return fail("You are not a member of that profile.", 10 * 60_000);
		profileRead = pick.has("cute_name") ? pick.get("cute_name").getAsString() : "?";
		dev.skyglass.rift.RiftGallery.read(uuid, pick, me);
		sacks(me);
		hotm(me);
		fetchedAt = System.currentTimeMillis();
		state = "working";
		return "Read profile " + profileRead + ": " + sackItems + " items in your sacks.";
	}

	private static JsonObject obj(JsonObject o, String key) {
		return o != null && o.has(key) && o.get(key).isJsonObject() ? o.getAsJsonObject(key) : null;
	}

	/** inventory.sacks_counts {"ENCHANTED_COAL": 123} - by the names SkyBlock shows. */
	private static void sacks(JsonObject me) {
		JsonObject counts = obj(obj(me, "inventory"), "sacks_counts");
		if (counts == null) { // the inventory API is switched off in the game's settings
			sackItems = 0;
			return;
		}
		Map<String, String> names = Prices.names();
		Map<String, Long> byName = new HashMap<>();
		for (Map.Entry<String, JsonElement> e : counts.entrySet()) {
			if (!e.getValue().isJsonPrimitive()) continue;
			String name = names.get(e.getKey());
			if (name == null) name = nameOf(e.getKey());
			byName.put(dev.skyglass.util.Rx.noCodes(name).strip(), e.getValue().getAsLong());
		}
		sackItems = byName.size();
		Sacks.fromApi(byName);
	}

	/** An id SkyGlass has no name for: "FISH_BAIT" → "Fish Bait". */
	static String nameOf(String id) {
		StringBuilder b = new StringBuilder();
		for (String w : id.toLowerCase(Locale.ROOT).split("_")) {
			if (w.isEmpty()) continue;
			if (b.length() > 0) b.append(' ');
			b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
		}
		return b.toString();
	}

	/** mining_core.experience: the Heart of the Mountain's EXP - taken when it is more than SkyGlass knew (EXP only grows). */
	private static void hotm(JsonObject me) {
		JsonObject core = obj(me, "mining_core");
		if (core == null || !core.has("experience")) return;
		double xp = core.get("experience").getAsDouble();
		double known = dev.skyglass.board.BoardTracker.hotmXp();
		if (Double.isNaN(known) || xp > known) dev.skyglass.board.BoardTracker.setHotm(xp, "api");
	}
}
