package dev.skyglass.world;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Pictures;
import dev.skyglass.util.PickFile;
import dev.skyglass.util.PictureFile;
import dev.skyglass.world.MapBoards.Board;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.phys.Vec3;

/**
 * Your own picture on the map that hangs in the Hub (6.4, asked for; the first try of 6.2 was a card on the HUD, which was not meant). That map is a
 * wall of framed maps: the biggest one in the Hub is found by itself, or you look at one and take it. The picture is a file or a web address; a copy
 * of it is kept, so it stays when the file is gone or the address is down. Only what is drawn changes - nothing is sent, the frames stay the server's.
 *
 * <p>The picture lies on the graphics card as one texture in a few sizes; every frame draws its piece of it. The size follows your distance, so it
 * does not flicker from afar.
 */
public final class HubMap {
	private HubMap() {
	}

	private static final int LONGEST = 4096, LOOK_EVERY = 40;

	/** What hangs in the Hub, the biggest first; the one with the picture; whether its frames are there now. */
	private static final List<Board> KNOWN = new ArrayList<>();
	private static Board board;
	private static boolean inSight;
	private static int ticks, missed;

	/** The picture as it lies on the graphics card: the sizes that are ready (0 is the sharpest), and which one is drawn. */
	private static final class Shown {
		final String of;
		final Board board;
		final Identifier[] sizes;
		final int sharpest;
		int ready, draw;

		Shown(String of, Board board, int sharpest, int count) {
			this.of = of;
			this.board = board;
			this.sharpest = sharpest;
			sizes = new Identifier[count];
			for (int i = 0; i < count; i++) sizes[i] = Identifier.fromNamespaceAndPath("skyglass", "hubmap/" + i);
			ready = draw = count;
		}
	}

	private static Shown shown;
	/** Sizes still to be handed to the graphics card, one a tick, the coarsest first. */
	private static final List<NativeImage> COMING = new ArrayList<>();
	private static String making = "", failed = "";

