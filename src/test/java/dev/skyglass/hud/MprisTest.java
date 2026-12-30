package dev.skyglass.hud;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Theme;
import dev.skyglass.look.Easel;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The desktop's media controls as busctl writes them (an invented song). */
class MprisTest {
	private static String all(String state, String title) {
		return "{\"type\":\"a{sv}\",\"data\":[{\"PlaybackStatus\":{\"type\":\"s\",\"data\":\"" + state + "\"},\"Metadata\":{\"type\":\"a{sv}\",\"data\":{\"mpris:length\":{\"type\":\"t\",\"data\":153803000},"
				+ "\"mpris:artUrl\":{\"type\":\"s\",\"data\":\"https://i.scdn.co/image/ab\"},\"xesam:artist\":{\"type\":\"as\",\"data\":[\"One\",\"Two\"]},\"xesam:title\":{\"type\":\"s\",\"data\":\"" + title
				+ "\"}}},\"Position\":{\"type\":\"x\",\"data\":61500000}}]}";
	}

	@Test
	void readsTheSong() {
		NowPlaying.Song s = Mpris.song(all("Playing", "A Song"), "spotify", 5);
		assertEquals(new NowPlaying.Song("A Song", "One, Two", "spotify", true, 61, 153, 5), s);
		assertFalse(Mpris.song(all("Paused", "A Song"), "spotify", 5).playing());
		assertNull(Mpris.song(all("Stopped", "A Song"), "spotify", 5));
		assertNull(Mpris.song(all("Playing", ""), "spotify", 5));
		assertNull(Mpris.song("", "spotify", 5), "a player that has just closed");
		assertNull(Mpris.song("{\"data\":[{}]}", "spotify", 5));
	}

	@Test
	void spotifyComesFirst() {
		assertEquals(List.of("org.mpris.MediaPlayer2.spotify", "org.mpris.MediaPlayer2.vlc"),
				Mpris.players("{\"type\":\"as\",\"data\":[[\"org.freedesktop.DBus\",\"org.mpris.MediaPlayer2.vlc\",\"org.mpris.MediaPlayer2.spotify\"]]}"));
		assertTrue(Mpris.players("").isEmpty());
	}

	@Test
	void coversOnlyFromHereAndFromSpotify() {
		assertEquals("https://i.scdn.co/image/ab", Mpris.source("https://open.spotify.com/image/ab").toString());
		assertNotNull(Mpris.source("file:///tmp/a.png"));
		for (String no : new String[] {"", "http://i.scdn.co/a", "https://example.org/a.png", "https://i.scdn.co.example.org/a", "file://host/a.png", "not a url"}) assertNull(Mpris.source(no), no);
	}

