package dev.skyglass.storage;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.PageData;
import dev.skyglass.data.PageStore;
import dev.skyglass.gui.Anim;
import dev.skyglass.gui.Glass;
import dev.skyglass.overlay.Overlay;
import dev.skyglass.overlay.OverlayStyle;
import dev.skyglass.overlay.ScreenKind;
import dev.skyglass.overlay.Scroll;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Compact glass overlay for Ender Chest, Backpack and Storage menus. All pages are shown at once; the page that is
 * currently open is "live" (its slots are the real menu slots), the others come from the cache and open on click.
 * <p>
 * New on 25.12.2026 (asked for: glassy, simpler, thrilling): what steers it stands in the header - which pages, the search, the way to the normal menu -,
 * a card shows only its name and its items until the mouse is on it, and beside the inventory there are three buttons left.
 */
public final class StorageOverlay extends Overlay {
	/** UI state that survives switching from one page (= one new screen) to the next. */
	private static final class Ui {
		String search = "";
		final Scroll scroll = new Scroll();
		int tab; // 0 all, 1 ender chests, 2 backpacks
		boolean focused;
	}

	private static final Ui UI = new Ui();

	/** AI 10.4: the Agent Pet found an item on a storage page - the overlay opens searching for it (that item marked, nothing clicked). */
	public static void search(String words) {
		UI.tab = 0;
		UI.search = words == null ? "" : words.strip().toLowerCase(java.util.Locale.ROOT);
		UI.focused = false;
	}

	private static final int PAD = 8;
	private static final int CARD_PAD = 4;
	private static final int CARD_HEADER = 13;
	private static final int GAP = 6;
	private static final int HEADER = OverlayStyle.HEAD, CONTROL = OverlayStyle.CONTROL;
	private static final String[] TABS = {"All", "Ender Chest", "Backpacks"};

	private final PageStore store = PageStore.get();
	private final String liveKey;
	private final String namespace;
	private final boolean overview;
	private int rowsContent;
	/** Menu rows at the top / bottom of a page that only hold the menu's own buttons (back, close, page icons). */
	private int topSkip = 1, bottomSkip;
	private int rowTick;
	private boolean sawContent;
	private String status = "";
	private long statusUntil;

	// layout results needed by input handlers
	private int bodyX, bodyY, bodyW, bodyH;
	private ItemStack icon;

	private record Ref(String key, String label, boolean ender, int number) {
	}

	/** A page as a card: what about it stays the same from one frame to the next. */
	private final class Card {
		private final Ref r;
		private final String light;
		private final boolean live, fav;
		private final PageData data;
		private final int h;
		private final ClickAction go;
		private int room = -1, labelW;
		private String label;

		private Card(Ref r, int cell) {
			this.r = r;
			light = "card:" + r.key();
			live = r.key().equals(liveKey);
			fav = GlassConfig.get().isFavoritePage(r.key());
			data = store.page(r.key());
			h = cardH(r, cell);
			go = (b, s, c) -> open(r);
		}

		/** Its name, as long as there is room for it. */
		private String label(int max) {
			if (max == room) return label;
			room = max;
			String s = r.label();
			if (font.width(s) > max) s = s.replace("Ender Chest ", "Ender ").replace("Backpack ", "Pack ");
			label = Glass.ellipsize(font, s, max);
			labelW = font.width(label);
			return label;
		}
	}

	/** Which pages there are and how big everything is: worked out again only when the pages, the window or a setting changed (26.12.2026: before in every frame). */
	private static final class Plan {
		private List<Ref> all;
		private final List<Card> cards = new ArrayList<>();
		private int cols, cell, cellW, cardW, gridW, contentH, invW, invH, bottomW, panelW, panelH;
		private int[] rows;
		private boolean balanced;
	}

	private static final int NAV = 84, BAND = 8, MARGIN = 8;
	private final Since planned = new Since(), searched = new Since();
	private Plan plan;
	private String[] terms;