	/** What the window says about the picture. */
	private static String said = "";
	private static boolean wrong, busy;
	private static int asked;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(HubMap::tick);
		String kept = GlassConfig.get().hubMapFound;
		Board b = MapBoards.parse(kept);
		if (b != null) KNOWN.add(b);
	}

	private static boolean here(Minecraft mc) {
		return mc.level != null && mc.player != null && BoardReader.onHypixel() && BoardReader.island() == Island.HUB;
	}

	private static void tick(Minecraft mc) {
		GlassConfig c = GlassConfig.get();
		if (!c.hubMap || c.hubMapImage.isEmpty() || !here(mc)) {
			if (shown != null || !COMING.isEmpty()) free();
			inSight = false;
			return;
		}
		if (++ticks % LOOK_EVERY == 0) look(mc);
		if (board == null) return;
		String want = board.key() + "|" + c.hubMapFit + "|" + c.hubMapImage;
		if ((shown == null || !shown.of.equals(want)) && !want.equals(making) && !want.equals(failed) && inSight) make(want, c);
		if (!COMING.isEmpty()) {
			Pictures.smooth(shown.sizes[COMING.size() - 1], "SkyGlass hub map", COMING.removeLast());
			shown.ready = COMING.size();
		}
		if (shown != null) shown.draw = Math.max(shown.ready, HubMapArt.size(shown.sharpest, shown.sizes.length, onScreen(mc, shown.board)));
	}

	/** How many pixels of your screen a frame is tall from where you stand. */
	private static double onScreen(Minecraft mc, Board b) {
		double[] m = b.middle();
		Vec3 eye = mc.player.getEyePosition();
		double sideways = Math.max(0, Math.hypot(eye.x - m[0], eye.z - m[2]) - b.cols() / 2.0), up = Math.max(0, Math.abs(eye.y - m[1]) - b.rows() / 2.0);
		double away = Math.max(1, Math.hypot(sideways, up));
		return mc.getWindow().getHeight() / (2 * Math.tan(Math.toRadians(mc.options.fov().get()) / 2) * away);
	}

	/** Looks which framed maps hang around. */
	private static void look(Minecraft mc) {
		List<MapBoards.Frame> frames = new ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) if (e instanceof ItemFrame f && f.hasFramedMap()) frames.add(new MapBoards.Frame(f.getDirection(), f.getPos()));
		List<Board> seen = MapBoards.find(frames);
		MapBoards.learn(KNOWN, seen);
		Board now = MapBoards.pick(KNOWN, MapBoards.parse(GlassConfig.get().hubMapBoard));
		inSight = now != null && seen.stream().anyMatch(now::touches);
		// a board that is gone (the Hub was rebuilt): you stand before it and there is nothing
		if (now != null && !inSight && GlassConfig.get().hubMapBoard.isEmpty() && onScreen(mc, now) > 60) {
			if (++missed >= 5) {
				KNOWN.remove(now);
				now = MapBoards.pick(KNOWN, null);
				missed = 0;
			}
		} else missed = 0;
		if (now == null ? board == null : now.equals(board)) return;
		board = now;
		String key = now == null ? "" : now.key();
		if (!GlassConfig.get().hubMapBoard.isEmpty() || key.equals(GlassConfig.get().hubMapFound)) return;
		GlassConfig.get().hubMapFound = key;
		GlassConfig.save();
	}

	// ------------------------------------------------------------------------------------------------ the picture

	private static Path copy(String source) {
		try {
			byte[] h = MessageDigest.getInstance("SHA-256").digest(source.getBytes(StandardCharsets.UTF_8));
			return GlassConfig.dir().resolve("hubmap-" + HexFormat.of().formatHex(h, 0, 8) + ".img");
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	/** The kept copy, or (on another computer, or when it was deleted) the picture itself once more. */
	private static byte[] bytes(String source) throws IOException {
		Path p = copy(source);
		return Files.isRegularFile(p) ? Files.readAllBytes(p) : keep(source);
	}

	private static byte[] keep(String source) throws IOException {
		byte[] data = PictureFile.fetch(source);
		PictureFile.read(data, 64); // not a picture, or a broken one: said now, not when you stand before the wall
		Path p = copy(source), part = p.resolveSibling(p.getFileName() + ".part");
		Files.write(part, data);
		Files.move(part, p, StandardCopyOption.REPLACE_EXISTING);
		try (var old = Files.newDirectoryStream(GlassConfig.dir(), "hubmap-*.img")) {
			for (Path o : old) if (!o.equals(p)) Files.deleteIfExists(o);
		}
		return data;
	}

	private interface Work<T> {
		T run() throws IOException;
	}

	/** Away from the game's thread; {@code then} gets the result or, in plain words, why there is none. */
	private static <T> void work(Work<T> job, BiConsumer<T, String> then) {
		Thread t = new Thread(() -> {
			T got = null;
			String why = null;
			try {
				got = job.run();
			} catch (PictureFile.Refused e) {
				why = e.getMessage();
			} catch (IOException | RuntimeException | OutOfMemoryError e) {
				SkyGlass.LOGGER.warn("The picture for the Hub's map: {}", e.toString());
				why = "That did not work.";
			}
			T result = got;
			String reason = why;
			Minecraft.getInstance().execute(() -> then.accept(result, reason));
		}, "SkyGlass hub map");
		t.setDaemon(true);
		t.start();
	}

	private static NativeImage nativeImage(BufferedImage img) {
		int w = img.getWidth(), h = img.getHeight();
		int[] px = ((DataBufferInt) img.getRaster().getDataBuffer()).getData();
		NativeImage out = new NativeImage(w, h, false);
		for (int y = 0, i = 0; y < h; y++) for (int x = 0; x < w; x++) out.setPixel(x, y, px[i++]);
		return out;
	}

	/** Cuts the picture for the board and hands it over size by size. */
	private static void make(String want, GlassConfig c) {
		making = want;
		String source = c.hubMapImage;
		int how = c.hubMapFit;
		Board b = board;
		work(() -> {
			List<BufferedImage> sizes = HubMapArt.sizes(PictureFile.read(bytes(source), LONGEST), b.cols(), b.rows(), how);
			List<NativeImage> out = new ArrayList<>();
			for (BufferedImage s : sizes) out.add(nativeImage(s));
			return out;
		}, (sizes, why) -> {
			boolean mine = want.equals(making);
			if (mine) making = "";
			if (sizes == null) {
				if (mine) {
					failed = want;
					say(why, true);
				}
				return;
			}
			if (!mine) {
				sizes.forEach(NativeImage::close);
				return;
			}
			free();
			shown = new Shown(want, b, sizes.getFirst().getHeight() / b.rows(), sizes.size());
			COMING.addAll(sizes);
		});
	}

	private static void free() {
		COMING.forEach(NativeImage::close);
		COMING.clear();
		if (shown != null) for (Identifier id : shown.sizes) Pictures.drop(id);
		shown = null;
		making = "";
	}

	// ------------------------------------------------------------------------------------------------ drawing (from the mixins)

	/** A frame is about to be drawn: notes on it which piece of the picture it shows. Asked for every frame in sight, so it only looks things up. */
	public static void mark(ItemFrame frame, ItemFrameRenderState state) {
		HubMapPiece piece = (HubMapPiece) state.mapRenderState;
		int cell = -1;
		Shown s = shown;
		if (s != null && s.draw < s.sizes.length) {
			int col = s.board.col(frame.getDirection(), frame.getPos());
			if (col >= 0 && state.mapId == null) state.mapId = frame.getFramedMapId(frame.getItem()); // the server has not sent what is on it yet
			if (col >= 0 && state.mapId != null) {
				cell = s.board.row(frame.getPos()) * s.board.cols() + col;
				state.rotation = 0;
			}
		}
		piece.skyglass$piece(cell);
	}

	/** Draws a piece of the picture in place of the map. False: not one of ours, the map is drawn as always. */
	public static boolean draw(int cell, PoseStack pose, SubmitNodeCollector out, int light) {
		Shown s = shown;
		if (cell < 0 || s == null || s.draw >= s.sizes.length) return false;
		int cols = s.board.cols(), rows = s.board.rows();
		float u0 = (cell % cols) / (float) cols, u1 = (cell % cols + 1) / (float) cols, v0 = (cell / cols) / (float) rows, v1 = (cell / cols + 1) / (float) rows;
		out.submitCustomGeometry(pose, RenderTypes.text(s.sizes[s.draw]), (at, buf) -> {
			buf.addVertex(at, 0, 128, -0.01f).setColor(-1).setUv(u0, v1).setLight(light);
			buf.addVertex(at, 128, 128, -0.01f).setColor(-1).setUv(u1, v1).setLight(light);
			buf.addVertex(at, 128, 0, -0.01f).setColor(-1).setUv(u1, v0).setLight(light);
			buf.addVertex(at, 0, 0, -0.01f).setColor(-1).setUv(u0, v0).setLight(light);
		});
		return true;
	}

	// ------------------------------------------------------------------------------------------------ the window

	private static void say(String text, boolean bad) {
		said = text;
		wrong = bad;
	}

	/** A picture was chosen: a file, or a web address. {@code then} runs when it is there (or is not). */
	static void choose(String source, Runnable then) {
		String s = PickFile.clean(source);
		if (s.isEmpty()) return;
		int mine = ++asked;
		busy = true;
		say(PictureFile.link(s) ? "Getting the picture ..." : "Reading the picture ...", false);
		work(() -> keep(s), (data, why) -> {
			if (mine != asked) return;
			busy = false;
			if (data == null) say(why, true);
			else {
				say("", false);
				failed = previewOf = ""; // the same address may bring another picture today
				GlassConfig c = GlassConfig.get();
				c.hubMapImage = s;
				c.hubMap = true;
				GlassConfig.save();
				free();
			}
			then.run();
		});
	}

	/** Hypixel's own map again. */
	static void remove() {
		asked++;
		busy = false;
		String was = GlassConfig.get().hubMapImage;
		GlassConfig.get().hubMapImage = "";
		GlassConfig.save();
		free();
		failed = "";
		say("", false);
		if (!was.isEmpty()) work(() -> Files.deleteIfExists(copy(was)), (gone, why) -> {
		});
	}

	static void fit(int how) {
		GlassConfig.get().hubMapFit = how;
		GlassConfig.save();
	}

	/** Takes the board the player looks at. Returns what to say about it. */
	public static String take(Minecraft mc) {
		if (!here(mc)) return "That works in the Hub, in front of the map.";
		look(mc);
		Vec3 eye = mc.player.getEyePosition(), to = mc.player.getLookAngle();
		Board b = MapBoards.at(KNOWN, new double[] {eye.x, eye.y, eye.z}, new double[] {to.x, to.y, to.z}, 96);
		if (b == null) return "There is no wall of maps where you look.";
		GlassConfig.get().hubMapBoard = b.key();
		GlassConfig.save();
		look(mc);
		return "Taken: " + b.cols() + " x " + b.rows() + " frames.";
	}

	/** The biggest board again. */
	static void auto(Minecraft mc) {
		GlassConfig.get().hubMapBoard = "";
		GlassConfig.save();
		if (here(mc)) look(mc);
	}

	static Board board() {
		return board != null ? board : MapBoards.pick(KNOWN, MapBoards.parse(GlassConfig.get().hubMapBoard));
	}

	static boolean busy() {
		return busy;
	}

	static boolean wrong() {
		return wrong;
	}

	/** Where things stand, in one or two sentences. */
	static String status(Minecraft mc) {
		if (!said.isEmpty()) return said;
		GlassConfig c = GlassConfig.get();
		if (c.hubMapImage.isEmpty()) return "Choose a picture, paste a link, or drop a file here.";
		if (!c.hubMap) return "Off: Hypixel's own map is shown.";
		if (!here(mc)) return "Ready. You see it on the map in the Hub.";
		if (board == null) return "Ready. No wall of maps is near: walk to the map in the Hub.";
		if (!inSight) return "Ready. The map hangs further away.";
		return shown == null ? "Putting it on the map ..." : "It is on the map: " + board.cols() + " x " + board.rows() + " frames.";
	}

	/** One word for the row in the settings. */
	public static String word() {
		return GlassConfig.get().hubMapImage.isEmpty() ? "None" : "Yours";
	}

	private static final Identifier PREVIEW = Identifier.fromNamespaceAndPath("skyglass", "hubmap/preview");
	private static String previewOf = "";
	private static int previewW, previewH;

	/** The picture as it will hang, no bigger than w x h, for the window; asks for it when it is not there yet. Null: nothing to show (yet). */
	static int[] preview(int w, int h) {
		GlassConfig c = GlassConfig.get();
		if (c.hubMapImage.isEmpty()) return null;
		Board b = board();
		String want = c.hubMapImage + "|" + c.hubMapFit + "|" + (b == null ? "" : b.cols() + "x" + b.rows());
		if (!want.equals(previewOf)) {
			previewOf = want;
			String source = c.hubMapImage;
			int how = c.hubMapFit;
			work(() -> {
				BufferedImage p = PictureFile.read(bytes(source), 1024);
				double shape = b == null ? p.getWidth() / (double) p.getHeight() : b.cols() / (double) b.rows();
				int pw = shape > w / (double) h ? w * 2 : Math.max(1, (int) Math.round(h * 2 * shape)), ph = shape > w / (double) h ? Math.max(1, (int) Math.round(w * 2 / shape)) : h * 2;
				return nativeImage(HubMapArt.lay(p, pw, ph, b == null ? HubMapArt.FILL : how));
			}, (img, why) -> {
				if (img == null) {
					if (want.equals(previewOf)) say(why, true);
					return;
				}
				if (!want.equals(previewOf)) {
					img.close();
					return;
				}
				previewW = img.getWidth();
				previewH = img.getHeight();
				Pictures.smooth(PREVIEW, "SkyGlass hub map preview", img);
			});
		}
		return previewW == 0 ? null : new int[] {previewW, previewH};
	}

	static Identifier previewId() {
		return PREVIEW;
	}

	static void closePreview() {
		previewOf = "";
		previewW = previewH = 0;
		Pictures.drop(PREVIEW);
		if (!busy) say("", false);
	}
}
