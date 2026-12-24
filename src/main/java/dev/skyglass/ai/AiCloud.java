package dev.skyglass.ai;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * SkyGlass AI's way to its model (30.11.2026): the author's service ({@code POST <cloud>/v1/chat}, the same as SkyAttribute's). Since
 * 24.12.2026 the service decides by the player's role who answers: Claude for Friends and the owner, a free open model for everyone else;
 * each answer says who it was ({@link ChatRequest.By}). The address is set when building ({@code gradlew build -PcloudUrl=…},
 * {@code assets/skyglass/cloud.properties}); without it SkyGlass AI says it has no online service. The key is only in the service.
 * Sent: the question, the talk so far, an attached picture and a context - island, Ironman, language, version, what the scoreboard
 * and the player's own tab widgets show, the armour worn and the item held, the todos, the goals of SkyAttribute and SkyForge, the
 * Minecraft name and SkyBlock profile (so the service can read the profile) - after the player allowed it once; "Send what SkyGlass
 * knows" off sends only the mod's version. Since AI 16 the model can also ask the mod's own tools while it answers (SkyForge,
 * SkyAttribute, where the player's items lie: {@link ClientTools}). Nothing is kept there. A random installation id counts the
 * questions (no name, no account).
 */
public final class AiCloud {
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
	private static String url;
	private static String install;
	/** Questions left today as the service last said (-1 = not known yet). */
	private static volatile int left = -1;
	/** What the question on its way is doing right now when it is more than thinking ("Working with SkyForge"), else "". */
	private static volatile String stage = "";
	/** How often the service may ask the mod's tools for one question (the service itself stops at three). */
	private static final int MAX_ROUNDS = 6;

	private AiCloud() {
	}

	/** The result of one question: an answer, or why there is none. */
	public record Result(ChatRequest.Answer answer, String error) {
	}

	/** The service's address from the build, or "" (no online service in this build). */
	public static synchronized String url() {
		if (url == null) {
			url = "";
			try (InputStream in = AiCloud.class.getResourceAsStream("/assets/skyglass/cloud.properties")) {
				if (in != null) {
					Properties p = new Properties();
					p.load(in);
					String u = p.getProperty("url", "").strip();
					if (valid(u)) url = u.replaceAll("/+$", "");
					else if (!u.isEmpty()) SkyGlass.LOGGER.warn("SkyGlass AI: cloud.properties holds no address ({}) - no online service in this build", u);
				}
			} catch (Exception e) {
				SkyGlass.LOGGER.warn("SkyGlass AI: cloud.properties unreadable", e);
			}
		}
		return url;
	}

	/** 5.8.1: an https address with a host - the placeholder of the build's comment ("https://...  (empty = …)") is none. */
	static boolean valid(String u) {
		if (u == null || !u.startsWith("https://") || u.chars().anyMatch(Character::isWhitespace)) return false;
		try {
			String host = URI.create(u).getHost();
			return host != null && host.contains(".") && !host.startsWith(".") && !host.endsWith(".");
		} catch (IllegalArgumentException e) {
			return false;
		}
	}

	public static boolean available() {
		return !url().isEmpty();
	}

	public static int left() {
		return left;
	}

	/** The questions a day of your role, as the service last said (4.21). */
	public static AiQuota quota() {
		return quota;
	}

	private static volatile AiQuota quota = AiQuota.UNKNOWN;

	/**
	 * The sign-in of SkyGlass roles goes along as a header (an older service ignores it): the questions are then your role's. 5.2: also
	 * for the pet's voice and reading aloud - signed in, they do not count against the guests' daily budget of the service.
	 */
	static HttpRequest.Builder signed(HttpRequest.Builder b) {
		String token = dev.skyglass.roles.RolesCloud.bearer();
		return token == null ? b : b.header("Authorization", "Bearer " + token);
	}

	/**
	 * The number of the permission text (24.12.2026). It goes up when questions may reach someone the text did not name before, and the
	 * window asks once more. 2: open models at Cloudflare and Groq.
	 */
	private static final int CONSENT = 2;

	/** Whether the player allowed questions to go out, with the text as it is today. */
	public static boolean allowed(GlassConfig cfg) {
		return cfg.aiConsent && cfg.aiConsentFor >= CONSENT;
	}

	public static boolean allowed() {
		return allowed(GlassConfig.get());
	}

	/** The player's word on it. */
	public static void allow(GlassConfig cfg, boolean on) {
		cfg.aiConsent = on;
		if (on) cfg.aiConsentFor = CONSENT;
	}

	private static volatile ChatRequest.By by;
	private static boolean byAsked;

	/** Who answers this player, as the service last said; null before it said anything. */
	public static ChatRequest.By by() {
		return by;
	}

	/** The same for the settings: the first look asks the service (which counts nothing). */
	public static String whoAnswers() {
		if (!available()) return "Not in this build";
		if (by == null && !byAsked && allowed()) {
			byAsked = true;
			refreshLeft();
		}
		return by == null ? "-" : by.line();
	}

	/** Takes what a reply says about the questions left and the role's limit. */
	private static void takeQuota(JsonObject o, String field) {
		if (o == null) return;
		AiQuota q = AiQuota.read(o.get(field));
		if (!q.known()) return;
		quota = q;
		if (q.unlimited()) left = -1;
	}

	public static String stage() {
		return stage;
	}

	/** What the running question does: its steps, the summary of the thinking, the text as it grows (4.23). */
	public static AiLive live() {
		return LIVE;
	}

	private static final AiLive LIVE = new AiLive();
	private static volatile boolean stopped;
	private static volatile java.io.Closeable reading;
	private static volatile CompletableFuture<?> sending;
	/** Reads the answers' streams (a question can take minutes: never on a shared pool). */
	private static final java.util.concurrent.ExecutorService READER = java.util.concurrent.Executors.newCachedThreadPool(r -> {
		Thread t = new Thread(r, "SkyGlass AI stream");
		t.setDaemon(true);
		return t;
	});

	/** The player's "Stop": the question on its way ends; the service stops working on it. */
	public static void stop() {
		stopped = true;
		CompletableFuture<?> s = sending;
		if (s != null) s.cancel(true);
		close(reading);
	}

	public static boolean stopped() {
		return stopped;
	}

	private static void close(java.io.Closeable c) {
		if (c == null) return;
		try {
			c.close();
		} catch (java.io.IOException ignored) {
			// closed already
		}
	}

	/** A random id for this installation (config/skyglass/ai/install-id), made once. */
	static synchronized String install() {
		if (install != null) return install;
		Path f = root().resolve("install-id");
		try {
			if (Files.isRegularFile(f)) {
				String s = Files.readString(f, StandardCharsets.UTF_8).strip();
				if (s.matches("[0-9a-f]{32}")) return install = s;
			}
			byte[] b = new byte[16];
			new SecureRandom().nextBytes(b);
			install = HexFormat.of().formatHex(b);
			Files.createDirectories(f.getParent());
			Files.writeString(f, install, StandardCharsets.UTF_8);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("SkyGlass AI: install id not saved", e);
			if (install == null) install = HexFormat.of().formatHex(new SecureRandom().generateSeed(16));
		}
		return install;
	}

	/** SkyGlass AI's folder: config/skyglass/ai/. */
	public static Path root() {
		return FabricLoader.getInstance().getConfigDir().resolve("skyglass").resolve("ai");
	}

	/**
	 * What the model knows of the player (AI 5, AI 15): island, Ironman, language, version, what the game shows of the profile
	 * ({@link #seen()}), the todos, what SkyAttribute and SkyForge know of the plans (their bridge, "context") and the last chat with
	 * each of them (so SkyGlass AI knows what was asked there). No coordinates, no other player's name, no inventory list. At most
	 * {@link ChatRequest#MAX_CONTEXT} characters.
	 */
	public static String context() {
		StringBuilder b = new StringBuilder(base());
		String seen = seen(); // AI 15: what the tab list, the scoreboard and the player's hands show - the profile as the game shows it
		if (!seen.isEmpty()) b.append('\n').append(seen);
		String todos = AiTodos.context(); // AI 6: the open todos, so they can be talked about
		if (!todos.isEmpty()) b.append('\n').append(todos);
		for (AiTools.Tool t : AiTools.all()) {
			Object c;
			try {
				c = t.bridge().apply("context");
			} catch (RuntimeException | LinkageError e) {
				c = null;
			}
			if (c instanceof String s && !s.isBlank()) b.append('\n').append(cut(s.strip(), 400));
		}
		long week = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000;
		for (String mod : new String[]{"skyattribute", "skyforge"}) {
			for (AiChats.Item i : AiChats.all()) {
				if (!i.mod().equals(mod)) continue;
				if (i.log().updated() >= week) b.append('\n').append(lastTalk(i));
				break; // only the newest chat of each
			}
		}
		return cut(b.toString(), ChatRequest.MAX_CONTEXT);
	}

	/** "Last SkyForge chat (title): asked … - answered …", short. */
	static String lastTalk(AiChats.Item i) {
		String q = "", a = "";
		for (ChatLog.Message m : i.log().messages()) {
			if (m.user()) q = m.text();
			else if (!"error".equals(m.via())) a = m.text();
		}
		return "Last " + i.modName() + " chat (" + cut(i.log().title(), 50) + "): asked \"" + cut(q, 90) + "\" - answered \"" + cut(a.replace('\n', ' '), 110) + "\"";
	}

	private static String cut(String s, int max) {
		return s.length() <= max ? s : s.substring(0, max - 1).stripTrailing() + "…";
	}

	/** Island, Ironman, language, version. */
	private static String base() {
		StringBuilder b = new StringBuilder();
		b.append("Mod: SkyGlass ").append(SkyGlass.version()).append(".\n");
		try {
			Island isl = BoardReader.island();
			if (isl != null && isl != Island.UNKNOWN) b.append("Island now: ").append(isl.display).append(".\n");
		} catch (RuntimeException ignored) {
			// not in SkyBlock
		}
		if (GlassConfig.get().ironman()) b.append("Profile: Ironman (no Bazaar, no Auction House, no trading).\n");
		String lang = Minecraft.getInstance().options.languageCode;
		if (lang != null && lang.startsWith("de")) b.append("Game language: German.\n");
		return b.toString().strip();
	}

	/** Tab widgets that are about the player's own profile (never the lists of other players). */
	private static final String[] WIDGETS = {"profile", "sb level", "skyblock level", "bank", "interest", "skills", "stats", "pet", "collection", "commissions",
			"powders", "forges", "crystals", "event", "dungeons", "essence", "timers", "bestiary", "trophy fish", "jacob", "garden", "crop", "composter", "pest",
			"election", "mayor", "minister", "cookie buff", "upgrades", "fairy souls", "frozen corpses", "daily quests", "active effects", "shards", "hunting"};
	private static final int MAX_SEEN = 2300, MAX_WIDGET = 240;

	/**
	 * What the game itself shows of the player's profile right now (AI 15, the owner: "Profiles soll sie einsehen können"): the
	 * scoreboard (place, purse, bits, powder, slayer quest), the tab list's own widgets (skills, stats, pet, collection, commissions,
	 * forges … - whatever the player has switched on with /widgets), the armour worn and the item held. Read when a question is asked,
	 * nothing kept. No other player's name is in it: only widgets about the profile are taken.
	 */
	static String seen() { // also the hotbar's SkyBlock items (4.24)
		StringBuilder b = new StringBuilder();
		try {
			dev.skyglass.board.BoardState st = BoardReader.state();
			if (st != null && st.skyblock) {
				List<String> parts = new ArrayList<>();
				if (!st.location.isBlank()) parts.add("at " + clean(st.location));
				for (Map.Entry<dev.skyglass.board.BoardState.Stat, dev.skyglass.board.BoardState.Entry> e : st.stats.entrySet())
					if (e.getValue() != null && !e.getValue().value().isBlank()) parts.add(e.getKey().label + " " + clean(e.getValue().value()));
				if (!st.skyblockDate.isBlank()) parts.add("SkyBlock date " + clean(st.skyblockDate));
				if (st.hasSlayer() && !st.slayerBoss.isBlank()) parts.add("slayer quest " + clean(st.slayerBoss) + (st.slayerStatus.isBlank() ? "" : " (" + clean(st.slayerStatus) + ")"));
				if (!parts.isEmpty()) b.append("Scoreboard: ").append(cut(String.join(", ", parts), 400)).append(".\n");
			}
			dev.skyglass.board.TabInfo tab = BoardReader.tab();
			if (tab != null) {
				// the maps are read directly: asking through TabInfo's getters would mark a widget as "used" and take it off the board
				for (Map.Entry<String, dev.skyglass.board.TabInfo.Widget> e : tab.widgets.entrySet()) {
					if (b.length() > MAX_SEEN) break;
					dev.skyglass.board.TabInfo.Widget w = e.getValue();
					if (w == null || !wanted(e.getKey())) continue;
					StringBuilder line = new StringBuilder(clean(w.name()));
					if (w.value() != null && !w.value().isBlank()) line.append(": ").append(clean(w.value()));
					List<String> rows = new ArrayList<>();
					for (String l : w.lines()) if (l != null && !l.isBlank()) rows.add(clean(l));
					if (!rows.isEmpty()) line.append(w.value() == null || w.value().isBlank() ? ": " : " | ").append(String.join("; ", rows));
					if (line.length() > 2) b.append("Tab ").append(cut(line.toString(), MAX_WIDGET)).append('\n');
				}
			}
		} catch (RuntimeException e) {
			// not in SkyBlock, or the board is not read yet: no lines
		}
		try {
			net.minecraft.client.player.LocalPlayer p = Minecraft.getInstance().player;
			if (p != null && b.length() > 0) { // only in SkyBlock (something was seen above)
				List<String> gear = new ArrayList<>();
				for (net.minecraft.world.entity.EquipmentSlot s : new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD,
						net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET}) {
					net.minecraft.world.item.ItemStack it = p.getItemBySlot(s);
					if (!it.isEmpty()) gear.add(clean(it.getHoverName().getString()));
				}
				if (!gear.isEmpty()) b.append("Wearing: ").append(cut(String.join(", ", gear), 260)).append(".\n");
				net.minecraft.world.item.ItemStack held = p.getMainHandItem();
				if (!held.isEmpty()) b.append("Holding: ").append(cut(clean(held.getHoverName().getString()), 80)).append(".\n");
				// 4.24: the SkyBlock items of the hotbar, so "my drill" and "my sword" mean something even without the profile
				List<String> bar = new ArrayList<>();
				for (int i = 0; i < 9; i++) {
					net.minecraft.world.item.ItemStack it = p.getInventory().getItem(i);
					if (it.isEmpty() || it == held) continue;
					String id = dev.skyglass.data.SbKey.idOf(it);
					if (id.isEmpty() || id.equals("SKYBLOCK_MENU")) continue;
					bar.add(clean(it.getHoverName().getString()));
				}
				if (!bar.isEmpty()) b.append("Hotbar: ").append(cut(String.join(", ", bar), 280)).append(".\n");
			}
		} catch (RuntimeException e) {
			// no player
		}
		String s = b.toString().strip();
		return s.isEmpty() ? "" : cut("Seen in game (the player's own profile, right now):\n" + s, MAX_SEEN);
	}

	private static boolean wanted(String widget) {
		for (String w : WIDGETS) if (widget.startsWith(w)) return true;
		return false;
	}

	/** Without colour codes and odd signs, spaces single. */
	private static String clean(String s) {
		return s == null ? "" : dev.skyglass.util.Rx.noCodes(s).replaceAll("[\\p{Cntrl}\\uE000-\\uF8FF]", " ").replaceAll("\\s+", " ").strip();
	}

	/** The Minecraft version ("26.2"), for mod and pack searches; null when it cannot be read. */
	private static String gameVersion() {
		try {
			return FabricLoader.getInstance().getModContainer("minecraft").map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse(null);
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** One answer of the service: the status and the JSON (null when it was none), or that it never came. */
	private record Reply(int status, JsonObject json, boolean failed, boolean timeout) {
	}

	/**
	 * Asks in the background; the future never fails (errors come back as {@link Result#error}). Called on the client thread. When
	 * the model wants a tool of the mod (SkyForge, SkyAttribute, the player's items), the service says so, the mod runs it on the client
	 * thread and sends the result - up to a few rounds, then the answer.
	 */
	public static CompletableFuture<Result> ask(List<ChatRequest.Turn> turns, String jpegBase64, String context, boolean withPlayer) {
		if (!available()) return CompletableFuture.completedFuture(new Result(null, "This build of SkyGlass has no online service."));
		String player = null, profile = null;
		if (withPlayer) { // who asks, so the service can read their profile (Settings > SkyGlass AI > "Send what SkyGlass knows")
			try {
				player = Minecraft.getInstance().getUser().getName();
				String p = dev.skyglass.board.BoardTracker.profileName();
				profile = p == null || p.equals("default") ? null : p;
			} catch (RuntimeException ignored) {
				// no player yet
			}
		}
		List<String> tools = List.of();
		try {
			ClientTools.begin();
			if (withPlayer) tools = ClientTools.offered(); // "Send what SkyGlass knows" off: the model gets no way to ask the mod either
		} catch (RuntimeException | LinkageError e) {
			SkyGlass.LOGGER.warn("SkyGlass AI: the mod's tools are not offered", e);
		}
		stage = "";
		stopped = false;
		LIVE.reset();
		String body = ChatRequest.body(install(), SkyGlass.version(), context, turns, jpegBase64, player, profile, tools, gameVersion()).toString();
		// a service that does not know the newest tools turns the question away ("tools"): then it goes without them
		List<String> older = tools.stream().filter(t -> !ModActions.is(t)).toList();
		String legacyBody = older.size() < tools.size() ? ChatRequest.body(install(), SkyGlass.version(), context, turns, jpegBase64,
				player, profile, older, gameVersion()).toString() : null;
		return post(body).thenCompose(r -> {
			if (legacyBody != null && r.status() == 400 && r.json() != null
					&& "tools".equals(r.json().has("error") ? r.json().get("error").getAsString() : ""))
				return post(legacyBody);
			return CompletableFuture.completedFuture(r);
		}).thenCompose(r -> step(r, 0)).exceptionally(e -> {
			SkyGlass.LOGGER.warn("SkyGlass AI: the question failed", e);
			return new Result(null, "Something went wrong - try again.");
		}).whenComplete((r, e) -> stage = "");
	}

	/**
	 * One POST to /v1/chat. The service thinks with Claude Opus, searches the web and reads whole pages: it gives up after 180 s. It is
	 * asked for the events of its way (4.23) - an older service answers at once as before.
	 */
	private static CompletableFuture<Reply> post(String body) {
		if (stopped) return CompletableFuture.completedFuture(new Reply(0, null, true, false));
		HttpRequest req = signed(HttpRequest.newBuilder(URI.create(url() + "/v1/chat")).timeout(Duration.ofSeconds(190))
				.header("Content-Type", "application/json").header("Accept", "text/event-stream, application/json")
				.header("User-Agent", "SkyGlass/" + SkyGlass.version() + " (Fabric mod)"))
				.POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build();
		CompletableFuture<HttpResponse<InputStream>> sent = HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofInputStream());
		sending = sent;
		return sent.handleAsync((res, err) -> {
			if (err != null) return new Reply(0, null, true, err instanceof java.net.http.HttpTimeoutException || err.getCause() instanceof java.net.http.HttpTimeoutException);
			Reply reply = receive(res);
			takeLeft(reply.json());
			return reply;
		}, READER);
	}

	/** The answer of a request: the events as they come, or the whole body of a service that does not send them. */
	private static Reply receive(HttpResponse<InputStream> res) {
		InputStream in = res.body();
		reading = in;
		// a stream that never ends is closed in the end (the service itself gives up after three minutes)
		CompletableFuture<Void> watchdog = new CompletableFuture<Void>().completeOnTimeout(null, 200, TimeUnit.SECONDS);
		watchdog.thenRun(() -> close(in));
		try (in) {
			if (stopped) return new Reply(0, null, true, false);
			if (res.headers().firstValue("content-type").orElse("").contains("text/event-stream")) {
				var lines = new java.io.BufferedReader(new java.io.InputStreamReader(in, StandardCharsets.UTF_8));
				JsonObject done = AiLive.read(lines, e -> {
					LIVE.event(e, System.currentTimeMillis());
					if (e.has("t") && "step".equals(e.get("t").getAsString()) && e.has("label")) stage = e.get("label").getAsString();
				});
				if (done == null || !done.has("status") || !(done.get("body") instanceof JsonObject answer)) return new Reply(0, null, true, false);
				return new Reply(done.get("status").getAsInt(), answer, false, false);
			}
			JsonObject o;
			try {
				o = JsonParser.parseString(new String(in.readNBytes(2_000_000), StandardCharsets.UTF_8)).getAsJsonObject();
			} catch (RuntimeException e) {
				o = null;
			}
			return new Reply(res.statusCode(), o, false, false);
		} catch (java.io.IOException | RuntimeException e) {
			return new Reply(0, null, true, false);
		} finally {
			watchdog.cancel(false);
			reading = null;
		}
	}

	private static void takeLeft(JsonObject o) {
		int l = ChatRequest.left(o);
		if (l >= 0) left = l;
		takeQuota(o, "quota");
	}

	/** What an answer of the service means: the answer, a failure, or tools to run and then the next request. */
	private static CompletableFuture<Result> step(Reply r, int round) {
		if (stopped) return CompletableFuture.completedFuture(new Result(null, "Stopped."));
		if (r.failed()) return CompletableFuture.completedFuture(new Result(null, r.timeout() ? "No answer in time - try again." : ChatRequest.why(0, null)));
		if (r.status() == 200) {
			ChatRequest.Need need = ChatRequest.need(r.json());
			if (need != null) {
				if (round >= MAX_ROUNDS) return CompletableFuture.completedFuture(new Result(null, "Something went wrong - try again."));
				stage = ClientTools.label(need.calls());
				List<ChatRequest.Done> late = new ArrayList<>();
				for (ChatRequest.Call c : need.calls()) late.add(new ChatRequest.Done(c.id(), "The mod did not answer in time. Go on without it."));
				// the tools read the game's state: on the client thread (a paused or closing game answers late - then without them)
				return CompletableFuture.supplyAsync(() -> ClientTools.run(need.calls()), Minecraft.getInstance()).thenCompose(f -> f).completeOnTimeout(late, 20, TimeUnit.SECONDS)
						.thenCompose(done -> post(ChatRequest.resume(install(), SkyGlass.version(), need, done).toString())).thenCompose(next -> step(next, round + 1));
			}
			ChatRequest.Answer a = ChatRequest.answer(r.json());
			if (a != null) {
				by = a.by();
				return CompletableFuture.completedFuture(new Result(a, null));
			}
		}
		return CompletableFuture.completedFuture(new Result(null, ChatRequest.ownLimit(r.status(), r.json()) ? quota.usedUp() : ChatRequest.why(r.status(), r.json())));
	}

	/** Asks the service how many questions are left today (counts nothing). */
	public static void refreshLeft() {
		if (!available() || !allowed()) return; // nothing goes out before the player has allowed questions
		HttpRequest req = signed(HttpRequest.newBuilder(URI.create(url() + "/v1/status?mod=0.0.0&install=" + install())).timeout(Duration.ofSeconds(10))
				.header("User-Agent", "SkyGlass/" + SkyGlass.version() + " (Fabric mod)")).GET().build();
		HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).thenAccept(res -> {
			try {
				JsonObject o = JsonParser.parseString(res.body()).getAsJsonObject();
				if (o.get("chat") instanceof JsonObject c && c.get("left") != null && !c.get("left").isJsonNull()) left = c.get("left").getAsInt();
				takeQuota(o, "chat");
				if (o.get("chat") instanceof JsonObject c) by = ChatRequest.By.read(c);
			} catch (RuntimeException ignored) {
				// an old service without the chat: unknown
			}
		});
	}
}
