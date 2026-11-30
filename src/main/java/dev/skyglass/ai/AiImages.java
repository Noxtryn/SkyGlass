package dev.skyglass.ai;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyglass.SkyGlass;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.stream.Stream;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * Pictures in SkyGlass AI: the newest screenshot (F2) is attached as a JPEG of at most 1280 pixels (copied into {@code chats/img/},
 * so the chat keeps it), sent to Claude as Base64, and drawn as a small picture in the chat (one texture per picture, made once,
 * at most {@value #THUMB} pixels wide).
 */
public final class AiImages {
	public static final int THUMB = 200;
	private static final int MAX_SIDE = 1280, MAX_BASE64 = 390_000;
	private static final Map<String, Thumb> THUMBS = new HashMap<>();
	private static int serial;

	private AiImages() {
	}

	/** A picture ready to draw: its texture and size. */
	public record Thumb(Identifier id, int w, int h) {
	}

	/** An attached picture: its file name in chats/img and the JPEG as Base64 for the service. */
	public record Attached(String name, String base64) {
	}

	/** The newest screenshot in the game's screenshots folder, or null. */
	public static Path newestScreenshot() {
		Path dir = Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots");
		if (!Files.isDirectory(dir)) return null;
		try (Stream<Path> s = Files.list(dir)) {
			return s.filter(p -> p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png"))
					.max(Comparator.comparingLong(p -> p.toFile().lastModified())).orElse(null);
		} catch (Exception e) {
			return null;
		}
	}

	/** Copies {@code source} as a JPEG into {@code imgDir} (name from {@code chatId}); null when it cannot be read. */
	public static Attached attach(Path source, Path imgDir, String chatId) {
		try {
			BufferedImage src = ImageIO.read(source.toFile());
			if (src == null) return null;
			byte[] jpg = null;
			for (int side = MAX_SIDE; side >= 480; side = side * 3 / 4) {
				jpg = jpeg(scale(src, side), 0.82f);
				if (Base64.getEncoder().encodeToString(jpg).length() <= MAX_BASE64) break;
				jpg = null;
			}
			if (jpg == null) return null;
			Files.createDirectories(imgDir);
			String name = chatId + "-" + Long.toString(System.currentTimeMillis(), 36) + ".jpg";
			Files.write(imgDir.resolve(name), jpg);
			return new Attached(name, Base64.getEncoder().encodeToString(jpg));
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("SkyGlass AI: picture not attached", e);
			return null;
		}
	}

	/** The saved picture as Base64 (to send it again), or null. */
	public static String base64(Path file) {
		try {
			return Base64.getEncoder().encodeToString(Files.readAllBytes(file));
		} catch (Exception e) {
			return null;
		}
	}

	/** The picture as a texture (made on the first call, on the render thread), or null when it cannot be read. */
	public static Thumb thumb(Path file) {
		String key = file.toString();
		if (THUMBS.containsKey(key)) return THUMBS.get(key);
		Thumb t = null;
		try {
			BufferedImage src = ImageIO.read(file.toFile());
			if (src != null) {
				BufferedImage img = scale(src, THUMB * 2);
				NativeImage ni = new NativeImage(NativeImage.Format.RGBA, img.getWidth(), img.getHeight(), false);
				for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) ni.setPixel(x, y, img.getRGB(x, y) | 0xFF000000);
				Identifier id = Identifier.fromNamespaceAndPath("skyglass", "ai/img" + (serial++));
				Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "skyglass_ai_image", ni));
				t = new Thumb(id, img.getWidth(), img.getHeight());
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("SkyGlass AI: picture unreadable", e);
		}
		THUMBS.put(key, t);
		return t;
	}

	/** Frees every picture texture (the window closed). */
	public static void release() {
		for (Thumb t : THUMBS.values()) if (t != null) Minecraft.getInstance().getTextureManager().release(t.id());
		THUMBS.clear();
	}

	private static BufferedImage scale(BufferedImage src, int maxSide) {
		float s = Math.min(1f, maxSide / (float) Math.max(src.getWidth(), src.getHeight()));
		int w = Math.max(1, Math.round(src.getWidth() * s)), h = Math.max(1, Math.round(src.getHeight() * s));
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		g.drawImage(src, 0, 0, w, h, null);
		g.dispose();
		return out;
	}

	private static byte[] jpeg(BufferedImage img, float quality) throws java.io.IOException {
		Iterator<ImageWriter> it = ImageIO.getImageWritersByFormatName("jpg");
		if (!it.hasNext()) throw new java.io.IOException("no JPEG writer");
		ImageWriter w = it.next();
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ImageOutputStream out = ImageIO.createImageOutputStream(bytes)) {
			w.setOutput(out);
			ImageWriteParam p = w.getDefaultWriteParam();
			p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
			p.setCompressionQuality(quality);
			w.write(null, new IIOImage(img, null, null), p);
		} finally {
			w.dispose();
		}
		return bytes.toByteArray();
	}
}
