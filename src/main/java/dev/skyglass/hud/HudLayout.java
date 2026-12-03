package dev.skyglass.hud;

import dev.skyglass.config.GlassConfig;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Where the HUD elements are. Each element works out its own spot as before (its anchor setting, the boss bars above it, ...) and calls
 * {@link #begin} with that rectangle before drawing; when the player has moved it in the HUD editor, begin moves and scales the drawing so
 * the rectangle lands where the player put it. A moved element is kept as a fraction of the free space on each axis: 0 = against the
 * left / top edge, 1 = against the right / bottom edge, so it stays in place on every screen size and grows away from the edge it sits at.
 * <p>
 * Stacks (2.6, asked for): an element can hang under another one ({@code hudStack} in the config) - put there in the editor (dropped
 * right under it), or on its own the moment the one above grows into it. It then always sits {@link #GAP} below the one above: pushed
 * down when that one grows, pulled up when it shrinks; when the one above is not shown, under the next one above that, else at its own spot.
 */
public final class HudLayout {
	private HudLayout() {
	}

	/** One movable element: its key in the config, its name in the editor and a size for it before it was ever drawn. */
	public record Element(String id, String name, int w, int h) {
	}

	/** Every place of the HUD editor. Extra parts of a build of their own add theirs at start ({@link #add}; 1.59.38). */
	public static volatile List<Element> ELEMENTS = List.of(
			new Element("live-player", "Live player", 76, 116),
			new Element("board", "Scoreboard", 148, 180),
			new Element("commissions", "Commissions", 150, 84),
			new Element("stats", "FPS / Ping / TPS / CPS", 240, 17),
			new Element("hollows_map", "Crystal Hollows map", 116, 126),
			new Element("nav", "Navigation", 150, 20),
			new Element("boss", "Boss bars", 182, 22),
			new Element("bars", "Health, mana, XP", 182, 30),
			new Element("vitality", "Vitality", 74, 14),
			new Element("charges", "Charges", 74, 14),
			new Element("fuel", "Drill fuel", 74, 14),
			new Element("arrows", "Arrows", 74, 14),
			new Element("bait", "Bait", 74, 14),
			new Element("inventory", "Inventory panel", 182, 62),
			new Element("pickup", "Item pickup log", 150, 37),
			new Element("profit", "Profit tracker", 150, 92),
			new Element("powder", "Powder card", 170, 110),
			new Element("chestcount", "Powder chests waiting", 9, 9),
			new Element("end", "Final Destination kills", 132, 51),
			new Element("pet", "Pet", 120, 36),
			new Element("agentpet", "Agent Pet", 56, 56),
			new Element("deploy", "Power orb", 96, 16),
			new Element("farming", "Farming", 140, 61),
			new Element("slayerboss", "Slayer boss", 200, 46),
			new Element("slayersession", "Slayer session", 170, 150),
			new Element("foraging", "Foraging", 150, 72),
			new Element("lasso", "Lasso", 120, 18),
			new Element("bestiary", "Bestiary", 172, 154),
			new Element("crimson-reputation", "Crimson Reputation", 158, 66),
			new Element("route", "Waypoints", 145, 57),
			new Element("crown-avarice", "Crown of Avarice", 154, 65),
			new Element("diana", "Diana", 140, 81),
			new Element("trophies", "Trophy collection", 242, 123),
			new Element("sacks", "Sack value", 150, 112),
			new Element("shards", "Shards", 150, 96),
			new Element("hoppity", "Hoppity's Hunt", 140, 102),
			new Element("fishing", "Sea creatures", 150, 100),
			new Element("bite", "Fishing countdown / bite", 110, 40),
			new Element("today", "Today (todos)", 150, 54),
			new Element("ghosts", "Ghost grinding", 158, 108),
			new Element("safari", "Critter Safari", 160, 150),
			new Element("treetitle", "Tree gift title", 150, 26),
			new Element("breaktimer", "Break timer", 46, 15),
			new Element("worms", "Worms / Scatha", 150, 90),
			new Element("nucleus", "Crystal Nucleus", 160, 110));

	/** A place of an extra part (at start, once per id). */
	public static synchronized void add(Element e) {
		for (Element o : ELEMENTS) if (o.id().equals(e.id())) return;
		List<Element> l = new java.util.ArrayList<>(ELEMENTS);
		l.add(e);
		ELEMENTS = List.copyOf(l);
	}

	public record Box(float x, float y, float w, float h) {
		public boolean contains(double px, double py) {
			return px >= x && py >= y && px < x + w && py < y + h;
		}
	}

	/** Each element's own rectangle (before moving) from the last time it was drawn. */
	private static final Map<String, Box> LAST = new HashMap<>();

	/** Whether the element was drawn within the last {@code ms}. */
	public static boolean shown(String id, long ms) {
		Long t = SEEN.get(id);
		return t != null && System.currentTimeMillis() - t < ms;
	}
	private static final Map<String, Long> SEEN = new HashMap<>();
	/** When each element last looked whether one above grew into it. */
	private static final Map<String, Long> AUTO_AT = new HashMap<>();

	/**
	 * Starts drawing an element whose own spot is x, y, w, h (screen units, its own scale included). Always pair with {@link #end}.
	 */
	public static void begin(GuiGraphicsExtractor g, String id, float x, float y, float w, float h) {
		LAST.put(id, new Box(x, y, w, h));
		long now = System.currentTimeMillis();
		SEEN.put(id, now);
		if (net.minecraft.client.Minecraft.getInstance().gui.screen() == null) gameAt = now;
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hud(id);
		g.pose().pushMatrix();
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		if (GlassConfig.get().hudHideOnTab && mc.gui.screen() == null && mc.options.keyPlayerList.isDown()) {
			g.pose().translate(-100000f, -100000f); // the tab list is open: every other overlay steps aside until the key is let go
			return;
		}
		GlassConfig.HudPos p = GlassConfig.get().hudPos.get(id);
		Box base = p == null ? new Box(x, y, w, h) : place(p, w, h, g.guiWidth(), g.guiHeight());
		if (mc.gui.screen() == null && now - AUTO_AT.getOrDefault(id, 0L) > 250) { // four times a second is enough to notice it
			AUTO_AT.put(id, now);
			autoStack(id, base, g.guiWidth(), g.guiHeight());
		}
		float dy = stacked(id, base, g.guiWidth(), g.guiHeight(), 0).y() - base.y();
		if (p == null) {
			if (dy != 0) g.pose().translate(0, dy);
			return;
		}
		g.pose().translate(base.x(), base.y() + dy);
		g.pose().scale(p.scale, p.scale);
		g.pose().translate(-x, -y);
	}

	public static void end(GuiGraphicsExtractor g) {
		g.pose().popMatrix();
	}

	/** The small gap between stacked elements. */
	static final float GAP = 4;

	/** An element's spot before stacking: where the player put it, else where it drew itself; null before it was ever drawn. */
	private static Box base(String id, float sw, float sh) {
		Box own = LAST.get(id);
		if (own == null) return null;
		GlassConfig.HudPos p = GlassConfig.get().hudPos.get(id);
		return p == null ? own : place(p, own.w(), own.h(), sw, sh);
	}

	/** Shown right now - in play drawn a moment ago; in a menu (the HUD editor) drawn in the last moments of play. */
	private static boolean live(String id) {
		return net.minecraft.client.Minecraft.getInstance().gui.screen() == null ? visible(id) : onScreenInGame(id) || visible(id);
	}

	/** Where an element really is: its spot, or under the shown element it hangs under (GAP below it, kept on the screen). */
	private static Box stacked(String id, Box base, float sw, float sh, int depth) {
		if (depth > 8) return base;
		Map<String, String> stack = GlassConfig.get().hudStack;
		String up = stack.get(id);
		for (int n = 0; up != null && !up.equals(id) && n < 8 && !live(up); n++) up = stack.get(up); // a hidden one: the next one above it
		if (up == null || up.equals(id) || !live(up)) return base;
		Box ub = base(up, sw, sh);
		if (ub == null) return base;
		Box above = stacked(up, ub, sw, sh, depth + 1);
		float y = Math.max(0, Math.min(sh - base.h(), above.y() + above.h() + GAP));
		return new Box(base.x(), y, base.w(), base.h());
	}

	/** Small things that sit over the game on purpose (the crosshair, the hotbar, the top bars): never taken along on their own. */
	private static final java.util.Set<String> FREE = java.util.Set.of("chestcount", "breaktimer", "bite", "lasso", "treetitle", "boss", "bars",
			"nav", "deploy", "stats", "vitality", "charges", "fuel", "arrows", "bait", "inventory", "pickup");

	/** Whether two boxes share a good part of their width (a third of the narrower one). */
	private static boolean sameColumn(Box a, Box b) {
		float overlap = Math.min(a.x() + a.w(), b.x() + b.w()) - Math.max(a.x(), b.x());
		return overlap >= Math.min(a.w(), b.w()) / 3f;
	}

	/** Would hanging {@code id} under {@code up} make a loop (up hangs under id already)? */
	private static boolean loop(String id, String up) {
		Map<String, String> stack = GlassConfig.get().hudStack;
		for (int n = 0; up != null && n < 10; n++, up = stack.get(up)) if (up.equals(id)) return true;
		return false;
	}

	/** In play: a shown element that grew into this one (from above) takes it along from now on. */
	private static void autoStack(String id, Box base, float sw, float sh) {
		Map<String, String> stack = GlassConfig.get().hudStack;
		if (stack.containsKey(id) || FREE.contains(id)) return;
		String best = null;
		float bestY = -1;
		for (Map.Entry<String, Box> e : LAST.entrySet()) {
			String o = e.getKey();
			if (o.equals(id) || !visible(o)) continue;
			Box ob = base(o, sw, sh);
			if (ob == null) continue;
			ob = stacked(o, ob, sw, sh, 0);
			if (!sameColumn(ob, base) || ob.y() >= base.y() || ob.y() + ob.h() <= base.y()) continue; // above it and reaching into it
			if (ob.y() > bestY && !loop(id, o)) {
				bestY = ob.y();
				best = o;
			}
		}
		if (best == null) return;
		stack.put(id, best);
		GlassConfig.save();
	}

	static Box place(GlassConfig.HudPos p, float w, float h, float sw, float sh) {
		float ws = w * p.scale;
		float hs = h * p.scale;
		return new Box(Math.round(p.fx * Math.max(0f, sw - ws)), Math.round(p.fy * Math.max(0f, sh - hs)), ws, hs);
	}

	/** Where this element is on screen right now (moved or not), or null before it was ever drawn. */
	public static Box last(String id) {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		float sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
		Box base = base(id, sw, sh);
		return base == null ? null : stacked(id, base, sw, sh, 0);
	}

	/** Drawn in the last moment (the editor shows the others as outlines). */
	public static boolean visible(String id) {
		Long t = SEEN.get(id);
		return t != null && System.currentTimeMillis() - t < 400;
	}

	/** When the HUD was last drawn over the game itself (no menu open). */
	private static long gameAt;

	/**
	 * Drawn in the last moments of play before a menu opened (2.1): the HUD editor lists only these - the cards stop drawing while a
	 * menu such as the settings is open, so "now" would be nothing.
	 */
	public static boolean onScreenInGame(String id) {
		Long t = SEEN.get(id);
		return t != null && gameAt > 0 && t >= gameAt - 1500;
	}

	/** Where the element is on screen: where the player put it, else its own spot (the last one it was drawn at, or a guess). */
	public static Box shown(Element e, float sw, float sh) {
		Box base = base(e.id(), sw, sh);
		if (base != null) return stacked(e.id(), base, sw, sh, 0);
		GlassConfig.HudPos p = GlassConfig.get().hudPos.get(e.id());
		return p != null ? place(p, e.w(), e.h(), sw, sh) : guess(e, sw, sh);
	}

	/** The usual spot of an element that was not drawn yet in this session. */
	private static Box guess(Element e, float sw, float sh) {
		float w = e.w(), h = e.h();
		return switch (e.id()) {
			case "route" -> new Box(8, 92, w, h);
			case "crimson-reputation" -> new Box(sw - 165, 190, w, h);
			case "bite" -> new Box((sw - w) / 2, (sh - h) / 2, w, h);
			case "end" -> new Box(6, Math.round(sh * 0.36f), w, h);
			case "fishing" -> new Box(6, Math.round(sh * 0.30f), w, h);
			case "pet" -> new Box(sw - 5 - w, sh - h - 7, w, h);
			case "deploy" -> new Box(sw / 2 + 100, sh - 40, w, h);
			case "farming" -> new Box(6, Math.round(sh * 0.36f), w, h);
			case "slayerboss" -> new Box((sw - w) / 2, 26, w, h);
			case "slayersession" -> new Box(6, Math.round(sh * 0.33f), w, h);
			case "foraging" -> new Box(6, Math.round(sh * 0.36f), w, h);
			case "safari" -> new Box(6, Math.round(sh * 0.28f), w, h);
			case "lasso" -> new Box((sw - w) / 2, sh / 2 + 14, w, h);
			case "treetitle" -> new Box((sw - w) / 2, sh / 2 - 58, w, h);
			case "crown-avarice" -> new Box(6, Math.max(26, Math.round(sh * .62f) - h), w, h);
			case "diana" -> new Box(6, Math.round(sh * 0.36f), w, h);
			case "trophies" -> new Box(6, Math.round(sh * 0.55f), w, h);
			case "sacks" -> new Box(6, Math.round(sh * 0.10f), w, h);
			case "shards" -> new Box(6, Math.round(sh * 0.62f) - h - 6, w, h);
			case "board" -> new Box(sw - 6 - w, (sh - h) / 2, w, h);
			case "commissions" -> new Box(6, (sh - h) / 2, w, h);
			case "stats" -> new Box(4, 4, w, h);
			case "hollows_map" -> new Box(4, 26, w, h);
			case "nav" -> new Box((sw - w) / 2, 33, w, h);
			case "boss" -> new Box((sw - w) / 2, 5, w, h);
			case "bars" -> new Box((sw - w) / 2, sh - 25 - h, w, h);
			// beside the hotbar (1.57.3: single cards): right of it vitality, charges and drill fuel from the bottom, left of it arrows / bait
			case "vitality" -> new Box(sw / 2 + 91 + 6, sh - h - 1, w, h);
			case "charges" -> new Box(sw / 2 + 91 + 6, sh - h - 17, w, h);
			case "fuel" -> new Box(sw / 2 + 91 + 6, sh - h - 33, w, h);
			case "arrows", "bait" -> new Box(sw / 2 - 91 - 6 - w, sh - h - 1, w, h);
			case "inventory" -> new Box((sw - w) / 2, sh - 25 - 30 - 22 - h, w, h);
			case "pickup" -> new Box(sw / 2 + 100, sh - 28 - h, w, h);
			case "profit", "powder" -> new Box(6, Math.min(sh * 0.62f, sh - 4 - h), w, h);
			case "chestcount" -> new Box((sw - w) / 2, sh / 2 - 18, w, h);
			default -> new Box((sw - w) / 2, (sh - h) / 2, w, h);
		};
	}

	/** Moves the element so its top-left corner is at x, y (screen units); its size stays. */
	public static void moveTo(Element e, float x, float y, float sw, float sh) {
		Box now = shown(e, sw, sh);
		// 2.6: dropped right under a shown element (within 10 of its foot): it hangs under it from now on, GAP below; else it is free
		Map<String, String> stack = GlassConfig.get().hudStack;
		stack.remove(e.id());
		Box at = new Box(x, y, now.w(), now.h());
		String best = null;
		Box bestBox = null;
		float bestD = 10.5f;
		for (Element o : ELEMENTS) {
			if (o.id().equals(e.id()) || !live(o.id()) || loop(e.id(), o.id())) continue;
			Box ob = shown(o, sw, sh);
			float d = Math.abs(y - (ob.y() + ob.h() + GAP));
			if (d < bestD && sameColumn(ob, at)) {
				bestD = d;
				best = o.id();
				bestBox = ob;
			}
		}
		if (best != null) {
			stack.put(e.id(), best);
			y = bestBox.y() + bestBox.h() + GAP;
		}
		GlassConfig.HudPos p = GlassConfig.get().hudPos.computeIfAbsent(e.id(), k -> new GlassConfig.HudPos());
		float freeX = sw - now.w();
		float freeY = sh - now.h();
		p.fx = freeX <= 0 ? 0f : Math.max(0f, Math.min(1f, x / freeX));
		p.fy = freeY <= 0 ? 0f : Math.max(0f, Math.min(1f, y / freeY));
	}

	/** Changes the element's size by {@code factor}, keeping its middle where it is. */
	public static void rescale(Element e, float scale, float sw, float sh) {
		Box before = shown(e, sw, sh);
		GlassConfig.HudPos p = GlassConfig.get().hudPos.computeIfAbsent(e.id(), k -> new GlassConfig.HudPos());
		float old = p.scale;
		p.scale = Math.max(0.5f, Math.min(2f, Math.round(scale * 20f) / 20f));
		float w = before.w() / old * p.scale;
		float h = before.h() / old * p.scale;
		float cx = before.x() + before.w() / 2f;
		float cy = before.y() + before.h() / 2f;
		float freeX = sw - w;
		float freeY = sh - h;
		p.fx = freeX <= 0 ? 0f : Math.max(0f, Math.min(1f, (cx - w / 2f) / freeX));
		p.fy = freeY <= 0 ? 0f : Math.max(0f, Math.min(1f, (cy - h / 2f) / freeY));
	}

	/** Back to the element's spot in the default layout (or its own spot when the default layout does not move it). */
	public static void reset(Element e) {
		GlassConfig.get().hudStack.remove(e.id());
		GlassConfig.HudPos d = GlassConfig.defaultHudPos().get(e.id());
		if (d == null) GlassConfig.get().hudPos.remove(e.id());
		else GlassConfig.get().hudPos.put(e.id(), d);
	}

	public static float scale(Element e) {
		GlassConfig.HudPos p = GlassConfig.get().hudPos.get(e.id());
		return p == null ? 1f : p.scale;
	}
}