	public StorageOverlay(ContainerScreen screen, ScreenKind.Match match) {
		super(screen, match);
		this.overview = match.kind() == ScreenKind.STORAGE_OVERVIEW;
		this.namespace = dev.skyglass.rift.RiftRun.here() ? "rift:" : "";
		this.liveKey = namespace + switch (match.kind()) {
			case ENDER_CHEST -> "ec:" + match.page();
			case BACKPACK -> "bp:" + match.page();
			default -> "overview";
		};
		this.rowsContent = overview ? menu.getRowCount() : Math.max(1, menu.getRowCount() - 1);
		snapshot();
		refreshRows();
	}

	// ------------------------------------------------------------------------------------------ data ------------

	@Override
	public void tick() {
		snapshot();
		if (++rowTick % 10 == 0) refreshRows();
	}

	/**
	 * Hypixel's Ender Chest and Backpack pages keep the menu's own buttons (back, close, ...) in the top row of the
	 * container; every row below it is storage, the bottom row included. The buttons are left out of the page cards.
	 */
	private void refreshRows() {
		topSkip = GlassConfig.get().storageHideButtons ? 1 : 0;
		bottomSkip = 0;
	}

	private int navRow(int rows) {
		return topSkip > 0 ? 0 : rows - 1;
	}

	/** Copies the live menu into the page cache (ignored while the server has not filled the menu yet). */
	private void snapshot() {
		if (!namespace.isEmpty() && !GlassConfig.get().riftStorage) return;
		int rows = menu.getRowCount();
		ItemStack[] fresh = new ItemStack[rows * 9];
		boolean any = false;
		for (int i = 0; i < fresh.length; i++) {
			fresh[i] = menu.getSlot(i).getItem();
			if (!ItemUtil.isFiller(fresh[i])) any = true;
		}
		if (!any && !sawContent) return;
		sawContent |= any;
		PageData d = store.getOrCreate(liveKey, rows);
		if (d.update(fresh, screen.getTitle().getString(), match.page(), match.pages(), rows)) store.markDirty();
	}

	/** The pages of a tab: 0 all, 1 ender chests, 2 backpacks; the favourites first. */
	private List<Ref> refs(int tab) {
		List<Ref> out = new ArrayList<>();
		if (tab != 2) {
			for (int n = 1; n <= 9; n++) {
				if (isLockedEnder(n)) continue;
				out.add(new Ref(namespace + "ec:" + n, "Ender Chest " + n, true, n));
			}
		}
		if (tab != 1) {
			List<Integer> nums = new ArrayList<>();
			for (String k : store.all().keySet()) {
				if (k.startsWith(namespace + "bp:")) {
					try {
						nums.add(Integer.parseInt(k.substring(namespace.length() + 3)));
					} catch (NumberFormatException ignored) {
					}
				}
			}
			PageData ov = store.page(namespace + "overview");
			if (ov != null) {
				for (int slot = 27; slot <= 44 && slot < ov.stacks.length; slot++) {
					ItemStack s = ov.stacks[slot];
					String n = ItemUtil.name(s).toLowerCase(Locale.ROOT);
					if (ItemUtil.isFiller(s) || n.contains("locked") || n.contains("empty") || !n.contains("backpack")) continue;
					int num = slot - 26;
					if (!nums.contains(num)) nums.add(num);
				}
			}
			nums.sort(Comparator.naturalOrder());
			for (int n : nums) out.add(new Ref(namespace + "bp:" + n, "Backpack " + n, false, n));
		}
		GlassConfig c = GlassConfig.get();
		out.sort(Comparator.comparing((Ref r) -> c.isFavoritePage(r.key()) ? 0 : 1));
		return out;
	}

