package dev.skyglass.hud;

import dev.skyglass.pace.Beat;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Letters;
import dev.skyglass.gui.Pictures;
import dev.skyglass.gui.Theme;
import dev.skyglass.ui.Lux;
import dev.skyglass.ui.Texts;
import net.minecraft.client.gui.Font;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

/**
 * (11.12.2026, ordered by the owner) "Now playing": the music Spotify plays (else any player Windows' media controls know) as a HUD card -
 * cover, title, artist, a time line - and /sg music play|next|prev. No login: a small Windows PowerShell script that ships with the mod
 * (assets/skyglass/media/now-playing.ps1) asks Windows and prints a line when something changes; it is started only while the card is on,
 * and stops with it and with the game. On Linux the desktop's media controls are asked instead ({@link Mpris}, 28.12.2026); on a Mac the card stays away.
 */
public final class NowPlaying {
	private NowPlaying() {
	}

	/** What plays: title, artist, the app, playing or paused, where in the song (seconds) and when that was read. */
	record Song(String title, String artist, String app, boolean playing, int pos, int len, long at) {
	}

	private static final Identifier COVER = Identifier.fromNamespaceAndPath("skyglass", "now_playing_cover");
	private static final int W = 150, H = 64, GREEN = 0x1ED760;
	static final HudLayout.Element ELEMENT = new HudLayout.Element("now playing", "Now playing (Spotify)", W, H);

