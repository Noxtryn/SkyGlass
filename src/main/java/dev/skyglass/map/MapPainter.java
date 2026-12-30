package dev.skyglass.map;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyglass.SkyGlass;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.LongFunction;
import net.minecraft.client.Minecraft;

/**
 * The thread of the maps (24.12.2026): it looks at the blocks, paints the ground of the small and of the big map and keeps what was seen - one thing after the
 * other, so the game never waits for it. Its tools are large; they are kept while maps are shown and given back by {@link #rest}.
 */
final class MapPainter {
	private MapPainter() {
	}

	private static final ThreadPoolExecutor WORKER = new ThreadPoolExecutor(1, 1, 20, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> {
		Thread t = new Thread(r, "SkyGlass map");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY + 1);
		return t;
	});
	static {
		WORKER.allowCoreThreadTimeOut(true);
	}

	/** Only its own thread touches them. */
	private static MapGround ground;
	private static int[] pixels = {};

	static void run(Runnable job) {
		WORKER.execute(job);
	}

	/** Waits until everything it was given so far is done (the game is closing), but not for long. */
	static void flush() {
		try {
			WORKER.submit(() -> {
			}).get(3, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
			SkyGlass.LOGGER.warn("What the maps have seen was not kept in time");
		}
	}

	/**
	 * Paints a piece of an island, with the chunks that were seen. {@code over}: a picture that is not needed any more - it is painted over, or closed when its size is another one -, or null.
	 * {@code then} gets the picture on the game's thread, and it is theirs; null when it could not be painted.
	 */
	static void paint(MapData d, LongFunction<BlockTile> seen, MapGround.Piece p, MapGround.Look l, NativeImage over, Consumer<NativeImage> then) {
		WORKER.execute(() -> {
			NativeImage img = over;
			try {
				int w = p.wide(), h = p.high();
				if (ground == null) ground = new MapGround();
				if (pixels.length < w * h) pixels = new int[w * h];
				ground.paint(d, seen, p, l, pixels);
				if (img != null && (img.getWidth() != w || img.getHeight() != h)) {
					img.close();
					img = null;
				}
				if (img == null) img = new NativeImage(w, h, false);
				for (int y = 0, i = 0; y < h; y++) for (int x = 0; x < w; x++) img.setPixel(x, y, pixels[i++]);
			} catch (RuntimeException | OutOfMemoryError e) {
				SkyGlass.LOGGER.warn("The ground of the map could not be painted - it stays off until the next start", e);
				if (img != null) img.close();
				img = null;
			}
			NativeImage done = img;
			Minecraft.getInstance().execute(() -> then.accept(done));
		});
	}

	/** No map is shown any more: some megabytes back. */
	static void rest() {
		WORKER.execute(() -> {
			ground = null;
			pixels = new int[0];
		});
	}
}