	private boolean isLockedEnder(int n) {
		PageData ov = store.page(namespace + "overview");
		if (ov == null) return false;
		int slot = 9 + n - 1;
		if (slot >= ov.stacks.length) return false;
		ItemStack s = ov.stacks[slot];
		return !s.isEmpty() && ItemUtil.name(s).toLowerCase(Locale.ROOT).contains("locked");
	}

	/** Button label and the command that opens the menu. */
	private static final String[][] TOOLKITS = {{"Farming", "farmingtoolkit"}, {"Hunting", "huntingtoolkit"}};

	private void open(Ref r) {
		if (r.key().equals(liveKey)) return;
		boolean ok = sendCommand((r.ender() ? "enderchest " : "backpack ") + r.number());
		if (ok) setStatus("Opening " + r.label() + "...");
	}

	private void setStatus(String s) {
		status = s;
		statusUntil = System.currentTimeMillis() + 1800;
	}

	// ------------------------------------------------------------------------------------------ rendering --------

	@Override
	protected boolean premium() {
		return true;
	}

	@Override
	public void extract(GuiGraphicsExtractor g, int mx, int my) {
		cardIndex = 0;
		beginFrame(g, mx, my);
		GlassConfig cfg = GlassConfig.get();
		int W = g.guiWidth(), H = g.guiHeight();
		if (planned.changed(W, H, store.version(), style, UI.tab, topSkip, cfg.storageColumns, cfg.storageRows, cfg.itemScale, cfg.widthScale, List.copyOf(cfg.favoritePages))) plan = plan(cfg, W, H);
		Plan p = plan;
		if (searched.changed(UI.search)) terms = ItemUtil.terms(UI.search);
		boolean searching = terms.length > 0;
		int panelX = (W - p.panelW) / 2;
		int panelY = (H - p.panelH) / 2;
		bodyX = panelX + (p.panelW - p.gridW) / 2;
		bodyY = panelY + HEADER + PAD;
		bodyW = p.gridW;
		bodyH = p.panelH - fixed(p);

		// ---- the window and its header: a quiet line says how many pages there are, what the search found or what happens
		OverlayStyle.window(g, panelX, panelY, p.panelW, p.panelH);
		int found = 0, on = 0;
		if (searching) for (Card c : p.cards) {
			int n = look(c.r, terms).count();
			found += n;
			if (n > 0) on++;
		}
		boolean news = System.currentTimeMillis() < statusUntil;
		String line = news ? status : !searching ? p.cards.size() + " pages" : found == 0 ? "Nothing found" : found + " found on " + on + (on == 1 ? " page" : " pages");
		if (icon == null) icon = new ItemStack(match.kind() == ScreenKind.BACKPACK ? Items.BUNDLE : match.kind() == ScreenKind.ENDER_CHEST ? Items.ENDER_CHEST : Items.CHEST);
		OverlayStyle.header(g, font, panelX, panelY, Math.min(p.panelW, OverlayStyle.WORDS), icon, "Storage", line, news);
		drawControls(g, panelX + OverlayStyle.WORDS, panelX + p.panelW - PAD - 2, OverlayStyle.controlY(panelY), p.all);

		// ---- scroll
		UI.scroll.room(p.contentH, bodyH, anim.dt());
		int scroll = UI.scroll.at();

		// ---- page cards (clipped to the body, with a little room for the light around the open one)
		g.enableScissor(bodyX - PAD, bodyY - 6, bodyX + bodyW + PAD, bodyY + bodyH + 6);
		for (int i = 0, y = bodyY - scroll; i < p.cards.size(); i++) {
			if (i > 0 && i % p.cols == 0) y += p.rows[i / p.cols - 1] + GAP;
			Card c = p.cards.get(i);
			if (y + c.h <= bodyY - GAP || y >= bodyY + bodyH + GAP) continue; // not even the light of the next row
			drawPageCard(g, c, bodyX + i % p.cols * (p.cardW + GAP), y, p, searching ? look(c.r, terms) : null);
		}
		g.disableScissor();
		UI.scroll.draw(g, bodyX + p.gridW + 3, bodyY, bodyH, mx, my);

		// ---- the inventory and the buttons beside it
		int bandY = bodyY + bodyH + BAND;
		int invX = p.balanced ? panelX + (p.panelW - p.invW) / 2 : panelX + (p.panelW - p.bottomW) / 2, beside = invX + p.invW + 10;
		drawInventoryCard(g, invX, bandY, p.cell, terms);
		drawDock(g, p.balanced, p.balanced ? bodyX : beside, p.balanced ? bodyX + p.gridW : beside + NAV, bandY, p.invH, (p.gridW - p.invW) / 2 - 10);
		endFrame(g, mx, my);
	}

