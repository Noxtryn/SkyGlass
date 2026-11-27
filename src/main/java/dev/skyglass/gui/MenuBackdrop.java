package dev.skyglass.gui;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * The picture behind the menus outside a world (title screen, options, server list), in place of the turning panorama.
 *
 * <p>Your own picture is used when there is one: {@code config/skyglass/background.png} (or .jpg, or an animated .gif). Without one a
 * built-in scene is drawn: a night sky with stars, glass diamonds and neon lines. The neon runs through the rainbow all the time - over
 * your own picture as well, if that is switched on.
 */
public final class MenuBackdrop {
	private MenuBackdrop() {
	}

	private record Frame(Identifier id, int delayMs) {
	}

	private static final List<Frame> FRAMES = new ArrayList<>();
	private static int imgW, imgH, totalMs;
	private static File loadedFile;
	private static long loadedStamp, checkedAt;
	private static int serial;
	private static boolean bundledTried;

	public static boolean on() {
		return GlassConfig.get().uiBackdrop;
	}

	/** Draws the backdrop over the whole screen. */
	public static void draw(GuiGraphicsExtractor g, int w, int h) {
		refresh();
		long now = System.currentTimeMillis();
		if (!FRAMES.isEmpty()) {
			Frame f = FRAMES.get(0);
			if (FRAMES.size() > 1 && totalMs > 0) {
				int t = (int) (now % totalMs);
				for (Frame c : FRAMES) {
					f = c;
					if ((t -= c.delayMs()) < 0) break;
				}
			}
			// fill the screen, keep the proportions, cut what sticks out
			float scale = Math.max(w / (float) imgW, h / (float) imgH);
			int rw = Math.max(1, Math.min(imgW, Math.round(w / scale))), rh = Math.max(1, Math.min(imgH, Math.round(h / scale)));
			g.blit(RenderPipelines.GUI_TEXTURED, f.id(), 0, 0, (imgW - rw) / 2f, (imgH - rh) / 2f, w, h, rw, rh, imgW, imgH, 0xFFFFFFFF);
			if (GlassConfig.get().uiBackdropFrame) neonFrame(g, w, h, now);
			badge(g);
			return;
		}
		scene(g, w, h, now);
	}

	// ------------------------------------------------------------------------------------- built-in scene --

	private static int hue(long now, float offset, float sat, float bri) {
		float hh = (now % 12_000L) / 12_000f + offset;
		return Color.HSBtoRGB(hh - (float) Math.floor(hh), sat, bri) & 0xFFFFFF;
	}

