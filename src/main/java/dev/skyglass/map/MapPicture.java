package dev.skyglass.map;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyglass.gui.Pictures;
import net.minecraft.resources.Identifier;

/**
 * A picture of the ground on the graphics card and what is on it (24.12.2026): each of the two maps has one. A pixel of it is a block, and stays one, sharp,
 * however large it is drawn. On the game's thread only; {@link MapPainter} paints it away from it.
 */
final class MapPicture {
	/** The ground could not be painted once: there is no map until the next start, instead of the same trouble every second. */
	static boolean failed;

	/** How a picture is painted. The look test, which has no graphics card, paints it at once. */
	interface Brush {
		void paint(MapPicture to, MapData d, MapGround.Piece p, MapGround.Look l);
	}

	static Brush brush = MapPicture::order;

	final Identifier id;
	private final String name;
	private Pictures.Canvas canvas;
	/** The one that is painted next; while the painter is busy it is his. */
	private NativeImage back;
	private boolean busy;
	/** How often it was given back: what the painter still brings after that is for nobody. */
	private int life;

	private MapData data;
	private MapGround.Piece piece;
	private MapGround.Look look;
	private long since, painted;
	/** What {@link BlockWorld#version} was when it was painted, and when the painter got the next one. */
	private int version, next;

	MapPicture(Identifier id, String name) {
		this.id = id;
		this.name = name;
	}

	/** The piece of this map that is on it, in these colours; null: it shows another one, or nothing yet. */
	MapGround.Piece piece(MapData d, MapGround.Look l) {
		return d != null && d == data && l.equals(look) ? piece : null;
	}

	/** The same in whatever colours: better than nothing until the new ones are there. */
	MapGround.Piece piece(MapData d) {
		return d != null && d == data ? piece : null;
	}

	/** More blocks were seen since it was painted. */
	boolean old() {
		return version != BlockWorld.version();
	}

	/** Since when it has shown this map, and when it was painted last. */
	long since() {
		return since;
	}

	long painted() {
		return painted;
	}

	boolean busy() {
		return busy;
	}

	/** Has a piece painted; it is shown once it is done. */
	void paint(MapData d, MapGround.Piece p, MapGround.Look l) {
		if (busy || failed) return;
		next = BlockWorld.version();
		brush.paint(this, d, p, l);
	}

	private void order(MapData d, MapGround.Piece p, MapGround.Look l) {
		busy = true;
		int now = life;
		NativeImage over = back;
		back = null;
		MapPainter.paint(d, BlockWorld.seen(), p, l, over, img -> {
			if (now != life) { // nobody waits for it any more
				if (img != null) img.close();
				return;
			}
			busy = false;
			if (img == null) {
				failed = true;
				return;
			}
			back = img;
			if (canvas == null || piece == null || piece.wide() != p.wide() || piece.high() != p.high()) canvas = Pictures.held(id, name, new NativeImage(p.wide(), p.high(), false), false);
			canvas.image().copyFrom(img);
			canvas.update();
			shows(d, p, l);
		});
	}

	/** That is on it now. */
	void shows(MapData d, MapGround.Piece p, MapGround.Look l) {
		painted = System.currentTimeMillis();
		if (data != d) since = painted;
		version = next;
		data = d;
		piece = p;
		look = l;
	}

	/** Gives its memory back, some megabytes; false when there was none. */
	boolean drop() {
		if (!busy && canvas == null && back == null) return false;
		life++;
		busy = false;
		Pictures.drop(id);
		canvas = null;
		if (back != null) back.close();
		back = null;
		data = null;
		piece = null;
		look = null;
		return true;
	}
}