	/** A fixed number of page cards per row (3 by default), as big as the screen allows; measured with all pages, so the window stays as it is when somebody only wants the ender chests. */
	private Plan plan(GlassConfig cfg, int W, int H) {
		Plan p = new Plan();
		List<Ref> all = p.all = refs(0), refs = UI.tab == 0 ? all : refs(UI.tab);
		int tallest = 1;
		for (Ref r : all) tallest = Math.max(tallest, rowsOf(r));
		int cols = Math.max(1, Math.min(cfg.storageColumns > 0 ? cfg.storageColumns : 3, Math.max(1, all.size())));
		int rowsTarget = Math.max(1, Math.min(cfg.storageRows, (all.size() + cols - 1) / cols));
		int cell = Math.max(12, Math.round(30 * cfg.itemScale));
		for (; cell > 11; cell--) {
			int cw = 9 * stride(cell) + CARD_PAD * 2;
			int rowH = CARD_HEADER + tallest * cell + CARD_PAD * 2;
			int needH = HEADER + PAD + rowsTarget * rowH + (rowsTarget - 1) * GAP + BAND + inventoryHeight(cell) + PAD;
			int needW = Math.max(cols * cw + (cols - 1) * GAP, inventoryWidth(stride(cell)) + 10 + NAV) + 2 * PAD;
			if (needH <= H - 2 * MARGIN && needW <= W - 2 * MARGIN) break;
		}
		p.cell = cell;
		p.cellW = stride(cell);
		p.cardW = 9 * p.cellW + CARD_PAD * 2;
		while (cols > 1 && cols * p.cardW + (cols - 1) * GAP + 2 * PAD > W - 2 * MARGIN) cols--; // very small windows
		p.cols = cols;
		p.gridW = cols * p.cardW + (cols - 1) * GAP;
		p.rows = heights(refs, cols, cell);
		p.contentH = sum(p.rows, p.rows.length);
		int limitH = sum(heights(all, cols, cell), rowsTarget);
		for (Ref r : refs) p.cards.add(new Card(r, cell));

		// the bottom band: the inventory (3 rows + hotbar) exactly in the middle, with room beside it for the buttons - else they stand at its right
		p.invW = inventoryWidth(p.cellW);
		p.invH = inventoryHeight(cell);
		p.balanced = p.gridW >= p.invW + 2 * (NAV + 10);
		p.bottomW = p.balanced ? p.gridW : p.invW + 10 + NAV;
		p.panelW = Math.min(W - 2 * MARGIN, Math.max(p.gridW, p.bottomW) + 2 * PAD);
		int maxBody = H - 2 * MARGIN - fixed(p);
		p.panelH = fixed(p) + Math.max(Math.min(maxBody, 70), Math.min(limitH, maxBody));
		return p;
	}

	/** How high everything but the cards is. */
	private static int fixed(Plan p) {
		return HEADER + PAD + BAND + p.invH + PAD;
	}

	private int cardH(Ref r, int cell) {
		return CARD_HEADER + rowsOf(r) * cell + CARD_PAD * 2;
	}

