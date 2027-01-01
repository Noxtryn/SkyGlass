package dev.skyglass.look;

import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.pipeline.RenderPipeline; // #mc26.2
//#mc26.3 import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skyglass.gui.Theme;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.glyphs.EffectGlyph;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;
import sun.misc.Unsafe;

/**
 * A stand-in for the game's drawing (6.12.2026): what SkyGlass draws goes into a picture, so its looks can be seen - and its drawing code run -
 * without starting Minecraft. Shapes are filled as the game does it (a colour per corner, no smoothing but what the shapes bring along), text is
 * the game's own pixel font or a font file ({@code -Dlook.font=...}, like a resource pack's), pictures come from the jars.
 * <p>
 * Neither this nor the game's classes it stands in for are made with a constructor: they would want a window and a graphics card.
 */
public final class Easel extends GuiGraphicsExtractor {
	static final int SCALE = 2;
	private static final Unsafe U = unsafe();

	private BufferedImage image;
	private int[] data;
	private int gw, gh;
	private Deque<int[]> clips;
	private Letters letters;
	/** While it is on, nothing is painted and everything else runs: for the frames of a movement that nobody looks at (painting a window takes a tenth of a second). */
	public boolean blind;
	/** What lies behind the windows: "" a field under the sky, "snow", "sand" or "cave". */
	public String world;
	public record Word(String text, int x, int y, int right, int bottom) {}
	public java.util.List<Word> words;
	/** Also measure the HUD in pictures made specifically for its contrast test. */
	boolean measureHud;
	/** The words of the painted frame that are hard to read on what is under them: contrast (below 4.5) and text; what is dimmed because it is off does not count. */
	public java.util.TreeMap<Double, String> faint;

	private static double light(int rgb) {
		double[] c = {(rgb >> 16 & 255) / 255.0, (rgb >> 8 & 255) / 255.0, (rgb & 255) / 255.0};
		for (int i = 0; i < 3; i++) c[i] = c[i] <= 0.04045 ? c[i] / 12.92 : Math.pow((c[i] + 0.055) / 1.055, 2.4);
		return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
	}

	private Easel() {
		super(null, null, 0, 0); // never called: see #of
	}

