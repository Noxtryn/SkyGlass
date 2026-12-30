package dev.skyglass.settings;

import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The HUD in small (28.12.2026): the cards that were on screen when the settings opened, each where it stands. On the HUD's page a click on one leads to its
 * settings; {@link #SWITCH} says which those are.
 */
final class HudPicture {
	private HudPicture() {
	}

	/** Which switch belongs to a card of the HUD, by its title in the settings. */
	static final Map<String, String> SWITCH = Map.ofEntries(Map.entry("live-player", "Live player HUD"), Map.entry("board", "Glass scoreboard"), Map.entry("commissions", "Commission HUD"),
			Map.entry("shaft_pity", "Mineshaft Pity HUD"), Map.entry("stats", "FPS · Ping · TPS · CPS"), Map.entry("hollows_map", "Map"), Map.entry("nav", "Navigation target capsule"),
			Map.entry("boss", "Boss bars and event banner"), Map.entry("bars", "Health, mana and XP bars"), Map.entry("vitality", "Cards beside the hotbar"), Map.entry("charges", "Cards beside the hotbar"),
			Map.entry("fuel", "Cards beside the hotbar"), Map.entry("arrows", "Cards beside the hotbar"), Map.entry("bait", "Cards beside the hotbar"), Map.entry("inventory", "Inventory panel (27 slots)"),
			Map.entry("pickup", "Item pickup log"), Map.entry("powder", "Powder card: powder per hour and chest drops"), Map.entry("chestcount", "How many wait, over the crosshair"), Map.entry("end", "Counter card"),
			Map.entry("now playing", "Now playing (Spotify)"), Map.entry("pet", "Pet tile with level ring"), Map.entry("agentpet", "Agent Pet"), Map.entry("deploy", "Power orb card"), Map.entry("farming", "Farming card"), Map.entry("milestone", "Crop milestone"),
			Map.entry("pests", "Pests"), Map.entry("contest", "Jacob's contest"), Map.entry("weight", "Farming weight and rank"), Map.entry("visitors", "Visitors"), Map.entry("composter", "Composter"),
			Map.entry("slayerboss", "Boss card: health, hits, time left"), Map.entry("slayersession", "Slayer session card"), Map.entry("foraging", "Foraging card"), Map.entry("lasso", "Lasso progress under the crosshair"),
			Map.entry("bestiary", "Bestiary HUD"), Map.entry("crimson-reputation", "Crimson Reputation HUD"), Map.entry("route", "Route progress HUD"), Map.entry("ghost", "Race your best run"),
			Map.entry("crown-avarice", "Crown of Avarice HUD"), Map.entry("diana", "Diana card and rare mob titles"), Map.entry("trophies", "Trophy collection card"), Map.entry("sacks", "Sack value card on the HUD"),
			Map.entry("shards", "Shards card"), Map.entry("hoppity", "Eggs card"), Map.entry("fishing", "Sea creature card"), Map.entry("bite", "Bite and its countdown as a title"), Map.entry("beach", "Bounces and treats"),
			Map.entry("today", "\"Today\" card: the next three todos"), Map.entry("ghosts", "Ghost card"), Map.entry("money", "Mining money card"), Map.entry("safari", "Safari card"),
			Map.entry("treetitle", "Tree gift title: your share of the tree"), Map.entry("breaktimer", "Break timer with ping offset"), Map.entry("bosstimer", "Fire Freeze timer"),
			Map.entry("worms", "Card: worms, Scathas, next spawn"), Map.entry("nucleus", "Card with the five crystals"), Map.entry("kings", "King Talisman: Kings spoken to, the next new one"), Map.entry("minimap", "Minimap"));

	/** What the picture shows before the game has shown a HUD (the title screen). */
	private static final List<String> USUAL = List.of("board", "stats", "bars", "pet", "commissions", "pickup");

	/** A card of the HUD with its settings; null where this edition has none. */
	record Card(HudLayout.Element element, Opt opt) {
		int color() {
			App a = opt == null ? null : Catalog.appOf(opt.owner());
			return a == null ? Ui.accent() : a.color & 0xFFFFFF;
		}
	}

	/** The switch of a card. */
	static Opt opt(String id) {
		String title = SWITCH.get(id);
		if (title != null) for (Opt o : Catalog.all()) if (title.equals(o.title) && !o.locked()) return o;
		return null;
	}

	/** The cards that are on screen now; asked once, when the settings open. */
	static List<Card> cards() {
		List<Card> out = new ArrayList<>();
		for (HudLayout.Element e : HudLayout.ELEMENTS) if (HudLayout.onScreenInGame(e.id()) || e.previewWhenIdle()) out.add(new Card(e, opt(e.id())));
		if (out.isEmpty()) for (HudLayout.Element e : HudLayout.ELEMENTS) if (USUAL.contains(e.id())) out.add(new Card(e, opt(e.id())));
		return out;
	}

	/** Where a card stands in a picture of the screen: x, y, width, height. */
	static float[] at(Card c, int x, int y, int w, int h, int sw, int sh) {
		HudLayout.Box b = HudLayout.shown(c.element, sw, sh);
		float x0 = Math.max(0, Math.min(1, b.x() / sw)), y0 = Math.max(0, Math.min(1, b.y() / sh)), x1 = Math.max(x0, Math.min(1, (b.x() + b.w()) / sw)), y1 = Math.max(y0, Math.min(1, (b.y() + b.h()) / sh));
		return new float[] {x + w * x0, y + h * y0, Math.max(5, w * (x1 - x0)), Math.max(4, h * (y1 - y0))};
	}

	/** Sky, field and the cards; {@code hot} is lit. In a batch. */
	static void draw(GuiGraphicsExtractor g, List<Card> cards, int x, int y, int w, int h, float r, int sw, int sh, Card hot, float a) {
		Glass.asIs(g, () -> paint(g, cards, x, y, w, h, r, sw, sh, hot, a)); // the HUD is dark in the light mode, too
	}

	private static void paint(GuiGraphicsExtractor g, List<Card> cards, int x, int y, int w, int h, float r, int sw, int sh, Card hot, float a) {
		int sky = Ui.fade(0xFF5E93CF, a), low = Ui.fade(0xFFA9CBE8, a), field = Ui.fade(0xFF7C8C3C, a), near = Ui.fade(0xFF3B4722, a);
		float mid = y + h * 0.5f;
		Glass.shape(g, x, y, w, h, r, (px, py) -> py < mid ? Glass.lerp(sky, low, (py - y) / (mid - y)) : Glass.lerp(field, near, (py - mid) / (y + h - mid)), 0.499f, 0.501f);
		for (Card c : cards) if (c != hot) card(g, c, at(c, x + 2, y + 2, w - 4, h - 4, sw, sh), false, a);
		if (hot != null) card(g, hot, at(hot, x + 2, y + 2, w - 4, h - 4, sw, sh), true, a);
		int slot = Ui.fade(0x9014161C, a);
		float s = Math.max(4, w * 0.024f), bar = s * 9 + 8;
		for (int i = 0; i < 9; i++) Glass.shape(g, x + (w - bar) / 2 + i * (s + 1), y + h - s - 3, s, s, 1, (px, py) -> slot);
	}

	private static void card(GuiGraphicsExtractor g, Card c, float[] b, boolean hot, float a) {
		int rgb = c.color(), ground = Ui.fade(hot ? 0xF22A2F3A : 0xD8181B22, a), head = Ui.fade(0xFF000000 | rgb, a), line = Ui.fade(0x8CFFFFFF, a), end = Ui.fade(0xD0FFFFFF, a), rim = Ui.fade(Theme.classic() ? 0xFFFFFFFF : 0xFF000000 | Glass.lighten(rgb, 0.4f), a);
		float x = b[0], y = b[1], w = b[2], h = b[3], r = Math.min(3, Math.min(w, h) / 3);
		Glass.shape(g, x, y, w, h, r, (px, py) -> ground);
		if (hot) Glass.stroke(g, x - 1, y - 1, w + 2, h + 2, r + 1, 1f, (px, py) -> rim);
		if (h < 9 || w < 14) {
			Glass.shape(g, x + 2, y + h / 2 - 0.8f, Math.max(1, (w - 4) * 0.7f), 1.6f, 0.8f, (px, py) -> head);
			return;
		}
		Glass.shape(g, x + 3, y + 3, w * 0.45f, 2, 1, (px, py) -> head);
		int i = 0;
		for (float ly = y + 8; ly < y + h - 2; ly += 4, i++) {
			Glass.shape(g, x + 3, ly, w * (0.32f + 0.1f * (i % 3)), 1.2f, 0.6f, (px, py) -> line);
			if (w > 24) Glass.shape(g, x + w - 9, ly, 6, 1.2f, 0.6f, (px, py) -> end);
		}
	}
}
