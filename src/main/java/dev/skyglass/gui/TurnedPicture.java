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
 * the minimap). Only the picture turns, the piece keeps its place and its outline.
 */
public final class TurnedPicture implements GuiElementRenderState {
	/** Corners of the round piece: a side is then shorter than two GUI pixels, and the map's rim lies over it. */
	private static final int ROUND = 96;
	private static final float[] CIRCLE = new float[2 * (ROUND + 1)];
	static {
		for (int i = 0; i <= ROUND; i++) { // from the top over the left: the way round the GUI draws
			double a = Math.PI * 2 * i / ROUND;
			CIRCLE[2 * i] = (float) -Math.sin(a);
			CIRCLE[2 * i + 1] = (float) -Math.cos(a);
		}
	}

	private final Matrix3x2fc pose;
	private final float cx, cy, r;
	private final boolean round;
	/** Where the middle is on the picture (0..1), and what a GUI pixel to the right adds to that; one downwards is the same, turned by a right angle. */
	private final float u, v, du, dv;
	private final int color;
	private final ScreenRectangle scissor, bounds;
	private final TextureSetup setup;
	private final Identifier picture;

	private TurnedPicture(Identifier picture, Matrix3x2fc pose, float cx, float cy, float r, boolean round, float u, float v, float du, float dv, int color, ScreenRectangle scissor,
			ScreenRectangle bounds) {
		this.picture = picture;
		var textures = Minecraft.getInstance().getTextureManager(); // none where look/Easel paints
		var t = textures == null ? null : textures.getTexture(picture);
		setup = t == null ? TextureSetup.noTexture() : TextureSetup.singleTexture(t.getTextureView(), t.getSampler());
		this.pose = pose;
		this.cx = cx;
		this.cy = cy;
		this.r = r;
		this.round = round;
		this.u = u;
		this.v = v;
		this.du = du;
		this.dv = dv;
		this.color = color;
		this.scissor = scissor;
		this.bounds = bounds;
	}

	/**
	 * Draws the piece around (cx, cy), {@code r} GUI pixels to each side. (u, v) is the spot of the picture (0..1) in its middle, {@code scale} how much of the
	 * picture one GUI pixel is, {@code turn} by how much the picture is turned (radians, clockwise).
	 */
	public static void draw(GuiGraphicsExtractor g, Identifier picture, float cx, float cy, float r, boolean round, double u, double v, double scale, double turn, int argb) {
		if (argb >>> 24 < 4 || r <= 0) return;
		Matrix3x2f pose = new Matrix3x2f(g.pose());
		ScreenRectangle scissor = g.scissorStack.peek();
		int x = (int) Math.floor(cx - r), y = (int) Math.floor(cy - r);
		ScreenRectangle b = new ScreenRectangle(x, y, (int) Math.ceil(cx + r) - x, (int) Math.ceil(cy + r) - y).transformMaxBounds(pose);
		if (scissor != null) b = scissor.intersection(b);
		if (b == null) return;
		g.guiRenderState.addGuiElement(new TurnedPicture(picture, pose, cx, cy, r, round, (float) u, (float) v, (float) (Math.cos(turn) * scale), (float) (-Math.sin(turn) * scale), argb,
				scissor, b));
	}

	/** Which picture it is, for one who paints without the graphics card (look/Easel). */
	public Identifier picture() {
		return picture;
	}

	private void corner(VertexConsumer vc, float x, float y) {
		vc.addVertexWith2DPose(pose, cx + x, cy + y).setUv(u + x * du - y * dv, v + x * dv + y * du).setColor(color);
	}

	@Override
	public void buildVertices(VertexConsumer vc) {
		if (!round) {
			corner(vc, -r, -r);
			corner(vc, -r, r);
			corner(vc, r, r);
			corner(vc, r, -r);
			return;
		}
		for (int i = 0; i < ROUND; i += 2) { // two sides of the outline and the middle: a kite each
			corner(vc, 0, 0);
			for (int k = i; k <= i + 2; k++) corner(vc, CIRCLE[2 * k] * r, CIRCLE[2 * k + 1] * r);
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
