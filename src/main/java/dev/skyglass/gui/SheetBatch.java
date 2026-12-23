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
 * Many small pictures of one sheet handed to the game as one GUI element, as {@link QuadBatch} does it with plain shapes (7.12.2026): the
 * scoreboard's thirty symbols cost what one does.
 */
public final class SheetBatch implements GuiElementRenderState {
	private final Identifier sheet;
	private final Matrix3x2fc pose;
	private final float[] at; // x0, y0, x1, y1 and u0, v0, u1, v1 of each picture
	private final int[] colors;
	private final ScreenRectangle scissor, bounds;
	private final TextureSetup setup;

	private SheetBatch(Identifier sheet, Matrix3x2fc pose, float[] at, int[] colors, ScreenRectangle scissor, ScreenRectangle bounds) {
		this.sheet = sheet;
		var textures = Minecraft.getInstance().getTextureManager(); // none where look/Easel paints
		var t = textures == null ? null : textures.getTexture(sheet); // now and not while the frame is drawn: the first time it is loaded
		setup = t == null ? TextureSetup.noTexture() : TextureSetup.singleTexture(t.getTextureView(), t.getSampler());
		this.pose = pose;
		this.at = at;
		this.colors = colors;
		this.scissor = scissor;
		this.bounds = bounds;
	}

	@Override
	public void buildVertices(VertexConsumer vc) {
		for (int i = 0; i < colors.length; i++) {
			int p = i * 8, c = colors[i];
			vc.addVertexWith2DPose(pose, at[p], at[p + 1]).setUv(at[p + 4], at[p + 5]).setColor(c);
			vc.addVertexWith2DPose(pose, at[p], at[p + 3]).setUv(at[p + 4], at[p + 7]).setColor(c);
			vc.addVertexWith2DPose(pose, at[p + 2], at[p + 3]).setUv(at[p + 6], at[p + 7]).setColor(c);
			vc.addVertexWith2DPose(pose, at[p + 2], at[p + 1]).setUv(at[p + 6], at[p + 5]).setColor(c);
		}
	}

	/** One picture of the batch: where it goes, which part of the sheet it is (0..1) and its colour. */
	public interface Picture {
		void draw(Identifier sheet, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int argb);
	}

	/** For one who paints without the graphics card (look/Easel). */
	public void each(Picture to) {
		for (int i = 0; i < colors.length; i++) {
			int p = i * 8;
			to.draw(sheet, at[p], at[p + 1], at[p + 2], at[p + 3], at[p + 4], at[p + 5], at[p + 6], at[p + 7], colors[i]);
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

	/** Collects pictures of a sheet until {@link #submit}. */
	public static final class Builder {
		private final Identifier sheet;
		private float[] at = new float[8 * 48];
		private int[] colors = new int[48];
		private int count;
		private float minX, minY, maxX, maxY;

		public Builder(Identifier sheet) {
			this.sheet = sheet;
			clear();
		}

		public void clear() {
			count = 0;
			minX = minY = Float.MAX_VALUE;
			maxX = maxY = -Float.MAX_VALUE;
		}

		public void add(float x, float y, float w, float h, float u0, float v0, float u1, float v1, int argb) {
			if (argb >>> 24 < 4) return; // nothing to see
			if (count == colors.length) {
				at = java.util.Arrays.copyOf(at, at.length * 2);
				colors = java.util.Arrays.copyOf(colors, colors.length * 2);
			}
			int p = count * 8;
			at[p] = x;
			at[p + 1] = y;
			at[p + 2] = x + w;
			at[p + 3] = y + h;
			at[p + 4] = u0;
			at[p + 5] = v0;
			at[p + 6] = u1;
			at[p + 7] = v1;
			colors[count++] = Tone.light() ? Tone.words(argb) : argb;
			minX = Math.min(minX, x);
			minY = Math.min(minY, y);
			maxX = Math.max(maxX, x + w);
			maxY = Math.max(maxY, y + h);
		}

		/** Hands what was collected to the game as one element (with the pose and clipping of this moment), and starts empty again. */
		public void submit(GuiGraphicsExtractor g) {
			if (count == 0) return;
			Matrix3x2f pose = new Matrix3x2f(g.pose());
			ScreenRectangle scissor = g.scissorStack.peek();
			int bx = (int) Math.floor(minX), by = (int) Math.floor(minY);
			ScreenRectangle b = new ScreenRectangle(bx, by, (int) Math.ceil(maxX) - bx, (int) Math.ceil(maxY) - by).transformMaxBounds(pose);
			if (scissor != null) b = scissor.intersection(b);
			if (b != null) g.guiRenderState.addGuiElement(new SheetBatch(sheet, pose, java.util.Arrays.copyOf(at, count * 8), java.util.Arrays.copyOf(colors, count), scissor, b));
			clear();
		}
	}
}
