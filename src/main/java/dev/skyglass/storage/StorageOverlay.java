package dev.skyglass.storage;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.PageData;
import dev.skyglass.data.PageStore;
import dev.skyglass.gui.Anim;
import dev.skyglass.gui.Glass;
import dev.skyglass.overlay.Overlay;
import dev.skyglass.overlay.ScreenKind;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Compact glass overlay for Ender Chest, Backpack and Storage menus. All pages are shown at once; the page that is
 * currently open is "live" (its slots are the real menu slots), the others come from the cache and open on click.
 */
public final class StorageOverlay extends Overlay {
	/** UI state that survives switching from one page (= one new screen) to the next. */
	private static final class Ui {
		String search = "";
		float scrollTarget;
		float scrollView;
		int tab; // 0 all, 1 ender chests, 2 backpacks
		boolean focused;
	}

	private static final Ui UI = new Ui();

	/** AI 10.4: the Agent Pet found an item on a storage page - the overlay opens searching for it (that item marked, nothing clicked). */
	public static void search(String words) {
		UI.search = words == null ? "" : words.strip().toLowerCase(java.util.Locale.ROOT);
		UI.focused = false;
	}

	private static final int PAD = 8;
	private static final int CARD_PAD = 4;
	private static final int CARD_HEADER = 13;
	private static final int GAP = 6;
	/** No header strip: the search field lives in the bottom band, so nothing sits at the top of the panel. */
	private static final int HEADER = dev.skyglass.overlay.OverlayStyle.HEAD;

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
	private float maxScroll;
	private int matches;

	private record Ref(String key, String label, boolean ender, int number) {
	}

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

