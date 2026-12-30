package dev.skyglass.photo;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.sound.Tone;
import dev.skyglass.sound.Tones;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.item.ItemStack;

/**
 * Photos (SkyGlass 7, phase 4). A key takes the world as it is - no HUD, no marks of SkyGlass in it - and only then one chooses how it looks
 * ({@link PhotoScreen}); so nothing has to stand still, and it works with every shader. Only on your PC: it is kept with your screenshots.
 */
public final class Photo {
	private Photo() {
	}

	public static final String KEY = "@photo";

	/** A picture as numbers, and what belongs to it. */
	record Shot(int[] pixels, int w, int h, ItemStack item, String place, String date) {
	}

	/** Frames until it is taken: the first one without the HUD may have been prepared before. */
	private static int frames;
	private static boolean hid;
	private static ItemStack item = ItemStack.EMPTY;

	/** A photo is being taken in this frame: SkyGlass draws nothing into the world. */
	public static boolean taking() {
		return frames > 0;
	}

	public static void take(Minecraft mc) {
		if (frames > 0 || mc.player == null || mc.level == null) return;
		item = mc.player.getMainHandItem().copy();
		hid = !GlassConfig.get().photoHand && !mc.gui.hud.isHidden();
		if (hid) mc.gui.hud.toggle(); // the game leaves out the hand, names and the frame around a block, too
		frames = 3;
	}

	/** The world of this frame is drawn. */
	public static void world() {
		if (frames == 0 || --frames > 0) return;
		Minecraft mc = Minecraft.getInstance();
		if (hid && mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		hid = false;
		if (mc.level == null) return;
		BoardState st = BoardReader.state();
		String place = st == null ? "" : st.location, date = st == null ? "" : st.skyblockDate;
		ItemStack held = item;
		Tones.touch(Tone.GLINT);
		try {
			Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image -> {
				Shot shot;
				try (image) {
					shot = new Shot(image.getPixels(), image.getWidth(), image.getHeight(), held, place, date);
				}
				mc.execute(() -> {
					if (mc.gui.screen() == null && mc.level != null) mc.gui.setScreen(new PhotoScreen(shot));
				});
			});
		} catch (RuntimeException e) {
			SkyGlass.LOGGER.warn("The photo could not be taken", e);
		}
	}

	// ------------------------------------------------------------------------------------------------ the finished one

	private static int[] cut;
	private static java.util.function.Consumer<Path> then;

	/** The finished photo stands on the screen in this frame, at the top left, so many screen pixels large. */
	static void keep(int w, int h, java.util.function.Consumer<Path> done) {
		cut = new int[] {w, h};
		then = done;
	}

	/** This frame is drawn, windows and all. */
	public static void screen() {
		if (frames > 0 && Minecraft.getInstance().level == null) { // the world went away before it was taken: the HUD comes back all the same
			frames = 0;
			if (hid && Minecraft.getInstance().gui.hud.isHidden()) Minecraft.getInstance().gui.hud.toggle();
			hid = false;
		}
		if (cut == null) return;
		int[] size = cut;
		var done = then;
		cut = null;
		then = null;
		Minecraft mc = Minecraft.getInstance();
		Path dir = mc.gameDirectory.toPath().resolve(Screenshot.SCREENSHOT_DIR);
		try {
			Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image -> Thread.ofVirtual().name("SkyGlass photo").start(() -> {
				Path file = null;
				try (image; NativeImage out = part(image, size[0], size[1])) {
					Files.createDirectories(dir);
					file = free(dir, LocalDateTime.now());
					out.writeToFile(file);
				} catch (IOException | RuntimeException e) {
					SkyGlass.LOGGER.warn("The photo could not be saved", e);
					file = null;
				}
				Path saved = file;
				mc.execute(() -> done.accept(saved));
			}));
		} catch (RuntimeException e) {
			SkyGlass.LOGGER.warn("The photo could not be saved", e);
			done.accept(null);
		}
	}

	private static NativeImage part(NativeImage in, int w, int h) {
		w = Math.min(w, in.getWidth());
		h = Math.min(h, in.getHeight());
		NativeImage out = new NativeImage(w, h, false);
		for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) out.setPixel(x, y, in.getPixel(x, y) | 0xFF000000);
		return out;
	}

	private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss");

	static Path free(Path dir, LocalDateTime now) {
		String name = NAME.format(now) + "_photo";
		Path p = dir.resolve(name + ".png");
		for (int i = 2; Files.exists(p); i++) p = dir.resolve(name + "_" + i + ".png");
		return p;
	}
}
