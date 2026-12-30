package dev.skyglass.inventory;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.data.Prices;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.ItemPictures;
import dev.skyglass.planner.ForgeData;
import dev.skyglass.planner.Stock;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * One item's recipe, drawn into any box (1.52/1.53): how it is made (forge with its time, crafting table, bought from an NPC), what it
 * needs with how many you have (sacks, storage, inventory - green when enough, "You can make N now"), and what it is used in. A click
 * on an ingredient or a use goes there, "‹" back. Used beside menus ({@link RecipePanel}) and in the item list ({@link ItemBrowserScreen}).
 * The data is the NotEnoughUpdates-REPO's (MIT, via ForgeData).
 */
public final class RecipeView {
	private static final int ROW = 18, PAD = 8;
	/** The picture for coins, made on first use (no ItemStack while the mod starts: the game is not ready then). */
	private static ItemStack coin;
	/** What uses an item: input id -> the items whose recipe needs it (built once, on first use, for every view). */
	private static Map<String, List<String>> usedIn;

	private String id;
	private boolean usesFirst;
	private final ArrayDeque<String> back = new ArrayDeque<>();
	private float scroll;
	// the last frame's layout, for the clicks
	private int px, py, pw, ph, listTop, listBottom;
	private boolean closeButton;
	private final List<String> rowIds = new ArrayList<>();
	private final List<Integer> rowY = new ArrayList<>();
	/** (1.57.1) Whether each drawn row is an ingredient (NEEDS), and where the mouse was in the last frame: for the "@gfs" key. */
	private final List<Boolean> rowNeed = new ArrayList<>();
	private int lastMx = Integer.MIN_VALUE, lastMy = Integer.MIN_VALUE;
	// the rows as last made, again only when the item, the order or what you have changes (1.56.29: every frame - an array and a
	// formatted number per ingredient)
	private String rowsFor;
	private boolean rowsUses;
	private int rowsStock;
	private List<String[]> rows = List.of();
	private String can = "";
	/** "Have: sacks 1,240 · backpack 3: 64" - where the shown item lies ("" when you have none that SkyGlass sees). */
	private String where = "";

	public String id() {
		return id;
	}

	/** Shows an item (its recipe first, or what it is used in first); the way back starts again. */
	public void show(String item, boolean uses) {
		back.clear();
		go(item, uses);
	}

	private void go(String item, boolean uses) {
		id = item;
		usesFirst = uses;
		scroll = 0;
	}

	public static List<String> uses(String item) {
		if (usedIn == null) {
			Map<String, List<String>> m = new HashMap<>();
			for (String t : ForgeData.targets()) {
				ForgeData.Recipe r = ForgeData.recipe(t);
				if (r != null) for (ForgeData.Ing i : r.inputs()) if (!ForgeData.COINS.equals(i.id())) m.computeIfAbsent(i.id(), k -> new ArrayList<>()).add(t);
			}
			for (List<String> l : m.values()) l.sort((a, b) -> ForgeData.name(a).compareToIgnoreCase(ForgeData.name(b)));
			usedIn = m;
		}
		return usedIn.getOrDefault(item, List.of());
	}

	static String time(long secs) {
		if (secs >= 3600) return secs / 3600 + "h" + (secs % 3600 >= 60 ? " " + secs % 3600 / 60 + "m" : "");
		if (secs >= 60) return secs / 60 + "m";
		return secs + "s";
	}

	static ItemStack icon(String item) {
		if (coin == null) coin = new ItemStack(Items.GOLD_NUGGET);
		if (ForgeData.COINS.equals(item)) return coin;
		ItemStack s = Icons.of(item);
		return s != null ? s : coin;
	}

	/** How the item is made, in a few words ("Forge · 2h 30m · makes 4"). */
	static String verb(ForgeData.Recipe r) {
		String v = r == null ? "Raw material" : r.forge() ? "Forge · " + time(r.seconds()) : r.npc() ? "Bought from an NPC" : "Crafting table";
		return r != null && r.count() > 1 ? v + " · makes " + r.count() : v;
	}

	// ------------------------------------------------------------------------------------------------ drawing