	private List<Ref> refs() {
		List<Ref> out = new ArrayList<>();
		if (UI.tab != 2) {
			for (int n = 1; n <= 9; n++) {
				if (isLockedEnder(n)) continue;
				out.add(new Ref(namespace + "ec:" + n, "Ender Chest " + n, true, n));
			}
		}
		if (UI.tab != 1) {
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
		int radius = cfg.cornerRadius;
		int margin = 8;

		List<Ref> refs = refs();
		String[] terms = ItemUtil.terms(UI.search);
		matches = countMatches(refs, terms);

		// ---- layout: a fixed number of page cards per row (3 by default), as big as the screen allows
		int rowsTarget = Math.max(1, Math.min(cfg.storageRows, Math.max(1, refs.size())));
		int tallest = 1;
		for (Ref r : refs) tallest = Math.max(tallest, rowsOf(r));
		int cols = Math.max(1, Math.min(cfg.storageColumns > 0 ? cfg.storageColumns : 3, Math.max(1, refs.size())));
		int navW = 124 + Math.round((cfg.widthScale - 1f) * 40);
		int cell = Math.max(12, Math.round(30 * cfg.itemScale));
		for (; cell > 11; cell--) {
			int cw = 9 * stride(cell) + CARD_PAD * 2;
			int rowH = CARD_HEADER + tallest * cell + CARD_PAD * 2;
			int needH = HEADER + PAD + rowsTarget * rowH + (rowsTarget - 1) * GAP + 8 + inventoryHeight(cell) + PAD;
			int needW = Math.max(cols * cw + (cols - 1) * GAP, inventoryWidth(stride(cell)) + 10 + navW) + 2 * PAD;
			if (needH <= H - 2 * margin && needW <= W - 2 * margin) break;
		}
		int item = cell - 2;
		int cellW = stride(cell);
		int cardW = 9 * cellW + CARD_PAD * 2;
		while (cols > 1 && cols * cardW + (cols - 1) * GAP + 2 * PAD > W - 2 * margin) cols--; // very small windows
		int gridW = cols * cardW + (cols - 1) * GAP;

		int[] cardH = new int[refs.size()];
		List<Integer> rowHeights = new ArrayList<>();
		for (int i = 0; i < refs.size(); i++) {
			cardH[i] = CARD_HEADER + rowsOf(refs.get(i)) * cell + CARD_PAD * 2;
			int row = i / cols;
			if (rowHeights.size() <= row) rowHeights.add(0);
			rowHeights.set(row, Math.max(rowHeights.get(row), cardH[i]));
		}
		int contentH = 0, limitH = 0;
		for (int r = 0; r < rowHeights.size(); r++) {
			contentH += rowHeights.get(r) + (r > 0 ? GAP : 0);
			if (r < rowsTarget) limitH = contentH;
		}

		// ---- bottom band: the inventory (3 rows + hotbar) exactly in the middle, page navigation to its right
		int invW = inventoryWidth(cellW);
		int invH = inventoryHeight(cell);
		boolean balanced = gridW >= invW + 2 * (navW + 10); // room for the navigation beside a centred inventory
		int bottomW = balanced ? invW : invW + 10 + navW;
		int contentW = Math.max(gridW, bottomW);
		int panelW = Math.min(W - 2 * margin, contentW + 2 * PAD);
		int bandGap = 8;
		int fixed = HEADER + PAD + bandGap + invH + PAD;
		int maxBody = H - 2 * margin - fixed;
		bodyH = Math.max(Math.min(maxBody, 70), Math.min(Math.min(contentH, limitH), maxBody));
		int panelH = fixed + bodyH;
		int panelX = (W - panelW) / 2;
		int panelY = (H - panelH) / 2;
		bodyX = panelX + (panelW - gridW) / 2;
		bodyY = panelY + HEADER + PAD;
		bodyW = gridW;

		dev.skyglass.overlay.OverlayStyle.window(g, panelX, panelY, panelW, panelH);
		String storeTitle = screen.getTitle().getString().toLowerCase(java.util.Locale.ROOT).contains("backpack") ? "Backpacks"
				: screen.getTitle().getString().toLowerCase(java.util.Locale.ROOT).contains("ender") ? "Ender Chest" : "Storage";
		String storeRight = refs.size() + " pages" + (terms.length > 0 ? "  ·  " + matches + " found" : "");
		drawHead(g, panelX, panelY, panelW, new ItemStack(storeTitle.equals("Backpacks") ? net.minecraft.world.item.Items.LEATHER_HORSE_ARMOR
				: net.minecraft.world.item.Items.ENDER_CHEST), storeTitle, storeRight);

		// ---- scroll
		maxScroll = Math.max(0, contentH - bodyH);
		UI.scrollTarget = Math.max(0, Math.min(maxScroll, UI.scrollTarget));
		UI.scrollView += (UI.scrollTarget - UI.scrollView) * Math.min(1f, anim.dt() * 16f);
		if (Math.abs(UI.scrollTarget - UI.scrollView) < 0.2f) UI.scrollView = UI.scrollTarget;
		int scroll = Math.round(UI.scrollView);

		// ---- page cards (clipped to the body)
		g.enableScissor(bodyX - 2, bodyY - 2, bodyX + bodyW + 2, bodyY + bodyH + 2);
		int[] rowY = new int[rowHeights.size()];
		int acc = 0;
		for (int i = 0; i < rowY.length; i++) {
			rowY[i] = acc;
			acc += rowHeights.get(i) + GAP;
		}
		for (int i = 0; i < refs.size(); i++) {
			int cx = bodyX + (i % cols) * (cardW + GAP);
			int cy = bodyY + rowY[i / cols] - scroll;
			if (cy + cardH[i] < bodyY - 2 || cy > bodyY + bodyH + 2) continue;
			drawPageCard(g, refs.get(i), cx, cy, cardW, cardH[i], cell, cellW, item, terms);
		}
		g.disableScissor();
		drawScrollbar(g, bodyX + gridW + 3);

		// ---- inventory + navigation, centred below the grid
		int bandY = bodyY + bodyH + bandGap;
		int bandX = panelX + (panelW - bottomW) / 2;
		drawInventoryCard(g, bandX, bandY, cell, terms);
		drawNav(g, bandX + invW + 10, bandY, navW);

		// ---- left of the inventory: the search field, below it a quiet page count or a short status message
		boolean toast = System.currentTimeMillis() < statusUntil;
		String footer = toast ? status : refs.size() + " pages";
		int footerX = panelX + PAD + 2;
		int leftW = bandX - footerX - 10;
		if (leftW >= 70) {
			drawSearch(g, footerX, bandY, Math.min(160, leftW), terms.length > 0);
		}
		if (bandX - footerX > font.width(footer) + 8) {
			Glass.text(g, font, footer, footerX, bandY + invH - 9, Glass.argb(toast ? 0xFF : 0x80, toast ? GlassConfig.get().accent : 0xB8C4D6));
		} else if (toast) {
			int tw = font.width(footer) + 14;
			dev.skyglass.overlay.OverlayStyle.button(g, font, panelX + (panelW - tw) / 2, Math.min(panelY + panelH + 5, H - 20), tw, 14, footer, true, 0f);
		}

		endFrame(g, mx, my);
	}

	/** Number of search hits across all page cards (live page from the menu, others from the cache). */
	private int countMatches(List<Ref> refs, String[] terms) {
		if (terms.length == 0) return 0;
		int n = 0;
		for (Ref r : refs) {
			if (r.key().equals(liveKey)) {
				int content = Math.min(menu.slots.size(), Math.max(1, menu.getRowCount() - (overview ? 0 : bottomSkip)) * 9);
				for (int i = overview ? 0 : topSkip * 9; i < content; i++) {
					ItemStack s = menu.getSlot(i).getItem();
					if (!s.isEmpty() && ItemUtil.matchesAll(ItemUtil.searchText(s), terms)) n++;
				}
				continue;
			}
			PageData d = store.page(r.key());
			if (d == null) continue;
			int content = Math.max(1, d.rows - bottomSkip) * 9;
			for (int i = topSkip * 9; i < content && i < d.stacks.length; i++) {
				if (!d.stacks[i].isEmpty() && ItemUtil.matchesAll(d.searchText(i), terms)) n++;
			}
		}
		return n;
	}

	private int rowsOf(Ref r) {
		PageData d = r.key().equals(liveKey) ? store.page(liveKey) : store.page(r.key());
		if (d == null) return Math.max(1, 6 - topSkip - bottomSkip);
		return Math.max(1, d.rows - topSkip - bottomSkip);
	}

	/** The search field (click it or press Ctrl+F); shows how many items match while searching. */
	private void drawSearch(GuiGraphicsExtractor g, int x, int y, int sw, boolean searching) {
		GlassConfig cfg = GlassConfig.get();
		boolean hover = hovered(x, y, sw, 14);
		float h = anim.toward("search", hover || UI.focused);
		dev.skyglass.overlay.OverlayStyle.field(g, x, y, sw, 14, UI.focused, h);
		String shown = UI.search;
		int tx = x + 17;
		if (shown.isEmpty() && !UI.focused) {
			Glass.text(g, font, "Search items...", tx, y + 3, Glass.argb(0x90, 0xB8C4D6));
		} else {
			String fit = font.plainSubstrByWidth(shown, sw - 28, true);
			Glass.text(g, font, fit, tx, y + 3, 0xFFFFFFFF);
			if (UI.focused && (System.currentTimeMillis() / 500) % 2 == 0) {
				int cx = tx + font.width(fit) + 1;
				g.fill(cx, y + 3, cx + 1, y + 11, 0xFFFFFFFF);
			}
		}
		addHit(x, y, sw, 14).onClick((b, s, c) -> {
			if (b == 1) UI.search = "";
			UI.focused = true;
		});
		if (searching) {
			Glass.text(g, font, matches + " found", x + 3, y + 18, Glass.argb(0xFF, cfg.accent));
		}
	}

	private int cardIndex;

	private void drawPageCard(GuiGraphicsExtractor g, Ref r, int cx, int cy, int cw, int ch, int cell, int cellW, int item, String[] terms) {
		float s = appear(cardIndex++);
		boolean scaled = s != 1f;
		if (scaled) scaleAround(g, cx + cw / 2f, cy + ch / 2f, s);
		try {
			drawPageCardInner(g, r, cx, cy, cw, ch, cell, cellW, item, terms);
		} finally {
			if (scaled) g.pose().popMatrix();
		}
	}

	private void drawPageCardInner(GuiGraphicsExtractor g, Ref r, int cx, int cy, int cw, int ch, int cell, int cellW, int item, String[] terms) {
		GlassConfig cfg = GlassConfig.get();
		boolean live = r.key().equals(liveKey);
		PageData data = store.page(r.key());
		boolean hoverCard = hovered(cx, cy, cw, ch) && hovered(bodyX, bodyY, bodyW, bodyH);
		float hv = anim.toward("card:" + r.key(), hoverCard);
		dev.skyglass.overlay.OverlayStyle.card(g, cx, cy, cw, ch, hv, live, 0);

		// header: label, live dot, age, star
		int lx = cx + CARD_PAD + 1;
		int ly = cy + 3;
		boolean fav = cfg.isFavoritePage(r.key());
		String label = r.label();
		if (font.width(label) > cw - 40) label = label.replace("Ender Chest ", "Ender ").replace("Backpack ", "Pack ");
		Glass.text(g, font, Glass.ellipsize(font, label, cw - 40), lx, ly, live ? 0xFFFFFFFF : 0xFFD4DCE8);
		String right = live ? "live" : data == null ? "" : age(data.time);
		int starW = font.width("\u2665") + 4;
		int starX = cx + cw - CARD_PAD - starW;
		if (!right.isEmpty()) {
			int rx = starX - font.width(right) - 5;
			// the open page wears a small filled pill, the others only say how old their picture is
			if (live) Glass.round(g, rx - 4, ly - 2, font.width(right) + 8, 11, 5, Glass.argb(0xE0, cfg.accent), Glass.argb(0xB0, cfg.accent));
			Glass.text(g, font, right, rx, ly, live ? 0xFFFFFFFF : Glass.argb(0x90, 0xC9D3E3));
		}
		Glass.text(g, font, "\u2665", starX, ly, fav ? 0xFFFF5A5A : Glass.argb(0x80, 0xB8C4D6));
		clipped(starX - 1, cy + 1, starW + 2, CARD_HEADER - 1).onClick((b, s, c) -> cfg.toggleFavoritePage(r.key()));
		// header click opens
		if (!live) clipped(cx, cy, cw - starW - 6, CARD_HEADER).onClick((b, s, c) -> {
			if (GlassConfig.get().menuMoments) dev.skyglass.gui.Sparkles.burst(cx + cw / 2f, cy + 6, GlassConfig.get().accent, 8);
			open(r);
		});

		int gx = cx + CARD_PAD;
		int gy = cy + CARD_HEADER + CARD_PAD - 2;
		int rows = Math.max(1, ch - CARD_HEADER - CARD_PAD * 2) / cell;
		boolean empty = !live && data == null;

		// the page's wells and rarity tiles as one element first, then the items over them
		Glass.begin();
		try {
			for (int row = 0; row < rows; row++) {
				for (int col = 0; col < 9; col++) {
					int idx = (row + topSkip) * 9 + col;
					int x = gx + col * cellW;
					int y = gy + row * cell;
					if (y + cell < bodyY || y > bodyY + bodyH) continue;
					ItemStack stack = live ? (idx < menu.slots.size() ? menu.getSlot(idx).getItem() : ItemStack.EMPTY) : data != null ? data.get(idx) : ItemStack.EMPTY;
					boolean hov = hovered(x, y, cellW, cell) && hovered(bodyX, bodyY, bodyW, bodyH);
					dev.skyglass.overlay.OverlayStyle.slot(g, x, y, cellW - 1, cell - 1, anim.toward("c" + r.key() + idx, hov));
					stackTile(g, stack, x + (int) ((cellW - 1 - (item - 0.5f)) / 2), y + 1, item - 0.5f);
				}
			}
		} finally {
			Glass.end(g);
		}
		for (int row = 0; row < rows; row++) {
			for (int col = 0; col < 9; col++) {
				int idx = (row + topSkip) * 9 + col;
				int x = gx + col * cellW;
				int y = gy + row * cell;
				if (y + cell < bodyY || y > bodyY + bodyH) continue;
				ItemStack stack;
				int slotId = -1;
				if (live) {
					slotId = idx;
					stack = idx < menu.slots.size() ? menu.getSlot(idx).getItem() : ItemStack.EMPTY;
				} else {
					stack = data != null ? data.get(idx) : ItemStack.EMPTY;
				}
				boolean has = !stack.isEmpty();
				boolean match = false;
				if (terms.length > 0 && has) {
					String text = live ? ItemUtil.searchText(stack) : data.searchText(idx);
					match = ItemUtil.matchesAll(text, terms);
				}
				if (has) drawStack(g, stack, x + (int) ((cellW - 1 - (item - 0.5f)) / 2), y + 1, item - 0.5f, false);
				if (terms.length > 0 && has) {
					if (match) Glass.outline(g, x - 1, y - 1, cellW + 1, cell + 1, 3, Glass.argb(0xFF, cfg.accent));
					else Glass.round(g, x, y, cellW - 1, cell - 1, 2, 0x9C06090F);
				}
				Hit hit = clipped(x, y, cellW - 1, cell - 1);
				if (hit != null) {
					hit.tip(stack);
					if (live) hit.slot(slotId);
					else hit.onClick((b, s, c) -> open(r));
				}
			}
		}
		if (empty) {
			String t = "Click to load";
			Glass.text(g, font, t, cx + (cw - font.width(t)) / 2, gy + rows * cell / 2 - 4, Glass.argb(0xA0, 0xB8C4D6));
		}
	}

	/** Back / close style buttons of the live page's navigation row. */
	private void drawNav(GuiGraphicsExtractor g, int x, int y, int w) {
		int rows = menu.getRowCount();
		int navStart = navRow(rows) * 9;
		int bx = x;
		// "Edit" opens the normal menu, like in the other overlays
		int ew = font.width("Edit") + 14;
		dev.skyglass.overlay.OverlayStyle.button(g, font, bx, y, ew, 14, "Edit", false, anim.toward("edit", hovered(bx, y, ew, 14)));
		addHit(bx, y, ew, 14).onClick((b, sh, c) -> vanilla = true);
		bx += ew + 4;
		// quick access to the two toolkit menus (they are normal chat commands, so they work from any storage page)
		if (GlassConfig.get().storageToolkits) {
			for (String[] t : TOOLKITS) {
				int tw = font.width(t[0]) + 12;
				if (bx + tw > x + w) {
					bx = x;
					y += 17;
				}
				boolean hov = hovered(bx, y, tw, 14);
				dev.skyglass.overlay.OverlayStyle.button(g, font, bx, y, tw, 14, t[0], false, anim.toward("tk" + t[1], hov));
				String cmd = t[1];
				String name = t[0] + " Toolkit";
				Hit hit = addHit(bx, y, tw, 14).onClick((b, sh, c) -> {
					if (sendCommand(cmd)) setStatus("Opening " + name + "...");
				});
				if (hov) hit.tip(List.of(Component.literal(name), Component.literal("/" + cmd).withStyle(net.minecraft.ChatFormatting.GRAY)));
				bx += tw + 4;
			}
		}
		for (int i = 0; i < 9; i++) {
			int slot = navStart + i;
			if (slot >= menu.slots.size()) break;
			ItemStack s = menu.getSlot(slot).getItem();
			if (ItemUtil.isFiller(s)) continue;
			String label = ItemUtil.name(s);
			String lower = label.toLowerCase(Locale.ROOT);
			if (!(lower.contains("back") || lower.contains("close") || lower.contains("next") || lower.contains("previous"))) continue;
			if (lower.contains("backpack") || lower.contains("ender chest")) continue; // page icons, not buttons
			String shortLabel = Glass.ellipsize(font, label, 52);
			int bw = font.width(shortLabel) + 12;
			if (bx + bw > x + w) {
				bx = x;
				y += 17;
			}
			boolean hov = hovered(bx, y, bw, 14);
			dev.skyglass.overlay.OverlayStyle.button(g, font, bx, y, bw, 14, shortLabel, false, anim.toward("nav" + slot, hov));
			addHit(bx, y, bw, 14).slot(slot).tip(s);
			bx += bw + 4;
		}
	}

	private void drawScrollbar(GuiGraphicsExtractor g, int x) {
		if (maxScroll <= 0) return;
		float ratio = bodyH / (bodyH + maxScroll);
		int barH = Math.max(16, Math.round(bodyH * ratio));
		int barY = bodyY + Math.round((bodyH - barH) * (UI.scrollView / maxScroll));
		dev.skyglass.overlay.OverlayStyle.scrollbar(g, x, bodyY, bodyH, barY, barH);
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
	public boolean mouseScrolled(double x, double y, double sx, double sy) {
		UI.scrollTarget -= (float) sy * 30f;
		UI.scrollTarget = Math.max(0, Math.min(maxScroll, UI.scrollTarget));
		return true;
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
			UI.scrollTarget = 0;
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
			UI.scrollTarget = 0;
		}
		return true;
	}

	@Override
	public void removed() {
		UI.focused = false;
	}
}
