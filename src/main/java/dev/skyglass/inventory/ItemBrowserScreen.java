package dev.skyglass.inventory;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.planner.ForgeData;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * The item list (1.53): every SkyBlock item, searchable - type a few letters, the list follows; up / down or a click choose one, and
 * its recipe shows on the right ({@link RecipeView}: what it needs with how many you have, what it is used in). {@code /sg items},
 * the "Item list" key, or Inventory & Items › Item List. Esc clears the search, then closes.
 */
public final class ItemBrowserScreen extends Screen {
	private static final int ROW = 18;
	private static List<String> lowerNames;

	private final Screen parent;
	private final RecipeView view = new RecipeView();
	private final Texts texts = new Texts();
	private String query;
	private List<String> results = List.of();
	private String resultsFor;
	/** "Can make": only the items you can make right now (kept while the game runs). */
	private static boolean canOnly;
	private int chipX, chipY, chipW;
	private int selected;
	private float scroll;
	// the last frame's layout
	private int listX, listY, listW, listH;

	public ItemBrowserScreen(Screen parent, String query) {
		super(Component.literal("Items"));
		this.parent = parent;
		this.query = query == null ? "" : query;
	}

	private void search() {
		// with "Can make" the list follows what you have: built again when the counts change
		String key = canOnly ? query + '\u0000' + dev.skyglass.planner.Stock.version() : query;
		if (key.equals(resultsFor)) return;
		boolean sameQuery = canOnly && resultsFor != null && resultsFor.startsWith(query + '\u0000');
		String keep = sameQuery && selected < results.size() ? results.get(selected) : null;
		resultsFor = key;
		java.util.Set<String> can = canOnly ? dev.skyglass.planner.Stock.makeable() : null;
		List<String> all = ForgeData.all();
		if (lowerNames == null || lowerNames.size() != all.size()) {
			List<String> l = new ArrayList<>(all.size());
			for (String id : all) l.add(ForgeData.name(id).toLowerCase(Locale.ROOT));
			lowerNames = l;
		}
		String q = query.toLowerCase(Locale.ROOT).strip();
		List<String> first = new ArrayList<>(), then = new ArrayList<>();
		for (int i = 0; i < all.size(); i++) {
			if (can != null && !can.contains(all.get(i))) continue;
			String n = lowerNames.get(i);
			if (q.isEmpty() || n.startsWith(q)) first.add(all.get(i)); // names that start with it first, then the ones that contain it
			else if (n.contains(q)) then.add(all.get(i));
		}
		first.addAll(then);
		results = first;
		int at = keep == null ? -1 : results.indexOf(keep);
		if (at >= 0) { // only the counts changed: the chosen item stays chosen
			selected = at;
			return;
		}
		selected = 0;
		scroll = 0;
		if (!results.isEmpty()) view.show(results.get(0), false);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (GlassConfig.get().blur) g.blurBeforeThisStratum();
		g.fillGradient(0, 0, width, height, 0x5A000000, 0x8A000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		search();
		int w = Math.min(560, width - 40), h = Math.min(340, height - 40);
		int x = (width - w) / 2, y = (height - h) / 2;
		int lw = Math.round(w * 0.46f);
		listX = x + 8;
		listY = y + 34;
		listW = lw - 12;
		listH = h - 42;
		float max = Math.max(0, results.size() * ROW - listH);
		scroll = Math.max(0, Math.min(max, scroll));
		Glass.begin();
		try {
			Glass.panel(g, x, y, w, h, Ui.R_WINDOW);
			// "Can make" beside the search: only what your sacks, storage and inventory pay for right now (Tab switches it too)
			chipW = font.width("Can make") + 12;
			chipX = x + 8 + lw - 12 - chipW;
			chipY = y + 8;
			boolean chipHover = mx >= chipX && mx < chipX + chipW && my >= chipY && my < chipY + 18;
			Glass.round(g, chipX, chipY, chipW, 18, Ui.R_HOVER, canOnly ? Ui.argb(0xD0, Ui.accent()) : chipHover ? Ui.CONTROL_HOT : Ui.CONTROL);
			texts.add("Can make", chipX + 6, chipY + 5, canOnly ? Ui.LABEL : Ui.SECONDARY);
			Controls.search(g, font, texts, x + 8, y + 8, lw - 16 - chipW, 18, query, canOnly ? "Search what you can make" : "Search " + String.format(Locale.ROOT, "%,d", ForgeData.all().size()) + " items", true,
					(System.currentTimeMillis() / 530) % 2 == 0, 0f);
			Glass.round(g, x + lw, y + 8, w - lw - 8, h - 16, Ui.R_GROUP, Ui.GROUP); // the recipe sits on a group field
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		// the results: only the rows in view
		g.enableScissor(listX, listY, listX + listW, listY + listH);
		try {
			int base = listY - Math.round(scroll);
			int first = Math.max(0, (int) (scroll / ROW)), last = Math.min(results.size(), first + listH / ROW + 2);
			Glass.begin();
			try {
				for (int i = first; i < last; i++) {
					int ry = base + i * ROW;
					if (i == selected) Glass.round(g, listX, ry, listW, ROW, Ui.R_HOVER, Ui.argb(0xD0, Ui.accent()));
					else if (mx >= listX && mx < listX + listW && my >= Math.max(ry, listY) && my < Math.min(ry + ROW, listY + listH)) Glass.round(g, listX, ry, listW, ROW, Ui.R_HOVER, Ui.HOVER);
				}
			} finally {
				Glass.end(g);
			}
			for (int i = first; i < last; i++) {
				String id = results.get(i);
				int ry = base + i * ROW;
				g.item(RecipeView.icon(id), listX + 2, ry + 1);
				g.text(font, Texts.fit(font, ForgeData.name(id), listW - 24), listX + 21, ry + 5, Ui.LABEL, false);
			}
				if (results.isEmpty()) g.text(font, canOnly && query.isEmpty() ? "Nothing you can make right now" : "No item called “" + query + "”", listX + 4, listY + 6, Ui.SECONDARY, false);
		} finally {
			g.disableScissor();
		}
		view.draw(g, font, x + lw, y + 8, w - lw - 8, h - 16, mx, my, false, false);
	}

	private void select(int i) {
		if (results.isEmpty()) return;
		selected = Math.max(0, Math.min(results.size() - 1, i));
		view.show(results.get(selected), false);
		int top = selected * ROW; // keep the chosen row in view
		if (top < scroll) scroll = top;
		if (top + ROW > scroll + listH) scroll = top + ROW - listH;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (e.x() >= chipX && e.x() < chipX + chipW && e.y() >= chipY && e.y() < chipY + 18) {
			canOnly = !canOnly;
			return true;
		}
		if (e.x() >= listX && e.x() < listX + listW && e.y() >= listY && e.y() < listY + listH) {
			int i = (int) ((e.y() - listY + scroll) / ROW);
			if (i >= 0 && i < results.size()) select(i);
			return true;
		}
		if (view.click(e.x(), e.y()) != RecipeView.Click.OUTSIDE) return true;
		return super.mouseClicked(e, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (view.scrolled(mx, my, sy)) return true;
		scroll -= (float) sy * ROW * 1.5f;
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		int k = e.key();
		if (k == InputConstants.KEY_ESCAPE) {
			if (!query.isEmpty()) query = "";
			else onClose();
			return true;
		}
		if (k == InputConstants.KEY_BACKSPACE && !query.isEmpty()) {
			query = query.substring(0, query.length() - 1);
			return true;
		}
		if (k == InputConstants.KEY_TAB) {
			canOnly = !canOnly;
			return true;
		}
		if (k == InputConstants.KEY_DOWN || k == InputConstants.KEY_UP) {
			select(selected + (k == InputConstants.KEY_DOWN ? 1 : -1));
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (!e.isAllowedChatCharacter()) return false;
		if (query.length() < 32) query += e.codepointAsString();
		return true;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
