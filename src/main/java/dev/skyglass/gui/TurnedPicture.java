package dev.skyglass.gui;

import com.mojang.blaze3d.pipeline.RenderPipeline; // #mc26.2
//#mc26.3= import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

/**
 * A round or a square piece of a picture, the picture turned under it as far as one likes - one GUI element, whatever its size (24.12.2026, the ground of
 * the minimap). Only the picture turns, the piece keeps its place and its outline. Or a plate of it with round corners, as wide and as high as one likes (the
 * ground of the big map).
 */
public final class TurnedPicture implements GuiElementRenderState {
	/** Corners of the round piece: a side is then shorter than two GUI pixels, and the map's rim lies over it. */
	private static final int ROUND = 96;
	private static final float[] CIRCLE = new float[2 * (ROUND + 1)];
	/** So many sides a round corner of a plate has; with the sides between the corners that makes an even number of them. */
	private static final int CORNER = 7;
	static {
		for (int i = 0; i <= ROUND; i++) { // from the top over the left: the way round the GUI draws
			double a = Math.PI * 2 * i / ROUND;
			CIRCLE[2 * i] = (float) -Math.sin(a);
			CIRCLE[2 * i + 1] = (float) -Math.cos(a);
		}
	}

	private final Matrix3x2fc pose;
	/** The middle, and the points of the outline as seen from it, the first one again at the end, each {@code r} times as far away; a square has no outline. */
	private final float cx, cy, r;
	private final float[] outline;
	/** Where the middle is on the picture (0..1), and what a GUI pixel to the right (x) and one downwards (y) adds to that. */
	private final float u, v, ux, uy, vx, vy;
	private final int color;
	private final ScreenRectangle scissor, bounds;
	private final TextureSetup setup;
	private final Identifier picture;

	private TurnedPicture(Identifier picture, Matrix3x2fc pose, float cx, float cy, float r, float[] outline, double u, double v, double ux, double uy, double vx, double vy, int color,
			ScreenRectangle scissor, ScreenRectangle bounds) {
		this.picture = picture;
		var textures = Minecraft.getInstance().getTextureManager(); // none where look/Easel paints
		var t = textures == null ? null : textures.getTexture(picture);
		setup = t == null ? TextureSetup.noTexture() : TextureSetup.singleTexture(t.getTextureView(), t.getSampler());
		this.pose = pose;
		this.cx = cx;
		this.cy = cy;
		this.r = r;
		this.outline = outline;
		this.u = (float) u;
		this.v = (float) v;
		this.ux = (float) ux;
		this.uy = (float) uy;
		this.vx = (float) vx;
		this.vy = (float) vy;
		this.color = color;
		this.scissor = scissor;
		this.bounds = bounds;
	}

	/**
	 * Draws the piece around (cx, cy), {@code r} GUI pixels to each side. (u, v) is the spot of the picture (0..1) in its middle, {@code scale} how much of the
	 * picture one GUI pixel is, {@code turn} by how much the picture is turned (radians, clockwise).
	 */
	public static void draw(GuiGraphicsExtractor g, Identifier picture, float cx, float cy, float r, boolean round, double u, double v, double scale, double turn, int argb) {
		if (r <= 0) return;
		double cos = Math.cos(turn) * scale, sin = Math.sin(turn) * scale;
		add(g, picture, cx, cy, r, round ? CIRCLE : null, r, r, u, v, cos, sin, -sin, cos, argb);
	}

	/**
	 * Draws the part of a plate that lies between (x0, y0) and (x1, y1). The plate itself has its upper left corner at (x, y) and corners {@code corner} GUI
	 * pixels round. (u, v) is the spot of the picture (0..1) in the plate's middle, {@code du} and {@code dv} how much of it one GUI pixel is.
	 */
	public static void plate(GuiGraphicsExtractor g, Identifier picture, float x, float y, float w, float h, float corner, float x0, float y0, float x1, float y1, double u, double v, double du,
			double dv, int argb) {
		float cx = x + w / 2, cy = y + h / 2, c = Math.clamp(corner, 0, Math.min(w, h) / 2);
		x0 = Math.max(x0, x) - cx;
		y0 = Math.max(y0, y) - cy;
		x1 = Math.min(x1, x + w) - cx;
		y1 = Math.min(y1, y + h) - cy;
		if (x0 >= x1 || y0 >= y1) return;
		// its middle is the one of what is drawn: from there every point of the outline is seen
		float mx = (x0 + x1) / 2, my = (y0 + y1) / 2;
		float[] o = new float[2 * (4 * (CORNER + 1) + 1)];
		for (int i = 0; i < 4 * (CORNER + 1); i++) { // from the top over the left again: the four corners one after the other
			int of = i / (CORNER + 1), at = i % (CORNER + 1);
			double a = Math.PI / 2 * (of + at / (double) CORNER);
			o[2 * i] = Math.clamp((of < 2 ? c - w / 2 : w / 2 - c) - (float) Math.sin(a) * c, x0, x1) - mx;
			o[2 * i + 1] = Math.clamp((of == 0 || of == 3 ? c - h / 2 : h / 2 - c) - (float) Math.cos(a) * c, y0, y1) - my;
		}
		o[o.length - 2] = o[0];
		o[o.length - 1] = o[1];
		add(g, picture, cx + mx, cy + my, 1, o, (x1 - x0) / 2, (y1 - y0) / 2, u + mx * du, v + my * dv, du, 0, 0, dv, argb);
	}

	private static void add(GuiGraphicsExtractor g, Identifier picture, float cx, float cy, float r, float[] outline, float w, float h, double u, double v, double ux, double uy, double vx,
			double vy, int argb) {
		if (argb >>> 24 < 4) return;
		Matrix3x2f pose = new Matrix3x2f(g.pose());
		ScreenRectangle scissor = g.scissorStack.peek();
		int x = (int) Math.floor(cx - w), y = (int) Math.floor(cy - h);
		ScreenRectangle b = new ScreenRectangle(x, y, (int) Math.ceil(cx + w) - x, (int) Math.ceil(cy + h) - y).transformMaxBounds(pose);
		if (scissor != null) b = scissor.intersection(b);
		if (b != null) g.guiRenderState.addGuiElement(new TurnedPicture(picture, pose, cx, cy, r, outline, u, v, ux, uy, vx, vy, argb, scissor, b));
	}

	/** Which picture it is, for one who paints without the graphics card (look/Easel). */
	public Identifier picture() {
		return picture;
	}

	private void corner(VertexConsumer vc, float x, float y) {
		vc.addVertexWith2DPose(pose, cx + x, cy + y).setUv(u + x * ux + y * uy, v + x * vx + y * vy).setColor(color);
	}

	@Override
	public void buildVertices(VertexConsumer vc) {
		if (outline == null) {
			corner(vc, -r, -r);
			corner(vc, -r, r);
			corner(vc, r, r);
			corner(vc, r, -r);
			return;
		}
		for (int i = 0; 2 * i < outline.length - 2; i += 2) { // two sides of the outline and the middle: a kite each
			corner(vc, 0, 0);
			for (int k = i; k <= i + 2; k++) corner(vc, outline[2 * k] * r, outline[2 * k + 1] * r);
		}
	}

	@Override
	public RenderPipeline pipeline() {
		return RenderPipelines.GUI_TEXTURED;
	}

	@Override
	public TextureSetup textureSetup() {
		return setup;
	}

	@Override
	public ScreenRectangle scissorArea() {
		return scissor;
	}

	@Override
	public ScreenRectangle bounds() {
		return bounds;
	}
}