	@Test
	void coverKeepsOriginalResolution() throws Exception {
		for (int[] size : new int[][] {{640, 640}, {1024, 1024}, {2048, 2048}, {2050, 2050}, {300, 200}, {64, 64}, {40, 90}}) {
			ByteArrayOutputStream o = new ByteArrayOutputStream();
			ImageIO.write(new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_RGB), "jpg", o);
			BufferedImage b = ImageIO.read(new ByteArrayInputStream(Mpris.coverPng(o.toByteArray())));
			int side = Math.min(2048, Math.min(size[0], size[1]));
			assertEquals(side, b.getWidth());
			assertEquals(side, b.getHeight());
		}
		assertNull(Mpris.coverPng(new byte[] {1, 2, 3}));
	}

	@SuppressWarnings("unchecked")
	private static <T> java.util.Map<String, T> hudState(String name) throws ReflectiveOperationException {
		var field = HudLayout.class.getDeclaredField(name);
		field.setAccessible(true);
		return (java.util.Map<String, T>) field.get(null);
	}

	@Test
	void musicCardCanBeDraggedBeforePlayback() throws Exception {
		GlassConfig cfg = GlassConfig.get();
		boolean enabled = cfg.nowPlaying;
		var element = NowPlaying.ELEMENT;
		// Start before playback, without live cards left over from another editor or screenshot.
		var seen = MprisTest.<Long>hudState("SEEN");
		var last = MprisTest.<HudLayout.Box>hudState("LAST");
		var came = MprisTest.<Long>hudState("CAME");
		var oldSeen = new java.util.HashMap<>(seen);
		seen.clear();
		var oldBox = last.remove(element.id());
		var oldStart = came.remove(element.id());
		var previous = cfg.hudPos.remove(element.id());
		try {
			cfg.nowPlaying = true;
			assertTrue(HudLayout.ELEMENTS.contains(element));
			assertEquals(new HudLayout.Box(6, 81, 150, 64), HudLayout.shown(element, 480, 270));
			Easel e = Easel.of(480, 270);
			HudEditorScreen editor = new HudEditorScreen(null);
			editor.width = 480;
			editor.height = 270;
			var left = new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0);
			editor.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(16, 91, left), false);
			editor.mouseDragged(new net.minecraft.client.input.MouseButtonEvent(340, 216, left), 324, 125);
			assertEquals(new HudLayout.Box(330, 206, 150, 64), HudLayout.shown(element, 480, 270));
			assertEquals(new HudLayout.Box(810, 476, 150, 64), HudLayout.shown(element, 960, 540));
			net.minecraft.client.Minecraft.getInstance().gui.setScreen(editor);
			var field = NowPlaying.class.getDeclaredField("song");
			field.setAccessible(true);
			Object oldSong = field.get(null);
			try {
				field.set(null, new NowPlaying.Song("A Song", "One, Two", "spotify", false, 1, 150, 0));
				e.world();
				NowPlaying.render(e);
				assertEquals(new HudLayout.Box(330, 206, 150, 64), HudLayout.last(element.id()));
				e.save("music-moved");
			} finally {
				field.set(null, oldSong);
			}
		} finally {
			Easel.leave();
			seen.clear();
			seen.putAll(oldSeen);
			last.remove(element.id());
			came.remove(element.id());
			if (oldBox != null) last.put(element.id(), oldBox);
			if (oldStart != null) came.put(element.id(), oldStart);
			cfg.nowPlaying = enabled;
			cfg.hudPos.remove(element.id());
			if (previous != null) cfg.hudPos.put(element.id(), previous);
		}
	}

	@Test
	void musicCard() throws Exception {
		BufferedImage art = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
		var brush = art.createGraphics();
		brush.setPaint(new java.awt.GradientPaint(0, 0, new java.awt.Color(0x935AFF), 64, 64, new java.awt.Color(0xFF7650)));
		brush.fillRect(0, 0, 64, 64);
		brush.setColor(java.awt.Color.WHITE);
		brush.fillOval(19, 19, 26, 26);
		brush.dispose();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(art, "png", out);
		int glow;
		try (NativeImage image = NativeImage.read(Mpris.coverPng(out.toByteArray()))) {
			glow = NowPlaying.prepare(image);
			assertEquals(0, image.getPixel(0, 0));
			assertEquals(0xFFFFFFFF, image.getPixel(32, 32));
			assertTrue((glow >> 16 & 255) > (glow >> 8 & 255));
			for (int y = 0; y < 64; y++) {
				for (int x = 0; x < 64; x++) art.setRGB(x, y, image.getPixel(x, y));
			}
		}
		Easel.put("/assets/skyglass/now_playing_cover", art);
		GlassConfig cfg = GlassConfig.get();
		String old = cfg.theme;
		boolean hud = Theme.hud;
		try {
			Theme.hud = true;
			for (String theme : List.of("glassy", "classic")) {
				cfg.theme = theme;
				Easel e = Easel.of(480, 270);
				e.world();
				NowPlaying.draw(e, e.font(), new NowPlaying.Song("After Hours", "One, Two", "spotify", true, 61, 153, 5), 61, 6, 3, glow, 0);
				assertEquals(0xFFFFFF, e.at(31, 28) & 0xFFFFFF);
				NowPlaying.draw(e, e.font(), new NowPlaying.Song("A very long title with a second part", "One, Two", "spotify", false, 0, 0, 5), 0, 6, 75, 0, 0);
				NowPlaying.draw(e, e.font(), new NowPlaying.Song("Quiet Morning", "Three", "spotify", false, 23, 140, 5), 23, 6, 147, glow, 0);
				assertEquals(0xFFFFFF, e.at(31, 172) & 0xFFFFFF);
				e.save("music-" + theme);
			}
		} finally {
			cfg.theme = old;
			Theme.hud = hud;
			Easel.leave();
		}
	}
}
