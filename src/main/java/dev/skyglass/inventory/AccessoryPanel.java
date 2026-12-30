package dev.skyglass.inventory;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.ItemPictures;
import dev.skyglass.planner.ForgeData;
import dev.skyglass.ui.Bands;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;

/**
 * The panel beside the Accessory Bag (1.54), as big as the menu and level with it, left of it: the Accessory Power big, how many
 * accessories count, then "Missing / Upgrades / Recomb" and a list you scroll with the wheel - picture, name in its rarity colour, how you
 * get it, "+16". A row with a recipe has a "›": a click shows the recipe right of the menu ({@link RecipePanel}). One per open bag page.
 */
final class AccessoryPanel {
	private static final int ROW = 32, PAD = 8, TINT = Ui.PURPLE;
	private static final String[] SEGMENTS = {"Missing", "Upgrades", "Recomb"};

	private final Texts texts = new Texts();
	/** The chosen list - kept while you turn the bag's pages. */
	private static int tab;
	private float scroll, scrollTarget;
	private long scrolledAt, frameAt;
	// the last frame's layout, for the clicks
	private int px, py, pw, ph, segY, listTop, listBottom;
	private boolean small;
	private final List<Accessories.Row> shown = new ArrayList<>();
	private final List<Integer> shownY = new ArrayList<>();
	// the small card (when there is no room for the panel), made again when the summary changes
	private Widget card;
	private Accessories.Summary cardFor;

	private List<Accessories.Row> rows(Accessories.Summary s) {
		return switch (tab) {
			case 1 -> s.upgrades();
			case 2 -> s.recomb();
			default -> s.missing();
		};
	}

	// ------------------------------------------------------------------------------------------------ drawing

