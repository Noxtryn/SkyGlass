package dev.skyglass.data;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.ui.Bands;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.world.item.ItemStack;

/**
 * Your sacks beside a sack menu (1.50), exactly as big as the menu and level with it: the total value big, "This sack / All" while
 * one sack is open, a search field, and every item in a list you scroll with the wheel - its picture, its name, how many, what they
 * are worth. The menu stays as it is; the panel only uses the room left of it (too little room: the small card). One per open screen.
 */
final class SackPanel {
	private static final int ROW = 20, PAD = 8, TINT = 0xFFC94A;
	private static final String[] SEGMENTS = {"This sack", "All"};

	private final boolean oneSack;
	/** The open sack's items (by the names the sacks are stored under). */
	final Set<String> here = new HashSet<>();
	private final Texts texts = new Texts();
	private String query = "";
	private boolean focused, onlyHere;
	private float scroll, scrollTarget;
	private long scrolledAt, frameAt;
	// the last frame's layout, for the clicks
	private int px, py, pw, ph, segY = -1, searchY, listTop, listBottom, modeX, modeW, clearX = -1;
	private boolean small;
	// what the list shows, worked out when the rows, the search or the choice change
	private List<Sacks.Row> shown = List.of();
	private Object shownFor;
	private String shownQuery = "";
	private boolean shownOnly;
	private int shownHere = -1;
	private double total;
	private long items;

	SackPanel(boolean oneSack) {
		this.oneSack = oneSack;
		this.onlyHere = oneSack;
	}

	private void update() {
		List<Sacks.Row> rows = Sacks.rows();
		if (rows == shownFor && query.equals(shownQuery) && onlyHere == shownOnly && here.size() == shownHere) return;
		shownFor = rows;
		shownQuery = query;
		shownOnly = onlyHere;
		shownHere = here.size();
		String q = query.toLowerCase(Locale.ROOT);
		List<Sacks.Row> out = new ArrayList<>();
		total = 0;
		items = 0;
		for (Sacks.Row r : rows) {
			if (onlyHere && !here.contains(r.name())) continue;
			if (!q.isEmpty() && !r.name().toLowerCase(Locale.ROOT).contains(q)) continue;
			out.add(r);
			total += r.value();
			items += r.count();
		}
		shown = out;
	}

	// ------------------------------------------------------------------------------------------------ drawing

