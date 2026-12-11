package dev.skyglass.hud;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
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

/**
 * (11.12.2026, ordered by the owner) "Now playing": the music Spotify plays (else any player Windows' media controls know) as a HUD card -
 * cover, title, artist, a time line - and /sg music play|next|prev. No login: a small Windows PowerShell script that ships with the mod
 * (assets/skyglass/media/now-playing.ps1) asks Windows and prints a line when something changes; it is started only while the card is on,
 * and stops with it and with the game. Windows only; elsewhere the card stays away.
 */
public final class NowPlaying {
	private NowPlaying() {
	}

	/** What plays: title, artist, the app, playing or paused, where in the song (seconds) and when that was read. */
	record Song(String title, String artist, String app, boolean playing, int pos, int len, long at) {
	}

	private static final Identifier COVER = Identifier.fromNamespaceAndPath("skyglass", "now_playing_cover");
	private static final int W = 150;
	private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");

	private static volatile Song song;
	private static volatile byte[] coverPng; // a new cover, made into a texture on the render thread
	private static boolean hasCover;
	private static Process process;
	private static OutputStream toScript;
	private static long startedAt;

	private static final Widget.Pic COVER_PIC = new Widget.Pic() {
		@Override
		public void draw(GuiGraphicsExtractor g, float x, float y, float size) {
			g.pose().pushMatrix();
			g.pose().translate(x, y);
			g.pose().scale(size / 64f, size / 64f);
			g.blit(RenderPipelines.GUI_TEXTURED, COVER, 0, 0, 0f, 0f, 64, 64, 64, 64, 64, 64, 0xFFFFFFFF);
			g.pose().popMatrix();
		}
	};

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> tick());
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> stop());
	}

	private static void tick() {
		boolean want = WINDOWS && GlassConfig.get().nowPlaying;
		if (!want) {
			if (process != null) stop();
			return;
		}
		if ((process == null || !process.isAlive()) && System.currentTimeMillis() - startedAt > 30_000) start();
		byte[] png = coverPng;
		if (png != null) {
			coverPng = null;
			try {
				dev.skyglass.gui.Pictures.put(COVER, "skyglass now playing", NativeImage.read(png));
				hasCover = true;
			} catch (Exception e) {
				hasCover = false;
			}
		}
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
						coverPng = art.isEmpty() ? null : Base64.getDecoder().decode(art);
						if (art.isEmpty()) hasCover = false;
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
		if (!WINDOWS) return "Now playing works on Windows only.";
		if (!GlassConfig.get().nowPlaying) return "Turn on \"Now playing\" first (HUD & Widgets > Equipment).";
		String cmd = switch (what) {
			case "play", "pause" -> "play";
			case "next", "skip" -> "next";
			case "prev", "previous", "back" -> "prev";
			default -> null;
		};
		if (cmd == null) return "Use play, next or prev.";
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

	public static void render(GuiGraphicsExtractor g) {
		Song s = song;
		if (s == null || !GlassConfig.get().nowPlaying) return;
		var font = Minecraft.getInstance().font;
		int pos = s.pos() + (s.playing() ? (int) ((System.currentTimeMillis() - s.at()) / 1000) : 0);
		if (s.len() > 0) pos = Math.min(pos, s.len());
		long now = System.currentTimeMillis();
		if (card == null || now >= nextLayout || s != cardFor) {
			card = make(s, pos, font);
			cardFor = s;
			nextLayout = now + 500;
		}
		card.show(g, font, 6, Math.max(26, Math.round(g.guiHeight() * 0.30f)));
	}

	private static Widget card;
	private static Song cardFor;
	private static long nextLayout;

	private static Widget make(Song s, int pos, net.minecraft.client.gui.Font font) {
		boolean spotify = s.app().toLowerCase(Locale.ROOT).contains("spotify");
		Widget w = Widget.of("now playing", Signs.BELL, spotify ? 0x1ED760 : 0x8AB4F8, s.playing() ? "Now playing" : "Paused", W);
		if (hasCover) w.picture(COVER_PIC);
		w.row(null, s.title(), Ui.FIELD, "", "");
		if (!s.artist().isEmpty()) w.row(null, s.artist(), Ui.SECONDARY, "", "");
		if (s.len() > 0) w.bar(time(pos), time(s.len()), s.len() > 0 ? pos / (float) s.len() : 0);
		return w.layout(font);
	}
}
