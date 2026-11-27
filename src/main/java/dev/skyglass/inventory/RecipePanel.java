package dev.skyglass.inventory;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.data.Prices;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.planner.ForgeData;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Recipes (1.52): R over an item in any menu shows beside the menu - as big as the menu - how it is made (forge with its time, crafting
 * table, or bought from an NPC) and what it needs; U shows what it is used in. A click on an ingredient or a use opens that one, "‹"
 * goes back, Esc closes the panel (a second Esc closes the menu). The data is the NotEnoughUpdates-REPO's (MIT, via ForgeData).
 */
public final class RecipePanel {
	private RecipePanel() {
	}

	private static final int ROW = 18, PAD = 8;
	/** The picture for coins, made on first use (no ItemStack while the mod starts: the game is not ready then). */
	private static ItemStack coin;

	/** The panel's screen and item; null when closed. */
	private static Screen owner;
	private static String id;
	private static final ArrayDeque<String> BACK = new ArrayDeque<>();
	private static float scroll;
	/** What uses an item: input id -> the items whose recipe needs it (built once, on first use). */
	private static Map<String, List<String>> usedIn;
	// the last frame's layout, for the clicks
	private static int px, py, pw, ph, listTop, listBottom;
	private static final List<String> ROW_IDS = new ArrayList<>();
	private static final List<Integer> ROW_Y = new ArrayList<>();

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?>)) return;
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, pt) -> {
				if (s == owner && id != null) draw(g, mc.font, s, mx, my);
			});
			ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> s != owner || id == null || !click(e.x(), e.y()));
			ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, sx, sy) -> s != owner || id == null || !scrolled(mx, my, sy));
			ScreenKeyboardEvents.allowKeyPress(screen).register((s, e) -> { // Esc closes the panel first, the menu only with the next one
				if (s != owner || id == null || e.key() != com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) return true;
				close();
				return false;
			});
			ScreenEvents.remove(screen).register(s -> {
				if (s == owner) close();
			});
		});
	}

	/** A key in a menu over a slot: R (recipe) or U (uses) opens the panel for that item. True when it was one of them. */
	public static boolean key(Screen screen, int key, Slot hovered) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.recipeView || hovered == null || !hovered.hasItem() || dev.skyglass.overlay.OverlayManager.get(screen) != null) return false;
		Integer recipeKey = cfg.keybinds.get("@recipe"), usesKey = cfg.keybinds.get("@uses");
		boolean recipe = recipeKey != null && key == recipeKey, uses = usesKey != null && key == usesKey;
		if (!recipe && !uses) return false;
		String item = SbKey.idOf(hovered.getItem());
		if (item.isEmpty() || !ForgeData.known(item)) return false;
		owner = screen;
		BACK.clear();
		open(item, uses);
		return true;
	}

	private static boolean usesFirst;

	private static void open(String item, boolean uses) {
		id = item;
		usesFirst = uses;
		scroll = 0;
	}

	private static void close() {
		owner = null;
		id = null;
		BACK.clear();
	}

	private static List<String> uses(String item) {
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

	private static String time(long secs) {
		if (secs >= 3600) return secs / 3600 + "h" + (secs % 3600 >= 60 ? " " + secs % 3600 / 60 + "m" : "");
		if (secs >= 60) return secs / 60 + "m";
		return secs + "s";
	}

	private static ItemStack icon(String item) {
		if (coin == null) coin = new ItemStack(Items.GOLD_NUGGET);
		if (ForgeData.COINS.equals(item)) return coin;
		ItemStack s = Icons.of(item);
		return s != null ? s : coin;
	}

	// ------------------------------------------------------------------------------------------------ drawing

	private static void draw(GuiGraphicsExtractor g, Font font, Screen s, int mx, int my) {
		int[] box = s instanceof GlassContainers.Access a ? a.skyglass$box() : new int[] {(s.width - 176) / 2, (s.height - 166) / 2, 176, 166};
		pw = box[2];
		ph = Math.max(150, box[3]);
		px = box[0] + box[2] + 8;
		py = box[1];
		if (px + pw > s.width - 4) px = Math.max(4, box[0] - 8 - pw); // no room on the right: on the left
		ForgeData.Recipe r = ForgeData.recipe(id);
		List<String> used = uses(id);
		String verb = r == null ? "Raw material" : r.forge() ? "Forge · " + time(r.seconds()) : r.npc() ? "Bought from an NPC" : "Crafting table";
		if (r != null && r.count() > 1) verb += " · makes " + r.count();
		// the rows: what it needs - with how many you have (sacks, inventory, storage) - then what it is used in (or the other way round after U)
		ROW_IDS.clear();
		ROW_Y.clear();
		List<String[]> rows = new ArrayList<>(); // id, label, right, "+" when you have enough; a null id is a heading
		List<String[]> needs = new ArrayList<>(), uses = new ArrayList<>();
		long times = Long.MAX_VALUE;
		if (r != null) for (ForgeData.Ing i : r.inputs()) {
			if (ForgeData.COINS.equals(i.id())) {
				needs.add(new String[] {i.id(), "Coins", Prices.fmt(i.amount()), ""});
				continue;
			}
			long have = dev.skyglass.planner.Stock.seen(i.id());
			times = Math.min(times, have / i.amount());
			needs.add(new String[] {i.id(), ForgeData.name(i.id()), String.format(Locale.ROOT, "%,d/%,d", have, i.amount()), have >= i.amount() ? "+" : ""});
		}
		String can = r != null && !r.npc() && times != Long.MAX_VALUE && times > 0 ? "You can make " + String.format(Locale.ROOT, "%,d", times * r.count()) + " now" : "";
		for (String u : used) {
			ForgeData.Recipe ur = ForgeData.recipe(u);
			uses.add(new String[] {u, ForgeData.name(u), ur == null ? "" : ur.forge() ? "Forge" : ur.npc() ? "NPC" : "Craft", ""});
		}
		if (usesFirst) {
			addSection(rows, "USED IN (" + uses.size() + ")", uses);
			addSection(rows, "NEEDS", needs);
		} else {
			addSection(rows, "NEEDS", needs);
			addSection(rows, "USED IN (" + uses.size() + ")", uses);
		}
		listTop = py + (can.isEmpty() ? 40 : 50);
		listBottom = py + ph - 6;
		float max = Math.max(0, rows.size() * ROW - (listBottom - listTop));
		scroll = Math.max(0, Math.min(max, scroll));
		Glass.begin();
		try {
			GlassKit.pane(g, px, py, pw, ph, Math.max(6, Math.min(12, GlassConfig.get().cornerRadius + 4)));
		} finally {
			Glass.end(g);
		}
		// the head: back, the item, how it is made
		String back = BACK.isEmpty() ? "" : "‹ " + ForgeData.name(BACK.peek());
		if (!back.isEmpty()) g.text(font, Texts.fit(font, back, pw - 2 * PAD - 10), px + PAD, py + 5, 0xFF000000 | Glass.lighten(Ui.accent(), 0.2f), false);
		g.text(font, "×", px + pw - PAD - font.width("×"), py + 5, Ui.SECONDARY, false);
		g.item(icon(id), px + PAD - 1, py + 17);
		g.text(font, Texts.fit(font, ForgeData.name(id), pw - 28 - PAD), px + 26, py + 17, Ui.LABEL, false);
		g.text(font, Texts.fit(font, verb, pw - 28 - PAD), px + 26, py + 27, Ui.SECONDARY, false);
		if (!can.isEmpty()) g.text(font, Texts.fit(font, can, pw - 28 - PAD), px + 26, py + 37, 0xFF000000 | Ui.GREEN, false); // everything there (sacks, storage, inventory)
		g.enableScissor(px, listTop, px + pw, listBottom);
		try {
			int base = listTop - Math.round(scroll);
			Glass.begin();
			try {
				for (int i = 0; i < rows.size(); i++) {
					int ry = base + i * ROW;
					if (rows.get(i)[0] != null && mx >= px + 4 && mx < px + pw - 4 && my >= Math.max(ry, listTop) && my < Math.min(ry + ROW, listBottom))
						Glass.round(g, px + 4, ry, pw - 8, ROW, Ui.R_HOVER, Ui.HOVER);
					if (i + 1 < rows.size() && rows.get(i)[0] != null && rows.get(i + 1)[0] != null) Controls.separator(g, px + 26, px + pw - PAD, ry + ROW, 1f);
				}
			} finally {
				Glass.end(g);
			}
			for (int i = 0; i < rows.size(); i++) {
				String[] row = rows.get(i);
				int ry = base + i * ROW;
				if (ry + ROW < listTop || ry > listBottom) continue;
				if (row[0] == null) { // a heading
					g.text(font, row[1], px + PAD, ry + 6, Ui.SECONDARY, false);
					continue;
				}
				ROW_IDS.add(row[0]);
				ROW_Y.add(ry);
				g.item(icon(row[0]), px + PAD - 1, ry + 1);
				int rw = row[2].isEmpty() ? 0 : font.width(row[2]);
				g.text(font, Texts.fit(font, row[1], pw - 26 - PAD - rw - 6), px + 26, ry + 5, Ui.LABEL, false);
				if (rw > 0) g.text(font, row[2], px + pw - PAD - rw, ry + 5, row[3].equals("+") ? 0xFF000000 | Ui.GREEN : Ui.SECONDARY, false); // green: you have enough
			}
			if (rows.isEmpty()) g.text(font, "Not made and not used in anything.", px + PAD, listTop + 4, Ui.SECONDARY, false);
		} finally {
			g.disableScissor();
		}
	}

	private static void addSection(List<String[]> rows, String head, List<String[]> items) {
		if (items.isEmpty()) return;
		rows.add(new String[] {null, head, "", ""});
		rows.addAll(items);
	}

	// ------------------------------------------------------------------------------------------------ input (true = used here)

	private static boolean click(double x, double y) {
		if (x < px || y < py || x >= px + pw || y >= py + ph) return false;
		if (y < py + 15) { // the head: back on the left, close on the right
			if (x >= px + pw - PAD - 10) close();
			else if (!BACK.isEmpty()) open(BACK.pop(), false);
			return true;
		}
		for (int i = 0; i < ROW_IDS.size(); i++) {
			int ry = ROW_Y.get(i);
			if (y >= Math.max(ry, listTop) && y < Math.min(ry + ROW, listBottom) && !ROW_IDS.get(i).equals(id) && !ForgeData.COINS.equals(ROW_IDS.get(i))) {
				BACK.push(id);
				open(ROW_IDS.get(i), false);
				return true;
			}
		}
		return true; // the panel takes every click: nothing behind it gets one
	}

	private static boolean scrolled(double x, double y, double amount) {
		if (x < px || y < py || x >= px + pw || y >= py + ph) return false;
		scroll -= (float) amount * ROW * 1.5f;
		return true;
	}

}