	void draw(GuiGraphicsExtractor g, Font font, Screen s, int mx, int my) {
		Accessories.Summary sum = Accessories.summary();
		int[] box = s instanceof GlassContainers.Access a ? a.skyglass$box() : new int[] {(s.width - 176) / 2, (s.height - 222) / 2, 176, 222};
		pw = box[2];
		ph = box[3];
		px = box[0] - 8 - pw;
		py = box[1];
		small = px < 4;
		if (small) { // no room for the panel: a small card with the total, if even that fits
			if (card == null || cardFor != sum) {
				cardFor = sum;
				card = Widget.of("accessories", Signs.SPARKLE, TINT, "Accessories", 120).hero(String.format(Locale.ROOT, "%,d", sum.total()), "AP")
						.caption(caption(sum)).layout(font);
			}
			if (box[0] - 8 - 120 >= 4) card.draw(g, font, box[0] - 8 - 120, box[1]);
			return;
		}
		long now = System.currentTimeMillis();
		float dt = frameAt == 0 ? 0f : Math.min(0.1f, (now - frameAt) / 1000f);
		frameAt = now;
		List<Accessories.Row> rows = rows(sum);
		int heroY = py + 23, capY = heroY + 18;
		segY = capY + 13;
		listTop = segY + 21;
		listBottom = py + ph - 6;
		int heading = tab == 2 && sum.recombAll() > 0 ? 14 : 0; // the Recomb list starts with what all of them would add
		float max = Math.max(0, heading + rows.size() * ROW - (listBottom - listTop));
		scrollTarget = Math.max(0, Math.min(max, scrollTarget));
		scroll += (scrollTarget - scroll) * (1f - (float) Math.exp(-dt * 16f));
		int sw = pw - 2 * PAD;
		Glass.begin();
		try {
			int r = Math.max(6, Math.min(12, GlassConfig.get().cornerRadius + 4));
			GlassKit.sheet(g, px, py, pw, ph, r);
			texts.clear = true;
			Bands.head(g, px, py, pw, r, TINT, 1f);
			int hov = inside(mx, my, px + PAD, segY, sw, 16) ? Math.min(SEGMENTS.length - 1, (mx - px - PAD) * SEGMENTS.length / sw) : -1;
			Controls.segmented(g, font, texts, px + PAD, segY, sw, SEGMENTS, tab, tab, hov, 1f);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		g.text(font, "Accessories", px + PAD, py + 6, Bands.col(Bands.bandName(TINT), 1f), false);
		String tuning = (sum.total() / 10) + " tuning pts"; // one Tuning Point per 10 Accessory Power
		g.text(font, tuning, px + pw - PAD - font.width(tuning), py + 6, 0xFF000000 | Bands.NOTE, false);
		String t = String.format(Locale.ROOT, "%,d", sum.total());
		g.pose().pushMatrix();
		g.pose().translate(px + PAD, heroY);
		g.pose().scale(2f, 2f);
		g.text(font, t, 0, 0, Ui.LABEL, false);
		g.pose().popMatrix();
		int unitX = px + PAD + font.width(t) * 2 + 3;
		g.text(font, unitX + font.width("Accessory Power") <= px + pw - PAD ? "Accessory Power" : "AP", unitX, heroY + 8, GlassKit.SHEET_NOTE, false);
		boolean pagesLeft = !sum.pagesLeft().isEmpty();
		g.text(font, Texts.fit(font, caption(sum), sw), px + PAD, capY, pagesLeft ? 0xFF000000 | Ui.ORANGE : GlassKit.SHEET_NOTE, false);
		list(g, font, sum, rows, heading, mx, my, max);
	}

	/** "56 accessories · 2 don't count" - or which pages of the bag were not opened yet. */
	private static String caption(Accessories.Summary s) {
		if (!s.pagesLeft().isEmpty()) {
			List<Integer> l = s.pagesLeft();
			StringBuilder b = new StringBuilder(l.size() == 1 ? "Open page " : "Open pages ");
			for (int i = 0; i < l.size(); i++) b.append(i == 0 ? "" : i == l.size() - 1 ? " and " : ", ").append(l.get(i));
			return b.append(" once").toString();
		}
		String c = String.format(Locale.ROOT, "%,d accessories", s.owned());
		int dupes = s.owned() - s.counted();
		if (dupes > 0) c += " · " + dupes + " don't count";
		else if (s.total() > 0) c += " · " + (10 - s.total() % 10) + " AP to the next point"; // every 10 AP a tuning point
		if (s.abicase()) c += " · Abicase + contacts";
		return c;
	}

	/** What a row of the list shows, cut to the panel's width (4.15: worked out once, not every frame). */
	private record Shown(boolean link, String name, java.util.List<String> lines, String gain, int gainWidth) {
	}

	private final java.util.Map<Accessories.Row, Shown> cut = new java.util.HashMap<>();
	private Accessories.Summary cutFor;
	private int cutWidth;

	private Shown cut(Font font, Accessories.Summary sum, Accessories.Row r) {
		if (cutFor != sum || cutWidth != pw) {
			cut.clear();
			cutFor = sum;
			cutWidth = pw;
		}
		Shown known = cut.get(r);
		if (known != null) return known;
		boolean link = ForgeData.recipe(r.id()) != null;
		String gain = "+" + r.gain();
		int gw = font.width(gain), cw = link ? font.width("›") + 4 : 0;
		java.util.List<String> lines = r.sub().isEmpty() ? java.util.List.of() : Texts.wrap(font, r.sub(), pw - 36);
		Shown made = new Shown(link, Texts.fit(font, r.name(), pw - 28 - PAD - gw - cw - 6), lines.size() > 2 ? java.util.List.copyOf(lines.subList(0, 2)) : lines, gain, gw);
		cut.put(r, made);
		return made;
	}

	/** The list: only the rows in view; hover and separators in one batch, then the pictures, then the text. */
	private void list(GuiGraphicsExtractor g, Font font, Accessories.Summary sum, List<Accessories.Row> rows, int heading, int mx, int my, float max) {
		shown.clear();
		shownY.clear();
		g.enableScissor(px, listTop, px + pw, listBottom);
		try {
			if (rows.isEmpty()) {
				String e = sum.owned() == 0 ? "Open your Accessory Bag's pages once - SkyGlass remembers them."
						: switch (tab) {
							case 1 -> "Every accessory you have is at its best tier.";
							case 2 -> "Every accessory you have is recombobulated.";
							default -> "You have every accessory family.";
						};
				int ly = listTop + 6;
				for (String l : Texts.wrap(font, e, pw - 2 * PAD)) {
					g.text(font, l, px + PAD, ly, GlassKit.SHEET_NOTE, false);
					ly += 10;
				}
				return;
			}
			int base = listTop + heading - Math.round(scroll);
			int first = Math.max(0, (Math.round(scroll) - heading) / ROW), last = Math.min(rows.size(), first + (listBottom - listTop) / ROW + 2);
			Glass.begin();
			try {
				for (int i = first; i < last; i++) {
					int ry = base + i * ROW;
					boolean link = cut(font, sum, rows.get(i)).link();
					if (link && inside(mx, my, px + 4, ry, pw - 8, ROW) && my >= listTop && my < listBottom) Glass.round(g, px + 4, ry, pw - 8, ROW, Ui.R_HOVER, Ui.HOVER);
					if (i < rows.size() - 1) Controls.separator(g, px + 28, px + pw - PAD, ry + ROW, 1f);
				}
				if (max > 0 && System.currentTimeMillis() - scrolledAt < 900) { // a thin bar while you scroll
					int track = listBottom - listTop - 4, thumb = Math.max(16, Math.round(track * track / (track + max)));
					Glass.round(g, px + pw - 5, listTop + 2 + Math.round((track - thumb) * (scroll / max)), 3, thumb, 1, 0x66FFFFFF);
				}
			} finally {
				Glass.end(g);
			}
			if (heading > 0) g.text(font, Texts.fit(font, "All of them: +" + sum.recombAll() + " Accessory Power", pw - 2 * PAD), px + PAD, listTop + 3 - Math.round(scroll), GlassKit.SHEET_NOTE, false);
			for (int i = first; i < last; i++) {
				ItemStack icon = Icons.of(rows.get(i).id());
				if (icon != null) ItemPictures.item(g, icon, px + PAD - 2, base + i * ROW + 2);
			}
			for (int i = first; i < last; i++) {
				Accessories.Row r = rows.get(i);
				int ry = base + i * ROW;
				shown.add(r);
				shownY.add(ry);
				Shown t = cut(font, sum, r);
				boolean link = t.link();
				int cw = link ? font.width("›") + 4 : 0;
				g.text(font, t.name(), px + 28, r.sub().isEmpty() ? ry + 6 : ry + 2, 0xFF000000 | Texts.bright(r.rgb()), false);
				int lineY = ry + 12;
				for (String line : t.lines()) {
					g.text(font, line, px + 28, lineY, GlassKit.SHEET_NOTE, false);
					lineY += 10;
				}
				g.text(font, t.gain(), px + pw - PAD - cw - t.gainWidth(), ry + 6, 0xFF000000 | Texts.bright(Ui.GREEN), false);
				if (link) g.text(font, "›", px + pw - PAD - font.width("›"), ry + 6, GlassKit.SHEET_NOTE, false);
			}
		} finally {
			g.disableScissor();
		}
	}

	// ------------------------------------------------------------------------------------------------ input (true = used here)

	boolean clicked(Screen s, double x, double y) {
		if (small || !inside((int) x, (int) y, px, py, pw, ph)) return false;
		int sw = pw - 2 * PAD;
		if (inside((int) x, (int) y, px + PAD, segY, sw, 16)) {
			int t = Math.max(0, Math.min(SEGMENTS.length - 1, (int) ((x - px - PAD) * SEGMENTS.length / sw)));
			if (t != tab) {
				tab = t;
				scroll = scrollTarget = 0;
			}
		} else if (y >= listTop && y < listBottom) {
			for (int i = 0; i < shown.size(); i++) {
				int ry = shownY.get(i);
				if (y >= ry && y < ry + ROW) {
					String id = shown.get(i).id();
					if (ForgeData.recipe(id) != null) RecipePanel.open(s, id);
					break;
				}
			}
		}
		return true; // never through to the menu: a click beside it with an item on the cursor would drop the item
	}

	boolean scrolled(double x, double y, double amount) {
		if (small || !inside((int) x, (int) y, px, py, pw, ph)) return false;
		scrollTarget -= (float) amount * ROW * 1.5f;
		scrolledAt = System.currentTimeMillis();
		return true;
	}

	private static boolean inside(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}
}