	void draw(GuiGraphicsExtractor g, Font font, Screen s, int mx, int my) {
		// the menu's own box: the panel takes its width and height and stands left of it, top and bottom level with it
		int[] box = s instanceof dev.skyglass.gui.GlassContainers.Access a ? a.skyglass$box() : new int[] {(s.width - 176) / 2, (s.height - 222) / 2, 176, 222};
		pw = box[2];
		ph = box[3];
		px = box[0] - 8 - pw;
		py = box[1];
		small = px < 4;
		if (small) { // no room for the panel: the small card beside the menu
			Sacks.drawCard(g, font, Math.max(4, box[0] - 156), Math.max(4, box[1]));
			return;
		}
		update();
		long now = System.currentTimeMillis();
		float dt = frameAt == 0 ? 0f : Math.min(0.1f, (now - frameAt) / 1000f);
		frameAt = now;
		int heroY = py + 23, capY = heroY + 18;
		segY = oneSack ? capY + 13 : -1;
		searchY = oneSack ? segY + 21 : capY + 13;
		listTop = searchY + 23;
		listBottom = py + ph - 6;
		float max = Math.max(0, shown.size() * ROW - (listBottom - listTop));
		scrollTarget = Math.max(0, Math.min(max, scrollTarget));
		scroll += (scrollTarget - scroll) * (1f - (float) Math.exp(-dt * 16f));
		String mode = GlassConfig.get().sackBazaar ? "Bazaar" : "NPC";
		modeW = font.width(mode);
		modeX = px + pw - PAD - modeW;
		boolean caret = (now / 530) % 2 == 0;
		int sw = pw - 2 * PAD;
		Glass.begin();
		try {
			int r = Math.max(6, Math.min(12, GlassConfig.get().cornerRadius + 4));
			GlassKit.pane(g, px, py, pw, ph, r);
			Bands.head(g, px, py, pw, r, TINT, 1f);
			if (oneSack) {
				int hov = inside(mx, my, px + PAD, segY, sw, 16) ? (mx < px + PAD + sw / 2 ? 0 : 1) : -1;
				Controls.segmented(g, font, texts, px + PAD, segY, sw, SEGMENTS, onlyHere ? 0f : 1f, onlyHere ? 0 : 1, hov, 1f);
			}
			clearX = Controls.search(g, font, texts, px + PAD, searchY, sw, 18, query, "Search your sacks", focused, focused && caret,
					inside(mx, my, px + PAD, searchY, sw, 18) ? 1f : 0f);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		Signs.begin();
		Signs.draw(Signs.BAG, px + PAD - 1, py + 5.5f, 9, 0xFFFFFFFF);
		Signs.end(g);
		g.text(font, "Sacks", px + PAD + 12, py + 6, Ui.LABEL, false);
		g.text(font, mode, modeX, py + 6, 0xFF000000 | Glass.lighten(Ui.accent(), 0.2f), false); // a link: click switches the prices
		String t = Prices.fmt(total);
		g.pose().pushMatrix();
		g.pose().translate(px + PAD, heroY);
		g.pose().scale(2f, 2f);
		g.text(font, t, 0, 0, 0xFF000000 | dev.skyglass.mmm.MoneyCards.GOLD, false);
		g.pose().popMatrix();
		g.text(font, "coins", px + PAD + font.width(t) * 2 + 3, heroY + 8, Ui.SECONDARY, false);
		g.text(font, String.format(Locale.ROOT, "%,d kinds · %,d items", shown.size(), items), px + PAD, capY, Ui.SECONDARY, false);
		list(g, font, mx, my, max);
	}

	/** The list: only the rows in view; separators and the hovered row in one batch, then the pictures, then the text. */
	private void list(GuiGraphicsExtractor g, Font font, int mx, int my, float max) {
		g.enableScissor(px, listTop, px + pw, listBottom);
		try {
			if (shown.isEmpty()) {
				String e = Sacks.rows().isEmpty() ? "Open each sack once - SkyGlass remembers them." : query.isEmpty() ? "This sack is empty." : "Nothing called “" + query + "”";
				int ly = listTop + 6;
				for (String l : Texts.wrap(font, e, pw - 2 * PAD)) {
					g.text(font, l, px + PAD, ly, Ui.SECONDARY, false);
					ly += 10;
				}
				return;
			}
			int first = Math.max(0, (int) (scroll / ROW)), last = Math.min(shown.size(), first + (listBottom - listTop) / ROW + 2);
			int base = listTop - Math.round(scroll);
			Glass.begin();
			try {
				for (int i = first; i < last; i++) {
					int ry = base + i * ROW;
					if (inside(mx, my, px + 4, ry, pw - 8, ROW) && my >= listTop && my < listBottom) Glass.round(g, px + 4, ry, pw - 8, ROW, Ui.R_HOVER, Ui.HOVER);
					if (i < shown.size() - 1) Controls.separator(g, px + 28, px + pw - PAD, ry + ROW, 1f);
				}
				if (max > 0 && System.currentTimeMillis() - scrolledAt < 900) { // a thin bar while you scroll
					int track = listBottom - listTop - 4, thumb = Math.max(16, Math.round(track * track / (track + max)));
					Glass.round(g, px + pw - 5, listTop + 2 + Math.round((track - thumb) * (scroll / max)), 3, thumb, 1, 0x66FFFFFF);
				}
			} finally {
				Glass.end(g);
			}
			for (int i = first; i < last; i++) {
				ItemStack icon = Icons.of(shown.get(i).id());
				if (icon != null) g.item(icon, px + PAD - 2, base + i * ROW + 2);
			}
			for (int i = first; i < last; i++) {
				Sacks.Row r = shown.get(i);
				int ry = base + i * ROW;
				String v = r.value() >= 1 ? Prices.fmt(r.value()) : "";
				int vw = v.isEmpty() ? 0 : font.width(v);
				g.text(font, Texts.fit(font, r.name(), pw - 28 - PAD - vw - 6), px + 28, ry + 2, Ui.LABEL, false);
				g.text(font, String.format(Locale.ROOT, "%,d", r.count()), px + 28, ry + 11, Ui.SECONDARY, false);
				if (vw > 0) g.text(font, v, px + pw - PAD - vw, ry + 6, 0xFF000000 | TINT, false);
			}
		} finally {
			g.disableScissor();
		}
	}

	// ------------------------------------------------------------------------------------------------ input (true = used here)

	boolean clicked(double x, double y) {
		if (small || !inside((int) x, (int) y, px, py, pw, ph)) {
			focused = false;
			return false;
		}
		int sw = pw - 2 * PAD;
		if (inside((int) x, (int) y, modeX - 2, py + 4, modeW + 4, 12)) {
			GlassConfig.get().sackBazaar = !GlassConfig.get().sackBazaar;
			GlassConfig.save();
			Sacks.refresh();
		} else if (oneSack && inside((int) x, (int) y, px + PAD, segY, sw, 16)) {
			onlyHere = x < px + PAD + sw / 2.0;
			scroll = scrollTarget = 0;
		} else if (inside((int) x, (int) y, px + PAD, searchY, sw, 18)) {
			if (clearX >= 0 && x >= clearX - 2) query = "";
			focused = true;
		} else focused = false;
		return true; // never through to the menu: a click beside it with an item on the cursor would drop the item
	}

	boolean scrolled(double x, double y, double amount) {
		if (small || !inside((int) x, (int) y, px, py, pw, ph)) return false;
		scrollTarget -= (float) amount * ROW * 1.5f;
		scrolledAt = System.currentTimeMillis();
		return true;
	}

	/** While the search has the focus, every key is for it (E or a number must not close the menu or swap an item). */
	boolean key(int key) {
		if (!focused) return false;
		if (key == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE || key == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN) focused = false;
		else if (key == com.mojang.blaze3d.platform.InputConstants.KEY_BACKSPACE && !query.isEmpty()) query = query.substring(0, query.length() - 1);
		scroll = scrollTarget = 0;
		return true;
	}

	/** Whether the search has the focus. */
	boolean typing() {
		return focused;
	}

	boolean typed(CharacterEvent e) {
		if (!focused) return false;
		if (e.isAllowedChatCharacter() && query.length() < 24) {
			query += e.codepointAsString();
			scroll = scrollTarget = 0;
		}
		return true;
	}

	private static boolean inside(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}
}