	private static Unsafe unsafe() {
		try {
			Field f = Unsafe.class.getDeclaredField("theUnsafe");
			f.setAccessible(true);
			return (Unsafe) f.get(null);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** One of the game's things without anything in it: made without its constructor. */
	@SuppressWarnings("unchecked")
	public static <T> T bare(Class<T> c) {
		try {
			return (T) U.allocateInstance(c);
		} catch (InstantiationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Puts something into it, whatever the field allows; {@code in}: the class the field stands in. */
	public static void set(Class<?> in, Object o, String field, Object value) {
		try {
			Field f = in.getDeclaredField(field);
			boolean isStatic = java.lang.reflect.Modifier.isStatic(f.getModifiers());
			Object base = isStatic ? U.staticFieldBase(f) : o;
			long at = isStatic ? U.staticFieldOffset(f) : U.objectFieldOffset(f);
			if (f.getType() == int.class) U.putInt(base, at, (Integer) value);
			else if (f.getType() == long.class) U.putLong(base, at, (Long) value);
			else if (f.getType() == double.class) U.putDouble(base, at, (Double) value);
			else if (f.getType() == float.class) U.putFloat(base, at, (Float) value);
			else if (f.getType() == boolean.class) U.putBoolean(base, at, (Boolean) value);
			else U.putObject(base, at, value);
		} catch (NoSuchFieldException e) {
			throw new IllegalStateException(e);
		}
	}

	/** An empty picture of so many GUI pixels, and a game around it that knows its window and its font. */
	public static Easel of(int gw, int gh) {
		dev.skyglass.ui.Live.clear(); // every picture shows its cards standing still
		Easel e = bare(Easel.class);
		e.gw = gw;
		e.gh = gh;
		e.mouse(MOUSE_X, MOUSE_Y);
		e.world = "";
		e.faint = new java.util.TreeMap<>();
		e.image = new BufferedImage(gw * SCALE, gh * SCALE, BufferedImage.TYPE_INT_RGB);
		e.data = ((DataBufferInt) e.image.getRaster().getDataBuffer()).getData();
		e.clips = new ArrayDeque<>();
		e.letters = new Letters();
		set(GuiGraphicsExtractor.class, e, "pose", new Matrix3x2fStack(32));
		set(GuiGraphicsExtractor.class, e, "guiRenderState", e.new Painter());
		set(GuiGraphicsExtractor.class, e, "scissorStack", e.stack());
		var window = bare(com.mojang.blaze3d.platform.Window.class);
		set(com.mojang.blaze3d.platform.Window.class, window, "guiScale", SCALE);
		set(com.mojang.blaze3d.platform.Window.class, window, "guiScaledWidth", gw);
		set(com.mojang.blaze3d.platform.Window.class, window, "guiScaledHeight", gh);
		Minecraft mc = bare(Minecraft.class);
		set(Minecraft.class, mc, "window", window);
		set(Minecraft.class, mc, "font", e.letters.font);
		set(Minecraft.class, mc, "gui", bare(Windows.class));
		set(Minecraft.class, mc, "deltaTracker", bare(net.minecraft.client.DeltaTracker.Timer.class)); // it stands still
		var user = bare(net.minecraft.client.User.class);
		set(net.minecraft.client.User.class, user, "name", "Player");
		set(Minecraft.class, mc, "user", user);
		var packs = bare(net.minecraft.server.packs.repository.PackRepository.class); // the settings ask which resource packs are on: none
		set(net.minecraft.server.packs.repository.PackRepository.class, packs, "available", Map.of());
		set(net.minecraft.server.packs.repository.PackRepository.class, packs, "selected", java.util.List.of());
		set(Minecraft.class, mc, "resourcePackRepository", packs);
		var renderer = bare(net.minecraft.client.renderer.GameRenderer.class); // the title screen asks for its panorama
		set(net.minecraft.client.renderer.GameRenderer.class, renderer, "panorama", bare(net.minecraft.client.renderer.Panorama.class));
		set(Minecraft.class, mc, "gameRenderer", renderer);
		set(Minecraft.class, mc, "lastInputType", net.minecraft.client.InputType.MOUSE);
		set(GuiGraphicsExtractor.class, e, "minecraft", mc);
		set(Minecraft.class, null, "instance", mc);
		return e;
	}

	/** The game is gone again: other tests run without one. */
	public static void leave() {
		set(Minecraft.class, null, "instance", null);
	}

	/** The game's windows without anything the game does around them: a window that is opened is there, and that is all. */
	private static final class Windows extends net.minecraft.client.gui.Gui {
		private net.minecraft.client.gui.screens.Screen open;

		private Windows() {
			super(null, null, null); // never called: see #of
		}

		@Override
		public net.minecraft.client.gui.screens.Screen screen() {
			return open;
		}

		@Override
		public void setScreen(net.minecraft.client.gui.screens.Screen s) {
			open = s;
		}
	}

	/** The commands that were sent to the server; there is none. */
	public static final java.util.List<String> SENT = new java.util.ArrayList<>();

	private static final class Server extends net.minecraft.client.multiplayer.ClientPacketListener {
		private Server() {
			super(null, null, null); // never called: see #player
		}

		@Override
		public void sendCommand(String s) {
			SENT.add(s);
		}
	}

	/** (24.12.2026) Somebody who plays: at this spot, looking to {@code yaw} (the game's degrees). */
	public static void player(double x, double y, double z, float yaw) {
		var p = bare(net.minecraft.client.player.LocalPlayer.class);
		set(net.minecraft.client.player.LocalPlayer.class, p, "connection", bare(Server.class));
		set(net.minecraft.world.entity.Entity.class, p, "position", new net.minecraft.world.phys.Vec3(x, y, z));
		set(net.minecraft.world.entity.Entity.class, p, "blockPosition", net.minecraft.core.BlockPos.containing(x, y, z));
		p.xo = x;
		p.yo = y;
		p.zo = z;
		p.setYRot(yaw);
		p.yRotO = yaw;
		set(Minecraft.class, Minecraft.getInstance(), "player", p);
	}

	public Font font() {
		return letters.font;
	}

	private Object stack() {
		try {
			Class<?> c = Class.forName("net.minecraft.client.gui.GuiGraphicsExtractor$ScissorStack");
			Object s = bare(c);
			set(c, s, "screenSize", new ScreenRectangle(0, 0, gw, gh));
			set(c, s, "stack", new ArrayDeque<ScreenRectangle>());
			return s;
		} catch (ClassNotFoundException e) {
			throw new IllegalStateException(e);
		}
	}

	/** The colour at a spot (GUI pixels). */
	public int at(float x, float y) {
		return image.getRGB(Math.round(x * SCALE), Math.round(y * SCALE));
	}

	public void save(String name) throws java.io.IOException {
		String dir = System.getenv("LOOK_OUT"); // the media tool paints the same pictures over black and over white, into its own folder
		File f = new File((dir == null || dir.isBlank() ? "build/look" : dir) + "/" + name + ".png");
		f.getParentFile().mkdirs();
		ImageIO.write(image, "png", f);
	}

	/** How many of the picture's pixels differ from another one's. */
	public int differs(Easel o) {
		int n = 0;
		for (int i = 0; i < data.length; i++) if (data[i] != o.data[i]) n++;
		return n;
	}

	/** Sky over a field, so that see-through glass has something behind it. */
	public void world() {
		Graphics2D g = image.createGraphics();
		String plain = System.getenv("LOOK_BACKDROP"); // "black" or "white": tools/media cuts the windows out of the two (see-through glass and all)
		if ("black".equals(plain) || "white".equals(plain)) {
			g.setColor("black".equals(plain) ? Color.BLACK : Color.WHITE);
			g.fillRect(0, 0, image.getWidth(), image.getHeight());
			g.dispose();
			return;
		}
		int w = image.getWidth(), h = image.getHeight(), hy = Math.round(h * 0.43f);
		if (!world.isEmpty()) {
			int[] c = switch (world) {
				case "snow" -> new int[] {0xC9DDF0, 0xF2F7FB, 0xF6FAFC, 0xE6EEF4};
				case "sand" -> new int[] {0x9CC8F0, 0xE6EED8, 0xE8DBA8, 0xD8C78C};
				default -> new int[] {0x0B0C10, 0x17181C, 0x1B1A1C, 0x0A0A0C};
			};
			g.setPaint(new java.awt.GradientPaint(0, 0, new Color(c[0]), 0, hy, new Color(c[1])));
			g.fillRect(0, 0, w, hy);
			g.setPaint(new java.awt.GradientPaint(0, hy, new Color(c[2]), 0, h, new Color(c[3])));
			g.fillRect(0, hy, w, h - hy);
			g.dispose();
			return;
		}
		g.setPaint(new java.awt.GradientPaint(0, 0, new Color(0x6FA6DC), 0, hy, new Color(0xB4D4EC)));
		g.fillRect(0, 0, w, hy);
		g.setPaint(new java.awt.GradientPaint(0, hy, new Color(0x8A9A3E), 0, h, new Color(0x4C5A1F)));
		g.fillRect(0, hy, w, h - hy);
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		for (int i = -40; i < 40; i++) {
			g.setColor(new Color(i % 2 == 0 ? 0x66D0B24A : 0x66A89234, true));
			g.fillPolygon(new int[] {w / 2 + i * 18, w / 2 + i * 124, w / 2 + (i + 1) * 124, w / 2 + (i + 1) * 18}, new int[] {hy, h, h, hy}, 4);
		}
		g.dispose();
	}

	// ------------------------------------------------------------------------------------------------ shapes

	/** Takes every element at once, in the order it is drawn. */
	private final class Painter extends GuiRenderState {
		@Override
		public void addGuiElement(GuiElementRenderState e) {
			if (e instanceof dev.skyglass.gui.SheetBatch b) b.each(Easel.this::picture);
			else if (e instanceof dev.skyglass.gui.TurnedPicture t) t.buildVertices(new Textured(t));
			else e.buildVertices(new Corners(e.scissorArea(), !(e instanceof dev.skyglass.gui.QuadBatch) && dev.skyglass.gui.Tone.light()));
		}

		@Override
		public void blurBeforeThisStratum() {
			if (blind) return;
			int w = image.getWidth(), h = image.getHeight(), k = 24;
			BufferedImage small = new BufferedImage(w / k + 1, h / k + 1, BufferedImage.TYPE_INT_RGB);
			Graphics2D g = small.createGraphics();
			g.drawImage(image.getScaledInstance(small.getWidth(), small.getHeight(), java.awt.Image.SCALE_AREA_AVERAGING), 0, 0, null);
			g.dispose();
			g = image.createGraphics();
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
			g.drawImage(small, 0, 0, w, h, null);
			g.dispose();
		}

		@Override
		public void nextStratum() {
		}
	}

	private final class Corners implements VertexConsumer {
		private final float[] x = new float[4], y = new float[4];
		private final int[] c = new int[4];
		private final ScreenRectangle clip;
		private int n;

		private final boolean tone; // what mixin/GuiGraphicsExtractorMixin does in the game

		Corners(ScreenRectangle clip, boolean tone) {
			this.tone = tone;
			this.clip = clip;
		}

		@Override
		public VertexConsumer addVertex(float px, float py, float pz) {
			x[n] = px;
			y[n] = py;
			return this;
		}

		@Override
		public VertexConsumer setColor(int argb) {
			c[n++] = tone ? dev.skyglass.gui.Tone.shape(argb) : argb;
			if (n == 4) {
				n = 0;
				if (blind) return this;
				triangle(0, 1, 2);
				triangle(0, 2, 3);
			}
			return this;
		}

		@Override
		public VertexConsumer setColor(int r, int g, int b, int a) {
			return setColor(a << 24 | r << 16 | g << 8 | b);
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			return this;
		}

		public VertexConsumer setUv3(float u, float v) { // from 26.4 on
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			return this;
		}

		@Override
		public VertexConsumer setNormal(float a, float b, float d) {
			return this;
		}

		@Override
		public VertexConsumer setLineWidth(float w) {
			return this;
		}

		private void triangle(int a, int b, int d) {
			float ax = x[a] * SCALE, ay = y[a] * SCALE, bx = x[b] * SCALE, by = y[b] * SCALE, dx = x[d] * SCALE, dy = y[d] * SCALE;
			float area = (bx - ax) * (dy - ay) - (dx - ax) * (by - ay);
			if (Math.abs(area) < 1e-6f) return;
			int w = gw * SCALE, h = gh * SCALE;
			int x0 = Math.max(0, (int) Math.floor(Math.min(ax, Math.min(bx, dx)))), x1 = Math.min(w - 1, (int) Math.ceil(Math.max(ax, Math.max(bx, dx))));
			int y0 = Math.max(0, (int) Math.floor(Math.min(ay, Math.min(by, dy)))), y1 = Math.min(h - 1, (int) Math.ceil(Math.max(ay, Math.max(by, dy))));
			if (clip != null) {
				x0 = Math.max(x0, clip.left() * SCALE);
				x1 = Math.min(x1, clip.right() * SCALE - 1);
				y0 = Math.max(y0, clip.top() * SCALE);
				y1 = Math.min(y1, clip.bottom() * SCALE - 1);
			}
			for (int py = y0; py <= y1; py++) {
				for (int px = x0; px <= x1; px++) {
					double fx = px + 0.5, fy = py + 0.5, ea = side(bx, by, dx, dy, fx, fy), eb = side(dx, dy, ax, ay, fx, fy), ed = side(ax, ay, bx, by, fx, fy);
					if (!inside(ea, bx, by, dx, dy, area) || !inside(eb, dx, dy, ax, ay, area) || !inside(ed, ax, ay, bx, by, area)) continue;
					float wa = (float) (ea / area), wb = (float) (eb / area), wd = 1 - wa - wb;
					blend(py * w + px, ch(a, b, d, wa, wb, wd, 24), ch(a, b, d, wa, wb, wd, 16), ch(a, b, d, wa, wb, wd, 8), ch(a, b, d, wa, wb, wd, 0));
				}
			}
		}

		/** On which side of an edge a point lies; from both ends the same number but for its sign, so two shapes next to each other never leave a gap. */
		private static double side(float x0, float y0, float x1, float y1, double px, double py) {
			if (x0 > x1 || x0 == x1 && y0 > y1) return -side(x1, y1, x0, y0, px, py);
			return ((double) x1 - x0) * (py - y0) - ((double) y1 - y0) * (px - x0);
		}

		/** A pixel on the edge of two shapes belongs to one of them only (the graphics card's top-left rule). */
		private static boolean inside(double side, float x0, float y0, float x1, float y1, float area) {
			if (side != 0) return side > 0 == area > 0;
			float ex = area < 0 ? x0 - x1 : x1 - x0, ey = area < 0 ? y0 - y1 : y1 - y0;
			return ey < 0 || ey == 0 && ex > 0;
		}

		private float ch(int a, int b, int d, float wa, float wb, float wd, int shift) {
			return (c[a] >>> shift & 255) * wa + (c[b] >>> shift & 255) * wb + (c[d] >>> shift & 255) * wd;
		}
	}

	/** Corners with a spot of a picture each (24.12.2026: the minimap's ground, which turns). Soft like the graphics card draws a smooth picture. */
	private final class Textured implements VertexConsumer {
		private final float[] x = new float[4], y = new float[4], u = new float[4], v = new float[4];
		private final BufferedImage of;
		private int n;

		Textured(dev.skyglass.gui.TurnedPicture t) {
			of = blind ? null : texture("/assets/" + t.picture().getNamespace() + "/" + t.picture().getPath());
		}

		@Override
		public VertexConsumer addVertex(float px, float py, float pz) {
			x[n] = px * SCALE;
			y[n] = py * SCALE;
			return this;
		}

		@Override
		public VertexConsumer setUv(float tu, float tv) {
			u[n] = tu;
			v[n] = tv;
			return this;
		}

		@Override
		public VertexConsumer setColor(int argb) {
			if (++n < 4) return this;
			n = 0;
			if (of == null) return this;
			triangle(0, 1, 2, argb);
			triangle(0, 2, 3, argb);
			return this;
		}

		@Override
		public VertexConsumer setColor(int r, int g, int b, int a) {
			return setColor(a << 24 | r << 16 | g << 8 | b);
		}

		@Override
		public VertexConsumer setUv1(int a, int b) {
			return this;
		}

		public VertexConsumer setUv3(float a, float b) { // from 26.4 on
			return this;
		}

		@Override
		public VertexConsumer setUv2(int a, int b) {
			return this;
		}

		@Override
		public VertexConsumer setNormal(float a, float b, float d) {
			return this;
		}

		@Override
		public VertexConsumer setLineWidth(float w) {
			return this;
		}

		private void triangle(int a, int b, int d, int argb) {
			float area = (x[b] - x[a]) * (y[d] - y[a]) - (x[d] - x[a]) * (y[b] - y[a]);
			if (area > -1e-6f) { // the graphics card leaves out what is wound the other way round
				if (area > 1e-6f) throw new IllegalStateException("wound the wrong way round: the game would not draw it");
				return;
			}
			int w = gw * SCALE, h = gh * SCALE;
			int x0 = Math.max(0, (int) Math.floor(Math.min(x[a], Math.min(x[b], x[d])))), x1 = Math.min(w - 1, (int) Math.ceil(Math.max(x[a], Math.max(x[b], x[d]))));
			int y0 = Math.max(0, (int) Math.floor(Math.min(y[a], Math.min(y[b], y[d])))), y1 = Math.min(h - 1, (int) Math.ceil(Math.max(y[a], Math.max(y[b], y[d]))));
			for (int py = y0; py <= y1; py++) for (int px = x0; px <= x1; px++) {
				double fx = px + 0.5, fy = py + 0.5, ea = side(b, d, fx, fy), eb = side(d, a, fx, fy), ed = side(a, b, fx, fy);
				if (!in(ea, b, d) || !in(eb, d, a) || !in(ed, a, b)) continue;
				float wa = (float) (ea / area), wb = (float) (eb / area), wd = 1 - wa - wb;
				int c = sample(wa * u[a] + wb * u[b] + wd * u[d], wa * v[a] + wb * v[b] + wd * v[d]);
				blend(py * w + px, (c >>> 24) * (argb >>> 24) / 255f, (c >> 16 & 255) * (argb >> 16 & 255) / 255f, (c >> 8 & 255) * (argb >> 8 & 255) / 255f, (c & 255) * (argb & 255) / 255f);
			}
		}

		/** On which side of the line from one corner to another a point lies; from both directions the same number but for its sign, so two triangles never leave a gap. */
		private double side(int from, int to, double px, double py) {
			boolean turned = x[from] > x[to] || x[from] == x[to] && y[from] > y[to];
			int s = turned ? to : from, e = turned ? from : to;
			double c = ((double) x[e] - x[s]) * (py - y[s]) - ((double) y[e] - y[s]) * (px - x[s]);
			return turned ? -c : c;
		}

		/** A point on the line itself belongs to one of the two triangles. */
		private boolean in(double side, int from, int to) {
			return side < 0 || side == 0 && (x[from] > x[to] || x[from] == x[to] && y[from] > y[to]);
		}

		/** Between the four pixels around the spot; outside the picture its edge goes on. */
		private int sample(float tu, float tv) {
			if (HARD.contains(of)) return pixel((int) Math.floor(tu * of.getWidth()), (int) Math.floor(tv * of.getHeight()));
			float px = tu * of.getWidth() - 0.5f, py = tv * of.getHeight() - 0.5f;
			int x0 = (int) Math.floor(px), y0 = (int) Math.floor(py);
			float fx = px - x0, fy = py - y0;
			return dev.skyglass.gui.Glass.lerp(dev.skyglass.gui.Glass.lerp(pixel(x0, y0), pixel(x0 + 1, y0), fx), dev.skyglass.gui.Glass.lerp(pixel(x0, y0 + 1), pixel(x0 + 1, y0 + 1), fx), fy);
		}

		private int pixel(int px, int py) {
			return of.getRGB(Math.clamp(px, 0, of.getWidth() - 1), Math.clamp(py, 0, of.getHeight() - 1));
		}
	}

	private void blend(int at, float a, float r, float g, float b) {
		float f = Math.max(0, Math.min(1, a / 255f));
		int o = data[at];
		int nr = Math.round((o >> 16 & 255) * (1 - f) + r * f), ng = Math.round((o >> 8 & 255) * (1 - f) + g * f), nb = Math.round((o & 255) * (1 - f) + b * f);
		data[at] = Math.min(255, nr) << 16 | Math.min(255, ng) << 8 | Math.min(255, nb);
	}

	// ------------------------------------------------------------------------------------------------ what is no shape

	@Override
	public int guiWidth() {
		return gw;
	}

	@Override
	public int guiHeight() {
		return gh;
	}

	/** Where the mouse is: the older versions are told with every call, 26.4 asks the graphics (8.12.2026) - for the mouse and for the time. */
	static final int MOUSE_X = 700, MOUSE_Y = 260;
	private int mouseX, mouseY;

	/** Puts it somewhere else. */
	public void mouse(int x, int y) {
		mouseX = x;
		mouseY = y;
	}

	public int mouseX() {
		return mouseX;
	}

	public int mouseY() {
		return mouseY;
	}

	public float partialTicks() {
		return 0;
	}

	public net.minecraft.client.DeltaTracker deltaTracker() {
		return net.minecraft.client.DeltaTracker.ZERO;
	}

	/** A brush with the pose and the clipping of this moment, in GUI pixels. */
	private Graphics2D brush() {
		Graphics2D g = image.createGraphics();
		ScreenRectangle clip = scissorStack.peek();
		if (clip != null) g.setClip(clip.left() * SCALE, clip.top() * SCALE, clip.width() * SCALE, clip.height() * SCALE);
		var m = pose();
		g.transform(AffineTransform.getScaleInstance(SCALE, SCALE));
		g.transform(new AffineTransform(m.m00(), m.m01(), m.m10(), m.m11(), m.m20(), m.m21()));
		return g;
	}

	@Override
	public void text(Font f, FormattedCharSequence s, int x, int y, int argb, boolean shadow) {
		if (blind || argb >>> 24 == 0) return;
		if (dev.skyglass.gui.Tone.light()) { // what mixin/GuiTextRenderStateMixin does
			s = dev.skyglass.gui.Tone.words(s);
			argb = dev.skyglass.gui.Tone.words(argb);
			shadow = false;
		}
		if (!world.isEmpty() && (!Theme.hud || measureHud)) {
			var m = pose();
			int tw = f.width(s), bx = Math.round((m.m00() * x + m.m10() * y + m.m20()) * SCALE), by = Math.round((m.m01() * x + m.m11() * y + m.m21()) * SCALE), bw = Math.round(tw * m.m00() * SCALE), bh = Math.round(8 * m.m11() * SCALE), n = 0;
			var area = scissorStack.peek();
			boolean in = area == null || by >= area.top() * SCALE && by + bh <= area.bottom() * SCALE;
			double ground = 0;
			if (in) for (int py = Math.max(0, by); py < Math.min(image.getHeight(), by + bh); py += 2) for (int px = Math.max(0, bx); px < Math.min(image.getWidth(), bx + bw); px += 3, n++) ground += light(image.getRGB(px, py));
			if (n > 0) {
				ground /= n;
				double al = (argb >>> 24) / 255.0, ink = light(argb) * al + ground * (1 - al), c = (Math.max(ink, ground) + 0.05) / (Math.min(ink, ground) + 0.05);
				StringBuilder said = new StringBuilder();
				s.accept((i, st, cp) -> { said.appendCodePoint(cp); return true; });
				if (words != null) words.add(new Word(said.toString(), bx / SCALE, by / SCALE, (bx + bw + SCALE - 1) / SCALE, (by + bh + SCALE - 1) / SCALE));
				if (c < 4.5 && argb >>> 24 >= 0xC0) faint.put(c + faint.size() * 1e-9, said + " #" + Integer.toHexString(argb));
			}
		}
		boolean dark = shadow || Theme.hud && Theme.classic(); // what mixin/GuiGraphicsExtractorMixin does in the game
		Graphics2D g = brush();
		try {
			if (dark) letters.write(g, s, x + 1, y + 1, argb, true);
			letters.write(g, s, x, y, argb, false);
		} finally {
			g.dispose();
		}
	}

	@Override
	public void blit(RenderPipeline pipeline, Identifier id, int x, int y, float u, float v, int w, int h, int uw, int vh, int tw, int th, int argb) {
		if (blind) return;
		BufferedImage t = texture("/assets/" + id.getNamespace() + "/" + id.getPath());
		if (t == null || argb >>> 24 == 0) return;
		if ((argb & 0xFFFFFF) != 0xFFFFFF) t = tinted(t, argb);
		Graphics2D g = brush();
		g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (argb >>> 24) / 255f));
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		float sx = t.getWidth() / (float) tw, sy = t.getHeight() / (float) th;
		g.drawImage(t, x, y, x + w, y + h, Math.round(u * sx), Math.round(v * sy), Math.round((u + uw) * sx), Math.round((v + vh) * sy), null);
		g.dispose();
	}

	/** One of the game's sprites as big as it is asked for (a slot, its light). */
	@Override
	public void blitSprite(RenderPipeline pipeline, Identifier id, int x, int y, int w, int h) {
		BufferedImage t = blind ? null : texture("/assets/" + id.getNamespace() + "/textures/gui/sprites/" + id.getPath() + ".png");
		if (t == null) return;
		Graphics2D g = brush();
		g.drawImage(t, x, y, w, h, null);
		g.dispose();
	}

	/** A part of a sheet (0..1) anywhere on the screen. */
	private void picture(Identifier id, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int argb) {
		BufferedImage t = blind ? null : texture("/assets/" + id.getNamespace() + "/" + id.getPath());
		if (t == null) return;
		int sx = Math.round(u0 * t.getWidth()), sy = Math.round(v0 * t.getHeight()), sw = Math.round(u1 * t.getWidth()) - sx, sh = Math.round(v1 * t.getHeight()) - sy;
		if (sw <= 0 || sh <= 0) return;
		Graphics2D g = brush();
		g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (argb >>> 24) / 255f));
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.translate(x0, y0);
		g.scale((x1 - x0) / sw, (y1 - y0) / sh);
		g.drawImage(tinted(t, sx, sy, sw, sh, argb), 0, 0, sw, sh, null);
		g.dispose();
	}