	private static void scene(GuiGraphicsExtractor g, int w, int h, long now) {
		GlassConfig c = GlassConfig.get();
		// the sky: deep blue at the top, a little of the tint and a faint glow at the horizon
		g.fillGradient(0, 0, w, h * 2 / 3, 0xFF03040C, 0xFF0A1030);
		g.fillGradient(0, h * 2 / 3, w, h, 0xFF0A1030, 0xFF000000 | Glass.lerp(0x141038, dev.skyglass.gui.Theme.tint(), 0.4f));
		Random rnd = new Random(7);
		for (int i = 0; i < 170; i++) {
			int x = rnd.nextInt(Math.max(1, w)), y = rnd.nextInt(Math.max(1, h * 4 / 5));
			float phase = rnd.nextFloat() * 6.28f, speed = 0.6f + rnd.nextFloat() * 1.8f;
			boolean big = rnd.nextInt(9) == 0;
			float tw = 0.45f + 0.55f * (float) Math.sin(now / 1000.0 * speed + phase);
			int a = Math.round(255 * Math.max(0.12f, tw) * (big ? 1f : 0.75f));
			g.fill(x, y, x + 1, y + 1, Glass.argb(a, 0xFFFFFF));
			if (big) {
				g.fill(x - 1, y, x + 2, y + 1, Glass.argb(a / 3, 0xCFE0FF));
				g.fill(x, y - 1, x + 1, y + 2, Glass.argb(a / 3, 0xCFE0FF));
			}
		}
		// neon lines along the horizon, each a little further along the rainbow
		int hy = h * 3 / 4;
		for (int i = 0; i < 5; i++) {
			int y = hy + i * i * 4 + i * 3;
			int col = hue(now, i * 0.07f, 0.85f, 1f);
			int inset = w / 10 - i * w / 60;
			g.fill(inset, y, w - inset, y + 1, Glass.argb(0xD0 - i * 30, col));
			g.fill(inset, y - 1, w - inset, y + 2, Glass.argb(0x30 - i * 5, col));
		}
		// glass diamonds: a large one in the middle, smaller ones around it, slowly bobbing
		double t = now / 1000.0;
		diamond(g, w / 2, h * 9 / 20 + (int) Math.round(Math.sin(t * 0.6) * 4), Math.min(w, h) / 5, Math.min(w, h) * 3 / 10, now, 0f);
		diamond(g, w / 5, h * 11 / 20 + (int) Math.round(Math.sin(t * 0.5 + 1) * 5), Math.min(w, h) / 11, Math.min(w, h) / 7, now, 0.22f);
		diamond(g, w * 4 / 5, h * 2 / 5 + (int) Math.round(Math.sin(t * 0.55 + 2) * 5), Math.min(w, h) / 10, Math.min(w, h) / 6, now, 0.5f);
		diamond(g, w * 13 / 40, h / 4 + (int) Math.round(Math.sin(t * 0.7 + 3) * 3), Math.min(w, h) / 22, Math.min(w, h) / 14, now, 0.72f);
		diamond(g, w * 27 / 40, h * 13 / 20 + (int) Math.round(Math.sin(t * 0.65 + 4) * 3), Math.min(w, h) / 20, Math.min(w, h) / 13, now, 0.38f);
		if (GlassConfig.get().uiBackdropFrame) neonFrame(g, w, h, now);
		badge(g);
	}

	/** On the title screen: the SkyGlass logo with its name and version in the top left corner. */
	private static void badge(GuiGraphicsExtractor g) {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		if (!(mc.gui.screen() instanceof net.minecraft.client.gui.screens.TitleScreen)) return;
		Logo.draw(g, 6, 5, 20);
		g.text(mc.font, "SkyGlass", 30, 7, 0xFFFFFFFF, true);
		g.text(mc.font, "v" + dev.skyglass.SkyGlass.version(), 30, 17, 0xFFB8C4D6, true);
	}

	/** One cut diamond of glass: half width {@code hw}, half height {@code hh}; its rim is neon in a colour that keeps changing. */
	private static void diamond(GuiGraphicsExtractor g, int cx, int cy, int hw, int hh, long now, float hueOffset) {
		if (hw < 4 || hh < 4) return;
		int neon = hue(now, hueOffset, 0.8f, 1f);
		int body = Glass.lerp(0x9CC8FF, neon, 0.25f);
		int girdle = cy - hh / 3; // the widest line sits above the middle, like a cut stone
		int top = cy - hh, bottom = cy + hh;
		for (int y = top; y <= bottom; y++) {
			float f = y <= girdle ? (y - top) / (float) Math.max(1, girdle - top) : (bottom - y) / (float) Math.max(1, bottom - girdle);
			// the crown is cut flat at the top: it starts at 45 % of the width
			float width = y <= girdle ? 0.45f + 0.55f * f : f;
			int half = Math.round(hw * width);
			if (half < 1) continue;
			float shade = (y - top) / (float) (bottom - top);
			g.fill(cx - half, y, cx + half, y + 1, Glass.argb(Math.round(0x50 - 0x28 * shade), body));
			g.fill(cx - half, y, cx - half / 3, y + 1, Glass.argb(0x18, 0xFFFFFF)); // the lit facet on the left
			// the neon rim with a soft glow outside
			g.fill(cx - half - 1, y, cx - half + 1, y + 1, Glass.argb(0xF0, neon));
			g.fill(cx + half - 1, y, cx + half + 1, y + 1, Glass.argb(0xF0, neon));
			g.fill(cx - half - 4, y, cx - half - 1, y + 1, Glass.argb(0x30, neon));
			g.fill(cx + half + 1, y, cx + half + 4, y + 1, Glass.argb(0x30, neon));
		}
		int crown = Math.round(hw * 0.45f);
		g.fill(cx - crown, top - 1, cx + crown, top + 1, Glass.argb(0xF0, neon));
		g.fill(cx - hw, girdle, cx + hw, girdle + 1, Glass.argb(0xA0, Glass.lighten(neon, 0.4f)));
		g.fill(cx - crown + 2, top + 2, cx - crown / 3, top + 3, 0x90FFFFFF); // a glint
	}

