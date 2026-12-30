package dev.skyglass.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 6.4: a picture from a file or a web address - and what is wrong with it in plain words. */
class PictureFileTest {
	private static byte[] picture(String as, int w, int h) throws IOException {
		BufferedImage img = new BufferedImage(w, h, as.equals("png") ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
		for (int x = 0; x < w; x++) for (int y = 0; y < h; y++) img.setRGB(x, y, 0xFF3366CC);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(img, as, out);
		return out.toByteArray();
	}

	@Test
	void readsWhatPeopleHaveAndMakesGiantsSmaller() throws IOException {
		for (String as : new String[] {"png", "jpg", "gif"}) {
			BufferedImage img = PictureFile.read(picture(as, 300, 200), 4096);
			assertEquals(300, img.getWidth(), as);
			assertEquals(200, img.getHeight(), as);
			assertEquals(0xFF, img.getRGB(10, 10) >>> 24);
		}
		BufferedImage small = PictureFile.read(picture("png", 1000, 500), 100);
		assertEquals(100, small.getWidth());
		assertEquals(50, small.getHeight());
		assertEquals(0xFF3366CC, small.getRGB(50, 25));
	}

	private static String refused(byte[] data) {
		String quick = PictureFile.wrong(data);
		return quick != null ? quick : assertThrows(PictureFile.Refused.class, () -> PictureFile.read(data, 100)).getMessage();
	}

	@Test
	void saysWhatIsWrong() {
		assertTrue(refused("RIFF\0\0\0\0WEBPVP8 ".getBytes(StandardCharsets.ISO_8859_1)).startsWith("WebP"));
		assertTrue(refused("\0\0\0\34ftypavif\0\0\0\0".getBytes(StandardCharsets.ISO_8859_1)).startsWith("AVIF"));
		assertTrue(refused("  <!DOCTYPE html><html>".getBytes(StandardCharsets.UTF_8)).contains("page, not a picture"));
		assertTrue(refused("<svg xmlns='x'></svg>".getBytes(StandardCharsets.UTF_8)).startsWith("SVG"));
		assertTrue(refused("just some words here".getBytes(StandardCharsets.UTF_8)).contains("PNG, JPG or GIF"));
		assertEquals("That file is empty.", refused(new byte[0]));
	}

	@Test
	void aBrokenPictureIsSaidToBeOne() throws IOException {
		byte[] png = picture("png", 200, 200), half = java.util.Arrays.copyOf(png, 60);
		assertTrue(refused(half).contains("cannot be read") || refused(half).contains("PNG"));
	}

	@Test
	void fromAFile(@TempDir Path dir) throws IOException {
		Path p = Files.write(dir.resolve("a map.png"), picture("png", 20, 10));
		assertEquals(20, PictureFile.read(PictureFile.fetch(p.toString()), 100).getWidth());
		assertEquals("That file is not there.", assertThrows(PictureFile.Refused.class, () -> PictureFile.fetch(dir.resolve("no.png").toString())).getMessage());
		assertEquals("That file is not there.", assertThrows(PictureFile.Refused.class, () -> PictureFile.fetch(dir.toString())).getMessage());
	}

	@Test
	void fromAWebAddressWhichLearnsNothingAboutThePlayer() throws IOException {
		byte[] png = picture("png", 20, 10);
		List<String> asked = new CopyOnWriteArrayList<>();
		HttpServer s = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		s.createContext("/", ex -> {
			asked.add(ex.getRequestURI() + " " + ex.getRequestHeaders().getFirst("User-agent"));
			boolean there = ex.getRequestURI().getPath().equals("/map.png"), page = ex.getRequestURI().getPath().equals("/page"), moved = ex.getRequestURI().getPath().equals("/moved");
			byte[] body = there ? png : page ? "<!doctype html><html></html>".getBytes(StandardCharsets.UTF_8) : new byte[0];
			if (moved) ex.getResponseHeaders().set("Location", "/map.png");
			ex.sendResponseHeaders(there || page ? 200 : moved ? 302 : 404, body.length == 0 ? -1 : body.length);
			ex.getResponseBody().write(body);
			ex.close();
		});
		s.start();
		try {
			String base = "http://127.0.0.1:" + s.getAddress().getPort();
			assertEquals(20, PictureFile.read(PictureFile.fetch(base + "/map.png"), 100).getWidth());
			assertEquals(20, PictureFile.read(PictureFile.fetch(base + "/moved"), 100).getWidth());
			assertTrue(assertThrows(PictureFile.Refused.class, () -> PictureFile.fetch(base + "/page")).getMessage().contains("page, not a picture"));
			assertTrue(assertThrows(PictureFile.Refused.class, () -> PictureFile.fetch(base + "/gone")).getMessage().contains("404"));
			assertEquals("/map.png SkyGlass (Fabric mod)", asked.getFirst());
		} finally {
			s.stop(0);
		}
		assertEquals("That address does not answer.", assertThrows(PictureFile.Refused.class, () -> PictureFile.fetch("http://127.0.0.1:" + s.getAddress().getPort() + "/map.png")).getMessage());
	}

	/** A name nobody has (.invalid is reserved for that): the same happens where a network filters picture hosts. */
	@Test
	void aNetworkThatDoesNotKnowTheHostIsNamedAsTheReason() {
		assertEquals("Your network cannot find pictures.invalid. Save the picture and drop the file here.",
				assertThrows(PictureFile.Refused.class, () -> PictureFile.fetch("https://pictures.invalid/map.png")).getMessage());
	}

	@Test
	void anImgurPageBecomesItsPicture() {
		assertEquals("https://i.imgur.com/AbC12xY.png", PictureFile.direct("https://imgur.com/AbC12xY"));
		assertEquals("https://i.imgur.com/AbC12xY.jpg", PictureFile.direct("https://i.imgur.com/AbC12xY.jpg"));
		assertEquals("https://imgur.com/gallery/AbC12xY", PictureFile.direct("https://imgur.com/gallery/AbC12xY"));
	}

	@Test
	void aPathAsPeopleCopyIt() {
		assertEquals("/a/b c.png", PickFile.clean(" \"/a/b c.png\"\n"));
		assertEquals("/a/b c.png", PickFile.clean("file:///a/b%20c.png"));
		assertEquals("C:\\maps\\hub.png", PickFile.clean("'C:\\maps\\hub.png'"));
		assertEquals("", PickFile.clean(null));
		assertTrue(PickFile.clean("~/x.png").endsWith("/x.png") && !PickFile.clean("~/x.png").startsWith("~"));
		assertTrue(PictureFile.link("HTTPS://x.y/z.png"));
		assertFalse(PictureFile.link("/home/x.png"));
		assertNull(PictureFile.wrong(new byte[] {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13}));
	}
}