	static int top(float height) {
		return Math.max(26, Math.round(height * 0.30f));
	}
	private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win"), LINUX = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux");

	private static volatile Song song;
	private record Artwork(byte[] png) {}
	private static final AtomicReference<Artwork> pending = new AtomicReference<>();
	private static int coverSize = 64;
	private static int glow; // zero until a cover has been uploaded
	private static Process process;
	private static OutputStream toScript;
	private static long startedAt;
	private static Mpris linux;
	public static void init() {
		Beat.end("hud.NowPlaying", mc -> tick());
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> stop());
	}

	private static void tick() {
		boolean want = (WINDOWS || LINUX) && GlassConfig.get().nowPlaying;
		if (!want) {
			if (process != null || linux != null) stop();
			return;
		}
		if (LINUX && linux == null) linux = new Mpris(s -> song = s, png -> pending.set(new Artwork(png)));
		if (WINDOWS && (process == null || !process.isAlive()) && System.currentTimeMillis() - startedAt > 30_000) start();
		Artwork next = pending.getAndSet(null);
		if (next == null) return;
		glow = 0;
		Pictures.drop(COVER);
		if (next.png() == null) return;
		try {
			NativeImage image = NativeImage.read(next.png());
			int color = prepare(image);
			coverSize = image.getWidth();
			Pictures.smooth(COVER, "skyglass now playing", image);
			glow = color;
		} catch (Exception e) {
			SkyGlass.LOGGER.debug("Now playing: cover could not be displayed");
		}
	}

	/** Round the PNG once and favour colourful pixels over black borders and white lettering. */
	static int prepare(NativeImage image) {
		int w = image.getWidth(), h = image.getHeight();
		float red = 0, green = 0, blue = 0, total = 0;
		// Only the corners need editing. Sample the colour on a fixed grid, even for large covers.
		int corner = (int) Math.ceil(Math.min(w, h) * 0.14);
		for (int y = 0; y < corner; y++) {
			for (int x = 0; x < corner; x++) {
				double dx = corner - x - 0.5, dy = corner - y - 0.5;
				if (dx * dx + dy * dy <= corner * corner) continue;
				image.setPixel(x, y, 0);
				image.setPixel(w - 1 - x, y, 0);
				image.setPixel(x, h - 1 - y, 0);
				image.setPixel(w - 1 - x, h - 1 - y, 0);
			}
		}
		int stride = Math.max(1, Math.min(w, h) / 64);
		for (int y = stride / 2; y < h; y += stride) {
			for (int x = stride / 2; x < w; x += stride) {
				int pixel = image.getPixel(x, y);
				int r = pixel >> 16 & 255, g = pixel >> 8 & 255, b = pixel & 255;
				float weight = (pixel >>> 24) * (Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)));
				red += r * weight;
				green += g * weight;
				blue += b * weight;
				total += weight;
			}
		}
		if (total == 0) return GREEN;
		int rgb = Math.round(red / total) << 16 | Math.round(green / total) << 8 | Math.round(blue / total);
		return Glass.lighten(rgb, 0.22f);
	}

	private static synchronized void start() {
		startedAt = System.currentTimeMillis();
		try {
			Path script = GlassConfig.dir().resolve("now-playing.ps1");
			try (InputStream in = NowPlaying.class.getResourceAsStream("/assets/skyglass/media/now-playing.ps1")) {
				if (in == null) return;
				Files.copy(in, script, StandardCopyOption.REPLACE_EXISTING);
			}
			Process p = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-WindowStyle", "Hidden",
					"-File", script.toString()).redirectError(ProcessBuilder.Redirect.DISCARD).start();
			process = p;
			toScript = p.getOutputStream();
			Thread t = new Thread(() -> read(p), "SkyGlass now playing");
			t.setDaemon(true);
			t.start();
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Now playing: could not start Windows PowerShell: {}", e.toString());
		}
	}

	private static void read(Process p) {
		try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
			String line;
			while ((line = r.readLine()) != null) {
				try {
					JsonObject o = JsonParser.parseString(line).getAsJsonObject();
					String title = str(o, "t");
					if (title.isEmpty()) {
						song = null;
						continue;
					}
					song = new Song(title, str(o, "a"), str(o, "app"), o.has("on") && o.get("on").getAsBoolean(), num(o, "pos"), num(o, "len"), System.currentTimeMillis());
					if (o.has("art")) {
						String art = str(o, "art");
						pending.set(new Artwork(art.isEmpty() ? null : Base64.getDecoder().decode(art)));
					}
				} catch (RuntimeException ignored) {
					// a line that is no JSON (a PowerShell message): skipped
				}
			}
		} catch (Exception ignored) {
			// the script ended
		}
		song = null;
	}

	private static String str(JsonObject o, String k) {
		return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : "";
	}

	private static int num(JsonObject o, String k) {
		return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsInt() : 0;
	}

	private static synchronized void stop() {
		if (linux != null) linux.stop();
		linux = null;
		pending.set(null);
		Pictures.drop(COVER);
		glow = 0;
		if (process != null) {
			try {
				toScript.close(); // the script ends when its input closes
			} catch (Exception ignored) {
			}
			process.destroy();
		}
		process = null;
		toScript = null;
		song = null;
	}

	/** /sg music play|next|prev: what the player asked for, to the script; returns what to answer. */
	public static String command(String what) {
		if (!WINDOWS && !LINUX) return "Now playing works on Windows and Linux only.";
		if (!GlassConfig.get().nowPlaying) return "Turn on \"Now playing\" first (HUD & Widgets > Equipment).";
		String cmd = switch (what) {
			case "play", "pause" -> "play";
			case "next", "skip" -> "next";
			case "prev", "previous", "back" -> "prev";
			default -> null;
		};
		if (cmd == null) return "Use play, next or prev.";
		if (LINUX) return linux != null && linux.press(switch (cmd) {
			case "next" -> "Next";
			case "prev" -> "Previous";
			default -> "PlayPause";
		}) ? null : "No music player is open.";
		synchronized (NowPlaying.class) {
			if (toScript == null) return "The music reader is still starting.";
			try {
				toScript.write((cmd + "\n").getBytes(StandardCharsets.UTF_8));
				toScript.flush();
			} catch (Exception e) {
				return "The music reader did not answer.";
			}
		}
		return null;
	}

	private static String time(int s) {
		return s < 0 ? "0:00" : String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
	}

	private static Card card;
	private static long nextLayout;
	private static boolean classic;

	public static void render(GuiGraphicsExtractor g) {
		Song s = song;
		if (s == null || !GlassConfig.get().nowPlaying) return;
		Font font = Minecraft.getInstance().font;
		long now = System.currentTimeMillis();
		int pos = s.pos() + (s.playing() ? (int) ((now - s.at()) / 1000) : 0);
		if (s.len() > 0) pos = Math.min(pos, s.len());
		int x = 6, y = top(g.guiHeight());
		HudLayout.begin(g, ELEMENT.id(), x, y, W, H);
		try {
			draw(g, font, s, pos, x, y, glow, now);
		} finally {
			HudLayout.end(g);
		}
	}

	private record Card(Song song, String title, String artists, String elapsed, String length, int accent) {}

	static void draw(GuiGraphicsExtractor g, Font font, Song s, int pos, int x, int y, int coverColor, long now) {
		int was = Theme.classic() ? Letters.beginGame() : Letters.beginCard();
		try {
			if (card == null || card.song() != s || now >= nextLayout || classic != Theme.classic()) {
				classic = Theme.classic();
				boolean spotify = s.app().toLowerCase(Locale.ROOT).contains("spotify");
				card = new Card(s, Texts.fit(font, s.title(), 96), Texts.fit(font, s.artist(), 96),
						time(pos), time(s.len()), spotify ? GREEN : 0x8AB4F8);
				nextLayout = now + 500;
			}
			int accent = card.accent(), color = coverColor == 0 ? accent : coverColor;
			int radius = Theme.r(8);
			Glass.begin();
			try {
				GlassKit.pane(g, x, y, W, H, radius, 1f, color);
				if (!Theme.classic()) {
					Lux.spot(g, x, y, W, H, radius, x + 24, y + 24, 49, 39, color, 0.44f);
					Lux.halo(g, x + 8, y + 8, 34, 34, 5, 7, color, 0.45f);
				}
				if (accent == GREEN) {
					Glass.round(g, x + 48, y + 7, 9, 9, 5, 0xFF000000 | GREEN);
					for (int i = 0; i < 3; i++) {
						float top = y + 9.5f + i * 1.65f;
						Glass.line(g, x + 50, top + 0.4f, x + 52.5f, top, 0.85f, 0xFF0D1C14);
						Glass.line(g, x + 52.5f, top, x + 55, top + 0.7f, 0.85f, 0xFF0D1C14);
					}
				}
				if (coverColor == 0) {
					Glass.round(g, x + 8, y + 8, 34, 34, 5, 0xB0101518);
					for (int i = 0; i < 5; i++) {
						int height = 6 + (i * 7 % 13);
						Glass.round(g, x + 14 + i * 5, y + 25 - height / 2, 3, height, 1, 0xFF000000 | accent);
					}
				}
				if (s.len() > 0) {
					if (Theme.classic()) Glass.rect(g, x + 34, y + 52, x + W - 34, y + 55, 0xB0101518);
					Lux.bar(g, x + 34, y + 52, W - 68, 3, pos / (float) s.len(), accent, 1f);
				}
			} finally {
				Glass.end(g);
			}
			if (coverColor != 0) {
				g.blit(RenderPipelines.GUI_TEXTURED, COVER, x + 8, y + 8, 0f, 0f, 34, 34, coverSize, coverSize, coverSize, coverSize, 0xFFFFFFFF);
			}
			boolean shadow = Theme.textShadow();
			g.text(font, s.playing() ? (accent == GREEN ? "Spotify" : "Now playing") : "Paused", x + (accent == GREEN ? 61 : 48), y + 7, 0xFF000000 | accent, shadow);
			g.text(font, card.title(), x + 48, y + 20, 0xFFFFFFFF, shadow);
			g.text(font, card.artists(), x + 48, y + 32, 0xFFD4D9DE, shadow);
			if (s.len() > 0) {
				g.text(font, card.elapsed(), x + 8, y + 49, 0xFFE0E4E8, shadow);
				g.text(font, card.length(), x + W - 8 - font.width(card.length()), y + 49, 0xFFE0E4E8, shadow);
			}
		} finally {
			Letters.end(was);
		}
	}
}