	/** Rounded neon lines around the screen, two of them, running through the rainbow in opposite phase. */
	private static void neonFrame(GuiGraphicsExtractor g, int w, int h, long now) {
		int r = Math.max(6, GlassConfig.get().cornerRadius + 4);
		int a = hue(now, 0f, 0.85f, 1f), b = hue(now, 0.5f, 0.85f, 1f);
		edge(g, 4, 4, w - 8, h - 8, r, a);
		edge(g, 9, 9, w - 18, h - 18, Math.max(3, r - 3), b);
	}

	/** A rounded outline, too large for the cached shapes: straight runs as fills, the corners as short arcs. */
	private static void edge(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int rgb) {
		if (w < r * 2 + 4 || h < r * 2 + 4) return;
		int line = Glass.argb(0xE0, rgb), glow = Glass.argb(0x34, rgb);
		g.fill(x + r, y, x + w - r, y + 1, line);
		g.fill(x + r, y + h - 1, x + w - r, y + h, line);
		g.fill(x, y + r, x + 1, y + h - r, line);
		g.fill(x + w - 1, y + r, x + w, y + h - r, line);
		g.fill(x + r, y - 1, x + w - r, y + 2, glow);
		g.fill(x + r, y + h - 2, x + w - r, y + h + 1, glow);
		g.fill(x - 1, y + r, x + 2, y + h - r, glow);
		g.fill(x + w - 2, y + r, x + w + 1, y + h - r, glow);
		for (int i = 0; i < r; i++) {
			double dy = r - i - 0.5;
			int in = (int) Math.round(r - Math.sqrt(r * r - dy * dy));
			double dy2 = r - i - 1.5;
			int next = i + 1 < r ? (int) Math.round(r - Math.sqrt(r * r - dy2 * dy2)) : 0;
			int from = Math.min(in, next), to = Math.max(in, next) + 1;
			g.fill(x + from, y + i, x + to, y + i + 1, line);
			g.fill(x + w - to, y + i, x + w - from, y + i + 1, line);
			g.fill(x + from, y + h - 1 - i, x + to, y + h - i, line);
			g.fill(x + w - to, y + h - 1 - i, x + w - from, y + h - i, line);
		}
	}

	// ------------------------------------------------------------------------------------------ own picture --

	/** Looks every two seconds whether the picture file appeared, changed or went away. */
	private static void refresh() {
		long now = System.currentTimeMillis();
		if (now - checkedAt < 2000) return;
		checkedAt = now;
		File dir = FabricLoader.getInstance().getConfigDir().resolve("skyglass").toFile();
		File found = null;
		for (String name : new String[] {"background.gif", "background.png", "background.jpg", "background.jpeg"}) {
			File f = new File(dir, name);
			if (f.isFile()) {
				found = f;
				break;
			}
		}
		if (found == null) { // no picture of your own: the one that comes with the mod
			if (loadedFile != null) drop();
			if (!bundledTried) {
				bundledTried = true;
				try (java.io.InputStream in = MenuBackdrop.class.getResourceAsStream("/assets/skyglass/backdrop/background.gif")) {
					if (in != null) load(in);
				} catch (Throwable t) {
					SkyGlass.LOGGER.warn("Bundled menu background could not be read: {}", t.toString());
					FRAMES.clear();
				}
			}
			return;
		}
		bundledTried = false;
		if (found.equals(loadedFile) && found.lastModified() == loadedStamp) return;
		drop();
		release();
		loadedFile = found;
		loadedStamp = found.lastModified();
		try {
			try (java.io.InputStream in = new java.io.FileInputStream(found)) {
				load(in);
			}
			SkyGlass.LOGGER.info("Menu background: {} ({} frame(s), {}x{})", found.getName(), FRAMES.size(), imgW, imgH);
		} catch (Throwable t) {
			SkyGlass.LOGGER.warn("Menu background {} could not be read: {}", found.getName(), t.toString());
			FRAMES.clear();
		}
	}