	/** How high each row of cards is. */
	private int[] heights(List<Ref> refs, int cols, int cell) {
		int[] out = new int[(refs.size() + cols - 1) / cols];
		for (int i = 0; i < refs.size(); i++) out[i / cols] = Math.max(out[i / cols], cardH(refs.get(i), cell));
		return out;
	}

	private static int sum(int[] rows, int first) {
		int h = 0;
		for (int i = 0; i < Math.min(rows.length, first); i++) h += rows[i] + (i > 0 ? GAP : 0);
		return h;
	}

	// ---- what the search found

	/** The items of a page the search is after, by their place on its card; {@code tick}: of the open one, when that was. */
	private record Look(String search, long time, int tick, boolean[] hits, int count) {
	}

	private final Map<String, Look> looks = new HashMap<>();

	/** Of a remembered page worked out once for each search; of the open one from its real slots, in each tick. */
	private Look look(Ref r, String[] terms) {
		boolean live = r.key().equals(liveKey);
		PageData d = store.page(r.key());
		Look known = looks.get(r.key());
		if (known != null && known.search.equals(UI.search) && known.time == (d == null ? 0 : d.time) && (!live || known.tick == rowTick)) return known;
		boolean[] hits = new boolean[rowsOf(r) * 9];
		int n = 0;
		for (int i = 0; i < hits.length; i++) {
			int slot = i + topSkip * 9;
			ItemStack s = live ? liveItem(slot) : d == null ? ItemStack.EMPTY : d.get(slot);
			if (!s.isEmpty() && ItemUtil.matchesAll(live ? ItemUtil.searchText(s) : d.searchText(slot), terms)) {
				hits[i] = true;
				n++;
			}
		}
		Look l = new Look(UI.search, d == null ? 0 : d.time, rowTick, hits, n);
		looks.put(r.key(), l);
		return l;
	}

	private ItemStack liveItem(int slot) {
		return slot < menu.slots.size() ? menu.getSlot(slot).getItem() : ItemStack.EMPTY;
	}

	private int rowsOf(Ref r) {
		PageData d = store.page(r.key());
		if (d == null) return Math.max(1, 6 - topSkip - bottomSkip);
		return Math.max(1, d.rows - topSkip - bottomSkip);
	}

	// ---- the header's controls

	/** From the right: to the normal menu, the search, and - with room for them - which pages are shown. */
	private void drawControls(GuiGraphicsExtractor g, int from, int to, int y, List<Ref> all) {
		int ew = font.width("Edit") + 16, x = to - ew;
		OverlayStyle.button(g, font, x, y, ew, CONTROL, "Edit", false, anim.toward("edit", hovered(x, y, ew, CONTROL)));
		addHit(x, y, ew, CONTROL).onClick((b, sh, c) -> vanilla = true);
		int tw = OverlayStyle.tabsW(font, TABS), room = x - 6 - from;
		boolean both = false, ender = false;
		for (Ref r : all) if (r.ender()) ender = true; else both = true;
		both &= ender;
		boolean tabs = both && room >= tw + 8 + 70;
		if (!tabs && UI.tab != 0) UI.tab = 0;
		int sw = Math.max(56, Math.min(150, room - (tabs ? tw + 8 : 0)));
		drawSearch(g, x - 6 - sw, y, sw);
		if (!tabs) return;
		int tx = x - 6 - sw - 8 - tw;
		float sum = 0, at = 0;
		for (int i = 0; i < TABS.length; i++) { // the light glides to the chosen one
			float w = anim.toward("tab" + i, i == UI.tab);
			sum += w;
			at += i * w;
		}
		int over = OverlayStyle.tabs(g, font, tx, y, TABS, sum > 0 && dev.skyglass.gui.Fx.light() ? at / sum : UI.tab, mouseX, mouseY);
		addHit(tx, y, tw, CONTROL).onClick((b, sh, c) -> {
			if (over < 0) return;
			UI.tab = over;
			UI.scroll.top();
		});
	}

