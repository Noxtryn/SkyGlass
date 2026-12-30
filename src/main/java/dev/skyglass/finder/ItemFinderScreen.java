package dev.skyglass.finder;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Rarity;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassTip;
import dev.skyglass.gui.ItemPictures;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The item list (6.12.2026, the owner: "die item list soll in einem dashboard anzeigen was ich besitze ... und mich dort hin führen";
 * StorageLens's item search as the model for the layout and the behaviour, drawn in SkyGlass's glass, SkyGlass's own code): what you own,
 * the places on the left (Storage, Inventory, Wardrobe, Pets, Sacks, Island Chests, Museum), the search, the skill and the sort at the
 * top, a grid of your items with their amounts. The tooltip says where an item lies; a click opens that place, or - with more than one -
 * a choice of the places first ("Show all" lights every chest that holds it). Opened with the item list key (O unless changed),
 * {@code /sg items [words]} or {@code /sg find [words]}.
 */
public final class ItemFinderScreen extends Screen {
	private static final int HEAD = 28, CELL = 23, PITCH = 24, SIDE_W = 104, SIDE_ICON_W = 24;
	private static final String[] SORTS = {"Amount", "Value", "Rarity", "Name"};
	/** The places on the left, "All" first (null). */
	private static final ItemIndex.Source[] SIDE = {null, ItemIndex.Source.STORAGE, ItemIndex.Source.INVENTORY, ItemIndex.Source.WARDROBE,
			ItemIndex.Source.PETS, ItemIndex.Source.SACKS, ItemIndex.Source.ISLAND, ItemIndex.Source.MUSEUM};
	private static final int PICK_W = 320, PICK_H = 260, PICK_ROW = 27, PICK_GAP = 4;
	private static final int PINK = 0xFF6AD5;
	/** Kept while the game runs: the search and the place (the sort starts at Amount each time). */
	private static String lastQuery = "";
	private static ItemIndex.Source lastSource;
	private static FinderCategory lastSkill;

	private final Screen parent;
	private final Texts texts = new Texts();
	private String query;
	private ItemIndex.Source source;
	private FinderCategory skill;
	private int sort;
	private boolean ascending;
	private List<ItemIndex.Entry> all = List.of();
	private long builtAt;
	private List<ItemIndex.Entry> shown = List.of();
	private String shownFor = "";
	private float scroll;
	/** The item whose places are being chosen (the picker is open), or null. */
	private ItemIndex.Entry picking;
	private List<ItemIndex.Place> pickPlaces = List.of();
	private float pickScroll;
	// the last frame's layout
	private int px, py, pw, ph;
	private int searchX, searchW, sortX, dirX, skillX, gearX, ctrlY;
	private boolean skillShown;
	private int sideX, sideY, sideW, pitch, btnH;
	private int gx, gy, gw, gh, cols;
	private ItemIndex.Entry hovered;
	private ItemStack[] icons;

	public ItemFinderScreen(Screen parent, String query) {
		super(Component.literal("Item Search"));
		this.parent = parent;
		this.query = query == null || query.isBlank() ? lastQuery : query.strip();
		this.source = lastSource;
		this.skill = lastSkill;
	}

	/** The places' pictures (made at the first draw, never in a static field: items are not ready when the mod starts). */
	private static ItemStack[] icons() {
		return new ItemStack[] {new ItemStack(Items.COMPASS), new ItemStack(Items.ENDER_CHEST), new ItemStack(Items.CHEST), new ItemStack(Items.IRON_CHESTPLATE),
				new ItemStack(Items.BONE), new ItemStack(Items.BUNDLE), new ItemStack(Items.TRAPPED_CHEST), new ItemStack(Items.PAINTING)};
	}

	private ItemStack iconOf(ItemIndex.Source s) {
		for (int i = 0; i < SIDE.length; i++) if (SIDE[i] == s) return icons[i];
		return icons[0];
	}

	// ------------------------------------------------------------------------------------------------ data

	/** What you own, read again every two seconds while the list is open (a chest you opened meanwhile, the inventory). */
	private void refresh() {
		long now = System.currentTimeMillis();
		if (now - builtAt < 2000) return;
		all = ItemIndex.build();
		builtAt = now;
		shownFor = "";
	}

	private void filter() {
		String key = query + '\u0000' + source + '\u0000' + skill + '\u0000' + sort + '\u0000' + ascending + '\u0000' + builtAt;
		if (key.equals(shownFor)) return;
		shownFor = key;
		String[] words = query.toLowerCase(Locale.ROOT).strip().split("\\s+");
		List<ItemIndex.Entry> out = new ArrayList<>();
		for (ItemIndex.Entry e : all) {
			if (source != null && !e.in(source)) continue;
			if (skill != null && e.category != skill) continue;
			if (e.matches(words)) out.add(e);
		}
		out.sort(order());
		shown = out;
	}

	/** Amount, value, rarity or name, up or down; what is not known (value, rarity) always last, alike ones by name. */
	private Comparator<ItemIndex.Entry> order() {
		Comparator<ItemIndex.Entry> byName = Comparator.comparing(e -> e.name.toLowerCase(Locale.ROOT));
		int dir = ascending ? 1 : -1;
		Comparator<ItemIndex.Entry> c = switch (sort) {
			case 1 -> (a, b) -> {
				double va = a.value(), vb = b.value();
				if (va < 0 || vb < 0) return va < 0 && vb < 0 ? 0 : va < 0 ? 1 : -1;
				return dir * Double.compare(va, vb);
			};
			case 2 -> (a, b) -> {
				if (a.rarity < 0 || b.rarity < 0) return a.rarity < 0 && b.rarity < 0 ? 0 : a.rarity < 0 ? 1 : -1;
				return dir * Integer.compare(a.rarity, b.rarity);
			};
			case 3 -> (a, b) -> dir * a.name.compareToIgnoreCase(b.name);
			default -> (a, b) -> dir * Long.compare(a.total, b.total);
		};
		return c.thenComparing(byName);
	}

	// ------------------------------------------------------------------------------------------------ drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		dev.skyglass.gui.Theme.soften(g);
		g.fillGradient(0, 0, width, height, 0x40000000, 0x70000000);
	}

	private void layout() {
		pw = Math.max(320, Math.min(720, width - 20));
		ph = Math.max(240, Math.min(440, height - 20));
		px = (width - pw) / 2;
		py = (height - ph) / 2;
		boolean narrow = pw < 520;
		ctrlY = py + 5;
		dirX = px + pw - 8 - 20;
		sortX = dirX - 3 - 72;
		searchW = Math.max(90, Math.min(240, pw - 305));
		searchX = sortX - 4 - searchW;
		skillX = searchX - 4 - 78;
		gearX = px + 10 + font.width("Item Search") + 6;
		skillShown = skillX > gearX + 22;
		sideX = px + 5;
		sideY = py + HEAD + 7;
		sideW = narrow ? SIDE_ICON_W : SIDE_W;
		pitch = Math.max(19, Math.min(25, (py + ph - 7 - sideY) / SIDE.length));
		btnH = pitch - 4;
		gx = sideX + sideW + 8;
		gy = sideY;
		gw = px + pw - 7 - 6 - gx; // the scroll bar and its gap on the right
		gh = py + ph - 7 - gy;
		cols = Math.max(1, gw / PITCH);
	}

	private int rows() {
		return (shown.size() + cols - 1) / cols;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		refresh();
		if (icons == null) icons = icons();
		layout();
		filter();
		float max = Math.max(0, rows() * PITCH - gh);
		scroll = Math.max(0, Math.min(max, scroll));
		boolean modal = picking != null;
		int hx = modal ? -1 : mx, hy = modal ? -1 : my; // with the picker open, nothing behind it reacts
		hovered = null;

		Glass.begin();
		try {
			Glass.window(g, px, py, pw, ph);
			Controls.keycap(g, gearX, py + 6, 16, false, hit(hx, hy, gearX, py + 6, 16, 16) ? 1f : 0f, 1f);
			if (skillShown) Controls.button(g, font, texts, skillX, ctrlY, 78, 18, skill == null ? "All skills" : skill.title, Controls.Style.GRAY,
					hit(hx, hy, skillX, ctrlY, 78, 18) ? 1f : 0f, 1f);
			Controls.search(g, font, texts, searchX, ctrlY - 1, searchW, 20, query, "Search items…", true, (System.currentTimeMillis() / 530) % 2 == 0,
					hit(hx, hy, searchX, ctrlY - 1, searchW, 20) ? 1f : 0f);
			Controls.button(g, font, texts, sortX, ctrlY, 72, 18, SORTS[sort], Controls.Style.GRAY, hit(hx, hy, sortX, ctrlY, 72, 18) ? 1f : 0f, 1f);
			Controls.button(g, font, texts, dirX, ctrlY, 20, 18, ascending ? "↑" : "↓", Controls.Style.GRAY, hit(hx, hy, dirX, ctrlY, 20, 18) ? 1f : 0f, 1f);
			Controls.separator(g, px + 8, px + pw - 8, py + HEAD, 1f);
			for (int i = 0; i < SIDE.length; i++) {
				int by = sideY + i * pitch;
				boolean sel = SIDE[i] == source, hot = hit(hx, hy, sideX, by, sideW, btnH);
				Controls.tab(g, sideX, by, sideW, btnH, sel, hot ? 1f : 0f, Ui.accent());
			}
			// the scroll bar
			if (max > 0) {
				int tx = px + pw - 7 - 3, track = gh;
				int thumb = Math.max(18, Math.round(track * (gh / (float) (rows() * PITCH))));
				int ty = gy + Math.round((track - thumb) * (scroll / max));
				Glass.round(g, tx, gy, 3, track, 1, 0x18FFFFFF);
				Glass.round(g, tx, ty, 3, thumb, 1, 0x90FFFFFF);
			}
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		g.text(font, "Item Search", px + 10, py + 10, Ui.LABEL, false);
		Symbols.draw(g, Symbols.GEAR, gearX + 3, py + 9, 0xFFC8CCD6);
		boolean narrow = sideW == SIDE_ICON_W;
		for (int i = 0; i < SIDE.length; i++) {
			int by = sideY + i * pitch;
			int iy = by + (btnH - 16) / 2;
			ItemPictures.item(g, icons[i], sideX + 4, iy);
			if (!narrow) {
				String label = SIDE[i] == null ? "All" : SIDE[i].title;
				g.text(font, Texts.fit(font, label, sideW - 28), sideX + 24, by + (btnH - 8) / 2, Controls.tabText(SIDE[i] == source, 0f), false);
			}
		}
		grid(g, hx, hy);
		if (modal) picker(g, mx, my);
		else tooltips(g, mx, my, narrow);
	}

	private static boolean hit(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	/** The items in view: their tiles first (one glass element), then the items and their amounts. */
	private void grid(GuiGraphicsExtractor g, int mx, int my) {
		g.enableScissor(gx, gy, gx + gw, gy + gh);
		try {
			int first = Math.max(0, (int) (scroll / PITCH)), last = Math.min(rows(), first + gh / PITCH + 2);
			int base = gy - Math.round(scroll);
			Glass.begin();
			try {
				for (int r = first; r < last; r++) {
					for (int c = 0; c < cols; c++) {
						int i = r * cols + c;
						if (i >= shown.size()) break;
						ItemIndex.Entry e = shown.get(i);
						int cx = gx + c * PITCH, cy = base + r * PITCH;
						boolean hot = hit(mx, my, cx, cy, CELL, CELL) && hit(mx, my, gx, gy, gw, gh);
						if (hot) hovered = e;
						if (dev.skyglass.gui.Theme.classic()) Glass.flatSlot(g, cx, cy, CELL, CELL, hot ? 1f : 0f);
						else Glass.round(g, cx, cy, CELL, CELL, 4, hot ? Ui.CONTROL_HOT : 0x14FFFFFF);
						if (!ItemFinder.tile(g, e.stack, cx + 2, cy + 2, CELL - 4, CELL - 4)) Rarity.paint(g, e.stack, cx + 2, cy + 2, CELL - 4, CELL - 4);
					}
				}
			} finally {
				Glass.end(g);
			}
			for (int r = first; r < last; r++) {
				for (int c = 0; c < cols; c++) {
					int i = r * cols + c;
					if (i >= shown.size()) break;
					ItemIndex.Entry e = shown.get(i);
					int cx = gx + c * PITCH, cy = base + r * PITCH;
					ItemPictures.item(g, e.stack, cx + 3, cy + 3);
					String n = compact(e.total);
					if (!n.isEmpty()) g.text(font, n, cx + CELL - 1 - font.width(n), cy + CELL - 9, 0xFFFFFFFF, true);
				}
			}
		} finally {
			g.disableScissor();
		}
		String empty = null;
		if (all.isEmpty()) empty = "Nothing seen yet - open your backpacks, Ender Chest, wardrobe, Pets menu, sacks, museum and island chests once.";
		else if (shown.isEmpty()) empty = query.isBlank() ? "No items here" : "No items match '" + query.strip() + "'";
		if (empty != null) {
			String t = Texts.fit(font, empty, gw - 8);
			g.text(font, t, gx + (gw - font.width(t)) / 2, gy + gh / 2 - 4, Ui.WINDOW_NOTE, false);
		}
	}

	/** "999", "1k", "4.8k", "1.5m", "12m", "3.2b": one decimal below ten, cut rather than rounded; nothing for one. */
	static String compact(long n) {
		if (n <= 1) return "";
		if (n < 1000) return String.valueOf(n);
		String[] units = {"k", "m", "b", "t"};
		double v = n;
		int u = -1;
		while (v >= 1000 && u < units.length - 1) {
			v /= 1000;
			u++;
		}
		if (v < 10) {
			long tenths = (long) Math.floor(v * 10);
			return (tenths % 10 == 0 ? String.valueOf(tenths / 10) : tenths / 10 + "." + tenths % 10) + units[u];
		}
		return (long) Math.floor(v) + units[u];
	}

	private void tooltips(GuiGraphicsExtractor g, int mx, int my, boolean narrow) {
		if (hovered != null) {
			List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(minecraft, hovered.stack));
			lines.add(Component.empty());
			lines.add(Component.literal(hovered.places.size() == 1 ? "Location" : "Locations").withStyle(ChatFormatting.GRAY));
			List<ItemIndex.Place> ps = byAmount(hovered.places);
			for (int i = 0; i < Math.min(8, ps.size()); i++) {
				ItemIndex.Place p = ps.get(i);
				lines.add(Component.literal("• ").withStyle(ChatFormatting.GRAY)
						.append(Component.literal(p.label() + (p.count() > 1 ? " × " + String.format(Locale.ROOT, "%,d", p.count()) : "")).withStyle(ChatFormatting.AQUA)));
			}
			if (ps.size() > 8) lines.add(Component.literal("…and " + (ps.size() - 8) + " more locations").withStyle(ChatFormatting.GRAY));
			GlassTip.hint = GlassConfig.get().rarityTooltips ? Rarity.colorOf(hovered.stack) : -1;
			GlassTip.stack = hovered.stack;
			g.setComponentTooltipForNextFrame(font, lines, mx, my);
			return;
		}
		if (hit(mx, my, gearX, py + 6, 16, 16)) {
			g.setComponentTooltipForNextFrame(font, List.of(Component.literal("SkyGlass settings")), mx, my);
			return;
		}
		if (narrow) {
			for (int i = 0; i < SIDE.length; i++) {
				if (hit(mx, my, sideX, sideY + i * pitch, sideW, btnH)) {
					g.setComponentTooltipForNextFrame(font, List.of(Component.literal(SIDE[i] == null ? "All" : SIDE[i].title)), mx, my);
					return;
				}
			}
		}
	}

	private static List<ItemIndex.Place> byAmount(List<ItemIndex.Place> places) {
		List<ItemIndex.Place> ps = new ArrayList<>(places);
		ps.sort(Comparator.comparingLong(ItemIndex.Place::count).reversed());
		return ps;
	}

	// ------------------------------------------------------------------------------------------------ the picker

	private int pickX() {
		return (width - PICK_W) / 2;
	}

	private int pickY() {
		return (height - PICK_H) / 2;
	}

	/** The island chests among the places (for "Show all"). */
	private List<ItemIndex.Place> chests() {
		List<ItemIndex.Place> out = new ArrayList<>();
		for (ItemIndex.Place p : pickPlaces) if (p.source() == ItemIndex.Source.ISLAND) out.add(p);
		return out;
	}

	private void picker(GuiGraphicsExtractor g, int mx, int my) {
		g.fill(0, 0, width, height, 0x88000000);
		int x = pickX(), y = pickY();
		int listY = y + 40, listH = PICK_H - 48;
		float max = Math.max(0, pickPlaces.size() * (PICK_ROW + PICK_GAP) - PICK_GAP - listH);
		pickScroll = Math.max(0, Math.min(max, pickScroll));
		boolean showAll = chests().size() >= 2;
		int saX = x + PICK_W - 8 - 70, saY = y + 8;
		Glass.begin();
		try {
			Glass.window(g, x, y, PICK_W, PICK_H);
			if (showAll) Controls.button(g, font, texts, saX, saY, 70, 20, "Show all", Controls.Style.TINTED, hit(mx, my, saX, saY, 70, 20) ? 1f : 0f, 1f);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		g.text(font, Texts.fit(font, picking.name, PICK_W - (showAll ? 96 : 20)), x + 10, y + 10, Ui.LABEL, false);
		g.text(font, "Choose a location", x + 10, y + 23, Ui.WINDOW_NOTE, false);
		g.enableScissor(x + 6, listY, x + PICK_W - 6, listY + listH);
		try {
			int base = listY - Math.round(pickScroll);
			long now = System.currentTimeMillis();
			Glass.begin();
			try {
				for (int i = 0; i < pickPlaces.size(); i++) {
					int ry = base + i * (PICK_ROW + PICK_GAP);
					if (ry + PICK_ROW < listY || ry > listY + listH) continue;
					boolean hot = hit(mx, my, x + 8, ry, PICK_W - 16, PICK_ROW) && hit(mx, my, x, listY, PICK_W, listH);
					Controls.tab(g, x + 8, ry, PICK_W - 16, PICK_ROW, false, hot ? 1f : 0f, Ui.accent());
				}
			} finally {
				Glass.end(g);
			}
			for (int i = 0; i < pickPlaces.size(); i++) {
				int ry = base + i * (PICK_ROW + PICK_GAP);
				if (ry + PICK_ROW < listY || ry > listY + listH) continue;
				ItemIndex.Place p = pickPlaces.get(i);
				ItemPictures.item(g, iconOf(p.source()), x + 13, ry + 5);
				String n = "× " + String.format(Locale.ROOT, "%,d", p.count());
				int nx = x + PICK_W - 14 - font.width(n);
				g.text(font, Texts.fit(font, p.label(), nx - (x + 34) - 6), x + 34, ry + 4, Ui.LABEL, false);
				g.text(font, n, nx, ry + 9, 0xFF000000 | Glass.lighten(Ui.accent(), 0.35f), false);
				g.text(font, seen(p.seen(), now), x + 34, ry + 15, Ui.WINDOW_NOTE, false);
			}
		} finally {
			g.disableScissor();
		}
		if (showAll && hit(mx, my, saX, saY, 70, 20)) {
			g.setComponentTooltipForNextFrame(font, List.of(Component.literal("Light all " + chests().size() + " chests")), mx, my);
		}
	}

	/** "Live", "Seen just now", "Seen 5m ago", "Seen 3h ago", "Seen 2d ago". */
	static String seen(long at, long now) {
		if (at <= 0) return "Live";
		long s = Math.max(0, (now - at) / 1000);
		if (s < 60) return "Seen just now";
		if (s < 3600) return "Seen " + s / 60 + "m ago";
		if (s < 86400) return "Seen " + s / 3600 + "h ago";
		return "Seen " + s / 86400 + "d ago";
	}

	private void open(ItemIndex.Entry e) {
		if (e.places.size() == 1) {
			say(ItemFinder.go(e, e.places.get(0)));
			return;
		}
		picking = e;
		pickPlaces = byAmount(e.places);
		pickScroll = 0;
	}

	private static void say(String text) {
		if (text != null) LuckShow.say(text, PINK);
	}

	// ------------------------------------------------------------------------------------------------ input

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		double mx = e.x(), my = e.y();
		boolean right = dev.skyglass.util.Mc.button(e) == 1;
		if (picking != null) {
			int x = pickX(), y = pickY();
			if (!hit(mx, my, x, y, PICK_W, PICK_H)) {
				picking = null; // a click beside the picker closes it
				return true;
			}
			List<ItemIndex.Place> chests = chests();
			if (chests.size() >= 2 && hit(mx, my, x + PICK_W - 8 - 70, y + 8, 70, 20)) {
				ItemIndex.Entry it = picking;
				picking = null;
				say(ItemFinder.goChests(it, chests));
				return true;
			}
			int listY = y + 40, listH = PICK_H - 48;
			if (hit(mx, my, x + 8, listY, PICK_W - 16, listH)) {
				int i = (int) ((my - listY + pickScroll) / (PICK_ROW + PICK_GAP));
				double inRow = (my - listY + pickScroll) - i * (PICK_ROW + PICK_GAP);
				if (i >= 0 && i < pickPlaces.size() && inRow < PICK_ROW) {
					ItemIndex.Entry it = picking;
					picking = null;
					say(ItemFinder.go(it, pickPlaces.get(i)));
				}
			}
			return true;
		}
		if (hit(mx, my, gearX, py + 6, 16, 16)) {
			minecraft.gui.setScreen(new dev.skyglass.settings.SettingsScreen(this));
			return true;
		}
		if (skillShown && hit(mx, my, skillX, ctrlY, 78, 18)) {
			FinderCategory[] all = FinderCategory.values();
			int at = skill == null ? -1 : skill.ordinal();
			at = right ? at - 1 : at + 1;
			if (at < -1) at = all.length - 1;
			skill = at < 0 || at >= all.length ? null : all[at];
			lastSkill = skill;
			scroll = 0;
			return true;
		}
		if (hit(mx, my, sortX, ctrlY, 72, 18)) {
			sort = (sort + (right ? SORTS.length - 1 : 1)) % SORTS.length;
			return true;
		}
		if (hit(mx, my, dirX, ctrlY, 20, 18)) {
			ascending = !ascending;
			return true;
		}
		for (int i = 0; i < SIDE.length; i++) {
			if (hit(mx, my, sideX, sideY + i * pitch, sideW, btnH)) {
				source = SIDE[i];
				lastSource = source;
				scroll = 0;
				return true;
			}
		}
		if (hit(mx, my, gx, gy, gw, gh)) {
			int c = (int) ((mx - gx) / PITCH), r = (int) ((my - gy + scroll) / PITCH);
			double inX = (mx - gx) - c * PITCH, inY = (my - gy + scroll) - r * PITCH;
			int i = r * cols + c;
			if (c < cols && inX < CELL && inY < CELL && i >= 0 && i < shown.size()) open(shown.get(i));
			return true;
		}
		return super.mouseClicked(e, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (picking != null) pickScroll -= (float) sy * (PICK_ROW + PICK_GAP);
		else scroll -= (float) sy * PITCH;
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		int k = e.key();
		if (k == InputConstants.KEY_ESCAPE) {
			onClose(); // closes everything, the picker too
			return true;
		}
		if (k == InputConstants.KEY_BACKSPACE && !query.isEmpty()) {
			query = query.substring(0, query.length() - 1);
			lastQuery = query;
			scroll = 0;
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (picking != null || !e.isAllowedChatCharacter()) return false;
		if (query.length() < 40) {
			query += e.codepointAsString();
			lastQuery = query;
			scroll = 0;
		}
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
