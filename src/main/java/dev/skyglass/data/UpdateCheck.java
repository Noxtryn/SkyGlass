package dev.skyglass.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipFile;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;
import net.minecraft.client.Minecraft;

/**
 * SkyGlass updates itself (1.59.38, asked for - since 1.58 it only said that a newer one is out).
 * <ul>
 * <li><b>Asking:</b> once a minute (the first time a few seconds after the start) GitHub is asked for the newest release:
 * {@code github.com/Noxtryn/skyglass/releases/latest} answers with a redirect to its tag. That is not the API, so there is no hourly
 * limit, and nothing about you is sent. Pre-releases are never "latest". While the repository is private the answer is "not found".</li>
 * <li><b>Downloading:</b> a newer one is downloaded at once, in the background, into {@code config/skyglass/update}. Its SHA-256 is
 * the one GitHub itself names for the file (6.0; before, the release had a .sha256 beside every jar). Only a jar that matches it, and whose fabric.mod.json says "skyglass" and that version, is
 * kept.</li>
 * <li><b>Telling:</b> then a title right away - "PLEASE RESTART" / "New update: SkyGlass 1.60.0" - and again every 30 minutes until you
 * restart (in a world only: on the title screen it would not be seen; no chat line).</li>
 * <li><b>Installing:</b> when Minecraft closes, {@link dev.skyglass.update.Swap} runs in a Java of its own: it waits until the game is
 * gone, moves the old jar out of mods (into the update folder's "old") and puts the new one in - never two SkyGlass jars. The next
 * start is the new version, without a download from GitHub by hand.</li>
 * </ul>
 * The dev client is never replaced: there it only says that a newer one is out. Off with its switch under About.
 */
public final class UpdateCheck {
	private UpdateCheck() {
	}

	public static final String PAGE = "https://github.com/Noxtryn/skyglass/releases/latest";
	private static final String REPO = "https://github.com/Noxtryn/skyglass";
	private static final String API = "https://api.github.com/repos/Noxtryn/SkyGlass/releases/tags/v";
	private static final Pattern TAG = Pattern.compile("/releases/tag/v?([0-9][0-9A-Za-z.+-]{0,23})$");
	private static final Pattern NUMBER = Pattern.compile("\\d+");
	private static final Pattern HEX = Pattern.compile("^[0-9a-f]{64}$");
	private static final long EVERY_MS = 60_000, REMIND_MS = 30 * 60_000;
	private static final long MAX_JAR = 64L << 20;
	private static final int GREEN = 0x6BE68A;