	/** The search field (click it or press Ctrl+F; the cross or a right click empties it). */
	private void drawSearch(GuiGraphicsExtractor g, int x, int y, int w) {
		OverlayStyle.field(g, x, y, w, CONTROL, UI.focused, anim.toward("search", hovered(x, y, w, CONTROL)));
		int tx = x + 17, ty = y + (CONTROL - 8) / 2;
		boolean typed = !UI.search.isEmpty();
		if (typed || UI.focused) {
			String fit = font.plainSubstrByWidth(UI.search, w - 34, true);
			Glass.text(g, font, fit, tx, ty, 0xFFFFFFFF);
			if (UI.focused && (System.currentTimeMillis() / 500) % 2 == 0) {
				int cx = tx + font.width(fit) + 1;
				g.fill(cx, ty, cx + 1, ty + 8, 0xFFFFFFFF);
			}
		} else Glass.text(g, font, "Search", tx, ty, Glass.argb(0x90, 0xB8C4D6));
		addHit(x, y, w, CONTROL).onClick((b, s, c) -> {
			if (b == 1) UI.search = "";
			UI.focused = true;
		});
		if (!typed) return;
		int cx = x + w - 14;
		int ink = hovered(cx, y, 14, CONTROL) ? 0xFFFFFFFF : OverlayStyle.quiet(0x90C9D3E3);
		float mx = cx + 6, my = y + CONTROL / 2f;
		Glass.begin();
		try {
			Glass.line(g, mx - 2.2f, my - 2.2f, mx + 2.2f, my + 2.2f, 1f, ink);
			Glass.line(g, mx - 2.2f, my + 2.2f, mx + 2.2f, my - 2.2f, 1f, ink);
		} finally {
			Glass.end(g);
		}
		addHit(cx, y, 14, CONTROL).onClick((b, s, c) -> UI.search = "");
	}

	// ---- the cards

	private int cardIndex;

	private void drawPageCard(GuiGraphicsExtractor g, Card card, int cx, int cy, Plan p, Look look) {
		float s = appear(cardIndex++);
		boolean scaled = s != 1f;
		if (scaled) scaleAround(g, cx + p.cardW / 2f, cy + card.h / 2f, s);
		try {
			drawPageCardInner(g, card, cx, cy, p.cardW, card.h, p.cell, p.cellW, look);
		} finally {
			if (scaled) g.pose().popMatrix();
		}
	}

