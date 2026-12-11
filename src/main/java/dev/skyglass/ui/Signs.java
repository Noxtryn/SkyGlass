package dev.skyglass.ui;

import dev.skyglass.gui.SheetBatch;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * The small white symbols of the scoreboard and the HUD's cards (7.12.2026, asked for: clearer, with more colours and structure): one for every
 * category and every kind of line, painted in the colour of its line. One sheet, drawn by {@code tools/icons/signs.html}.
 */
public final class Signs {
	private Signs() {
	}

	private static final SheetBatch.Builder BATCH = new SheetBatch.Builder(Identifier.fromNamespaceAndPath("skyglass", "textures/gui/signs.png"));
	private static final int COLS = 8, ROWS = 8;

	/** The cells of the sheet, in the order of tools/icons/signs.html. */
	public static final int NONE = -1, COIN = 0, BANK = 1, BITS = 2, GEM = 3, INGOT = 4, SPARKLE = 5, STAR = 6, FLAME = 7, POWDER = 8, UP = 9, PICKAXE = 10, HEART = 11, SNOW = 12,
			BELL = 13, DOOR = 14, SKULL = 15, GEAR = 16, SWORD = 17, CLOCK = 18, CHART = 19, SPROUT = 20, PERSON = 21, BUG = 22, DROP = 23, TROPHY = 24, TREE = 25, FISH = 26, COOKIE = 27,
			ARROW = 28, BOLT = 29, PEOPLE = 30, POTION = 31, CROWN = 32, CHECK = 33, CALENDAR = 34, PORTAL = 35, EYE = 36, SPIDER = 37, VOLCANO = 38, HOME = 39, ANVIL = 40, PIN = 41,
			SUN = 42, MOON = 43, INFO = 44, WHEAT = 45, PAW = 46, SHIELD = 47, DOT = 48, FLAG = 49, GHOST = 50, CHEST = 51, KEY = 52, BAG = 53, HOOK = 54, AXE = 55, TARGET = 56, EGG = 57,
			SHOVEL = 58, SHARD = 59, CHAIN = 60, MEDAL = 61, HOURGLASS = 62, WARP = 63;

	public static void begin() {
		BATCH.clear();
	}

	/** One symbol, {@code size} GUI pixels square. All from {@link #begin} to {@link #end} are one element for the game. */
	public static void draw(int sign, float x, float y, float size, int argb) {
		if (sign < 0) return;
		float u = sign % COLS / (float) COLS, v = sign / COLS / (float) ROWS;
		BATCH.add(x, y, size, size, u, v, u + 1f / COLS, v + 1f / ROWS, argb);
	}

	public static void end(GuiGraphicsExtractor g) {
		BATCH.submit(g);
	}
}