	/** The newest release seen ("1.60.0"), null until known. */
	private static volatile String latest;
	private static volatile boolean newer;
	/** The version downloaded and checked; it goes in when Minecraft closes. Null while there is none. */
	private static volatile String ready;
	/** What the About page says while something runs ("Downloading 1.60.0 …"), or why an update was not kept. */
	private static volatile String state = "";
	private static volatile boolean busy, installStarted;
	/** A version whose download did not work out, how often, and until when it is left alone (4.10: before, it was tried again every minute). */
	private static volatile String failed;
	private static volatile int failures;
	private static volatile long failedUntil;
	/** When the next question to GitHub and the next title are due (0 = now). */
	private static volatile long nextCheck, nextTitle;
	private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "SkyGlass updater");
		t.setDaemon(true);
		return t;
	});

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(UpdateCheck::tick);
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> install());
		Runtime.getRuntime().addShutdownHook(new Thread(UpdateCheck::install, "SkyGlass update install")); // closed without CLIENT_STOPPING
		nextCheck = System.currentTimeMillis() + 5_000;
		WORKER.execute(UpdateCheck::resume);
	}

	/** Asks GitHub at the next tick (from the settings, when the switch is turned on). */
	public static void ask() {
		nextCheck = 0;
		failedUntil = 0;
	}

	/** How long a version that could not be downloaded is left alone: ten minutes after the first try, twice as long each time, six hours at most. */
	static long retryAfterMs(int failures) {
		long ms = 10L * 60_000 << Math.min(Math.max(failures, 1) - 1, 6);
		return Math.min(ms, 6L * 3_600_000);
	}

	private static void tick(Minecraft mc) {
		if (!GlassConfig.get().updateCheck) return;
		long now = System.currentTimeMillis();
		if (!busy && now >= nextCheck) {
			nextCheck = now + EVERY_MS;
			busy = true;
			WORKER.execute(UpdateCheck::check);
		}
		// the title: right when the update is ready, then every 30 minutes until the restart
		if (ready != null && mc.player != null && now >= nextTitle && replaceable()) {
			nextTitle = now + REMIND_MS;
			Titles.show("PLEASE RESTART", "New update: SkyGlass " + ready, GREEN);
		}
	}

	// ----------------------------------------------------------------------------------------------- asking

	/** One client each for the whole session (4.10: before, every question once a minute made a new one with its own thread). */
	private static final class Clients {
		static final HttpClient DIRECT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NEVER).build();
		static final HttpClient FOLLOW = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();
	}

	private static HttpClient client(boolean follow) {
		return follow ? Clients.FOLLOW : Clients.DIRECT;
	}

	private static HttpRequest.Builder request(String url) {
		return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60)).header("User-Agent", "SkyGlass");
	}

	/** One question to GitHub (on the updater's thread): which release is the newest? A newer one is downloaded at once. */
	private static void check() {
		try {
			HttpResponse<Void> res = client(false).send(request(REPO + "/releases/latest").method("HEAD", HttpRequest.BodyPublishers.noBody()).build(),
					HttpResponse.BodyHandlers.discarding());
			if (res.statusCode() / 100 != 3) return; // offline, private repository: nothing to say
			Matcher m = TAG.matcher(res.headers().firstValue("location").orElse(""));
			if (!m.find()) return;
			String v = m.group(1);
			latest = v;
			newer = compare(v, SkyGlass.version()) > 0;
			if (!newer || v.equals(ready) || !replaceable()) return;
			if (v.equals(failed) && System.currentTimeMillis() < failedUntil) return;
			boolean ok;
			try {
				ok = download(v);
			} catch (Exception e) {
				ok = false;
				state = v + " is out - the download did not finish, it is tried again later";
			}
			if (ok) {
				failed = null;
				failures = 0;
			} else {
				failures = v.equals(failed) ? failures + 1 : 1;
				failed = v;
				failedUntil = System.currentTimeMillis() + retryAfterMs(failures);
			}
		} catch (Exception e) {
			// offline or GitHub slow: the next minute asks again
		} finally {
			busy = false;
		}
	}

	// ------------------------------------------------------------------------------------------- downloading

	private static Path dir() throws java.io.IOException {
		Path d = GlassConfig.dir().resolve("update");
		Files.createDirectories(d);
		return d;
	}

	/** The Minecraft version this SkyGlass was built for ("26.4"), as the build wrote it down; empty when that cannot be read. */
	static final String MINECRAFT = minecraft();

	private static String minecraft() {
		try (InputStream in = UpdateCheck.class.getResourceAsStream("/assets/skyglass/edition.properties")) {
			java.util.Properties p = new java.util.Properties();
			p.load(in);
			return p.getProperty("minecraft", "").trim();
		} catch (Exception e) {
			return "";
		}
	}

	/** 6.0: a release holds two jars per Minecraft version, cheat and legit; this build takes the cheat one of its own version. */
	static String jarName(String v, String minecraft) {
		return "skyglass-" + v + "+mc" + minecraft + "-cheat.jar";
	}

	/** The SHA-256 GitHub names for a file of a release (the answer of its API), or "" when it names none. */
	static String digest(String release, String file) {
		JsonArray assets = JsonParser.parseString(release).getAsJsonObject().getAsJsonArray("assets");
		if (assets == null) return "";
		for (JsonElement e : assets) {
			JsonObject a = e.getAsJsonObject();
			if (!file.equals(a.get("name").getAsString())) continue;
			JsonElement d = a.get("digest");
			String s = d == null || d.isJsonNull() ? "" : d.getAsString().toLowerCase(Locale.ROOT);
			return s.startsWith("sha256:") && HEX.matcher(s.substring(7)).matches() ? s.substring(7) : "";
		}
		return "";
	}

	/** True when the new jar is there and checked; false when it was not kept ({@link #state} says why). */
	private static boolean download(String v) throws Exception {
		state = "Downloading " + v + " …";
		Path dir = dir();
		if (MINECRAFT.isEmpty()) return false; // without knowing which of the jars is ours, none is taken
		String name = jarName(v, MINECRAFT);
		String base = REPO + "/releases/download/v" + v + "/";
		HttpResponse<String> sum = client(true).send(request(API + v).header("Accept", "application/vnd.github+json").GET().build(), HttpResponse.BodyHandlers.ofString());
		String want = sum.statusCode() == 200 ? digest(sum.body(), name) : "";
		if (want.isEmpty()) {
			state = v + " is out - it has no checksum, so it is not installed";
			return false;
		}
		Path part = dir.resolve(name + ".part");
		HttpResponse<Path> res = client(true).send(request(base + name.replace("+", "%2B")).GET().build(), HttpResponse.BodyHandlers.ofFile(part));
		long size = res.statusCode() == 200 && Files.exists(part) ? Files.size(part) : -1;
		if (size <= 0 || size > MAX_JAR || !want.equals(sha256(part)) || !isSkyGlass(part, v)) {
			Files.deleteIfExists(part);
			state = v + " is out - the download did not check out, so it is not installed";
			return false;
		}
		Path jar = dir.resolve(name);
		Files.move(part, jar, StandardCopyOption.REPLACE_EXISTING);
		clean(dir, jar);
		ready = v;
		state = "";
		nextTitle = 0; // the title at the next tick
		return true;
	}

	/** Earlier downloads that are not needed any more. */
	private static void clean(Path dir, Path keep) {
		try (Stream<Path> s = Files.list(dir)) {
			s.filter(p -> p.getFileName().toString().matches("skyglass-.+\\.jar(\\.part)?") && !p.equals(keep)).forEach(p -> {
				try {
					Files.deleteIfExists(p);
				} catch (java.io.IOException ignored) {
					// in use: next time
				}
			});
		} catch (java.io.IOException ignored) {
			// nothing to clean
		}
	}

	/** A download from an earlier session that never went in (the game was killed): it goes in at this close. */
	private static void resume() {
		try {
			Path dir = dir();
			String best = null;
			try (Stream<Path> s = Files.list(dir)) {
				for (Path p : (Iterable<Path>) s::iterator) {
					Matcher m = Pattern.compile("^skyglass-(.+)\\+mc" + Pattern.quote(MINECRAFT) + "-cheat\\.jar$").matcher(p.getFileName().toString());
					if (!m.matches()) continue;
					String v = m.group(1);
					if (compare(v, SkyGlass.version()) > 0 && isSkyGlass(p, v) && (best == null || compare(v, best) > 0)) best = v;
				}
			}
			if (best != null) {
				clean(dir, dir.resolve(jarName(best, MINECRAFT)));
				ready = best;
				nextTitle = 0;
			} else clean(dir, null); // already installed: the old downloads go
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not look at the SkyGlass update folder: {}", e.toString());
		}
	}

	static String sha256(Path p) throws Exception {
		MessageDigest md = MessageDigest.getInstance("SHA-256");
		try (InputStream in = Files.newInputStream(p)) {
			byte[] buf = new byte[1 << 16];
			for (int n; (n = in.read(buf)) > 0;) md.update(buf, 0, n);
		}
		return HexFormat.of().formatHex(md.digest());
	}

	/** Whether the jar is SkyGlass in that version, for the Minecraft that runs (its fabric.mod.json). */
	private static boolean isSkyGlass(Path jar, String v) {
		try (ZipFile z = new ZipFile(jar.toFile())) {
			var e = z.getEntry("fabric.mod.json");
			if (e == null) return false;
			try (InputStream in = z.getInputStream(e)) {
				JsonObject o = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
				return "skyglass".equals(o.get("id").getAsString()) && v.equals(o.get("version").getAsString())
						&& starts(o, FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion());
			}
		} catch (Exception ex) {
			return false;
		}
	}

	/**
	 * Whether a mod with this fabric.mod.json starts in that Minecraft (8.12.2026): one for another version would keep the game from starting - also a download that was
	 * still waiting when you moved to a newer Minecraft.
	 */
	static boolean starts(JsonObject mod, Version minecraft) throws VersionParsingException {
		JsonElement want = mod.getAsJsonObject("depends").get("minecraft");
		for (JsonElement one : want.isJsonArray() ? want.getAsJsonArray() : java.util.List.of(want)) {
			if (VersionPredicate.parse(one.getAsString()).test(minecraft)) return true;
		}
		return false;
	}

	// ------------------------------------------------------------------------------------------- installing

	/** The jar this SkyGlass runs from, or null (the dev client runs from folders). */
	private static Path runningJar() {
		try {
			for (Path p : FabricLoader.getInstance().getModContainer(SkyGlass.MOD_ID).orElseThrow().getOrigin().getPaths()) {
				if (Files.isRegularFile(p) && p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")) return p;
			}
		} catch (Exception ignored) {
			// not from a plain jar
		}
		return null;
	}

	private static volatile Boolean replaceable;

	/** Whether this SkyGlass may be replaced: a jar only, not the dev client (worked out once). */
	private static boolean replaceable() {
		Boolean r = replaceable;
		if (r == null) replaceable = r = !FabricLoader.getInstance().isDevelopmentEnvironment() && runningJar() != null;
		return r;
	}

	/** When Minecraft closes: the helper that swaps the jars once the game is gone (once). */
	private static synchronized void install() {
		if (installStarted || ready == null || !GlassConfig.get().updateCheck || !replaceable()) return;
		installStarted = true;
		try {
			Path dir = dir();
			Path jar = dir.resolve(jarName(ready, MINECRAFT));
			Path old = runningJar();
			String java = ProcessHandle.current().info().command().orElse(null);
			if (!Files.isRegularFile(jar) || old == null || java == null) return;
			// the helper runs from a copy of its class: the jar it replaces must not be in use
			Path helper = dir.resolve("helper");
			Path cls = helper.resolve("dev/skyglass/update/Swap.class");
			Files.createDirectories(cls.getParent());
			try (InputStream in = UpdateCheck.class.getResourceAsStream("/dev/skyglass/update/Swap.class")) {
				if (in == null) return;
				Files.copy(in, cls, StandardCopyOption.REPLACE_EXISTING);
			}
			new ProcessBuilder(java, "-cp", helper.toString(), "dev.skyglass.update.Swap", String.valueOf(ProcessHandle.current().pid()), old.toString(),
					jar.toString(), dir.resolve("update.log").toString()).redirectErrorStream(true).redirectOutput(dir.resolve("helper.txt").toFile()).start();
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not start the SkyGlass update: {}", e.toString());
		}
	}

	// ------------------------------------------------------------------------------------------- for the settings

	/** Whether a newer release than the running one is out (and the updater is on): a dot beside About. */
	public static boolean available() {
		return newer && GlassConfig.get().updateCheck;
	}

	public static String latest() {
		return latest;
	}

	/** For the About page. */
	public static String status() {
		if (!GlassConfig.get().updateCheck) return "";
		if (ready != null && replaceable()) return ready + " is ready - restart Minecraft";
		if (!state.isEmpty()) return state;
		if (latest == null) return "";
		if (!newer) return "Up to date";
		return replaceable() ? latest + " is out" : latest + " is out - this build updates by hand";
	}

	/** Compares two versions by their numbers ("1.57.10" is newer than "1.57.2"; "1.58" equals "1.58.0"). */
	static int compare(String a, String b) {
		Matcher x = NUMBER.matcher(a), y = NUMBER.matcher(b);
		while (true) {
			boolean hx = x.find(), hy = y.find();
			if (!hx && !hy) return 0;
			long nx = hx ? parse(x.group()) : 0, ny = hy ? parse(y.group()) : 0;
			if (nx != ny) return Long.compare(nx, ny);
		}
	}

	private static long parse(String s) {
		try {
			return Long.parseLong(s);
		} catch (NumberFormatException e) {
			return 0;
		}
	}
}
