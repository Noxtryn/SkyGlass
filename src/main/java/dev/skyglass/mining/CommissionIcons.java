package dev.skyglass.mining;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * The icon of a commission (2.1; drawn anew 28.12.2026, asked for: as modern as the menu's symbols - round lines, a quiet second layer, a cut of its own for each gemstone): SkyGlass's own drawings, sharp at any GUI scale - Mithril and Titanium as their ore, a Golden Goblin
 * as a golden goblin, each gemstone in its colour, an icon for every commission of the Dwarven Mines, the Crystal Hollows and the Glacite
 * Tunnels (events too). One sheet, {@code textures/gui/commissions.png}, made from {@code tools/icons/duo.py}: 8 columns of 128
 * pixels, drawn smooth ({@code blur} in its .mcmeta).
 */
public final class CommissionIcons {
	private CommissionIcons() {
	}

	private static final Identifier SHEET = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/commissions.png");
	private static final int CELL = 128, COLS = 8, SHEET_W = 1024, SHEET_H = 640;

	// the cells of the sheet, in the order of tools/icons/duo.py
	private static final int MITHRIL = 0, TITANIUM = 1, GOLDEN_GOBLIN = 2, GOBLIN = 3, GLACITE_WALKER = 4, STAR_SENTRY = 5, TREASURE = 6,
			GHAST = 7, RAFFLE = 8, RAID = 9, POWDER = 10, HARD_STONE = 11, RUBY = 12, AMBER = 13, SAPPHIRE = 14, JADE = 15, AMETHYST = 16,
			TOPAZ = 17, ONYX = 18, AQUAMARINE = 19, CITRINE = 20, PERIDOT = 21, GLACITE = 22, UMBER = 23, TUNGSTEN = 24, CHEST = 25,
			AUTOMATON = 26, TREASURITE = 27, YOG = 28, THYST = 29, SLUDGE = 30, CORLEONE = 31, CRYSTAL = 32, MINESHAFT = 33, CORPSE = 34,
			SCRAP = 35, SLAYER = 36, WORM = 37, PICKAXE = 38;

	/** The colour of each drawing, in the same order: a commission's line on the card has it. */
	private static final int[] COLORS = {0x2FBF97, 0xB8C0CC, 0xF0B030, 0x5FC85F, 0x6CC0F0, 0xFFB638, 0xC88A4A, 0xC9D0DC, 0xFF9F3F, 0xF0554E, 0x2FBF8A, 0x8C93A0, 0xE8404E, 0xFF9A3A, 0x4AA0FF, 0x4CC86A, 0xA868F0,
			0xF8D028, 0x8A8EA0, 0x3FC8E0, 0xD99A4A, 0x8CC83C, 0x8CD0F8, 0xB0683C, 0x8A919C, 0xB8743C, 0x9AA4B4, 0xF5B020, 0xFF6A30, 0x9A60E0, 0x6CC840, 0xD04048, 0xD090F0, 0xF0A840, 0xC8C4B0, 0xB87048, 0xE84848,
			0xE87060, 0x5A90E0};

	private static final Map<String, Integer> CACHE = new HashMap<>();

	/** First match wins: a lower-case part of the commission's name, then its cell. */
	private static int pick(String name) {
		String n = name.toLowerCase(Locale.ROOT);
		// events and slayers first: their names hold other words ("Goblin Raid", "2x Mithril Powder")
		if (n.contains("golden goblin")) return GOLDEN_GOBLIN;
		if (n.contains("raid")) return RAID;
		if (n.contains("raffle") || n.contains("lucky")) return RAFFLE;
		if (n.contains("powder ghast")) return GHAST;
		if (n.contains("2x") || n.contains("powder")) return POWDER;
		if (n.contains("goblin")) return GOBLIN;
		if (n.contains("glacite walker") || n.contains("ice walker")) return GLACITE_WALKER;
		if (n.contains("star sentry") || n.contains("first event")) return STAR_SENTRY;
		if (n.contains("treasure hoarder")) return TREASURE;
		if (n.contains("automaton")) return AUTOMATON;
		if (n.contains("treasurite")) return TREASURITE;
		if (n.contains("yog")) return YOG;
		if (n.contains("thyst")) return THYST;
		if (n.contains("sludge")) return SLUDGE;
		if (n.contains("corleone")) return CORLEONE;
		if (n.contains("crystal hunter")) return CRYSTAL;
		if (n.contains("worm") || n.contains("scatha")) return WORM;
		// the Glacite Tunnels and mineshafts
		if (n.contains("mineshaft")) return MINESHAFT;
		if (n.contains("corpse")) return CORPSE;
		if (n.contains("scrap")) return SCRAP;
		if (n.contains("glacite")) return GLACITE;
		if (n.contains("umber")) return UMBER;
		if (n.contains("tungsten")) return TUNGSTEN;
		// the gemstones
		if (n.contains("ruby")) return RUBY;
		if (n.contains("amber")) return AMBER;
		if (n.contains("sapphire")) return SAPPHIRE;
		if (n.contains("jade")) return JADE;
		if (n.contains("amethyst")) return AMETHYST;
		if (n.contains("topaz")) return TOPAZ;
		if (n.contains("onyx")) return ONYX;
		if (n.contains("aquamarine")) return AQUAMARINE;
		if (n.contains("citrine")) return CITRINE;
		if (n.contains("peridot")) return PERIDOT;
		// the Dwarven Mines and the Crystal Hollows
		if (n.contains("mithril")) return MITHRIL;
		if (n.contains("titanium")) return TITANIUM;
		if (n.contains("hard stone") || n.contains("hardstone")) return HARD_STONE;
		if (n.contains("chest") || n.contains("treasure")) return CHEST;
		if (n.contains("slayer") || n.contains("maniac") || n.contains("puncher")) return SLAYER;
		return PICKAXE;
	}

	/** The cell of a commission's icon (worked out once per name). */
	public static int cell(String commission) {
		return CACHE.computeIfAbsent(commission, CommissionIcons::pick);
	}

	public static int color(String commission) {
		return COLORS[cell(commission)];
	}

	/** Draws the commission's icon, {@code size} GUI pixels square, at (x, y). */
	public static void draw(GuiGraphicsExtractor g, String commission, int x, int y, int size, int argb) {
		int c = cell(commission);
		int u = (c % COLS) * CELL, v = (c / COLS) * CELL;
		g.blit(RenderPipelines.GUI_TEXTURED, SHEET, x, y, u, v, size, size, CELL, CELL, SHEET_W, SHEET_H, argb);
	}
}