	private void drawPageCardInner(GuiGraphicsExtractor g, Card card, int cx, int cy, int cw, int ch, int cell, int cellW, Look look) {
		GlassConfig cfg = GlassConfig.get();
		Ref r = card.r;
		boolean live = card.live, fav = card.fav;
		PageData data = card.data;
		boolean mouse = hovered(bodyX, bodyY, bodyW, bodyH), over = mouse && hovered(cx, cy, cw, ch), unseen = !live && data == null;
		float hv = anim.toward(card.light, over);
		OverlayStyle.card(g, cx, cy, cw, ch, hv, live, 0);

		// what one can do with the whole card lies under everything else on it
		if (!live) clipped(cx, cy, cw, unseen ? ch : CARD_HEADER).onClick((b, s, c) -> {
			if (cfg.menuMoments) dev.skyglass.gui.Sparkles.burst(cx + cw / 2f, cy + 6, cfg.accent, 8);
			open(r);
		});

		// its name; at the right what the search found, that it is the open one, or - under the mouse - how old the picture of it is
		int lx = cx + CARD_PAD + 2, ly = cy + 4, right = cx + cw - CARD_PAD - 1;
		boolean hit = look != null && look.count() > 0;
		if (hit || live) {
			String t = hit ? String.valueOf(look.count()) : "OPEN";
			right -= OverlayStyle.labelW(font, t);
			OverlayStyle.label(g, font, t, right, cy + 3, cfg.accent & 0xFFFFFF);
		} else if (over && data != null) {
			String t = age(data.time);
			right -= font.width(t);
			Glass.text(g, font, t, right, ly, Glass.argb(0x90, 0xC9D3E3));
		}
		int heart = font.width("\u2665");
		String label = card.label(right - lx - heart - 10);
		int ink = live ? 0xFFFFFFFF : Glass.lerp(OverlayStyle.quiet(0xFFB9C3D2), 0xFFFFFFFF, hv);
		Glass.text(g, font, label, lx, ly, look != null && !hit ? Glass.mulAlpha(ink, 0.5f) : ink);
		if (fav || over) { // the heart: there when it is one, else only under the mouse
			int hx = lx + card.labelW + 4, hw = heart;
			boolean on = mouse && hovered(hx - 2, cy + 1, hw + 4, CARD_HEADER - 1);
			Glass.text(g, font, "\u2665", hx, ly, fav ? 0xFFFF5A5A : Glass.argb(on ? 0xF0 : 0x80, 0xB8C4D6));
			Hit h = clipped(hx - 2, cy + 1, hw + 4, CARD_HEADER - 1).onClick((b, s, c) -> cfg.toggleFavoritePage(r.key()));
			if (on) h.tip(List.of(Component.literal(fav ? "Remove favorite" : "Favorite: shown first")));
		}

		if (unseen) { // never opened: nothing to show yet
			String t = "Click to load";
			Glass.text(g, font, t, cx + (cw - font.width(t)) / 2, cy + CARD_HEADER + (ch - CARD_HEADER) / 2 - 6, Glass.lerp(OverlayStyle.quiet(0x70B8C4D6), 0xFFFFFFFF, hv));
			return;
		}
		Grid s = new Grid(cx + CARD_PAD, cy + CARD_HEADER + CARD_PAD - 1, Math.max(1, ch - CARD_HEADER - CARD_PAD * 2) / cell, cellW, cell, 0);
		java.util.function.IntFunction<ItemStack> at = i -> live ? liveItem(i + topSkip * 9) : data.get(i + topSkip * 9);
		drawGrid(g, r.key(), s, bodyY - 6, bodyY + bodyH + 6, mouse, at, look == null ? null : i -> i < look.hits().length && look.hits()[i]);
		for (int i = 0; i < s.rows() * 9; i++) {
			Hit h = clipped(s.left(i), s.top(i), cellW - 1, cell - 1);
			h.tip(at.apply(i));
			if (live) h.slot(i + topSkip * 9);
			else h.onClick(card.go);
		}
	}

	/** A button beside the inventory: it clicks a slot of the menu, or does something of its own. */
	private record Key(String label, String id, int slot, ClickAction action, String tip, String more) {
	}

	/**
	 * What stands beside the inventory: at its left the two toolkits (they are normal chat commands, so they work from any storage page), at its right the
	 * menu's own way back. Its other buttons are not needed here: every page is on the screen, and Esc closes it.
	 */
	private void drawDock(GuiGraphicsExtractor g, boolean balanced, int from, int to, int y, int h, int side) {
		List<Key> left = new ArrayList<>(), right = balanced ? new ArrayList<>() : left;
		if (GlassConfig.get().storageToolkits) for (String[] t : TOOLKITS) {
			String name = t[0] + " Toolkit";
			left.add(new Key(t[0], "tk" + t[1], -1, (b, sh, c) -> {
				if (sendCommand(t[1])) setStatus("Opening " + name + "...");
			}, name, "/" + t[1]));
		}
		int rows = menu.getRowCount(), nav = (overview ? rows - 1 : navRow(rows)) * 9;
		for (int i = nav; i < nav + 9 && i < menu.slots.size(); i++) {
			ItemStack s = menu.getSlot(i).getItem();
			String n = ItemUtil.isFiller(s) ? "" : ItemUtil.name(s), low = n.toLowerCase(Locale.ROOT);
			if (low.contains("back") && !low.contains("backpack")) right.add(new Key(n, "nav" + i, i, null, null, null));
		}
		if (!balanced) { // in a column
			for (int i = 0; i < left.size() && (i + 1) * (CONTROL + 4) <= h + 4; i++) drawKey(g, left.get(i), from, y + i * (CONTROL + 4), to - from);
			return;
		}
		int w = Math.min(76, (side - 4) / 2), ky = y + (h - CONTROL) / 2;
		for (int i = 0; i < left.size(); i++) drawKey(g, left.get(i), from + i * (w + 4), ky, w);
		for (int i = 0; i < Math.min(2, right.size()); i++) drawKey(g, right.get(i), to - (Math.min(2, right.size()) - i) * (w + 4) + 4, ky, w);
	}

