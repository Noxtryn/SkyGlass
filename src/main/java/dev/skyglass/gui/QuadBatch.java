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
import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * Many coloured rectangles handed to the game as one GUI element. Minecraft checks every new GUI element against the ones already there
 * (to keep the drawing order right) - with a glass card built from dozens of small fills (rounded corners row by row, a shadow, a sheen,
 * two outlines) those checks were a third of the frame. A whole card is one element now: its rectangles are only vertices.
 */
public final class QuadBatch implements GuiElementRenderState {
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

	/** Implemented by the game's GUI render state; ownership ends only when that state is reset. */
	public interface Frame {
		void skyglass$retain(QuadBatch batch);
	}

	private record Buffer(float[] xy, int[] col) {
		int bytes() { return (xy.length + col.length) * Integer.BYTES; }
	}

	private static final int POOL_BYTES = 4 * 1024 * 1024;
	private static final ArrayDeque<Buffer> POOL = new ArrayDeque<>();
	private static int pooledBytes;

	private static Buffer acquire() {
		Buffer buffer = POOL.pollLast();
		if (buffer == null) return new Buffer(new float[8 * 256], new int[4 * 256]);
		pooledBytes -= buffer.bytes();
		return buffer;
	}

	/** Called after GuiRenderState.reset has discarded every reference to this batch. */
	public void recycle() {
		Buffer buffer = new Buffer(xy, col);
		if (buffer.bytes() <= POOL_BYTES - pooledBytes) {
			POOL.addLast(buffer);
			pooledBytes += buffer.bytes();
		}
	}

	/** Immutable, independently owned geometry for static cards. */
	record Mesh(float[] xy, int[] col, float minX, float minY, float maxX, float maxY) {
		int count() { return col.length / 4; }
	}

	static boolean visible(GuiGraphicsExtractor g, ScreenRectangle bounds) {
		if (g.guiWidth() > 0 && g.guiHeight() > 0 && bounds.intersection(new ScreenRectangle(0, 0, g.guiWidth(), g.guiHeight())) == null) return false;
		ScreenRectangle clip = g.scissorStack.peek();
		return clip == null || clip.intersection(bounds) != null;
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
			ensureCapacity(count + 1);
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

		private void ensureCapacity(int required) {
			if (required <= col.length / 4) return;
			int capacity = Math.max(required, col.length / 2);
			xy = Arrays.copyOf(xy, capacity * 8);
			col = Arrays.copyOf(col, capacity * 4);
		}

		int count() { return count; }

		Mesh snapshot(int from) {
			float[] points = Arrays.copyOfRange(xy, from * 8, count * 8);
			float left = Float.MAX_VALUE, top = Float.MAX_VALUE, right = -Float.MAX_VALUE, bottom = -Float.MAX_VALUE;
			for (int i = 0; i < points.length; i += 2) {
				left = Math.min(left, points[i]);
				right = Math.max(right, points[i]);
				top = Math.min(top, points[i + 1]);
				bottom = Math.max(bottom, points[i + 1]);
			}
			return new Mesh(points, Arrays.copyOfRange(col, from * 4, count * 4), left, top, right, bottom);
		}

		void append(Mesh mesh) {
			if (mesh.count() == 0) return;
			ensureCapacity(count + mesh.count());
			System.arraycopy(mesh.xy(), 0, xy, count * 8, mesh.xy().length);
			System.arraycopy(mesh.col(), 0, col, count * 4, mesh.col().length);
			count += mesh.count();
			minX = Math.min(minX, mesh.minX());
			minY = Math.min(minY, mesh.minY());
			maxX = Math.max(maxX, mesh.maxX());
			maxY = Math.max(maxY, mesh.maxY());
		}

		/** Hands what was collected to the game as one element (with the pose and clipping of this moment), and starts empty again. */
		void submit(GuiGraphicsExtractor g) {
			if (count == 0) return;
			if (Tone.light()) { // the light mode: the colours are translated here, once for everything
				int was = 0, to = 0;
				for (int i = 0; i < count * 4; i++) {
					if (col[i] != was) to = Tone.shape(was = col[i]);
					col[i] = to;
				}
			}
			Matrix3x2f pose = new Matrix3x2f(g.pose());
			ScreenRectangle scissor = g.scissorStack.peek();
			int bx = (int) Math.floor(minX), by = (int) Math.floor(minY);
			ScreenRectangle b = new ScreenRectangle(bx, by, (int) Math.ceil(maxX) - bx, (int) Math.ceil(maxY) - by).transformMaxBounds(pose);
			if (visible(g, b)) {
				if (scissor != null) b = scissor.intersection(b);
				if (g.guiRenderState instanceof Frame frame) {
					QuadBatch batch = new QuadBatch(pose, xy, col, count, scissor, b);
					Buffer next = acquire();
					xy = next.xy();
					col = next.col();
					clear();
					frame.skyglass$retain(batch);
					g.guiRenderState.addGuiElement(batch);
					return;
				}
				// Stand-alone render states (including the headless painter) have no reset hook.
				g.guiRenderState.addGuiElement(new QuadBatch(pose, Arrays.copyOf(xy, count * 8), Arrays.copyOf(col, count * 4), count, scissor, b));
			}
			clear();
		}
	}
}