	private static BufferedImage tinted(BufferedImage of, int argb) {
		return tinted(of, 0, 0, of.getWidth(), of.getHeight(), argb);
	}

	/** A part of a picture in the colour it is drawn in (kept: the same few are asked for again; only the part, as the sheet of icons is large). */
	private static BufferedImage tinted(BufferedImage of, int left, int top, int w, int h, int argb) {
		return TINTED.computeIfAbsent(System.identityHashCode(of) + ":" + left + ":" + top + ":" + w + ":" + h + ":" + (argb & 0xFFFFFF), k -> {
			BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
			for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
				if (left + x < 0 || top + y < 0 || left + x >= of.getWidth() || top + y >= of.getHeight()) continue;
				int c = of.getRGB(left + x, top + y);
				out.setRGB(x, y, c & 0xFF000000 | (c >> 16 & 255) * (argb >> 16 & 255) / 255 << 16 | (c >> 8 & 255) * (argb >> 8 & 255) / 255 << 8 | (c & 255) * (argb & 255) / 255);
			}
			return out;
		});
	}

	private static final Map<String, BufferedImage> TINTED = new HashMap<>();

	@Override
	public void item(ItemStack s, int x, int y) {
		if (blind) return;
		String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
		if (id.endsWith("chest") && chest(id, x, y)) return;
		if (id.equals("player_head")) {
			cube(x, y, 0xFF000000 | Color.HSBtoRGB(Math.floorMod(s.getComponents().hashCode(), 360) / 360f, 0.45f, 0.85f));
			return;
		}
		BufferedImage t = texture("/assets/minecraft/textures/item/" + id + ".png");
		if (t == null) t = texture("/assets/minecraft/textures/item/" + id + "_00.png"); // a clock: its first picture
		if (t == null) t = texture("/assets/minecraft/textures/block/" + id + ".png");
		if (t == null) t = texture("/assets/minecraft/textures/block/" + id + "_side.png");
		if (t == null) t = texture("/assets/minecraft/textures/block/" + id + "_front.png"); // a crafting table
		if (t == null) t = texture("/assets/minecraft/textures/block/" + id.replace("_block", "") + ".png"); // a block of snow
		if (t == null) return;
		Graphics2D g = brush();
		g.drawImage(t, x, y, x + 16, y + 16, 0, 0, t.getWidth(), Math.min(t.getWidth(), t.getHeight()), null);
		g.dispose();
	}

	private void cube(int x, int y, int argb) {
		Graphics2D g = brush();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.translate(x, y);
		g.setColor(new Color(argb).brighter());
		g.fill(new java.awt.geom.Path2D.Float(new java.awt.Polygon(new int[] {8, 14, 8, 2}, new int[] {2, 5, 8, 5}, 4)));
		g.setColor(new Color(argb));
		g.fill(new java.awt.geom.Path2D.Float(new java.awt.Polygon(new int[] {2, 8, 8, 2}, new int[] {5, 8, 14, 11}, 4)));
		g.setColor(new Color(argb).darker());
		g.fill(new java.awt.geom.Path2D.Float(new java.awt.Polygon(new int[] {14, 8, 8, 14}, new int[] {5, 8, 14, 11}, 4)));
		g.dispose();
	}

	/** A chest from the front (the game draws it as a block of its own). */
	private boolean chest(String id, int x, int y) {
		BufferedImage t = texture("/assets/minecraft/textures/entity/chest/" + (id.equals("chest") ? "normal" : id.substring(0, id.indexOf('_'))) + ".png");
		if (t == null) return false;
		Graphics2D g = brush();
		g.drawImage(t, x + 1, y + 7, x + 15, y + 16, 14, 34, 28, 43, null);
		g.drawImage(t, x + 1, y + 2, x + 15, y + 7, 14, 14, 28, 19, null);
		g.drawImage(t, x + 7, y + 5, x + 9, y + 9, 1, 1, 3, 5, null);
		g.dispose();
		return true;
	}

	private static final Map<String, java.util.Optional<BufferedImage>> TEXTURES = new HashMap<>();

	/** Those whose pixels stay hard when they are drawn bigger. */
	private static final java.util.Set<BufferedImage> HARD = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

	/** A picture that lies on the graphics card in the game (made or loaded there), for this path. */
	public static void put(String path, BufferedImage img) {
		put(path, img, true);
	}

	public static void put(String path, BufferedImage img, boolean smooth) {
		TEXTURES.put(path, java.util.Optional.of(img));
		if (!smooth) HARD.add(img);
	}

	private static BufferedImage texture(String path) {
		return TEXTURES.computeIfAbsent(path, p -> {
			try (InputStream in = Easel.class.getResourceAsStream(p)) {
				if (in == null) return java.util.Optional.empty();
				BufferedImage raw = ImageIO.read(in), argb = new BufferedImage(raw.getWidth(), raw.getHeight(), BufferedImage.TYPE_INT_ARGB);
				Graphics2D g = argb.createGraphics();
				g.drawImage(raw, 0, 0, null);
				g.dispose();
				return java.util.Optional.of(argb);
			} catch (java.io.IOException e) {
				return java.util.Optional.empty();
			}
		}).orElse(null);
	}

	// ------------------------------------------------------------------------------------------------ letters

	/**
	 * The game's pixel font ({@code textures/font/ascii.png}) - or a font file at ten pixels as a resource pack would bring it ({@code look.font}) -,
	 * and SkyGlass's own letters where the mod has them in use at that moment (what mixin/FontMixin does in the game).
	 */
	private static final class Letters {
		private final BufferedImage sheet = texture("/assets/minecraft/textures/font/ascii.png");
		private final java.awt.Font pack, own, quiet;
		private final java.awt.font.FontRenderContext sizes = new java.awt.font.FontRenderContext(null, true, true);
		private final Map<String, Float> widths = new HashMap<>();
		final Font font;

		Letters() {
			String path = System.getProperty("look.font", "");
			try (InputStream in = Easel.class.getResourceAsStream("/assets/skyglass/font/russo_one.ttf"); InputStream inter = Easel.class.getResourceAsStream("/assets/skyglass/font/inter_window.ttf")) {
				pack = path.isEmpty() ? null : java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, new File(path)).deriveFont(Float.parseFloat(System.getProperty("look.size", "10")));
				own = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, in).deriveFont(10f);
				quiet = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, inter).deriveFont(9.5f);
			} catch (Exception e) {
				throw new IllegalStateException("font: " + path, e);
			}
			font = new Font(new Font.Provider() {
				@Override
				public GlyphSource glyphs(FontDescription d) {
					return new GlyphSource() {
						@Override
						public BakedGlyph getGlyph(int cp) {
							return glyph(cp);
						}

						@Override
						public BakedGlyph getRandomGlyph(net.minecraft.util.RandomSource r, int w) {
							return glyph('?');
						}
					};
				}

				@Override
				public EffectGlyph effect() {
					return null;
				}
			});
		}

		/** The font file in use right now, null for the game's pixels. */
		private java.awt.Font file() {
			return dev.skyglass.gui.Letters.on() ? dev.skyglass.gui.Letters.quiet() ? quiet : own : pack;
		}

		private BakedGlyph glyph(int cp) {
			GlyphInfo info = GlyphInfo.simple(width(cp));
			return new BakedGlyph() {
				@Override
				public GlyphInfo info() {
					return info;
				}

				@Override
				public TextRenderable.Styled createGlyph(float a, float b, int c, int d, Style s, float e, float f) {
					return null;
				}
			};
		}

		private static java.awt.Font other(java.awt.Font file, int cp) {
			return file != null && file.canDisplay(cp) ? file : new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 8);
		}

		float width(int cp) {
			java.awt.Font file = file();
			return widths.computeIfAbsent((file == null ? "p" : file.getName()) + cp, key -> {
				if (cp == ' ') return file == null ? 4f : (float) file.getStringBounds(" ", sizes).getWidth();
				if (file != null || cp > 127) return (float) other(file, cp).getStringBounds(Character.toString(cp), sizes).getWidth() + (file == null ? 1 : 0);
				int cell = sheet.getWidth() / 16, u = cp % 16 * cell, v = cp / 16 * cell, w = 0;
				for (int i = 0; i < cell; i++) for (int j = 0; j < cell; j++) if (sheet.getRGB(u + i, v + j) >>> 24 > 0) w = Math.max(w, i + 1);
				return w * 8f / cell + 1;
			});
		}

		void write(Graphics2D g, FormattedCharSequence s, int x, int y, int argb, boolean shadow) {
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
			float[] cx = {x};
			s.accept((i, style, cp) -> {
				int rgb = style.getColor() != null ? style.getColor().getValue() : argb & 0xFFFFFF, a = argb >>> 24;
				if (shadow) rgb = rgb >> 2 & 0x3F3F3F;
				float w = width(cp);
				if (cp != ' ') {
					put(g, cp, cx[0], y, a << 24 | rgb);
					if (style.isBold()) put(g, cp, cx[0] + 1, y, a << 24 | rgb);
				}
				cx[0] += w + (style.isBold() ? 1 : 0);
				return true;
			});
		}

		private void put(Graphics2D g, int cp, float x, int y, int argb) {
			java.awt.Font file = file();
			g.setColor(new Color(argb, true));
			if (file != null || cp > 127) {
				g.setFont(other(file, cp));
				g.drawString(Character.toString(cp), x, y + (file == null ? 7f : 7.6f));
				return;
			}
			int cell = sheet.getWidth() / 16;
			for (int i = 0; i < cell; i++)
				for (int j = 0; j < cell; j++)
					if (sheet.getRGB(cp % 16 * cell + i, cp / 16 * cell + j) >>> 24 > 0) g.fill(new java.awt.geom.Rectangle2D.Float(x + i * 8f / cell, y + j * 8f / cell, 8f / cell, 8f / cell));
		}
	}
}
