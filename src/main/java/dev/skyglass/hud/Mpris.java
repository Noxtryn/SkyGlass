package dev.skyglass.hud;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * (28.12.2026, asked for: the card has to work on Linux) What plays, from the desktop's own media controls (MPRIS, over the session bus): Spotify first, else a player
 * that is playing. Asked once a second through {@code busctl}, which comes with systemd, on a thread of its own; only while the card is on. No login. The cover is a
 * local file or, for Spotify, a picture from Spotify's own picture server.
 */
final class Mpris implements Runnable {
	private static final String PLAYER = "org.mpris.MediaPlayer2.", PATH = "/org/mpris/MediaPlayer2", FACE = "org.mpris.MediaPlayer2.Player";
	private static final int MAX_SIDE = 2048, MOST = 16 << 20;

	private final Consumer<NowPlaying.Song> song;
	private final Consumer<byte[]> cover;
	private final Thread thread = new Thread(this, "SkyGlass now playing");
	private volatile boolean stopped;
	private volatile String player;
	private String art = "";
	private long retryAt;

	/** {@code cover}: a PNG at the original size, up to 2048 pixels, or null when the song has none. */
	Mpris(Consumer<NowPlaying.Song> song, Consumer<byte[]> cover) {
		this.song = song;
		this.cover = cover;
		thread.setDaemon(true);
		thread.start();
	}

	void stop() {
		stopped = true;
		thread.interrupt();
	}

	/** PlayPause, Next or Previous; false when no player is there. */
	boolean press(String method) {
		String to = player;
		if (to == null) return false;
		Thread t = new Thread(() -> {
			try {
				ask(to, PATH, FACE, method);
			} catch (Exception e) {
				SkyGlass.LOGGER.warn("Now playing: the player did not take the key: {}", e.toString());
			}
		}, "SkyGlass music key");
		t.setDaemon(true);
		t.start();
		return true;
	}

	@Override
	public void run() {
		boolean told = false;
		while (!stopped) {
			long wait = 1000;
			try {
				NowPlaying.Song s = look();
				if (stopped) return;
				song.accept(s);
				if (s == null) wait = 3000;
			} catch (InterruptedException e) {
				return;
			} catch (Exception e) {
				if (!told) SkyGlass.LOGGER.warn("Now playing: the desktop's media controls did not answer: {}", e.toString());
				told = true;
				if (!stopped) song.accept(null);
				wait = 10_000;
			}
			try {
				Thread.sleep(wait);
			} catch (InterruptedException e) {
				return;
			}
		}
	}

	private NowPlaying.Song look() throws Exception {
		String had = player;
		if (had != null && had.startsWith(PLAYER + "spotify")) {
			NowPlaying.Song s = read(had);
			if (s != null) return s;
		}
		for (String name : players(ask("org.freedesktop.DBus", "/org/freedesktop/DBus", "org.freedesktop.DBus", "ListNames"))) {
			NowPlaying.Song s = read(name);
			if (s == null || !s.playing() && !name.startsWith(PLAYER + "spotify")) continue;
			player = name;
			return s;
		}
		player = null;
		return null;
	}

	private NowPlaying.Song read(String name) throws Exception {
		String json = ask(name, PATH, "org.freedesktop.DBus.Properties", "GetAll", "s", FACE);
		NowPlaying.Song s = song(json, name.substring(PLAYER.length()), System.currentTimeMillis());
		if (s == null) return null;
		String now = artOf(json);
		if ((s.playing() || name.startsWith(PLAYER + "spotify")) && (!now.equals(art) || retryAt != 0 && System.currentTimeMillis() >= retryAt)) {
			if (!now.equals(art)) cover.accept(null);
			art = now;
			byte[] png = null;
			try {
				png = picture(now);
			} catch (InterruptedException e) {
				throw e;
			} catch (Exception e) {
				SkyGlass.LOGGER.debug("Now playing: no cover: {}", e.toString());
			}
			if (stopped) return null;
			retryAt = png == null && source(now) != null ? System.currentTimeMillis() + 30_000 : 0;
			cover.accept(png);
		}
		return s;
	}

	/** The players on the bus, Spotify first. */
	static List<String> players(String json) {
		List<String> all = new ArrayList<>();
		JsonObject o = object(json);
		if (o == null) return all;
		for (JsonElement e : o.getAsJsonArray("data").get(0).getAsJsonArray()) {
			String n = e.getAsString();
			if (n.startsWith(PLAYER)) all.add(n.startsWith(PLAYER + "spotify") ? 0 : all.size(), n);
		}
		return all;
	}