	private static void drop() {
		release();
		loadedFile = null;
	}

	private static void release() {
		for (Frame f : FRAMES) {
			try {
				Minecraft.getInstance().getTextureManager().release(f.id());
			} catch (Throwable ignored) {
			}
		}
		FRAMES.clear();
		totalMs = 0;
	}

	private static void load(java.io.InputStream source) throws Exception {
		try (ImageInputStream in = ImageIO.createImageInputStream(source)) {
			Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
			if (!readers.hasNext()) throw new IllegalStateException("unknown picture format");
			ImageReader reader = readers.next();
			reader.setInput(in);
			boolean gif = "gif".equalsIgnoreCase(reader.getFormatName());
			int count = gif ? Math.min(90, reader.getNumImages(true)) : 1;
			BufferedImage canvas = null;
			int maxW = count > 1 ? 960 : 1920;
			for (int i = 0; i < count; i++) {
				BufferedImage img = reader.read(i);
				int left = 0, top = 0, delay = 100;
				String disposal = "none";
				if (gif) {
					Node tree = reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");
					for (Node n = tree.getFirstChild(); n != null; n = n.getNextSibling()) {
						NamedNodeMap at = n.getAttributes();
						if (n.getNodeName().equals("ImageDescriptor")) {
							left = Integer.parseInt(at.getNamedItem("imageLeftPosition").getNodeValue());
							top = Integer.parseInt(at.getNamedItem("imageTopPosition").getNodeValue());
						} else if (n.getNodeName().equals("GraphicControlExtension")) {
							delay = Math.max(20, Integer.parseInt(at.getNamedItem("delayTime").getNodeValue()) * 10);
							disposal = at.getNamedItem("disposalMethod").getNodeValue();
						}
					}
				}
				if (canvas == null) canvas = new BufferedImage(Math.max(1, left + img.getWidth()), Math.max(1, top + img.getHeight()), BufferedImage.TYPE_INT_ARGB);
				Graphics2D cg = canvas.createGraphics();
				cg.drawImage(img, left, top, null);
				cg.dispose();
				// to a size the game can hold comfortably
				float s = maxW / (float) canvas.getWidth();
				if (s > 1f) s = Math.min(s, Math.min(3f, 1280f / canvas.getWidth())); // a small picture is smoothed up a little, not blown up blocky
				if (s > 1f && s < 1.05f) s = 1f;
				int w = Math.max(1, Math.round(canvas.getWidth() * s)), h = Math.max(1, Math.round(canvas.getHeight() * s));
				BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
				Graphics2D og = out.createGraphics();
				og.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				og.drawImage(canvas, 0, 0, w, h, null);
				og.dispose();
				NativeImage ni = new NativeImage(NativeImage.Format.RGBA, w, h, false);
				for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) ni.setPixel(x, y, out.getRGB(x, y) | 0xFF000000);
				Identifier id = Identifier.fromNamespaceAndPath("skyglass", "backdrop/" + (serial++));
				Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "skyglass_backdrop", ni));
				FRAMES.add(new Frame(id, delay));
				imgW = w;
				imgH = h;
				totalMs += delay;
				if (disposal.equals("restoreToBackgroundColor")) {
					Graphics2D clear = canvas.createGraphics();
					clear.setComposite(java.awt.AlphaComposite.Clear);
					clear.fillRect(left, top, img.getWidth(), img.getHeight());
					clear.dispose();
				}
			}
			reader.dispose();
		}
	}
}
