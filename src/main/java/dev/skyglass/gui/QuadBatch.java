package dev.skyglass.gui;

import com.mojang.blaze3d.pipeline.RenderPipeline; // #mc26.2
//#mc26.3= import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

/**
 * Many coloured rectangles handed to the game as one GUI element. Minecraft checks every new GUI element against the ones already there
 * (to keep the drawing order right) - with a glass card built from dozens of small fills (rounded corners row by row, a shadow, a sheen,
 * two outlines) those checks were a third of the frame. A whole card is one element now: its rectangles are only vertices.
 */
final class QuadBatch implements GuiElementRenderState {
	private final Matrix3x2fc pose;
	private final float[] xy; // four corners (x, y) per shape
	private final int[] col; // a colour per corner
	private final int count;
	private final ScreenRectangle scissor, bounds;

	private QuadBatch(Matrix3x2fc pose, float[] xy, int[] col, int count, ScreenRectangle scissor, ScreenRectangle bounds) {
		this.pose = pose;
		this.xy = xy;
		this.col = col;
		this.count = count;
		this.scissor = scissor;
		this.bounds = bounds;
	}

	@Override
	public void buildVertices(VertexConsumer vc) {
		for (int i = 0; i < count; i++) {
			int p = i * 8, c = i * 4;
			for (int k = 0; k < 4; k++) vc.addVertexWith2DPose(pose, xy[p + 2 * k], xy[p + 2 * k + 1]).setColor(col[c + k]);
		}
	}

	@Override
	public RenderPipeline pipeline() {
		return RenderPipelines.GUI;
	}

	@Override
	public TextureSetup textureSetup() {
		return TextureSetup.noTexture();
	}

	@Override
	public ScreenRectangle scissorArea() {
		return scissor;
	}

	@Override
	public ScreenRectangle bounds() {
		return bounds;
	}

	// ------------------------------------------------------------------------------------------------ building

	/** Collects rectangles until {@link #submit}. Drawing runs on the render thread only, so one shared builder is enough. */
	static final class Builder {
		private float[] xy = new float[8 * 256];
		private int[] col = new int[4 * 256];
		private int count;
		private float minX, minY, maxX, maxY;

		void clear() {
			count = 0;
			minX = minY = Float.MAX_VALUE;
			maxX = maxY = -Float.MAX_VALUE;
		}

		boolean isEmpty() {
			return count == 0;
		}

		void add(int x0, int y0, int x1, int y1, int top, int bottom) {
			if (x0 > x1) {
				int t = x0;
				x0 = x1;
				x1 = t;
			}
			if (y0 > y1) {
				int t = y0;
				y0 = y1;
				y1 = t;
			}
			if (x0 == x1 || y0 == y1 || ((top | bottom) >>> 24) == 0) return; // nothing to see
			quad(x0, y0, top, x0, y1, bottom, x1, y1, bottom, x1, y0, top);
		}

		/** Any four-cornered shape, corners in order around it, each with its colour. */
		void quad(float ax, float ay, int ac, float bx, float by, int bc, float cx, float cy, int cc, float dx, float dy, int dc) {
			if (((ac | bc | cc | dc) >>> 24) == 0) return;
			// 2.1: the GUI only draws shapes wound one way round - a shape given the other way is turned, so every shape shows
			float area = (bx - ax) * (cy - ay) - (cx - ax) * (by - ay) + (cx - ax) * (dy - ay) - (dx - ax) * (cy - ay);
			if (area > 0) {
				float tx = bx, ty = by;
				int tc = bc;
				bx = dx;
				by = dy;
				bc = dc;
				dx = tx;
				dy = ty;
				dc = tc;
			}
			if ((count + 1) * 8 > xy.length) {
				xy = java.util.Arrays.copyOf(xy, xy.length * 2);
				col = java.util.Arrays.copyOf(col, col.length * 2);
			}
			int p = count * 8, c = count * 4;
			xy[p] = ax;
			xy[p + 1] = ay;
			xy[p + 2] = bx;
			xy[p + 3] = by;
			xy[p + 4] = cx;
			xy[p + 5] = cy;
			xy[p + 6] = dx;
			xy[p + 7] = dy;
			col[c] = ac;
			col[c + 1] = bc;
			col[c + 2] = cc;
			col[c + 3] = dc;
			count++;
			minX = Math.min(minX, Math.min(Math.min(ax, bx), Math.min(cx, dx)));
			maxX = Math.max(maxX, Math.max(Math.max(ax, bx), Math.max(cx, dx)));
			minY = Math.min(minY, Math.min(Math.min(ay, by), Math.min(cy, dy)));
			maxY = Math.max(maxY, Math.max(Math.max(ay, by), Math.max(cy, dy)));
		}

		/** Hands what was collected to the game as one element (with the pose and clipping of this moment), and starts empty again. */
		void submit(GuiGraphicsExtractor g) {
			if (count == 0) return;
			Matrix3x2f pose = new Matrix3x2f(g.pose());
			ScreenRectangle scissor = g.scissorStack.peek();
			int bx = (int) Math.floor(minX), by = (int) Math.floor(minY);
			ScreenRectangle b = new ScreenRectangle(bx, by, (int) Math.ceil(maxX) - bx, (int) Math.ceil(maxY) - by).transformMaxBounds(pose);
			if (scissor != null) b = scissor.intersection(b);
			if (b != null) g.guiRenderState.addGuiElement(new QuadBatch(pose, java.util.Arrays.copyOf(xy, count * 8), java.util.Arrays.copyOf(col, count * 4), count, scissor, b));
			clear();
		}
	}
}
