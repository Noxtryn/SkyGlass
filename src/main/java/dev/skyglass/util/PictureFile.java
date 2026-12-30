package dev.skyglass.util;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.channels.UnresolvedAddressException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Iterator;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.net.ssl.SSLException;

/**
 * A picture the player chose, from a file or a web address (6.4): fetched and read with limits, and what is wrong with it said in plain words.
 * For a web address only that address is asked for - nothing of the player goes along. Slow: never on the game's own thread.
 */
public final class PictureFile {
	private PictureFile() {
	}

	private static final int MAX_BYTES = 24 << 20;
	private static final long MAX_PIXELS = 150_000_000L;

	/** Why a picture cannot be used, in words for the player. */
	public static final class Refused extends IOException {
		public Refused(String why) {
			super(why);
		}
	}

	public static boolean link(String source) {
		String s = source.toLowerCase(Locale.ROOT);
		return s.startsWith("https://") || s.startsWith("http://");
	}

	private static final Pattern IMGUR = Pattern.compile("^https?://(?:www\\.|m\\.)?imgur\\.com/(\\w{5,8})/?(?:[?#].*)?$");

	/** The picture's own address behind a page that shows only this picture (Imgur). */
	static String direct(String link) {
		Matcher m = IMGUR.matcher(link);
		return m.matches() ? "https://i.imgur.com/" + m.group(1) + ".png" : link;
	}

	/** The file as it is, from this computer or from the web. */
	public static byte[] fetch(String source) throws IOException {
		byte[] data = link(source) ? download(direct(source.strip())) : file(source);
		if (data.length > MAX_BYTES) throw new Refused("That picture is too big: 24 MB at most.");
		String wrong = wrong(data);
		if (wrong != null) throw new Refused(wrong);
		return data;
	}

	private static byte[] file(String source) throws IOException {
		Path p;
		try {
			p = Path.of(source);
		} catch (InvalidPathException e) {
			throw new Refused("That is no file and no web address.");
		}
		if (!Files.isRegularFile(p)) throw new Refused("That file is not there.");
		if (Files.size(p) > MAX_BYTES) throw new Refused("That picture is too big: 24 MB at most.");
		return Files.readAllBytes(p);
	}

	private static final String BY_HAND = "Save the picture and drop the file here.";

	private static byte[] download(String link) throws IOException {
		try {
			HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();
			HttpRequest ask = HttpRequest.newBuilder(URI.create(link)).timeout(Duration.ofSeconds(20)).header("User-Agent", "SkyGlass (Fabric mod)").header("Accept", "image/png,image/jpeg,image/*;q=0.8").GET().build();
			HttpResponse<InputStream> got = http.send(ask, HttpResponse.BodyHandlers.ofInputStream());
			try (InputStream in = got.body()) {
				if (got.statusCode() != 200) throw new Refused("There is no picture at that address (" + got.statusCode() + ").");
				return in.readNBytes(MAX_BYTES + 1);
			}
		} catch (IllegalArgumentException e) {
			throw new Refused("That is no web address.");
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new Refused("Stopped.");
		} catch (Refused e) {
			throw e;
		} catch (SSLException e) {
			throw new Refused("No safe connection to " + URI.create(link).getHost() + ". " + BY_HAND);
		} catch (ConnectException | HttpTimeoutException e) {
			// 24.12.2026: a network that filters picture hosts does not even know their names - that is not the address's fault
			for (Throwable t = e; t != null; t = t.getCause()) if (t instanceof UnresolvedAddressException) throw new Refused("Your network cannot find " + URI.create(link).getHost() + ". " + BY_HAND);
			throw new Refused("That address does not answer.");
		}
	}

	/** What is wrong with these bytes by their first ones, or null when they can be a picture. */
	static String wrong(byte[] b) {
		String head = new String(b, 0, Math.min(b.length, 256), StandardCharsets.ISO_8859_1), low = head.stripLeading().toLowerCase(Locale.ROOT);
		if (b.length < 12) return "That file is empty.";
		if (head.startsWith("RIFF") && head.startsWith("WEBP", 8)) return "WebP cannot be read here - save the picture as PNG or JPG first.";
		if (head.startsWith("ftypavif", 4) || head.startsWith("ftyphei", 4)) return "AVIF and HEIC cannot be read here - save the picture as PNG or JPG first.";
		if (low.startsWith("<svg") || low.startsWith("<?xml")) return "SVG cannot be read here - save the picture as PNG first.";
		if (low.startsWith("<!doctype") || low.startsWith("<html") || low.startsWith("<head")) return "That address is a page, not a picture. Copy the picture's own address (right click on it).";
		return null;
	}

	/** The picture in it (the first one of a GIF), no side longer than {@code most}. */
	public static BufferedImage read(byte[] data, int most) throws IOException {
		try (MemoryCacheImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
			Iterator<ImageReader> all = ImageIO.getImageReaders(in);
			if (!all.hasNext()) throw new Refused("That is no picture I can read: PNG, JPG or GIF.");
			ImageReader r = all.next();
			try {
				r.setInput(in, true, true);
				int w = r.getWidth(0), h = r.getHeight(0);
				if (w < 1 || h < 1 || (long) w * h > MAX_PIXELS) throw new Refused("That picture has too many pixels.");
				ImageReadParam p = r.getDefaultReadParam();
				int every = Math.max(1, Math.max(w, h) / (2 * most)); // a giant is read in a coarser grid, still finer than what is needed
				if (every > 1) p.setSourceSubsampling(every, every, 0, 0);
				BufferedImage img = r.read(0, p);
				double s = Math.min(1, most / (double) Math.max(img.getWidth(), img.getHeight()));
				return scaled(img, new Rectangle(0, 0, img.getWidth(), img.getHeight()), Math.max(1, (int) Math.round(img.getWidth() * s)), Math.max(1, (int) Math.round(img.getHeight() * s)));
			} catch (Refused e) {
				throw e;
			} catch (IOException | RuntimeException e) {
				throw new Refused("That picture cannot be read (" + r.getFormatName().toUpperCase(Locale.ROOT) + ").");
			} finally {
				r.dispose();
			}
		}
	}

	/** A part of a picture in another size, with its transparency: halved step by step on the way down, so nothing falls between the pixels. */
	public static BufferedImage scaled(BufferedImage src, Rectangle part, int w, int h) {
		BufferedImage now = src;
		Rectangle p = part;
		while (p.width >= 2 * w && p.height >= 2 * h) {
			int hw = p.width / 2, hh = p.height / 2;
			now = draw(now, p, hw, hh, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			p = new Rectangle(0, 0, hw, hh);
		}
		return draw(now, p, w, h, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
	}

	private static BufferedImage draw(BufferedImage src, Rectangle p, int w, int h, Object how) {
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, how);
		g.drawImage(src, 0, 0, w, h, p.x, p.y, p.x + p.width, p.y + p.height, null);
		g.dispose();
		return out;
	}
}