	/** Draws into the box; {@code pane}: with its own glass card, {@code closable}: with an × that {@link #click} answers with CLOSE. */
	public void draw(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, int mx, int my, boolean pane, boolean closable) {
		px = x;
		py = y;
		pw = w;
		ph = h;
		closeButton = closable;
		lastMx = mx;
		lastMy = my;
		if (id == null) return;
		ForgeData.Recipe r = ForgeData.recipe(id);
		rowIds.clear();
		rowY.clear();
		rowNeed.clear();
		int stock = Stock.version();
		if (!id.equals(rowsFor) || usesFirst != rowsUses || stock != rowsStock) {
			rowsFor = id;
			rowsUses = usesFirst;
			rowsStock = stock;
			build(r);
		}
		List<String[]> rows = this.rows;
		String can = this.can;
		listTop = y + 40 + (can.isEmpty() ? 0 : 10) + (where.isEmpty() ? 0 : 10);
		listBottom = y + h - 6;
		float max = Math.max(0, rows.size() * ROW - (listBottom - listTop));
		scroll = Math.max(0, Math.min(max, scroll));
		if (pane) {
			Glass.begin();
			try {
				GlassKit.sheet(g, x, y, w, h, Math.max(6, Math.min(12, GlassConfig.get().cornerRadius + 4)));
			} finally {
				Glass.end(g);
			}
		}
		// the head: back, the item, how it is made
		if (!back.isEmpty()) g.text(font, Texts.fit(font, "‹ " + ForgeData.name(back.peek()), w - 2 * PAD - 10), x + PAD, y + 5, 0xFF000000 | Glass.lighten(Ui.accent(), 0.2f), false);
		if (closable) g.text(font, "×", x + w - PAD - font.width("×"), y + 5, GlassKit.SHEET_NOTE, false);
		ItemPictures.item(g, icon(id), x + PAD - 1, y + 17);
		g.text(font, Texts.fit(font, ForgeData.name(id), w - 28 - PAD), x + 26, y + 17, Ui.LABEL, false);
		g.text(font, Texts.fit(font, verb(r), w - 28 - PAD), x + 26, y + 27, GlassKit.SHEET_NOTE, false);
		if (!can.isEmpty()) g.text(font, Texts.fit(font, can, w - 28 - PAD), x + 26, y + 37, 0xFF000000 | Texts.bright(Ui.GREEN), false); // everything there
		// where it lies (1.58): sacks, inventory, each storage page that holds it
		if (!where.isEmpty()) g.text(font, Texts.fit(font, where, w - 28 - PAD), x + 26, y + (can.isEmpty() ? 37 : 47), GlassKit.SHEET_NOTE, false);
		g.enableScissor(x, listTop, x + w, listBottom);
		try {
			int base = listTop - Math.round(scroll);
			Glass.begin();
			try {
				for (int i = 0; i < rows.size(); i++) {
					int ry = base + i * ROW;
					if (rows.get(i)[0] != null && mx >= x + 4 && mx < x + w - 4 && my >= Math.max(ry, listTop) && my < Math.min(ry + ROW, listBottom))
						Glass.round(g, x + 4, ry, w - 8, ROW, Ui.R_HOVER, Ui.HOVER);
					if (i + 1 < rows.size() && rows.get(i)[0] != null && rows.get(i + 1)[0] != null) Controls.separator(g, x + 26, x + w - PAD, ry + ROW, 1f);
				}
			} finally {
				Glass.end(g);
			}
			for (int i = 0; i < rows.size(); i++) {
				String[] row = rows.get(i);
				int ry = base + i * ROW;
				if (ry + ROW < listTop || ry > listBottom) continue;
				if (row[0] == null) { // a heading
					g.text(font, row[1], x + PAD, ry + 6, GlassKit.SHEET_NOTE, false);
					continue;
				}
				rowIds.add(row[0]);
				rowY.add(ry);
				rowNeed.add(row.length > 4); // an ingredient row (see build)
				ItemPictures.item(g, icon(row[0]), x + PAD - 1, ry + 1);
				int rw = row[2].isEmpty() ? 0 : font.width(row[2]);
				g.text(font, Texts.fit(font, row[1], w - 26 - PAD - rw - 6), x + 26, ry + 5, Ui.LABEL, false);
				if (rw > 0) g.text(font, row[2], x + w - PAD - rw, ry + 5, row[3].equals("+") ? 0xFF000000 | Texts.bright(Ui.GREEN) : GlassKit.SHEET_NOTE, false); // green: enough
			}
			if (rows.isEmpty()) g.text(font, "Not made and not used in anything.", x + PAD, listTop + 4, GlassKit.SHEET_NOTE, false);
		} finally {
			g.disableScissor();
		}
	}