	/** What {@code busctl --json=short … GetAll} wrote, or null when nothing plays. */
	static NowPlaying.Song song(String json, String app, long at) {
		JsonObject o = object(json);
		if (o == null) return null;
		JsonObject p = o.getAsJsonArray("data").get(0).getAsJsonObject(), m = meta(p);
		if (m == null) return null;
		String title = text(m, "xesam:title"), state = text(p, "PlaybackStatus");
		if (title.isEmpty() || state.equals("Stopped")) return null;
		return new NowPlaying.Song(title, text(m, "xesam:artist"), app, state.equals("Playing"), seconds(p, "Position"), seconds(m, "mpris:length"), at);
	}

	static String artOf(String json) {
		JsonObject o = object(json), m = o == null ? null : meta(o.getAsJsonArray("data").get(0).getAsJsonObject());
		return m == null ? "" : text(m, "mpris:artUrl");
	}

	private static JsonObject object(String json) {
		return json.isBlank() ? null : JsonParser.parseString(json).getAsJsonObject();
	}

	private static JsonObject meta(JsonObject p) {
		return p.has("Metadata") && p.getAsJsonObject("Metadata").get("data").isJsonObject() ? p.getAsJsonObject("Metadata").getAsJsonObject("data") : null;
	}

	/** A text, or several joined by commas. */
	private static String text(JsonObject o, String k) {
		if (!o.has(k)) return "";
		JsonElement v = o.getAsJsonObject(k).get("data");
		if (!(v instanceof JsonArray a)) return v.getAsString();
		List<String> all = new ArrayList<>();
		for (JsonElement e : a) if (!e.getAsString().isEmpty()) all.add(e.getAsString());
		return String.join(", ", all);
	}

	private static int seconds(JsonObject o, String k) {
		return o.has(k) ? (int) Math.max(0, Math.min(359_999, o.getAsJsonObject(k).get("data").getAsLong() / 1_000_000)) : 0;
	}

	/** One call on the session bus; its answer as JSON, empty when it was refused. */
	private static String ask(String to, String path, String face, String method, String... more) throws Exception {
		List<String> c = new ArrayList<>(List.of("busctl", "--user", "--json=short", "--timeout=2", "call", to, path, face, method));
		c.addAll(List.of(more));
		Process p = new ProcessBuilder(c).redirectError(ProcessBuilder.Redirect.DISCARD).start();
		try {
			p.getOutputStream().close();
			String all = new String(p.getInputStream().readNBytes(MOST), StandardCharsets.UTF_8);
			return p.waitFor(3, TimeUnit.SECONDS) && p.exitValue() == 0 ? all : "";
		} finally {
			p.destroy();
		}
	}

	/** Where a cover may come from: a file of this computer or Spotify's picture server; null for anything else. */
	static URI source(String url) {
		if (url.startsWith("https://open.spotify.com/image/")) url = "https://i.scdn.co/image/" + url.substring(31);
		try {
			URI u = URI.create(url);
			String scheme = String.valueOf(u.getScheme()).toLowerCase(Locale.ROOT);
			return scheme.equals("file") && (u.getHost() == null || u.getHost().isEmpty()) || scheme.equals("https") && "i.scdn.co".equals(u.getHost()) ? u : null;
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	private static byte[] picture(String url) throws Exception {
		URI u = source(url);
		if (u == null) return null;
		byte[] raw;
		if (u.getScheme().equalsIgnoreCase("file")) {
			Path f = Path.of(u);
			if (!Files.isRegularFile(f) || Files.size(f) > MOST) return null;
			raw = Files.readAllBytes(f);
		} else {
			try (HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
				HttpResponse<InputStream> r = http.send(HttpRequest.newBuilder(u).timeout(Duration.ofSeconds(8)).build(), HttpResponse.BodyHandlers.ofInputStream());
				try (InputStream in = r.body()) {
					if (r.statusCode() != 200) return null;
					raw = in.readNBytes(MOST);
				}
			}
		}
		return coverPng(raw);
	}

	/** Keep the available detail. Only crop rectangular artwork or shrink oversized images. */
	static byte[] coverPng(byte[] raw) throws Exception {
		BufferedImage from = ImageIO.read(new ByteArrayInputStream(raw));
		if (from == null) return null;
		int side = Math.min(from.getWidth(), from.getHeight());
		if (side > MAX_SIDE || from.getWidth() != from.getHeight()) {
			int left = (from.getWidth() - side) / 2, top = (from.getHeight() - side) / 2;
			from = scaled(from, left, top, side, Math.min(side, MAX_SIDE));
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(from, "png", out);
		return out.toByteArray();
	}

	private static BufferedImage scaled(BufferedImage from, int x, int y, int side, int to) {
		BufferedImage b = new BufferedImage(to, to, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = b.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(from, 0, 0, to, to, x, y, x + side, y + side, null);
		g.dispose();
		return b;
	}
}
