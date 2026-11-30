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
import java.util.HexFormat;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * SkyGlass AI's way to Claude (30.11.2026): the author's service ({@code POST <cloud>/v1/chat}, the same as SkyAttribute's, Claude
 * Sonnet 5.5 with web search, 20 questions a day per player). The address is set when building ({@code gradlew build -PcloudUrl=…},
 * {@code assets/skyglass/cloud.properties}); without it SkyGlass AI says it has no online service. The key is only in the service.
 * Sent: the question, the talk so far, an attached picture and a short context (island, Ironman, language, version, the goals of
 * SkyAttribute and SkyForge, the Minecraft name and SkyBlock profile for the SkyCrypt page) - after the player allowed it once. Nothing is kept there. A random installation id counts the daily limit (no name, no account).
 */
public final class AiCloud {
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
	private static String url;
	private static String install;
	/** Questions left today as the service last said (-1 = not known yet). */
	private static volatile int left = -1;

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
					if (u.startsWith("https://")) url = u.replaceAll("/+$", "");
				}
			} catch (Exception e) {
				SkyGlass.LOGGER.warn("SkyGlass AI: cloud.properties unreadable", e);
			}
		}
		return url;
	}

	public static boolean available() {
		return !url().isEmpty();
	}

	public static int left() {
		return left;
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
	 * What the model knows of the player (AI 5): island, Ironman, language, version, what SkyAttribute and SkyForge know of the plans
	 * (their bridge, "context") and the last chat with each of them (so SkyGlass AI knows what was asked there). No name, no
	 * coordinates, no inventory. At most {@link ChatRequest#MAX_CONTEXT} characters.
	 */
	public static String context() {
		StringBuilder b = new StringBuilder(base());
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

	/** Asks in the background; the future never fails (errors come back as {@link Result#error}). */
	public static CompletableFuture<Result> ask(List<ChatRequest.Turn> turns, String jpegBase64, String context, boolean withPlayer) {
		if (!available()) return CompletableFuture.completedFuture(new Result(null, "This build of SkyGlass has no online service."));
		String player = null, profile = null;
		if (withPlayer) { // the SkyCrypt page of the one who asks (Settings > AI Tools > "Send what SkyGlass knows")
			try {
				player = Minecraft.getInstance().getUser().getName();
				String p = dev.skyglass.board.BoardTracker.profileName();
				profile = p == null || p.equals("default") ? null : p;
			} catch (RuntimeException ignored) {
				// no player yet
			}
		}
		String body = ChatRequest.body(install(), SkyGlass.version(), context, turns, jpegBase64, player, profile).toString();
		// the service may search the web and read whole pages (SkyCrypt, the wiki): it gives up after 90 s, the mod waits a little longer
		HttpRequest req = HttpRequest.newBuilder(URI.create(url() + "/v1/chat")).timeout(Duration.ofSeconds(100))
				.header("Content-Type", "application/json").header("User-Agent", "SkyGlass/" + SkyGlass.version() + " (Fabric mod)")
				.POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build();
		return HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).handle((res, err) -> {
			if (err != null) return new Result(null, err instanceof java.net.http.HttpTimeoutException ? "No answer in time - try again." : ChatRequest.why(0, null));
			JsonObject o;
			try {
				o = JsonParser.parseString(res.body()).getAsJsonObject();
			} catch (RuntimeException e) {
				o = null;
			}
			int l = ChatRequest.left(o);
			if (l >= 0) left = l;
			if (res.statusCode() == 200) {
				ChatRequest.Answer a = ChatRequest.answer(o);
				if (a != null) return new Result(a, null);
			}
			return new Result(null, ChatRequest.why(res.statusCode(), o));
		});
	}

	/** Asks the service how many questions are left today (counts nothing). */
	public static void refreshLeft() {
		if (!available()) return;
		HttpRequest req = HttpRequest.newBuilder(URI.create(url() + "/v1/status?mod=0.0.0&install=" + install())).timeout(Duration.ofSeconds(10))
				.header("User-Agent", "SkyGlass/" + SkyGlass.version() + " (Fabric mod)").GET().build();
		HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).thenAccept(res -> {
			try {
				JsonObject o = JsonParser.parseString(res.body()).getAsJsonObject();
				if (o.get("chat") instanceof JsonObject c && c.get("left") != null) left = c.get("left").getAsInt();
			} catch (RuntimeException ignored) {
				// an old service without the chat: unknown
			}
		});
	}
}
