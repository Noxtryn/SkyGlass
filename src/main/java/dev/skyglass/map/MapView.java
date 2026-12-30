package dev.skyglass.map;

/**
 * What a window shows of an island (24.12.2026, the big map): the spot in its middle and how large the blocks are; north is up. A block is always a whole
 * number of the screen's pixels, one at least, and lies right on them - so each is as large as the other and none is left out. It glides to where it is sent,
 * and never leaves the island. Pure, tested.
 */
final class MapView {
	/** So many blocks around the island belong to its map: the shore, some rock. */
	static final double SHORE = 24;
	/** So many GUI pixels is a block at the closest. */
	private static final int CLOSEST = 6;
	/** So much farther than one can move the map the ground is painted: where there are blocks they are seen beside the island, too. */
	private static final int BEYOND = 160;

	/** Where the island and its shore end - and as far as there is more land one can move the map, too. */
	private final double west, north, east, south;
	private double landWest, landNorth, landEast, landSouth;
	/** The window in GUI pixels, and how many of the screen's are one of them. */
	private double w, h, pixels;
	/** How many of the screen's pixels a block is: where it glides to, from the farthest, and at the closest (0: the window has no size yet). */
	private int block, far, close;
	/** What is shown - {@code per}: how many blocks a GUI pixel is -, and where it glides to. */
	double x, z, per;
	private double toX, toZ, toPer;

	/** It begins around a spot, or where the island ends as close to it as it can. */
	MapView(MapData d, double x, double z) {
		west = landWest = d.west - SHORE;
		north = landNorth = d.north - SHORE;
		east = landEast = d.east + SHORE;
		south = landSouth = d.south + SHORE;
		toX = x;
		toZ = z;
	}

	/** Land was seen up to there (west, north, east, south), maybe beyond what is known of the island. */
	void land(int[] reach) {
		if (reach == null) return; // in large steps: with each of them the ground is painted anew
		if (reach[0] < landWest) landWest = Math.max(Math.floorDiv(reach[0], 64) * 64, west - BEYOND);
		if (reach[1] < landNorth) landNorth = Math.max(Math.floorDiv(reach[1], 64) * 64, north - BEYOND);
		if (reach[2] > landEast) landEast = Math.min(Math.ceilDiv(reach[2], 64) * 64, east + BEYOND);
		if (reach[3] > landSouth) landSouth = Math.min(Math.ceilDiv(reach[3], 64) * 64, south + BEYOND);
	}

	/** The window's size, and how many of the screen's pixels a GUI pixel is. */
	void room(double w, double h, double pixels) {
		if (this.w == w && this.h == h && this.pixels == pixels) return;
		this.w = w;
		this.h = h;
		this.pixels = pixels;
		boolean all = block == far; // all of it was to be seen: it stays so
		// from the farthest all of the island is in the window, unless that is too small for it: a block is never less than a pixel
		double fits = Math.min(w * pixels / (east - west - 2 * SHORE), h * pixels / (south - north - 2 * SHORE));
		far = Math.max(1, (int) fits);
		close = Math.max((int) Math.rint(CLOSEST * pixels), 2 * far);
		block = block == 0 ? Math.max(1, (int) (fits * 1.15)) : all ? far : Math.clamp(block, far, close); // at first rather a little too large than small
		toPer = pixels / block;
		hold();
		rest();
	}

	/** Closer ({@code by} above 1) or farther. (px, py), from the window's middle: what is there stays there. */
	void zoom(double by, double px, double py) {
		int to = Math.clamp(by > 1 ? (int) Math.ceil(block * by - 1e-6) : (int) Math.floor(block * by + 1e-6), far, close);
		if (to == block) return;
		double wx = wx(px), wz = wz(py);
		block = to;
		toPer = pixels / block;
		toX = wx - px * toPer;
		toZ = wz - py * toPer;
		hold();
	}

	/** The map under the hand: it goes along at once. */
	void drag(double dx, double dy) {
		x -= dx * per;
		z -= dy * per;
		toX -= dx * toPer;
		toZ -= dy * toPer;
		hold();
		x = held(x, west, east, landWest, landEast, w, per);
		z = held(z, north, south, landNorth, landSouth, h, per);
	}

	/** Glides to a spot. */
	void to(double x, double z) {
		toX = x;
		toZ = z;
		hold();
	}

	/** Glides to a spot, and closer to it when a block is less than so many GUI pixels. */
	void to(double x, double z, int large) {
		block = Math.max(block, Math.clamp((int) Math.rint(large * pixels), far, close));
		toPer = pixels / block;
		to(x, z);
	}

	/** Where it glides to lies on the island, and on the screen's pixels. */
	private void hold() {
		toX = held(toX, west, east, landWest, landEast, w, toPer);
		toZ = held(toZ, north, south, landNorth, landSouth, h, toPer);
	}

	private double held(double at, double from, double to, double landFrom, double landTo, double window, double per) {
		double seen = window * per; // an island that fits lies in the middle
		return even(seen >= to - from - 2 * SHORE ? (from + to) / 2 : Math.clamp(at, landFrom + seen / 2, landTo - seen / 2), window * pixels / 2, pixels / per);
	}

	/**
	 * The nearest spot at which the blocks lie on the screen's pixels, none of which then looks between two of them: the spot is drawn at {@code middle}, counted
	 * in those pixels, and {@code block} of them are a block.
	 */
	static double even(double at, double middle, double block) {
		return (Math.rint(at * block - middle) + middle) / block;
	}

	/** Glides on by {@code part} of what is left (1: it is there). A spot one zooms in on keeps its place all the while. False: it rests. */
	boolean step(double part) {
		if (rests()) return false;
		x += (toX - x) * part;
		z += (toZ - z) * part;
		per += (toPer - per) * part;
		if (part >= 1 || Math.abs(per / toPer - 1) < 0.002 && Math.hypot(toX - x, toZ - z) < 0.2 * toPer) rest();
		return true;
	}

	private void rest() {
		x = toX;
		z = toZ;
		per = toPer;
	}

	boolean rests() {
		return x == toX && z == toZ && per == toPer;
	}

	/** The piece of ground that is ever to be seen in this window: the whole island and some of what is around it. */
	MapGround.Piece ground(MapGround.Eye eye) {
		double wide = Math.min(w * pixels / far, east - west + 2 * BEYOND) / 2, high = Math.min(h * pixels / far, south - north + 2 * BEYOND) / 2, x = (west + east) / 2, z = (north + south) / 2;
		int x0 = (int) Math.floor(Math.min(landWest, x - wide)) - 1, z0 = (int) Math.floor(Math.min(landNorth, z - high)) - 1; // its outermost blocks are its edge
		return new MapGround.Piece(x0, z0, (int) Math.ceil(Math.max(landEast, x + wide)) + 1 - x0, (int) Math.ceil(Math.max(landSouth, z + high)) + 1 - z0, eye);
	}

	/** Where a spot of the island is in the window, from its middle. */
	double px(double wx) {
		return (wx - x) / per;
	}

	double py(double wz) {
		return (wz - z) / per;
	}

	/** And which spot is where in the window. */
	double wx(double px) {
		return x + px * per;
	}

	double wz(double py) {
		return z + py * per;
	}
}
