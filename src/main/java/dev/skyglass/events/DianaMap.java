package dev.skyglass.events;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Logo;
import dev.skyglass.gui.Pictures;
import dev.skyglass.gui.Theme;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * The Diana hub map (6.2, asked for): a small top-down map of the Hub, drawn in SkyGlass's own style - a rounded glass card with the
 * burrows on it as coloured dots (blue a start, red a mob, gold treasure, pink a close; a guess is hollow), you as an arrow, and a shared
 * mob marked too. In the middle, by default, SkyGlass's own mark breathes softly. You can put your own picture behind it instead, from a
 * file or a web address: {@code Settings > Events > Diana > Hub map}. Only the picture is fetched for a web address - nothing of yours is sent.
 * A HUD card like the others ({@link dev.skyglass.hud.HudCards}); drawn only on the Hub, worked out from {@link Diana#SPOTS}.
 */
public final class DianaMap {
	private DianaMap() {
	}

	private static final int SIZE = 120, PAD = 4;
	// the Hub's reach (DianaHubTerrain): x -283..204, z -208..208
	private static final int MINX = -283, MAXX = 204, MINZ = -208, MAXZ = 208;
	private static final int INK = 0xFF12151B;

	public static void render(GuiGraphicsExtractor g) {
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		if (!cfg.diana || !cfg.dianaMap || mc.player == null) return;
		if (!dev.skyglass.board.BoardReader.onHypixel() || dev.skyglass.board.BoardReader.island() != dev.skyglass.board.Island.HUB) return;
		int x = 4, y = 150, w = SIZE + 2 * PAD, h = SIZE + 2 * PAD;
		dev.skyglass.hud.HudLayout.begin(g, "diana-map", x, y, w, h);
		try {
			draw(g, mc, cfg, mc.font, x, y, System.currentTimeMillis());
		} finally {
			dev.skyglass.hud.HudLayout.end(g);
		}
	}

	private static float atX(int m, double v) {
		return m + (float) ((v - MINX) * SIZE / (double) (MAXX - MINX));
	}

	private static float atZ(int m, double v) {
		return m + (float) ((v - MINZ) * SIZE / (double) (MAXZ - MINZ));
	}

	private static void draw(GuiGraphicsExtractor g, Minecraft mc, GlassConfig cfg, Font font, int x, int y, long now) {
		int w = SIZE + 2 * PAD, h = SIZE + 2 * PAD, mx = x + PAD, my = y + PAD;
		GlassKit.pane(g, x, y, w, h, Math.max(4, cfg.cornerRadius));
		Background.draw(g, mx, my, SIZE, cfg, now); // your own picture, or SkyGlass's breathing mark
		Glass.begin();
		try {
			if (!Theme.plain()) Glass.stroke(g, mx, my, SIZE, SIZE, Theme.r(3), (px, py) -> INK);
			for (DianaPick.Spot s : Diana.SPOTS) dot(g, mx, my, s.x, s.z, color(s), s.sure);
			long t = now; // a shared mob, if one is up, as a pink ring
			net.minecraft.world.phys.Vec3 shared = DianaParty.latest(t);
			if (shared != null) {
				float px = atX(mx, shared.x), pz = atZ(my, shared.z);
				if (px >= mx && pz >= my && px <= mx + SIZE && pz <= my + SIZE) {
					Glass.ring(g, px, pz, 2.4f, 3.4f, INK);
					Glass.ring(g, px, pz, 0, 2.6f, 0xFFFF7AD9);
				}
			}
		} finally {
			Glass.end(g);
		}
		arrow(g, mc, mx, my);
		word(g, font, "Diana", mx + SIZE / 2f, my + 6, 0xC8FFFFFF);
	}

	/** A burrow dot: filled when the spot is sure, a hollow ring when it is only a guess. */
	private static void dot(GuiGraphicsExtractor g, int mx, int my, double wx, double wz, int rgb, boolean sure) {
		float px = atX(mx, wx), pz = atZ(my, wz);
		if (px < mx || pz < my || px > mx + SIZE || pz > my + SIZE) return;
		Glass.ring(g, px, pz, 0, 2.9f, INK);
		if (sure) {
			Glass.ring(g, px, pz, 0, 2.1f, 0xFF000000 | rgb);
		} else {
			Glass.ring(g, px, pz, 1.1f, 2.1f, 0xFF000000 | rgb);
		}
	}

	/** The colour of a burrow, matching its world mark: blue a start, red a mob, gold treasure, pink a close, grey otherwise. */
	private static int color(DianaPick.Spot s) {
		if (s.closing) return 0xFF7AD9;
		if (s.start) return 0x55CCFF;
		return switch (s.kind) {
			case 2 -> 0xFF6B6B;
			case 3 -> 0xFFD25A;
			case 1 -> 0xBFD0DE;
			default -> 0x9AA5B1;
		};
	}

	/** You: an arrow in the direction you look (as the Crystal Hollows map). */
	private static void arrow(GuiGraphicsExtractor g, Minecraft mc, int mx, int my) {
		float px = atX(mx, mc.player.getX()), pz = atZ(my, mc.player.getZ());
		if (px < mx || pz < my || px > mx + SIZE || pz > my + SIZE) return;
		g.pose().pushMatrix();
		g.pose().translate(px, pz);
		g.pose().rotate((float) Math.toRadians(mc.player.getYRot() + 180));
		Glass.begin();
		try {
			kite(g, 1.3f, INK);
			kite(g, 0.86f, 0xFFFFFFFF);
		} finally {
			Glass.end(g);
			g.pose().popMatrix();
		}
	}

	private static void kite(GuiGraphicsExtractor g, float s, int c) {
		float tip = -4.6f * s, foot = 3.6f * s, wing = 3.1f * s, notch = 1.8f * s;
		Glass.quad(g, 0, tip, c, -wing, foot, c, 0, notch, c, 0, notch, c);
		Glass.quad(g, 0, tip, c, 0, notch, c, wing, foot, c, wing, foot, c);
		Glass.line(g, 0, tip, -wing, foot, 0.6f, c);
		Glass.line(g, 0, tip, wing, foot, 0.6f, c);
		Glass.line(g, -wing, foot, 0, notch, 0.6f, c);
		Glass.line(g, wing, foot, 0, notch, 0.6f, c);
	}

	private static void word(GuiGraphicsExtractor g, Font font, String s, float cx, float top, int color) {
		boolean hud = Theme.hud;
		if (Theme.classic()) Theme.hud = false;
		g.text(font, s, Math.round(cx - font.width(s) / 2f), Math.round(top), color, !Theme.classic());
		Theme.hud = hud;
	}

	// ---------------------------------------------------------------------------------------- the background ---

	/**
	 * What sits behind the dots: by default SkyGlass's mark, breathing softly in the middle; or your own picture from a file or a web
	 * address when one is set (`dianaMapImage`). The picture is loaded once, off the render thread, and kept; a web address is fetched
	 * once into {@code config/skyglass/dianamap-cache} - only the picture, nothing of yours is sent.
	 */
	private static final class Background {
		private Background() {
		}

		private static String want = "";
		private static Identifier id;
		private static int imgW, imgH;
		private static long resolvedAt;
		private static volatile int state; // 0 idle, 1 loading, 2 ready, 3 failed

		static void draw(GuiGraphicsExtractor g, int mx, int my, int size, GlassConfig cfg, long now) {
			if (now - resolvedAt > 2000 || resolvedAt == 0) { // look for the picture at most every two seconds, not every frame
				resolvedAt = now;
				resolve(cfg);
			}
			if (!want.isEmpty() && state == 2 && id != null) {
				g.blit(RenderPipelines.GUI_TEXTURED, id, mx, my, 0f, 0f, size, size, imgW, imgH, imgW, imgH, 0xFFFFFFFF);
				return;
			}
			mark(g, mx, my, size, now); // default, and while a picture loads or after it failed
		}

		/** The picture to use: the address or path you set ({@code dianaMapImage}), else a file you dropped in, else none (the default mark). */
		private static void resolve(GlassConfig cfg) {
			String src = cfg.dianaMapImage == null ? "" : cfg.dianaMapImage.strip();
			if (src.isEmpty()) src = wellKnown();
			if (src.equals(want)) return;
			want = src;
			release();
			state = src.isEmpty() ? 0 : 1;
			if (!src.isEmpty()) load(src);
		}

		/** A picture dropped in as {@code config/skyglass/dianamap.png} (or .gif / .jpg), so no address has to be typed. */
		private static String wellKnown() {
			Path dir = FabricLoader.getInstance().getConfigDir().resolve("skyglass");
			for (String n : new String[] {"dianamap.gif", "dianamap.png", "dianamap.jpg", "dianamap.jpeg"}) {
				Path p = dir.resolve(n);
				if (Files.isRegularFile(p)) return p.toString();
			}
			return "";
		}

		/** SkyGlass's mark in the middle, breathing: a gentle pulse in size and brightness (still with Effects off). */
		private static void mark(GuiGraphicsExtractor g, int mx, int my, int size, long now) {
			float beat = Fx.none() ? 0f : (float) Math.sin(now / 900.0);
			int logo = Math.round(size * 0.42f + (Fx.none() ? 0 : beat * size * 0.03f));
			logo = Math.max(16, logo & ~1);
			int alpha = Math.round(170 + (Fx.none() ? 0 : beat * 40));
			Logo.draw(g, mx + (size - logo) / 2, my + (size - logo) / 2, logo, Glass.argb(Math.max(90, Math.min(255, alpha)), 0xFFFFFF));
		}

		private static void release() {
			if (id != null) {
				try {
					Pictures.drop(id);
				} catch (Throwable ignored) {
				}
				id = null;
			}
		}

		/** Off the render thread: resolve a file or fetch a web address, decode it, then hand the picture to the texture manager. */
		private static void load(String src) {
			Thread t = new Thread(() -> {
				try {
					BufferedImage img = read(src);
					if (img == null) {
						state = 3;
						return;
					}
					int w = Math.min(512, img.getWidth()), h = Math.min(512, img.getHeight());
					BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
					var og = out.createGraphics();
					og.drawImage(img, 0, 0, w, h, null);
					og.dispose();
					NativeImage ni = new NativeImage(NativeImage.Format.RGBA, w, h, false);
					for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) ni.setPixel(x, y, out.getRGB(x, y) | 0xFF000000);
					Minecraft.getInstance().execute(() -> { // the texture must be registered on the render thread
						if (!src.equals(want)) {
							ni.close();
							return;
						}
						Identifier newId = Identifier.fromNamespaceAndPath("skyglass", "dianamap/" + Math.abs(src.hashCode()));
						Pictures.put(newId, "skyglass_dianamap", ni);
						id = newId;
						imgW = w;
						imgH = h;
						state = 2;
					});
				} catch (Throwable e) {
					state = 3;
					SkyGlass.LOGGER.warn("Diana map picture could not be loaded: {}", e.toString());
				}
			}, "skyglass-dianamap");
			t.setDaemon(true);
			t.start();
		}

		private static BufferedImage read(String src) throws Exception {
			Path dir = FabricLoader.getInstance().getConfigDir().resolve("skyglass");
			if (src.startsWith("http://") || src.startsWith("https://")) {
				Path cache = dir.resolve("dianamap-cache");
				var con = java.net.URI.create(src).toURL().openConnection();
				con.setConnectTimeout(8000);
				con.setReadTimeout(8000);
				con.setRequestProperty("User-Agent", "SkyGlass (Fabric mod)");
				Files.createDirectories(dir);
				try (InputStream in = con.getInputStream()) {
					Files.copy(in, cache, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
				}
				return ImageIO.read(cache.toFile());
			}
			Path p = Path.of(src);
			if (!p.isAbsolute()) p = dir.resolve(src);
			return Files.isRegularFile(p) ? ImageIO.read(p.toFile()) : null;
		}
	}
}
