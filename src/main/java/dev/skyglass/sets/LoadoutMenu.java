package dev.skyglass.sets;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.PageData;
import dev.skyglass.data.PageStore;
import dev.skyglass.data.Rarity;
import dev.skyglass.finder.ItemFinder;
import dev.skyglass.garden.Loadouts;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.gui.GlassTip;
import dev.skyglass.gui.ItemPictures;
import dev.skyglass.gui.Letters;
import dev.skyglass.gui.MenuSlots;
import dev.skyglass.gui.QuadBatch;
import dev.skyglass.gui.SlotText;
import dev.skyglass.gui.Theme;
import dev.skyglass.gui.TipScroll;
import dev.skyglass.inventory.PageFlip;
import dev.skyglass.inventory.SlotMarks;
import dev.skyglass.overlay.Overlay;
import dev.skyglass.overlay.OverlayStyle;
import dev.skyglass.overlay.ScreenKind;
import dev.skyglass.ui.Lux;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Loadouts menu with your loadouts at once (25.12.2026, asked for): two pages side by side - or all of them ({@link GlassConfig#loadoutAllPages}) -, every page
 * always at the same spot. On glass it has the look of the storage and wardrobe overlays ({@link OverlayStyle}): each page on a card, the open one lit, the loadout
 * you wear green, and - where the screen has room - the loadouts twice as big as your inventory. In Classic, or without glass menus, it is the menu it always was.
 * <p>
 * No command leads to a page, so the way there is Hypixel's own, and <b>every click of yours is one click in the real menu</b>: on a loadout of the open page the
 * click on that loadout; on one of another page a press of the arrow towards it - then its page is open, and the next click at the same spot is on the loadout
 * itself. SkyGlass clicks nothing alone and keeps no click for later: one that comes before the page is there does nothing.
 * <p>
 * The other pages are shown as you last saw them (data/PageStore, per profile). One you never opened has empty places until you go there.
 */
public class LoadoutMenu extends Overlay {
	private static final int SLOT = 18, COLS = 3, ROWS = 4;
	/** The game's own panel: from its edge to the first slot, to the first page (after the five columns with what you wear), between two pages, over the slots. */
	private static final int EDGE = 7, LEFT = EDGE + 5 * SLOT, GAP = 9, TOP = 17;
	/** On cards: around them, between them, the line with a card's name, around its slots; and what has to stay free above for the shortcuts. */
	private static final int PAD = 8, SPACE = 6, NAME = 13, RIM = 4, ABOVE = 30;
	/** How wide a button beside the inventory is there. */
	private static final int KEY = 60;
	/** How big a loadout can be there, the biggest that has room. */
	private static final int[] SIZES = {36, 27, SLOT};
	/** How long a pressed arrow has to bring its page until the next click counts again. */
	private static final long TURN_MS = 1500;
	private static final int WORN = 0xFF6BE88A;
	private static final Identifier CHEST = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png"), WELL = Identifier.withDefaultNamespace("container/slot"),
			LIGHT_BACK = Identifier.withDefaultNamespace("container/slot_highlight_back"), LIGHT_FRONT = Identifier.withDefaultNamespace("container/slot_highlight_front");

	/**
	 * The menu as it was when its last page was left: what you wear and the buttons are the same on every page and must not blink while the next one is on its way.
	 */
	private static ItemStack[] before = {};
	private static long beforeAt;

	private final PageStore store = PageStore.get();
	/** The open page, how many are shown, how many there are. */
	private final int page, pages, total;
	/** The server has filled this page; until then it is shown as it was. */
	private boolean loaded;
	/** The menu's own items as they are drawn while it is not filled yet. */
	private ItemStack[] shown = {};
	/** Where the menu has something beside the loadouts: at the left (what you wear, the trees, power stone and tuning) and in the row with Close, by column. */
	private int[] side = {}, foot = {};
	/** The columns that takes at the left, and the places with something in it there and in the row with Close. */
	private int worn = 4;
	private List<Integer> sideWells = List.of(), footWells = List.of();
	/** The loadout you wear: its page and its place there (0: not known). */
	private int wornPage, wornPlace;
	private int turnTo;
	private long turnedAt;
	private static long wheelAt;
	/** Your last press was beside the panel: only then its release belongs to the game (which drops what the mouse carries there). */
	private boolean beside;

	public LoadoutMenu(ContainerScreen screen, ScreenKind.Match match) {
		super(screen, match);
		page = Math.max(1, match.page());
		total = Math.max(page, match.pages());
		pages = shown(page, total);
		read();
		if (loaded) return;
		PageData known = known(page);
		arrange(System.currentTimeMillis() - beforeAt < 3000 ? before : known != null ? known.stacks : new ItemStack[0]);
		wear();
	}

	@Override
	protected boolean premium() {
		return glass();
	}

	// ------------------------------------------------------------------------------------------------ what is in it

	/** The first two pages and never less than up to the open one, or all of them. */
	static int shown(int page, int total) {
		return GlassConfig.get().loadoutAllPages ? total : Math.min(total, Math.max(page, 2));
	}

	private PageData known(int p) {
		return store.page("loadout:" + p);
	}

	@Override
	public void tick() {
		read();
	}

	@Override
	public void removed() {
		if (!loaded) return;
		before = shown;
		beforeAt = System.currentTimeMillis();
	}

	/** The open page as the server filled it: remembered for when another one is open. */
	private void read() {
		int rows = menu.getRowCount();
		ItemStack[] fresh = new ItemStack[rows * 9];
		boolean any = false;
		for (int i = 0; i < fresh.length; i++) {
			fresh[i] = menu.getSlot(i).getItem();
			any |= !loaded && !ItemUtil.isFiller(fresh[i]);
		}
		if (!loaded && !any) return;
		boolean news = store.getOrCreate("loadout:" + page, rows).update(fresh, screen.getTitle().getString(), page, total, rows);
		if (news) store.markDirty();
		if (loaded && !news) return;
		loaded = true;
		arrange(fresh);
		wear();
	}

	private void arrange(ItemStack[] stacks) {
		shown = stacks;
		List<Integer> left = new ArrayList<>(), rest = new ArrayList<>();
		int[] row = new int[9];
		Arrays.fill(row, -1);
		for (int i = 0; i < stacks.length; i++) {
			if (ItemUtil.isFiller(stacks[i]) || place(i) >= 0 || PageFlip.isArrow(stacks[i])) continue; // the arrows are the other pages' loadouts here
			if (i % 9 < 5 && i / 9 >= 1 && i / 9 <= ROWS) left.add(i);
			else if (i / 9 == 5) row[i % 9] = i;
			else rest.add(i); // nothing stands there today; whatever comes gets a free place beside Close
		}
		for (int k = 8; k >= 0 && !rest.isEmpty(); k--) if (row[k] < 0) row[k] = rest.removeLast();
		side = left.stream().mapToInt(Integer::intValue).toArray();
		foot = row;
		worn = Math.max(4, 1 + left.stream().mapToInt(i -> i % 9).max().orElse(0));
		sideWells = left.stream().map(i -> i % 9 + (i / 9 - 1) * worn).toList();
		footWells = java.util.stream.IntStream.range(0, 9).filter(k -> row[k] >= 0).boxed().toList();
	}

	/** Which loadout you wear: the open page tells it itself, for another one the name the game said last (or, before it said any, that page as you last saw it). */
	private void wear() {
		wornPage = 0;
		if (loaded && wears(page, "")) return;
		String name = Loadouts.worn();
		for (int p = 1; p <= pages; p++) if ((p != page || !loaded) && wears(p, name)) return;
	}

	private boolean wears(int p, String name) {
		for (int k = 0; k < COLS * ROWS; k++) {
			ItemStack s = item(p, k);
			if (s.isEmpty() || !(name.isEmpty() ? Loadouts.wornOne(ItemUtil.lore(s)) : name.equals(ItemUtil.name(s).strip()))) continue;
			wornPage = p;
			wornPlace = k;
			return true;
		}
		return false;
	}

	/** The loadout at a place of a page: from the open menu, else as it was last seen. */
	private ItemStack item(int p, int place) {
		return item(p, known(p), place);
	}

	private ItemStack item(int p, PageData d, int place) {
		int slot = Loadouts.SLOTS[place];
		if (p == page && loaded) return menu.getSlot(slot).getItem();
		return d == null || ItemUtil.isFiller(d.get(slot)) ? ItemStack.EMPTY : d.get(slot);
	}

	/** The place (from 0) of a slot among the twelve of a page, -1 for the menu's other slots. */
	static int place(int slot) {
		for (int k = 0; k < Loadouts.SLOTS.length; k++) if (Loadouts.SLOTS[k] == slot) return k;
		return -1;
	}

	// ------------------------------------------------------------------------------------------------ where it stands

	/**
	 * The panel and what is in it, everything from its corner: {@code beside} pages next to each other, {@code cell}: how big a loadout is, where the slots of what
	 * you wear and of the first page begin, how far it is to the next page and to the next line of them, the row with Close, the inventory ({@code -1}: no room for
	 * it). {@code cards}: with a header, each page on a card, and buttons in place of that row.
	 */
	record Layout(int x, int y, int w, int h, int beside, int cell, int left, int first, int top, int stepX, int stepY, int foot, int inventory, boolean cards) {
		int pageX(int page) {
			return x + first + (page - 1) % beside * stepX;
		}

		int pageY(int page) {
			return y + top + (page - 1) / beside * stepY;
		}

		/** Nine slots in the middle of the panel. */
		int nineX() {
			return x + (w - 9 * SLOT) / 2;
		}

		/** On cards the menu's other entries (Close) are buttons at the right of the inventory: the {@code i}-th from the right. */
		int keyX(int i) {
			return x + w - PAD - KEY - i * (KEY + 4);
		}
	}

	/** {@code worn}: the columns with what you wear. */
	static Layout layout(int pages, int worn, int width, int height, boolean glass) {
		for (int c : glass ? SIZES : new int[0]) {
			int gear = worn * c + 2 * RIM - 1, step = COLS * c + 2 * RIM - 1 + SPACE, beside = Math.clamp((width - 4 * PAD - gear) / step, 1, pages);
			int lines = (pages + beside - 1) / beside, line = NAME + ROWS * c - 1 + RIM + SPACE, w = 2 * PAD + gear + beside * step;
			int inventory = OverlayStyle.HEAD + PAD + lines * line + RIM, high = 4 * SLOT + 3, foot = inventory + (high - OverlayStyle.CONTROL) / 2, h = inventory + high + RIM + PAD;
			if (w + 2 * PAD > width || h + 2 * ABOVE > height) continue;
			return new Layout((width - w) / 2, (height - h) / 2, w, h, beside, c, PAD + RIM, PAD + gear + SPACE + RIM, OverlayStyle.HEAD + PAD + NAME, step, line, foot, inventory, true);
		}
		int one = COLS * SLOT + GAP, beside = Math.clamp((width - 8 - LEFT - EDGE + GAP) / one, 1, pages), lines = (pages + beside - 1) / beside;
		int w = LEFT + beside * one - GAP + EDGE, foot = lines * (TOP + ROWS * SLOT), h = foot + SLOT + 97; // as high as Minecraft's: 97 from the last row to the bottom
		boolean room = h <= height;
		if (!room) h = foot + SLOT + EDGE;
		w = Math.max(9 * SLOT + 2 * EDGE, w);
		return new Layout((width - w) / 2, Math.max(0, (height - h) / 2), w, h, beside, SLOT, EDGE, LEFT, TOP, one, ROWS * SLOT + TOP, foot, room ? foot + SLOT + 14 : -1, false);
	}

	private Layout layout(int width, int height) {
		return layout(pages, worn, width, height, glass());
	}

	/** Whether the menu is one of glass, like all the others then. */
	private static boolean glass() {
		return GlassConfig.get().glassInventory && !Theme.classic();
	}

	@Override
	public int[] box() {
		Layout l = layout(screen.width, screen.height);
		return new int[] {l.x, l.y, l.w, l.h};
	}

	// ------------------------------------------------------------------------------------------------ the picture

	/** Something in a slot of this {@code size}: {@code slot} of the open menu (-1: not in it), or the loadout at a place of a page. */
	private record Cell(int x, int y, int size, ItemStack stack, int slot, int page, int place) {
	}

	private List<Cell> cells(Layout l) {
		List<Cell> out = new ArrayList<>(100);
		for (int i : side) out.add(own(l.x + l.left + i % 9 * l.cell, l.y + l.top + (i / 9 - 1) * l.cell, l.cell, i));
		for (int p = 1; p <= pages; p++) {
			PageData d = known(p);
			for (int k = 0; k < COLS * ROWS; k++)
				out.add(new Cell(l.pageX(p) + k % COLS * l.cell, l.pageY(p) + k / COLS * l.cell, l.cell, item(p, d, k), p == page && loaded ? Loadouts.SLOTS[k] : -1, p, k));
		}
		if (!l.cards) for (int k = 0; k < foot.length; k++) if (foot[k] >= 0) out.add(own(l.nineX() + k * SLOT, l.y + l.foot, SLOT, foot[k]));
		int first = menu.getRowCount() * 9;
		if (l.inventory >= 0) for (int k = 0; k < 36 && first + k < menu.slots.size(); k++) {
			Slot s = menu.getSlot(first + k);
			out.add(new Cell(l.nineX() + k % 9 * SLOT, l.y + l.inventory + k / 9 * SLOT + (k >= 27 ? 4 : 0), SLOT, s.getItem(), s.index, 0, 0));
		}
		return out;
	}

	private Cell own(int x, int y, int size, int slot) {
		return new Cell(x, y, size, loaded ? menu.getSlot(slot).getItem() : shown[slot], loaded ? slot : -1, 0, 0);
	}

	@Override
	public void extract(GuiGraphicsExtractor g, int mx, int my) {
		boolean glass = glass();
		int was = glass ? Letters.begin() : Letters.beginGame(); // on glass SkyGlass's letters, else those of every other menu
		try {
			if (glass) beginFrame(g, mx, my);
			else {
				hits.clear();
				mouseX = mx;
				mouseY = my;
				screen.extractTransparentBackground(g);
			}
			Layout l = layout(g.guiWidth(), g.guiHeight());
			List<Cell> cells = cells(l);
			Cell over = null;
			for (Cell c : cells) if (hovered(c.x, c.y, c.size, c.size)) over = c;
			boolean live = over != null && over.slot >= 0, tip = !live || MenuSlots.tip(menu.getSlot(over.slot));
			if (screen instanceof GlassContainers.Access a) a.skyglass$hover(live && !waiting() ? menu.getSlot(over.slot) : null);
			if (glass) onGlass(g, l, cells, over);
			else asChest(g, l, cells, over);
			for (Cell c : cells) click(c, c == over && tip);
			if (over == null) TipScroll.hover(-1);
			else if (!live) {
				TipScroll.hover(100 * over.page + over.place);
				GlassTip.hint = GlassConfig.get().rarityTooltips && !over.stack.isEmpty() ? Rarity.colorOf(over.stack) : -1;
				GlassTip.stack = over.stack;
			}
			endFrame(g, mx, my);
		} finally {
			MenuSlots.tipDone();
			Letters.end(was);
		}
	}

	/** How lit every slot is. They stand at the same spots on every page, so the light stays under the mouse while a page turns. */
	private static float[] lights = {};
	private static long lightsAt;
	private ItemStack icon;
	/** The cards, the hollows and the light of what lies in them as one piece: put together again only when something in it is another (26.12.2026). */
	private QuadBatch.Mesh ground;
	private final Since grounds = new Since();

	/** On glass: the window of the other overlays, every page on a card of its own. */
	private void onGlass(GuiGraphicsExtractor g, Layout l, List<Cell> cells, Cell over) {
		int open = waiting() ? turnTo : page, accent = GlassConfig.get().accent & 0xFFFFFF, c = l.cell, gear = worn * c + 2 * RIM - 1, wide = COLS * c + 2 * RIM - 1;
		int high = NAME + ROWS * c - 1 + RIM;
		if (lights.length != cells.size() || System.currentTimeMillis() - lightsAt > 600) lights = new float[cells.size()];
		lightsAt = System.currentTimeMillis();
		float in = appear(0), step = anim.dt() * 9f;
		if (in != 1f) scaleAround(g, l.x + l.w / 2f, l.y + l.h / 2f, in);
		OverlayStyle.window(g, l.x, l.y, l.w, l.h);
		if (l.cards) {
			String on = wornPage > 0 ? ItemUtil.name(item(wornPage, wornPlace)).strip() : Loadouts.worn(); // it may be one of a page that is not shown
			if (icon == null) icon = new ItemStack(Items.ARMOR_STAND);
			OverlayStyle.header(g, font, l.x, l.y, l.w - 12, icon, "Loadouts", open != page ? "Opening page " + open + " ..."
					: on.isEmpty() ? pages + " pages" : on + " equipped", open != page);
		}
		float[] near = new float[pages + 1]; // how far each card is lit by the mouse
		boolean[] unseen = new boolean[pages + 1];
		for (int p = 1; p <= pages; p++) {
			unseen[p] = p != page && known(p) == null;
			near[p] = l.cards ? anim.toward("page" + p, p != open && hovered(l.pageX(p) - RIM, l.pageY(p) - NAME, wide, high)) : 0;
		}
		boolean finding = ItemFinder.active();
		int[] glow = new int[cells.size()]; // the rarity of what lies in each slot; -1: none, -2: a loadout without one that is one click away
		for (int i = 0; i < glow.length; i++) {
			Cell e = cells.get(i);
			glow[i] = e.stack.isEmpty() || finding && ItemFinder.wanted(e.stack) ? -1 : Rarity.colorOf(e.stack);
			if (glow[i] < 0 && !e.stack.isEmpty() && e.page > 0 && e.page == open && !(finding && ItemFinder.wanted(e.stack))) glow[i] = -2;
		}
		if (grounds.changed(l, style, accent, open, near, unseen, glow, sideWells, footWells, worn)) ground = Glass.mesh(() -> {
			if (l.cards) {
				OverlayStyle.card(g, l.x + PAD, l.y + l.top - NAME, gear, high, 0, false, 0);
				if (l.inventory >= 0) OverlayStyle.card(g, l.nineX() - RIM, l.y + l.inventory - RIM, 9 * SLOT + 2 * RIM - 1, 4 * SLOT + 3 + 2 * RIM, 0, false, 0);
			}
			for (int p = 1; p <= pages; p++) {
				int x = l.pageX(p) - RIM, y = l.pageY(p) - NAME;
				if (l.cards && unseen[p] && p != open) OverlayStyle.blank(g, x, y, wide, high, near[p]);
				else if (l.cards) OverlayStyle.card(g, x, y, wide, high, near[p], p == open, 0);
				if (!unseen[p] || !l.cards) OverlayStyle.wells(g, l.pageX(p), l.pageY(p), PLACES, COLS, c);
			}
			OverlayStyle.wells(g, l.x + l.left, l.y + l.top, sideWells, worn, c);
			if (!l.cards) OverlayStyle.wells(g, l.nineX(), l.y + l.foot, footWells, 9, SLOT);
			if (l.inventory >= 0) OverlayStyle.wells(g, l.nineX(), l.y + l.inventory, 4, SLOT, SLOT, 4);
			for (int i = 0; i < glow.length; i++) {
				Cell e = cells.get(i);
				if (glow[i] >= 0) OverlayStyle.prize(g, e.stack, e.x, e.y, e.size - 1, e.size - 1);
				else if (glow[i] == -2) OverlayStyle.shine(g, e.x, e.y, e.size - 1, e.size - 1, accent, 0.5f);
			}
		});
		Glass.begin(); // all of it and what moves on it as one element
		try {
			Glass.stamp(g, ground, 0, 0);
			for (int i = 0; i < glow.length; i++) {
				Cell e = cells.get(i);
				int side = e.size - 1;
				lights[i] = e == over ? Math.min(1f, lights[i] + step) : Math.max(0f, lights[i] - step);
				if (finding && !e.stack.isEmpty()) ItemFinder.tile(g, e.stack, e.x, e.y, side, side);
				OverlayStyle.lit(g, e.x, e.y, side, side, lights[i]);
				if (e.page > 0 && e.page == wornPage && e.place == wornPlace) OverlayStyle.mark(g, e.x, e.y, side, side, WORN);
			}
		} finally {
			Glass.end(g);
		}
		names(g, l, open, wide, high);
		if (l.cards) keys(g, l);
		for (Cell e : cells) if (!e.stack.isEmpty()) {
			float to = sharp(e.size - 2), s = to / 16f, px = Glass.hp(), at = Math.round((e.size - 1 - to) / 2 / px) * px;
			g.pose().pushMatrix();
			try {
				g.pose().translate(e.x + at, e.y + at);
				g.pose().scale(s, s);
				ItemPictures.item(g, font, e.stack, 0, 0);
				if (e.slot >= 0) {
					Slot slot = menu.getSlot(e.slot);
					g.pose().translate(-slot.x, -slot.y);
					MenuSlots.over(screen, g, slot);
				} else SlotText.draw(g, e.stack, screen, -1, -1);
			} finally {
				g.pose().popMatrix();
			}
		}
		if (in != 1f) g.pose().popMatrix();
	}

	/** Every place of a page. */
	private static final List<Integer> PLACES = java.util.stream.IntStream.range(0, COLS * ROWS).boxed().toList();

	/** What is written on glass: over each page its number - the open one says so -, and a click there is the arrow towards it, as everywhere on the page's card. */
	private void names(GuiGraphicsExtractor g, Layout l, int open, int wide, int high) {
		int quiet = OverlayStyle.quiet(0xB0C2CCDA);
		if (l.cards) Glass.text(g, font, "Equipped", l.x + PAD + 6, l.y + l.top - NAME + 3, quiet);
		else {
			g.text(font, Lux.title(match.name(), GlassConfig.get().accent & 0xFFFFFF), l.x + 8, l.y + 5, 0xFFFFFFFF, false);
			if (l.inventory >= 0) Glass.text(g, font, "Inventory", l.nineX() + 1, l.y + l.inventory - 11, quiet);
		}
		for (int p = 1; p <= pages; p++) {
			int x = l.pageX(p) - RIM, y = l.pageY(p) - NAME, to = p;
			String n = String.valueOf(p);
			if (l.cards) {
				String name = "Page " + n;
				Glass.text(g, font, name, x + 6, y + 3, p == open ? 0xFFFFFFFF : quiet);
				int label = OverlayStyle.labelW(font, "OPEN");
				if (p == open && font.width(name) + label + 14 <= wide) OverlayStyle.label(g, font, "OPEN", x + wide - label - 4, y + 2, GlassConfig.get().accent & 0xFFFFFF);
				if (p != open && p != page && known(p) == null) {
					String t = "Click to load";
					if (font.width(t) <= wide - 6) Glass.text(g, font, t, x + (wide - font.width(t)) / 2, y + high / 2, Glass.lerp(OverlayStyle.quiet(0x70B8C4D6), 0xD0FFFFFF, anim.toward("page" + p, hovered(x, y, wide, high))));
				}
			} else if (p == open) OverlayStyle.label(g, font, n, l.pageX(p) + (COLS * SLOT - OverlayStyle.labelW(font, n)) / 2f, l.pageY(p) - 12, GlassConfig.get().accent & 0xFFFFFF);
			else Glass.text(g, font, n, l.pageX(p) + (COLS * SLOT - font.width(n)) / 2, l.pageY(p) - 11, quiet);
			if (p != page) addHit(l.cards ? x : l.pageX(p), l.cards ? y : l.pageY(p) - TOP, l.cards ? wide : COLS * SLOT, l.cards ? high : TOP).onClick((button, shift, ctrl) -> turn(to > page));
		}
	}

	/** The menu's other entries as buttons, the last one at the right; each click is one on its slot. */
	private void keys(GuiGraphicsExtractor g, Layout l) {
		int room = (l.nineX() - RIM - l.x - PAD) / (KEY + 4);
		for (int i = 0; i < Math.min(room, footWells.size()); i++) {
			int slot = foot[footWells.get(footWells.size() - 1 - i)], x = l.keyX(i), y = l.y + l.foot;
			ItemStack stack = loaded ? menu.getSlot(slot).getItem() : shown[slot];
			OverlayStyle.button(g, font, x, y, KEY, OverlayStyle.CONTROL, Glass.ellipsize(font, ItemUtil.name(stack).strip(), KEY - 8), false,
					anim.toward("key" + i, hovered(x, y, KEY, OverlayStyle.CONTROL)));
			addHit(x, y, KEY, OverlayStyle.CONTROL).onClick((button, shift, ctrl) -> press(loaded ? slot : -1, button, shift)).tip(stack);
		}
	}

	/** Without glass: Minecraft's own chest, and everything in it as in every chest. */
	private void asChest(GuiGraphicsExtractor g, Layout l, List<Cell> cells, Cell over) {
		chest(g, l.x, l.y, l.w, l.h);
		for (Cell c : cells) g.blitSprite(RenderPipelines.GUI_TEXTURED, WELL, c.x, c.y, SLOT, SLOT);
		int ink = 0xFF404040, faint = 0xFF8B8B8B, open = waiting() ? turnTo : page;
		g.text(font, match.name(), l.x + 8, l.y + 6, ink, false);
		if (l.inventory >= 0) g.text(font, Component.translatable("container.inventory"), l.nineX() + 1, l.y + l.inventory - 11, ink, false);
		for (int p = 1; p <= pages; p++) {
			String n = String.valueOf(p);
			g.text(font, n, l.pageX(p) + (COLS * SLOT - font.width(n)) / 2 + 1, l.pageY(p) - 11, p == open ? ink : faint, false);
			int to = p;
			if (p != page) addHit(l.pageX(p), l.pageY(p) - TOP, COLS * SLOT, TOP).onClick((button, shift, ctrl) -> turn(to > page));
		}
		if (over != null) g.blitSprite(RenderPipelines.GUI_TEXTURED, LIGHT_BACK, over.x - 3, over.y - 3, 24, 24);
		for (Cell c : cells) {
			if (c.slot >= 0) live(g, menu.getSlot(c.slot), c.x + 1, c.y + 1);
			else if (!c.stack.isEmpty()) {
				if (GlassConfig.get().rarityMenus) Rarity.paint(g, c.stack, c.x, c.y, SLOT, SLOT);
				ItemPictures.item(g, font, c.stack, c.x + 1, c.y + 1);
				SlotText.draw(g, c.stack, screen, c.x, c.y);
			}
		}
		Glass.begin(); // the other pages step back a little: a click there turns the page first
		try {
			for (Cell c : cells) if (c.page > 0 && c.page != page && c != over) Glass.rect(g, c.x + 1, c.y + 1, c.x + SLOT - 1, c.y + SLOT - 1, 0x80C6C6C6);
		} finally {
			Glass.end(g);
		}
		for (Cell c : cells) if (c.page > 0 && c.page == wornPage && c.place == wornPlace) SlotMarks.frame(g, c.x, c.y, WORN);
		if (over != null) g.blitSprite(RenderPipelines.GUI_TEXTURED, LIGHT_FRONT, over.x - 3, over.y - 3, 24, 24);
	}

	/** A slot of the open menu, wherever it stands here: all that SkyGlass draws on slots measures from the slot's own place. */
	private void live(GuiGraphicsExtractor g, Slot slot, int x, int y) {
		g.pose().pushMatrix();
		try {
			g.pose().translate(x - slot.x, y - slot.y);
			MenuSlots.under(g, slot);
			if (slot.hasItem()) ItemPictures.item(g, font, slot.getItem(), slot.x, slot.y);
			MenuSlots.over(screen, g, slot);
		} finally {
			g.pose().popMatrix();
		}
	}

	/** Minecraft's own chest as wide and as high as it has to be: its title strip, the strip between chest and inventory over and over, its lower edge. */
	private static void chest(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		int[][] strips = {{0, 0, TOP, TOP}, {TOP, 127, h - TOP - EDGE, 10}, {h - EDGE, 215, EDGE, EDGE}}; // from the top, in the texture, its height, there
		for (int[] s : strips) {
			g.blit(RenderPipelines.GUI_TEXTURED, CHEST, x, y + s[0], 0f, s[1], EDGE, s[2], EDGE, s[3], 256, 256);
			g.blit(RenderPipelines.GUI_TEXTURED, CHEST, x + EDGE, y + s[0], EDGE, s[1], w - 2 * EDGE, s[2], 162, s[3], 256, 256);
			g.blit(RenderPipelines.GUI_TEXTURED, CHEST, x + w - EDGE, y + s[0], 169f, s[1], EDGE, s[2], EDGE, s[3], 256, 256);
		}
	}

	// ------------------------------------------------------------------------------------------------ the clicks

	private void click(Cell c, boolean tip) {
		Hit h = addHit(c.x, c.y, c.size, c.size);
		if (c.page == 0 || c.page == page) {
			h.onClick((button, shift, ctrl) -> press(c.slot, button, shift));
			if (tip) h.tip(c.stack);
		} else {
			h.onClick((button, shift, ctrl) -> turn(c.page > page));
			if (tip) h.tip(tip(c));
		}
	}

	/** One click on a slot of the open menu, past the guards every menu has. */
	private void press(int slot, int button, boolean shift) {
		if (slot < 0 || button != 0 && button != 1 || waiting()) return;
		ContainerInput type = shift ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP;
		if (!MenuSlots.blocks(screen, menu, menu.getSlot(slot), slot, button, type)) sendClick(slot, button, type);
	}

	/** One press of an arrow, as far as the pages shown go. While its page is on the way nothing else is pressed: a second press would turn one page too many. */
	private void turn(boolean next) {
		if (waiting() || next && page >= pages) return;
		Slot arrow = PageFlip.arrow(menu, next);
		if (arrow == null) return;
		turnTo = page + (next ? 1 : -1);
		turnedAt = System.currentTimeMillis();
		sendClick(arrow.index, 0, ContainerInput.PICKUP);
	}

	private boolean waiting() {
		return turnedAt > 0 && System.currentTimeMillis() - turnedAt < TURN_MS;
	}

	/** The tooltip of a loadout on another page: Hypixel's, and in place of its last lines the clicks that lead there. */
	private List<Component> tip(Cell c) {
		List<Component> out = new ArrayList<>();
		boolean equip = false;
		if (c.stack.isEmpty()) out.add(Component.literal("Page " + c.page + (known(c.page) == null ? " - not seen yet" : "")));
		else for (Component line : Screen.getTooltipFromItem(mc, c.stack)) {
			String s = line.getString().strip();
			equip |= s.startsWith(Loadouts.EQUIP);
			if (!s.startsWith(Loadouts.EQUIP) && !s.startsWith(Loadouts.EDIT)) out.add(line);
		}
		for (String s : way(page, c.page, equip)) out.add(Component.literal(s).withStyle(ChatFormatting.YELLOW));
		return out;
	}

	/** "1st click: page 2", "2nd click: equip". */
	static List<String> way(int from, int to, boolean equip) {
		List<String> out = new ArrayList<>();
		for (int p = from; p != to; ) {
			p += p < to ? 1 : -1;
			out.add(nth(out.size() + 1) + " click: page " + p);
		}
		if (equip) out.add(nth(out.size() + 1) + " click: equip");
		return out;
	}

	private static String nth(int n) {
		return n + (n == 1 ? "st" : n == 2 ? "nd" : n == 3 ? "rd" : "th");
	}

	// ------------------------------------------------------------------------------------------------ the rest of the screen stays the game's

	/** On the panel - or on the last two pixels of the game's own slots, which lie hidden under it and reach out below. */
	private boolean here(double x, double y) {
		int[] b = box();
		int h = 114 + menu.getRowCount() * SLOT; // the game's own panel: as every chest's, in the middle
		return Glass.inside((int) x, (int) y, b[0], b[1], b[2], b[3])
				|| y >= b[1] + b[3] && Glass.inside((int) x, (int) y, (screen.width - 176) / 2, (screen.height - h) / 2, 176, h);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e) {
		beside = !here(e.x(), e.y());
		return !beside && super.mouseClicked(e);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		return !beside || here(e.x(), e.y());
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		return !beside || here(e.x(), e.y());
	}

	/** The wheel turns the pages as in every menu (inventory/PageFlip), a tooltip taller than the screen comes first. */
	@Override
	public boolean mouseScrolled(double x, double y, double sx, double sy) {
		if (TipScroll.wheel(sy)) return true;
		if (!here(x, y)) return false; // what stands beside it may have a list of its own
		long now = System.currentTimeMillis();
		if (sy == 0 || !GlassConfig.get().pageFlip || now - wheelAt < 300) return true;
		wheelAt = now;
		turn(sy < 0);
		return true;
	}

	/** The arrow keys press the arrows, once each - unless you are typing in a field beside the menu. */
	@Override
	public boolean keyPressed(KeyEvent e) {
		if ((e.isLeft() || e.isRight()) && !(screen.getFocused() instanceof EditBox)) {
			turn(e.isRight());
			return true;
		}
		return super.keyPressed(e);
	}
}