	/** The rows: what it needs with how many you have, then what it is used in (or the other way round), and the "You can make" line. */
	private void build(ForgeData.Recipe r) {
		List<String[]> out = new ArrayList<>(); // id, label, right, "+" when you have enough; a null id is a heading
		List<String[]> needs = new ArrayList<>(), uses = new ArrayList<>();
		long times = Long.MAX_VALUE;
		if (r != null) for (ForgeData.Ing i : r.inputs()) {
			if (ForgeData.COINS.equals(i.id())) {
				needs.add(new String[] {i.id(), "Coins", Prices.fmt(i.amount()), ""});
				continue;
			}
			long have = Stock.seen(i.id());
			times = Math.min(times, have / i.amount());
			// the fifth field marks an ingredient (1.57.1): the "@gfs" key fetches the one under the mouse from the sacks
			needs.add(new String[] {i.id(), ForgeData.name(i.id()), String.format(Locale.ROOT, "%,d/%,d", have, i.amount()), have >= i.amount() ? "+" : "", "need"});
		}
		String lies = Stock.where(id);
		where = lies.isEmpty() ? "" : "Have: " + lies;
		can = r != null && !r.npc() && times != Long.MAX_VALUE && times > 0 ? "You can make " + String.format(Locale.ROOT, "%,d", times * r.count()) + " now" : "";
		for (String u : uses(id)) {
			ForgeData.Recipe ur = ForgeData.recipe(u);
			uses.add(new String[] {u, ForgeData.name(u), ur == null ? "" : ur.forge() ? "Forge" : ur.npc() ? "NPC" : "Craft", ""});
		}
		if (usesFirst) {
			section(out, "USED IN (" + uses.size() + ")", uses);
			section(out, "NEEDS", needs);
		} else {
			section(out, "NEEDS", needs);
			section(out, "USED IN (" + uses.size() + ")", uses);
		}
		rows = out;
	}

	private static void section(List<String[]> rows, String head, List<String[]> items) {
		if (items.isEmpty()) return;
		rows.add(new String[] {null, head, "", ""});
		rows.addAll(items);
	}

	// ------------------------------------------------------------------------------------------------ input

	/** What a click did: nothing here, used here, or the × (close). */
	public enum Click {
		OUTSIDE, USED, CLOSE
	}

	public Click click(double x, double y) {
		if (x < px || y < py || x >= px + pw || y >= py + ph) return Click.OUTSIDE;
		if (y < py + 15) { // the head: back on the left, close on the right
			if (closeButton && x >= px + pw - PAD - 10) return Click.CLOSE;
			if (!back.isEmpty()) go(back.pop(), false);
			return Click.USED;
		}
		for (int i = 0; i < rowIds.size(); i++) {
			int ry = rowY.get(i);
			String target = rowIds.get(i);
			if (y >= Math.max(ry, listTop) && y < Math.min(ry + ROW, listBottom) && !target.equals(id) && !ForgeData.COINS.equals(target)) {
				back.push(id);
				go(target, false);
				return Click.USED;
			}
		}
		return Click.USED; // the view takes every click inside it: nothing behind it gets one
	}

	/**
	 * (1.57.1) The ingredient row under the mouse as it was last drawn, with how many one craft of the shown item needs of it (an
	 * ingredient in several places of the recipe counts once with their sum); null when the mouse is on no ingredient. For the "@gfs" key.
	 */
	public ForgeData.Ing hoveredNeed() {
		if (id == null) return null;
		for (int i = 0; i < rowIds.size(); i++) {
			if (!rowNeed.get(i)) continue;
			int ry = rowY.get(i);
			if (lastMx < px + 4 || lastMx >= px + pw - 4 || lastMy < Math.max(ry, listTop) || lastMy >= Math.min(ry + ROW, listBottom)) continue;
			String ing = rowIds.get(i);
			ForgeData.Recipe r = ForgeData.recipe(id);
			if (r == null || ForgeData.COINS.equals(ing)) return null;
			long need = 0;
			for (ForgeData.Ing x : r.inputs()) if (x.id().equals(ing)) need += x.amount();
			return need > 0 ? new ForgeData.Ing(ing, need) : null;
		}
		return null;
	}

	public boolean scrolled(double x, double y, double amount) {
		if (x < px || y < py || x >= px + pw || y >= py + ph) return false;
		scroll -= (float) amount * ROW * 1.5f;
		return true;
	}
}