	private void drawKey(GuiGraphicsExtractor g, Key k, int x, int y, int w) {
		boolean over = hovered(x, y, w, CONTROL);
		OverlayStyle.button(g, font, x, y, w, CONTROL, Glass.ellipsize(font, k.label, w - 8), false, anim.toward(k.id, over));
		Hit hit = addHit(x, y, w, CONTROL);
		if (k.slot >= 0) hit.slot(k.slot).tip(menu.getSlot(k.slot).getItem());
		else {
			hit.onClick(k.action);
			if (over) hit.tip(List.of(Component.literal(k.tip), Component.literal(k.more).withStyle(net.minecraft.ChatFormatting.GRAY)));
		}
	}

	/** A hit rectangle clipped to the scrolling body, or null when fully outside. */
	private Hit clipped(int x, int y, int w, int h) {
		int x1 = Math.max(x, bodyX - 2), y1 = Math.max(y, bodyY - 2);
		int x2 = Math.min(x + w, bodyX + bodyW + 2), y2 = Math.min(y + h, bodyY + bodyH + 2);
		if (x2 <= x1 || y2 <= y1) return new Hit(0, 0, 0, 0); // not registered: invisible, so it can never be hit
		return addHit(x1, y1, x2 - x1, y2 - y1);
	}

	private static String age(long t) {
		long s = Math.max(0, (System.currentTimeMillis() - t) / 1000);
		if (s < 60) return "now";
		if (s < 3600) return (s / 60) + "m";
		if (s < 86400) return (s / 3600) + "h";
		return (s / 86400) + "d";
	}

	// ------------------------------------------------------------------------------------------ input ------------

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent e) {
		Hit h = hitAt((int) e.x(), (int) e.y());
		if (UI.focused && h != null && h.action == null) UI.focused = false;
		if (h == null) UI.focused = false;
		return super.mouseClicked(e);
	}

	@Override
	protected Scroll scroll() {
		return UI.scroll;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (UI.focused) {
			if (e.isEscape() || e.isConfirmation()) {
				UI.focused = false;
			} else if (e.key() == InputConstants.KEY_BACKSPACE) {
				if (e.hasControlDown()) UI.search = "";
				else if (!UI.search.isEmpty()) UI.search = UI.search.substring(0, UI.search.length() - 1);
			} else if (e.isPaste()) {
				String clip = mc.keyboardHandler.getClipboard();
				if (clip != null) UI.search += clip.replace('\n', ' ').strip();
			} else if (e.isCopy() || e.isCut()) {
				mc.keyboardHandler.setClipboard(UI.search);
				if (e.isCut()) UI.search = "";
			}
			UI.scroll.top();
			return true; // never let hotkeys fire while typing
		}
		if (e.hasControlDown() && e.key() == InputConstants.KEY_F) {
			UI.focused = true;
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public boolean typing() {
		return UI.focused;
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (!UI.focused) return false;
		if (e.isAllowedChatCharacter() && UI.search.length() < 48) {
			UI.search += e.codepointAsString();
			UI.scroll.top();
		}
		return true;
	}

	@Override
	public void removed() {
		super.removed();
		UI.focused = false;
	}
}
