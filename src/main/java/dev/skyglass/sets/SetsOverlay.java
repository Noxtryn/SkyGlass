package dev.skyglass.sets;

import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.PageData;
import dev.skyglass.data.PageStore;
import dev.skyglass.data.Rarity;
import dev.skyglass.gui.Glass;
import dev.skyglass.overlay.Overlay;
import dev.skyglass.overlay.OverlayStyle;
import dev.skyglass.overlay.ScreenKind;
import dev.skyglass.overlay.Scroll;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Glass overlay for the Wardrobe (armor sets), Equipment Sets and Loadouts menus. Every page of the menu is one row
 * of cards (a full wardrobe is 3 rows of 9 = 27 slots). Left click selects through the real menu slot, right click
 * sends the right click (the server's own edit); sets on other pages are reached by flipping the pages with the
 * menu's own arrows, exactly as a player would. Up to five favourites can be pinned, which hides everything else.
 */
public final class SetsOverlay extends Overlay {
	public enum Mode {
		WARDROBE("wardrobe"),
		EQUIPMENT_SETS("eqsets"),
		LOADOUTS("loadout");

		final String prefix;

		Mode(String prefix) {
			this.prefix = prefix;
		}
	}

	enum Status {EQUIPPED, READY, LOCKED, EMPTY}

	/** How a card is drawn. */
	enum Look {
		/** Four pieces as small symbols in one column (wardrobe, equipment sets). */
		COLUMN,
		/** Three columns of four symbols: equipment, armor, and HOTM / HOTF / power stone / tuning (loadouts). */
		TRIPLE,
		/** One icon (unknown menu layouts). */
		TILE
	}

	// card metrics (the symbol size is chosen to fit the screen)
	static final int CARD_PAD_X = 6;
	static final int CARD_HEADER = 12;
	/** Wide cards keep the heart inside the first symbol tile, so they need hardly any header row. */
	static final int CARD_HEADER_COMPACT = 4;
	static final int CARD_GAP = 2;
	static final int CARD_PAD_BOTTOM = 4;

	/** Width of one symbol tile: the width setting stretches the tiles sideways, not upwards. */
	static int tileW(Look look, int cell, float ws) {
		float k = look == Look.TRIPLE ? 1.6f : 2.2f;
		return Math.max(cell, Math.round(cell * (1f + (ws - 1f) * k)));
	}

	/** Horizontal gap between the symbol columns of a loadout card. */
	static int colGap(float ws) {
		return CARD_GAP + Math.round((ws - 1f) * 3f);
	}

	static int cardW(Look look, int cell, float ws) {
		return switch (look) {
			case COLUMN -> tileW(look, cell, ws) + 2 * CARD_PAD_X;
			case TRIPLE -> 3 * tileW(look, cell, ws) + 2 * colGap(ws) + 2 * CARD_PAD_X;
			case TILE -> Math.round(68 * (1f + (ws - 1f) * 0.6f));
		};
	}

	static boolean compactHeader(Look look, float ws) {
		// wide cards would rather save the header row for the symbols - unless the names are wanted there
		return look != Look.TILE && ws >= 1.3f && !GlassConfig.get().cardLabels;
	}

	static int headerH(Look look, float ws) {
		return compactHeader(look, ws) ? CARD_HEADER_COMPACT : CARD_HEADER;
	}

	static int cardH(Look look, int cell, float ws) {
		return look == Look.TILE ? 70 : headerH(look, ws) + 4 * cell + 3 * CARD_GAP + CARD_PAD_BOTTOM;
	}

	/** What a loadout entry points at: wardrobe slot, equipment set, and the lore line of each extra symbol. */
	record Loadout(int armorSlot, int equipmentSlot, String[] extras, List<String> lines) {
	}

	/** One selectable set (or one clickable entry in generic menus). */
	record Card(int page, int number, String label, List<ItemStack> pieces, ItemStack icon, Status status, int slot,
				Look look, Loadout loadout) {
		boolean armor() {
			return look == Look.COLUMN;
		}
	}

	/** A place in the grid: a card, or a ghost standing in for a page that has not been loaded yet. */
	private record Cell(Card card, View view, int ghostPage) {
		private Cell(Card card, int ghostPage) {
			this(card, null, ghostPage);
		}
	}

	/** A card with what about it stays the same from one frame to the next. */
	private final class View {
		private final Card c;
		private final Status st;
		private final boolean fav, nothing;
		/** Its names in {@link #anim}. */
		private final String light, lift;
		/** The colour it lights up in (-1: none): green the one you wear, the others in their rarity. */
		private final int shine;
		/** What a loadout stands for. */
		private final List<ItemStack> equipment, armor;
		/** The rarities of what the figure wears, for the line at its feet. */
		private final List<Integer> colors;
		/** What stands on it (null: nothing) and how wide that is; of an unknown entry its name in lines. */
		private final String title;
		private final int titleW;
		private final List<FormattedCharSequence> name;
		private final PlayerFigure.Kept figure;
		private final ClickAction click, heart;
		/** Where it was drawn last, and its heart. */
		private int x, y, w, h, hx, hy;
		/** When it was equipped: it pops for a moment. */
		private long popped;

		private View(Card c, int w, boolean fav) {
			String key = c.page() + ":" + c.number();
			this.c = c;
			this.fav = fav;
			st = effective(c);
			light = "card" + key;
			lift = "lift" + key;
			boolean column = c.look() == Look.COLUMN;
			nothing = column && !PlayerFigure.hasPieces(c.pieces());
			shine = st == Status.EQUIPPED ? GREEN : column ? shine(c.pieces()) : -1;
			equipment = c.loadout() == null ? List.of() : equipmentFor(c.loadout(), st == Status.EQUIPPED);
			armor = c.loadout() == null ? c.pieces() : armorFor(c.loadout(), st == Status.EQUIPPED);
			colors = armor.stream().map(Rarity::colorOf).toList();
			title = compact || c.look() == Look.TILE || !GlassConfig.get().cardLabels ? null : fitTitle(c, mode == Mode.LOADOUTS ? w - 14 - heartW - 3 : w - 8);
			titleW = title == null ? 0 : font.width(title);
			name = c.look() == Look.TILE ? font.split(FormattedText.of(Glass.ellipsize(font, c.label(), 2 * (w - 10))), w - 8) : List.of();
			figure = figures.computeIfAbsent(key, k -> new PlayerFigure.Kept());
			click = (b, shift, ctrl) -> {
				if (b == 0 || b == 1) activate(c, b);
				if (b == 0 && st != Status.EQUIPPED && st != Status.LOCKED && GlassConfig.get().menuMoments && dev.skyglass.gui.Fx.light()) { // equipped: a pop, a chime (sparkles with Full)
					pops.put(key, popped = System.currentTimeMillis());
					dev.skyglass.gui.Sparkles.burst(x + this.w / 2f, y + h / 2f, GREEN, 14);
					if (mc.player != null) dev.skyglass.sound.Tones.play(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, 0.6f, 1.3f);
				}
			};
			heart = (b, shift, ctrl) -> {
				if (b == 0 && !fav && GlassConfig.get().menuMoments) dev.skyglass.gui.Sparkles.burst(hx + heartW / 2f, hy + 4, HEART, 8);
				if (b == 0) toggleFavorite(c);
				else if (b == 1) activate(c, 1); // a right click is the menu's own edit, wherever on the card it lands
			};
			popped = pops.getOrDefault(key, 0L);
		}
	}

	/** Which cards there are and how big everything is. */
	private static final class Plan {
		private final List<List<Cell>> lines = new ArrayList<>();
		private int cell, cw, ch, gridW, contentH, panelW, panelH;
		private boolean favorites;
		/** The quiet line in the header. */
		private String line;
	}

	private final Since planned = new Since();
	private Plan plan;
	/** How wide the heart is, in the letters of the overlay: they are only on while a frame is drawn. */
	private int heartW;
	/** By card: what is remembered of its figure, and when it was equipped (both outlast a new plan). */
	private final Map<String, PlayerFigure.Kept> figures = new HashMap<>();
	private final Map<String, Long> pops = new HashMap<>();

	private record Cached(long time, List<Card> cards) {
	}

	private static final class Pending {
		final int page;
		final int slot;
		final int button;
		final long expires;

		Pending(int page, int slot, int button, long expires) {
			this.page = page;
			this.slot = slot;
			this.button = button;
			this.expires = expires;
		}
	}

	/** UI state per mode; static so it survives the screen being replaced when the page changes. */
	private static final class Ui {
		final Scroll scroll = new Scroll();
		boolean showAll;
		long lastSeen;
		int equipped = -1;
		Pending pending;
		long lastNav;
	}

	private static final Map<Mode, Ui> UIS = new EnumMap<>(Mode.class);
	private static final Pattern SLOT_NAME = Pattern.compile("(?i)slot\\s*(\\d+)\\s*[:\\-]?\\s*(.*)");
	private static final int ARMOR_ROWS = 4;
	private static final int STATUS_ROW = 4;

	private static final int PAD = 8;
	private static final int GAP = 6;
	/** Below the cards: the label of the equipped one stands over their lower edge. */
	private static final int LABEL = 4;
	private static final int GREEN = 0x6BE88A;
	private static final int HEART = 0xFF5A5A;
	private static final String HEART_SIGN = "\u2665";

	private final Mode mode;
	private final Ui ui;
	private final PageStore store = PageStore.get();
	private final Map<String, Cached> cache = new HashMap<>();
	private final int livePage;
	private final int pages;
	private boolean sawContent;
	private boolean favMode;
	private String status = "";
	private long statusUntil;
	private int bodyX, bodyY, bodyW, bodyH;
	private int tileW, colGap, header; // symbol tile width / loadout column gap / card header height of the plan
	private boolean compact;

	public SetsOverlay(ContainerScreen screen, ScreenKind.Match match, Mode mode) {
		super(screen, match);
		this.mode = mode;
		this.ui = UIS.computeIfAbsent(mode, m -> new Ui());
		// a menu that was closed in between starts in its favourites view again; a page flip does not count as closing
		if (System.currentTimeMillis() - ui.lastSeen > 2500) ui.showAll = false;
		this.livePage = Math.max(1, match.page());
		int cachedMax = 1;
		for (PageData d : store.all().values()) {
			if (d.key.startsWith(mode.prefix + ":")) cachedMax = Math.max(cachedMax, d.pages);
		}
		this.pages = Math.max(Math.max(1, match.pages()), cachedMax);
		snapshot();
		trackEquipped();
	}

	private String key(int page) {
		return mode.prefix + ":" + page;
	}

	// ------------------------------------------------------------------------------------------ data ------------

	@Override
	public void tick() {
		snapshot();
		trackEquipped();
		handlePending();
	}

	private void snapshot() {
		int rows = menu.getRowCount();
		ItemStack[] fresh = new ItemStack[rows * 9];
		boolean any = false;
		for (int i = 0; i < fresh.length; i++) {
			fresh[i] = menu.getSlot(i).getItem();
			if (!ItemUtil.isFiller(fresh[i])) any = true;
		}
		if (!any && !sawContent) return;
		sawContent |= any;
		PageData d = store.getOrCreate(key(livePage), rows);
		if (d.update(fresh, screen.getTitle().getString(), livePage, pages, rows)) store.markDirty();
	}

	private List<Card> cards(int page) {
		PageData d = store.page(key(page));
		if (d == null) return null;
		Cached c = cache.get(d.key);
		if (c == null || c.time() != d.time) {
			c = new Cached(d.time, number(extract(d, page), page));
			cache.put(d.key, c);
		}
		return c.cards();
	}

	/** Loadouts are numbered across pages (page 2 continues after page 1). */
	private List<Card> number(List<Card> cards, int page) {
		if (mode != Mode.LOADOUTS) return cards;
		// the real layout: a card's number follows from the slot it sits in, 12 loadouts per page
		boolean block = !cards.isEmpty();
		for (Card c : cards) block &= isLoadoutSlot(c.slot());
		if (block) {
			List<Card> out = new ArrayList<>(cards.size());
			for (Card c : cards) {
				out.add(new Card(c.page(), (page - 1) * LOADOUT_SLOTS.length + loadoutIndex(c.slot()) + 1, c.label(), c.pieces(), c.icon(), c.status(), c.slot(), c.look(), c.loadout()));
			}
			return out;
		}
		if (page <= 1) return cards;
		int perPage = cards.size();
		for (PageData d : store.all().values()) {
			if (d.key.startsWith(mode.prefix + ":")) perPage = Math.max(perPage, extractLoadouts(d, 1).size());
		}
		List<Card> out = new ArrayList<>(cards.size());
		for (Card c : cards) {
			out.add(new Card(c.page(), (page - 1) * perPage + c.number(), c.label(), c.pieces(), c.icon(), c.status(), c.slot(), c.look(), c.loadout()));
		}
		return out;
	}

	private List<Card> extract(PageData d, int page) {
		if (mode == Mode.LOADOUTS) return extractLoadouts(d, page);
		if (isSetLayout(d)) return extractArmor(d, page, Look.COLUMN);
		return extractGeneric(d, page);
	}

	/** Wardrobe-like layout: four rows of pieces and a status row with at least one entry. */
	private static boolean isSetLayout(PageData d) {
		if (d.rows < STATUS_ROW + 1) return false;
		for (int col = 0; col < 9; col++) {
			if (!ItemUtil.isFiller(d.get(STATUS_ROW * 9 + col))) return true;
		}
		return false;
	}

	/** Classic wardrobe layout: 4 rows of pieces, the row below holds one status item per column. */
	private static List<Card> extractArmor(PageData d, int page, Look look) {
		List<Card> out = new ArrayList<>();
		for (int col = 0; col < 9; col++) {
			List<ItemStack> pieces = new ArrayList<>(ARMOR_ROWS);
			boolean any = false;
			for (int r = 0; r < ARMOR_ROWS; r++) {
				ItemStack s = d.get(r * 9 + col);
				if (ItemUtil.isFiller(s)) s = ItemStack.EMPTY;
				else {
					any = true;
				}
				pieces.add(s);
			}
			int statusSlot = STATUS_ROW * 9 + col;
			ItemStack st = d.get(statusSlot);
			Matcher m = SLOT_NAME.matcher(ItemUtil.name(st));
			int number = (page - 1) * 9 + col + 1;
			if (m.matches()) number = Integer.parseInt(m.group(1));
			if (!any && ItemUtil.isFiller(st)) continue; // nothing here at all
			Status status = parseStatus(st, any);
			out.add(new Card(page, number, "Slot " + number, pieces, ItemStack.EMPTY, status, statusSlot, look, null));
		}
		return out;
	}

	private static final Pattern STATE_IN_NAME = Pattern.compile("(?i):\\s*(equipped|selected|ready|empty|locked|unlocked)\\b");

	/**
	 * Wardrobe / equipment / loadout status. The item name is read first ("Slot 3: Equipped"); only when it carries no
	 * state do state lines of the lore count - never the "Click to equip" hints, which must not mark a set as active.
	 */
	private static Status parseStatus(ItemStack st, boolean hasPieces) {
		String n = ItemUtil.name(st).toLowerCase(Locale.ROOT);
		Matcher m = STATE_IN_NAME.matcher(n);
		if (m.find()) {
			return switch (m.group(1)) {
				case "equipped", "selected" -> Status.EQUIPPED;
				case "locked" -> Status.LOCKED;
				case "empty" -> Status.EMPTY;
				default -> hasPieces ? Status.READY : Status.EMPTY;
			};
		}
		boolean locked = n.contains("locked") && !n.contains("unlocked");
		boolean equipped = n.contains("(selected)") || n.contains("(equipped)");
		for (String line : ItemUtil.lore(st)) {
			String l = line.strip().toLowerCase(Locale.ROOT);
			if (l.contains("click") || l.contains("to equip") || l.contains("to select") || l.contains("unequip") || l.contains("unselect")) continue;
			if (l.contains("locked") && !l.contains("unlocked")) locked = true;
			else if (l.equals("equipped") || l.equals("selected") || l.contains("currently equipped") || l.contains("currently selected")
					|| l.endsWith(": equipped") || l.endsWith(": selected")) equipped = true;
		}
		if (locked) return Status.LOCKED;
		if (equipped) return Status.EQUIPPED;
		return hasPieces ? Status.READY : Status.EMPTY;
	}

	/** Fallback for layouts we do not know: every named item in the content area becomes a card. */
	private List<Card> extractGeneric(PageData d, int page) {
		List<Card> out = new ArrayList<>();
		int contentSlots = Math.max(1, d.rows - 1) * 9;
		int n = 0;
		for (int i = 0; i < contentSlots && i < d.stacks.length; i++) {
			ItemStack s = d.stacks[i];
			if (ItemUtil.isFiller(s)) continue;
			String name = ItemUtil.name(s);
			String lower = name.toLowerCase(Locale.ROOT);
			if (isNavName(lower)) continue;
			n++;
			Status st = parseStatus(s, true);
			out.add(new Card(page, (page - 1) * 100 + n, name, List.of(s), s, st, i, Look.TILE, null));
		}
		return out;
	}

	private static final Map<String, Pattern> PATTERNS = new HashMap<>();

	private static Pattern rx(String regex) {
		return PATTERNS.computeIfAbsent(regex == null ? "" : regex, r -> {
			try {
				return Pattern.compile(r);
			} catch (RuntimeException e) {
				return Pattern.compile("(?!)");
			}
		});
	}

	/** Every named entry of a loadouts page becomes a card; its lore says which wardrobe slot / sets it points at. */
	private List<Card> extractLoadouts(PageData d, int page) {
		GlassConfig cfg = GlassConfig.get();
		Pattern armorP = rx(cfg.loadoutArmorLine), equipP = rx(cfg.loadoutEquipmentLine);
		Pattern[] extraP = new Pattern[4];
		for (int k = 0; k < 4; k++) extraP[k] = rx(cfg.loadoutExtraLines[k]);
		record Found(int slot, ItemStack stack, String name, int armor, int equip, String[] extras, List<String> lines, boolean looksLikeLoadout, int richness,
						 boolean marker, boolean equipHint) {
		}
		List<Found> found = new ArrayList<>();
		int contentSlots = Math.max(1, d.rows - 1) * 9;
		for (int i = 0; i < contentSlots && i < d.stacks.length; i++) {
			ItemStack s = d.stacks[i];
			if (ItemUtil.isFiller(s)) continue;
			String name = ItemUtil.name(s);
			if (isNavName(name.toLowerCase(Locale.ROOT))) continue;
			List<String> lines = new ArrayList<>();
			lines.add(name);
			lines.addAll(ItemUtil.lore(s));
			int armorSlot = -1, equipSlot = -1;
			String[] extras = new String[4];
			boolean hit = name.toLowerCase(Locale.ROOT).contains("loadout");
			for (String raw : lines) {
				String line = raw.strip();
				Matcher m;
				if (armorSlot < 0 && (m = armorP.matcher(line)).find() && m.groupCount() >= 1) armorSlot = intOr(m.group(1));
				if (equipSlot < 0 && (m = equipP.matcher(line)).find() && m.groupCount() >= 1) equipSlot = intOr(m.group(1));
				for (int k = 0; k < 4; k++) {
					if (extras[k] == null && extraP[k].matcher(line).find()) extras[k] = line;
				}
			}
			if (armorSlot > 0 || equipSlot > 0) hit = true;
			for (String e : extras) if (e != null) hit = true;
			boolean editHint = false, equipHint = false;
			for (int k = 1; k < lines.size(); k++) {
				String l = lines.get(k).toLowerCase(Locale.ROOT);
				if (l.contains("right-click to edit") || l.contains("right click to edit")) editHint = true;
				if (l.contains("left-click to equip") || l.contains("left click to equip")) equipHint = true;
			}
			found.add(new Found(i, s, name, armorSlot, equipSlot, extras, lines, hit, richness(lines), editHint || equipHint, equipHint));
		}
		// Hypixel's Loadouts menu keeps its loadouts in a fixed block (3 columns x 4 rows, 12 per page); everything
		// around it is buttons or info. When the block holds entries that carry the menu's own "Left-click to equip!" /
		// "Right-click to edit" hints, exactly the entries of that block are the loadouts - empty ones included.
		boolean known = false;
		for (Found f : found) known |= isLoadoutSlot(f.slot()) && f.marker();
		List<Found> chosen = new ArrayList<>();
		List<Found> ignored = new ArrayList<>();
		if (known) {
			for (Found f : found) (isLoadoutSlot(f.slot()) ? chosen : ignored).add(f);
		} else {
			// unknown layout: pick the entries that look like loadouts. A real loadout lists most of what it saves
			// (armor, equipment, pet, HOTM, ...); buttons and info items that merely mention a word do not.
			boolean any = false;
			int rich = 0;
			for (Found f : found) {
				any |= f.looksLikeLoadout();
				if (f.richness() >= RICH_MIN) rich++;
			}
			boolean strict = rich >= 2;
			for (Found f : found) {
				boolean skip = strict ? f.richness() < RICH_MIN : any && !f.looksLikeLoadout();
				(skip ? ignored : chosen).add(f);
			}
		}
		if (LOG_DROPS) {
			StringBuilder dropped = new StringBuilder(known ? "[block] " : "[search] ");
			for (Found f : ignored) dropped.append(f.slot()).append('=').append(f.name()).append("; ");
			String msg = dropped.toString();
			if (!msg.equals(lastDropLog)) {
				lastDropLog = msg;
				SkyGlass.LOGGER.info("Loadouts page {}: {} loadouts, ignored {}", page, chosen.size(), msg);
			}
		}
		// the active loadout has no "Left-click to equip!" hint but is a real, filled loadout
		int activeCandidate = -1, candidates = 0;
		if (known) {
			for (int k = 0; k < chosen.size(); k++) {
				Found f = chosen.get(k);
				if (f.marker() && !f.equipHint() && f.richness() >= RICH_MIN) {
					activeCandidate = k;
					candidates++;
				}
			}
		}
		List<Card> out = new ArrayList<>();
		int n = 0;
		for (int k = 0; k < chosen.size(); k++) {
			Found f = chosen.get(k);
			n++;
			Status st = parseStatus(f.stack(), true);
			if (st == Status.READY && candidates == 1 && k == activeCandidate) st = Status.EQUIPPED;
			out.add(new Card(page, n, f.name(), List.of(), f.stack(), st, f.slot(), Look.TRIPLE, new Loadout(f.armor(), f.equip(), f.extras(), f.lines())));
		}
		return out;
	}

	/** Container slots of the 12 loadouts on one Loadouts page (page buttons sit in slots 17 and 44). */
	private static final int[] LOADOUT_SLOTS = {14, 15, 16, 23, 24, 25, 32, 33, 34, 41, 42, 43};

	private static boolean isLoadoutSlot(int slot) {
		return loadoutIndex(slot) >= 0;
	}

	private static int loadoutIndex(int slot) {
		for (int i = 0; i < LOADOUT_SLOTS.length; i++) if (LOADOUT_SLOTS[i] == slot) return i;
		return -1;
	}

	private static final boolean LOG_DROPS = true;
	private static String lastDropLog = "";
	private static final int RICH_MIN = 3;
	private static final Pattern[] RICH = {
			Pattern.compile("armou?r|wardrobe"), Pattern.compile("equipment"), Pattern.compile("\\bpet\\b"),
			Pattern.compile("power stone|accessory power"), Pattern.compile("tuning"),
			Pattern.compile("heart of the mountain|hotm"), Pattern.compile("heart of the forest|hotf")};

	/** How many of the things a loadout saves its lore (not its name) talks about. */
	private static int richness(List<String> lines) {
		int n = 0;
		for (Pattern p : RICH) {
			for (int i = 1; i < lines.size(); i++) {
				if (p.matcher(lines.get(i).toLowerCase(Locale.ROOT)).find()) {
					n++;
					break;
				}
			}
		}
		return n;
	}

	private static int intOr(String s) {
		try {
			return Integer.parseInt(s);
		} catch (RuntimeException e) {
			return -1;
		}
	}

	/** Pieces of the wardrobe / equipment-set slots we have seen, looked up by slot number. */
	private static final class Lookup {
		private record Entry(long version, Map<Integer, List<ItemStack>> byNumber, Map<String, List<ItemStack>> resolved) {
		}

		private static final Map<String, Entry> CACHE = new HashMap<>();

		static List<ItemStack> pieces(String prefix, int number) {
			if (number <= 0) return List.of();
			PageStore store = PageStore.get();
			long version = store.version();
			Entry e = CACHE.get(prefix);
			if (e == null || e.version() != version) {
				Map<Integer, List<ItemStack>> map = new HashMap<>();
				for (PageData d : store.all().values()) {
					if (!d.key.startsWith(prefix + ":") || !isSetLayout(d)) continue;
					int page = intOr(d.key.substring(prefix.length() + 1));
					for (Card c : extractArmor(d, Math.max(1, page), Look.COLUMN)) map.put(c.number(), c.pieces());
				}
				e = new Entry(version, map, new HashMap<>());
				CACHE.put(prefix, e);
			}
			return e.byNumber().getOrDefault(number, List.of());
		}

		/** Finds the seen set whose piece names appear in the given lore lines (when a loadout names no slot number). */
		static List<ItemStack> byLore(String prefix, List<String> lines) {
			pieces(prefix, 1); // refreshes the cache entry
			Entry e = CACHE.get(prefix);
			if (e == null) return List.of();
			String key = Integer.toString(lines.hashCode());
			List<ItemStack> known = e.resolved().get(key);
			if (known != null) return known;
			String blob = String.join("\n", lines).toLowerCase(Locale.ROOT);
			List<ItemStack> best = List.of();
			int bestScore = 0;
			for (List<ItemStack> set : e.byNumber().values()) {
				int score = 0, named = 0;
				for (ItemStack s : set) {
					if (s.isEmpty()) continue;
					named++;
					String n = ItemUtil.name(s).toLowerCase(Locale.ROOT).strip();
					if (!n.isEmpty() && blob.contains(n)) score++;
				}
				if (score > bestScore && score >= Math.min(2, named)) {
					best = set;
					bestScore = score;
				}
			}
			e.resolved().put(key, best);
			return best;
		}
	}

	private static List<ItemStack> wornArmor() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return List.of();
		List<ItemStack> out = new ArrayList<>(4);
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			out.add(mc.player.getItemBySlot(slot).copy());
		}
		return out;
	}

	/** Armor of a loadout: its wardrobe slot, else the set named in its lore, else - when active - what you wear now. */
	private static List<ItemStack> armorFor(Loadout lo, boolean active) {
		List<ItemStack> p = Lookup.pieces("wardrobe", lo.armorSlot());
		if (p.isEmpty()) p = Lookup.byLore("wardrobe", lo.lines());
		if (p.isEmpty() && active) {
			Ui w = UIS.get(Mode.WARDROBE);
			if (w != null && w.equipped > 0) p = Lookup.pieces("wardrobe", w.equipped);
			if (p.isEmpty()) p = wornArmor();
		}
		return p;
	}

	private static List<ItemStack> equipmentFor(Loadout lo, boolean active) {
		List<ItemStack> p = Lookup.pieces("eqsets", lo.equipmentSlot());
		if (p.isEmpty()) p = Lookup.byLore("eqsets", lo.lines());
		if (p.isEmpty() && active) {
			Ui w = UIS.get(Mode.EQUIPMENT_SETS);
			if (w != null && w.equipped > 0) p = Lookup.pieces("eqsets", w.equipped);
		}
		return p;
	}

	private static boolean isNavName(String lower) {
		return lower.contains("next page") || lower.contains("previous page") || lower.startsWith("go back")
				|| lower.equals("close") || lower.startsWith("back to");
	}

	/**
	 * Remembers which set is active. The live page names it when exactly one entry carries the active marker; if the
	 * menu marks several (its wording is not what we expect) the last known one is kept instead of lighting up a row.
	 */
	private void trackEquipped() {
		List<Card> live = cards(livePage);
		if (live == null || live.isEmpty() || live.get(0).look() == Look.TILE) return;
		int marked = 0, number = -1;
		for (Card c : live) {
			if (c.status() == Status.EQUIPPED) {
				marked++;
				number = c.number();
			}
		}
		if (marked == 1) {
			ui.equipped = number;
		} else if (marked == 0) {
			for (Card c : live) {
				if (c.number() == ui.equipped) {
					ui.equipped = -1;
					break;
				}
			}
		}
	}

	/** At most one set is ever shown as active: the tracked one. */
	private Status effective(Card c) {
		if (c.look() == Look.TILE || c.status() == Status.LOCKED) return c.status();
		if (c.number() == ui.equipped) return Status.EQUIPPED;
		if (c.status() == Status.EQUIPPED) return c.look() == Look.TRIPLE || PlayerFigure.hasPieces(c.pieces()) ? Status.READY : Status.EMPTY;
		return c.status();
	}

	// ------------------------------------------------------------------------------------------ actions ----------

	/** Left click selects (equips) the entry, right click sends the right click to the real slot: the menu's own edit. */
	private void activate(Card c, int button) {
		Status st = effective(c);
		if (st == Status.LOCKED) {
			setStatus("That slot is locked");
			return;
		}
		if (button == 0 && st == Status.EMPTY && c.armor()) {
			setStatus("That slot is empty");
			return;
		}
		if (c.page() == livePage) {
			clickLiveSlot(c.slot(), button, false);
		} else {
			ui.pending = new Pending(c.page(), c.slot(), button, System.currentTimeMillis() + 5000);
			setStatus("Switching to page " + c.page() + "...");
		}
		if (button == 0 && c.look() != Look.TILE) ui.equipped = st == Status.EQUIPPED && mode != Mode.LOADOUTS ? -1 : c.number();
	}

	private void loadPage(int page) {
		ui.pending = new Pending(page, -1, 0, System.currentTimeMillis() + 5000);
		setStatus("Loading page " + page + "...");
	}

	private void handlePending() {
		Pending p = ui.pending;
		if (p == null) return;
		long now = System.currentTimeMillis();
		if (now > p.expires) {
			ui.pending = null;
			return;
		}
		if (!sawContent) return; // wait until the server filled this page
		if (livePage == p.page) {
			if (p.slot >= 0) clickLiveSlot(p.slot, p.button, false);
			ui.pending = null;
		} else if (now - ui.lastNav > 420) {
			int nav = navSlot(p.page > livePage);
			if (nav >= 0) {
				sendClick(nav, 0, ContainerInput.PICKUP);
				ui.lastNav = now;
			}
		}
	}

	/** Finds the menu's own next / previous page arrow. */
	private int navSlot(boolean next) {
		int rows = menu.getRowCount();
		for (int i = 0; i < rows * 9; i++) {
			String n = ItemUtil.name(menu.getSlot(i).getItem()).toLowerCase(Locale.ROOT);
			if (next && n.contains("next page")) return i;
			if (!next && (n.contains("previous page") || n.contains("prev page"))) return i;
		}
		int fallback = next ? rows * 9 - 1 : (rows - 1) * 9;
		return ItemUtil.isFiller(menu.getSlot(fallback).getItem()) ? -1 : fallback;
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

	private static final String[] EXTRA_NAMES = {"Heart of the Mountain", "Heart of the Forest", "Power Stone", "Tuning"};
	private static ItemStack[] extraIcons;

	private static ItemStack[] extraIcons() {
		if (extraIcons == null) {
			extraIcons = new ItemStack[]{new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.IRON_AXE),
					new ItemStack(Items.AMETHYST_SHARD), new ItemStack(Items.REDSTONE)};
		}
		return extraIcons;
	}

	/** Cuts a row into lines of at most {@code maxCols} cells. */
	private static void addLines(List<List<Cell>> lines, List<Cell> row, int maxCols) {
		for (int i = 0; i < row.size(); i += maxCols) lines.add(row.subList(i, Math.min(row.size(), i + maxCols)));
	}

	private static final EquipmentSlot[] WORN = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	/** Another number when you wear something else: the active loadout shows that when nothing is known of its armor. */
	private long worn() {
		if (mode != Mode.LOADOUTS || mc.player == null) return 0;
		long n = 0;
		for (EquipmentSlot e : WORN) n = n * 31 + System.identityHashCode(mc.player.getItemBySlot(e));
		return n;
	}

	private static int equipped(Mode m) {
		Ui u = UIS.get(m);
		return u == null ? -1 : u.equipped;
	}

	/** Every page's cards, how they stand and how big they are (26.12.2026: worked out when something changed, not in every frame). */
	private Plan plan(GlassConfig cfg, int W, int H) {
		Plan plan = new Plan();
		int margin = 4;
		heartW = font.width(HEART_SIGN);

		// ---- cards of every page we know; locked ones are not shown at all
		Map<Integer, List<Card>> byPage = new HashMap<>();
		List<Card> all = new ArrayList<>();
		Look look = null;
		int perPage = 0;
		for (int p = 1; p <= pages; p++) {
			List<Card> cs = cards(p);
			if (cs == null) continue;
			List<Card> shown = new ArrayList<>();
			for (Card c : cs) {
				if (effective(c) != Status.LOCKED) shown.add(c);
			}
			byPage.put(p, shown);
			all.addAll(shown);
			if (look == null && !shown.isEmpty()) look = shown.get(0).look();
			perPage = Math.max(perPage, shown.size());
		}
		if (look == null) look = mode == Mode.LOADOUTS ? Look.TRIPLE : Look.COLUMN;
		if (perPage == 0) perPage = look == Look.TRIPLE ? 6 : look == Look.TILE ? 4 : 9;

		// ---- favourites: when there are any, only they are shown and the overlay shrinks around them
		List<Integer> favNumbers = cfg.favorites(mode.prefix);
		List<Card> favCards = new ArrayList<>();
		for (Card c : all) {
			if (favNumbers.contains(c.number())) favCards.add(c);
		}
		plan.favorites = !favCards.isEmpty();
		favMode = plan.favorites && !ui.showAll;

		List<List<Cell>> rows = new ArrayList<>();
		if (favMode) {
			List<Cell> row = new ArrayList<>();
			for (Card c : favCards) row.add(new Cell(c, 0));
			rows.add(row);
		} else if (mode == Mode.LOADOUTS) {
			// loadouts run on as one grid with a fixed number of cards per row, page after page
			List<Cell> row = new ArrayList<>();
			for (int p = 1; p <= pages; p++) {
				List<Card> cs = byPage.get(p);
				if (cs == null) {
					for (int i = 0; i < perPage; i++) row.add(new Cell(null, p));
				} else {
					for (Card c : cs) row.add(new Cell(c, 0));
				}
			}
			int cap = Math.max(1, cfg.loadoutColumns) * Math.max(1, cfg.loadoutRows);
			while (row.size() > cap) row.remove(row.size() - 1); // only so many rows, no scrolling
			if (!row.isEmpty()) rows.add(row);
		} else {
			for (int p = 1; p <= pages; p++) {
				List<Cell> row = new ArrayList<>();
				List<Card> cs = byPage.get(p);
				if (cs == null) {
					for (int i = 0; i < perPage; i++) row.add(new Cell(null, p));
				} else {
					for (Card c : cs) row.add(new Cell(c, 0));
				}
				if (!row.isEmpty()) rows.add(row);
			}
		}

		// ---- symbol size: the biggest one for which all rows fit the screen
		int availW = W - 2 * margin - 2 * PAD;
		int availH = H - 2 * margin - 2 * PAD - LABEL - OverlayStyle.HEAD;
		int maxCell = look == Look.TRIPLE ? 30 : 36;
		int cell = look == Look.TILE ? 16 : maxCell;
		int widest = 1;
		for (List<Cell> row : rows) widest = Math.max(widest, row.size());
		int fixedCols = mode == Mode.LOADOUTS ? Math.max(1, cfg.loadoutColumns) : 0;
		if (fixedCols > 0) widest = Math.min(widest, fixedCols);
		float ws = cfg.widthScale;
		int cw = cardW(look, cell, ws), ch = cardH(look, cell, ws);
		List<List<Cell>> lines = new ArrayList<>();
		while (true) {
			// as wide as the setting says, but a row of cards should still fit the screen
			ws = cfg.widthScale;
			while (ws > 1f && widest * cardW(look, cell, ws) + (widest - 1) * GAP > availW) ws -= 0.05f;
			ws = Math.max(1f, ws);
			cw = cardW(look, cell, ws);
			ch = cardH(look, cell, ws);
			int maxCols = fixedCols > 0 ? fixedCols : Math.max(1, (availW + GAP) / (cw + GAP));
			lines.clear();
			for (List<Cell> row : rows) addLines(lines, row, maxCols);
			int need = lines.size() * ch + Math.max(0, lines.size() - 1) * GAP;
			boolean fitsW = fixedCols == 0 || widest * cw + (widest - 1) * GAP <= availW;
			if (look == Look.TILE || (need <= availH && fitsW) || cell <= 12) break;
			cell--;
		}
		tileW = tileW(look, cell, ws);
		colGap = colGap(ws);
		header = headerH(look, ws);
		compact = compactHeader(look, ws);
		int lineMax = 1;
		for (List<Cell> line : lines) lineMax = Math.max(lineMax, line.size());
		plan.cell = cell;
		plan.cw = cw;
		plan.ch = ch;
		plan.gridW = lineMax * cw + (lineMax - 1) * GAP;
		plan.contentH = lines.isEmpty() ? ch : lines.size() * ch + (lines.size() - 1) * GAP;
		plan.panelW = Math.min(W - 2 * margin, Math.max(plan.gridW + 2 * PAD, OverlayStyle.WORDS + 90));
		bodyW = plan.gridW;
		bodyH = Math.min(plan.contentH, availH);
		plan.panelH = OverlayStyle.HEAD + PAD + bodyH + LABEL + PAD;
		for (List<Cell> line : lines) {
			List<Cell> done = new ArrayList<>(line.size());
			for (Cell c : line) done.add(c.card() == null ? c : new Cell(c.card(), new View(c.card(), cw, favNumbers.contains(c.card().number())), 0));
			plan.lines.add(done);
		}
		plan.line = (ui.equipped > 0 ? (mode == Mode.LOADOUTS ? "Loadout " : "Slot ") + ui.equipped + " equipped" : "Nothing equipped")
				+ (favMode ? "  \u00b7  favorites" : "  \u00b7  " + all.size() + (mode == Mode.LOADOUTS ? " loadouts" : " sets"));
		return plan;
	}

	@Override
	public void extract(GuiGraphicsExtractor g, int mx, int my) {
		beginFrame(g, mx, my);
		GlassConfig cfg = GlassConfig.get();
		int W = g.guiWidth(), H = g.guiHeight();
		ui.lastSeen = System.currentTimeMillis();
		if (planned.changed(W, H, store.version(), style, ui.equipped, ui.showAll, equipped(Mode.WARDROBE), equipped(Mode.EQUIPMENT_SETS), worn(), List.copyOf(cfg.favorites(mode.prefix)),
				cfg.loadoutColumns, cfg.loadoutRows, cfg.widthScale, cfg.cardLabels)) plan = plan(cfg, W, H);
		Plan p = plan;
		int panelX = (W - p.panelW) / 2;
		int panelY = (H - p.panelH) / 2;
		bodyX = panelX + (p.panelW - p.gridW) / 2;
		bodyY = panelY + OverlayStyle.HEAD + PAD;

		float in = appear(0) * 0.5f + 0.5f; // the panel comes in a little before its cards
		boolean scaledPanel = in < 1f;
		if (scaledPanel) scaleAround(g, panelX + p.panelW / 2f, panelY + p.panelH / 2f, 0.97f + 0.03f * (in - 0.5f) * 2f);
		OverlayStyle.window(g, panelX, panelY, p.panelW, p.panelH);
		if (scaledPanel) g.pose().popMatrix();
		String titleText = switch (mode) {
			case WARDROBE -> "Wardrobe";
			case EQUIPMENT_SETS -> "Equipment Sets";
			case LOADOUTS -> "Loadouts";
		};
		if (icon == null) icon = new ItemStack(switch (mode) {
			case WARDROBE -> Items.DIAMOND_CHESTPLATE;
			case EQUIPMENT_SETS -> Items.GOLDEN_HELMET;
			case LOADOUTS -> Items.ARMOR_STAND;
		});
		boolean news = System.currentTimeMillis() < statusUntil;
		int room = p.panelW - controls(g, panelX + p.panelW - PAD - 2, OverlayStyle.controlY(panelY), p.favorites) - 12;
		OverlayStyle.header(g, font, panelX, panelY, room, icon, titleText, news ? status : p.line, news);

		ui.scroll.room(p.contentH, bodyH, anim.dt());
		int scroll = ui.scroll.at(), cw = p.cw, ch = p.ch;

		g.enableScissor(bodyX - PAD, bodyY - 6, bodyX + bodyW + PAD, bodyY + bodyH + 6); // a little room for the light around the equipped one
		for (int li = 0; li < p.lines.size(); li++) {
			List<Cell> line = p.lines.get(li);
			int y = bodyY + li * (ch + GAP) - scroll;
			if (y + ch <= bodyY - GAP || y >= bodyY + bodyH + GAP) continue;
			for (int i = 0; i < line.size(); i++) {
				int x = bodyX + i * (cw + GAP), n = 1;
				Cell c = line.get(i);
				if (c.view() != null) {
					drawCard(g, c.view(), x, y, cw, ch, p.cell);
					continue;
				}
				while (i + n < line.size() && line.get(i + n).card() == null && line.get(i + n).ghostPage() == c.ghostPage()) n++;
				drawUnseen(g, c.ghostPage(), x, y, n * (cw + GAP) - GAP, ch); // all of that page's places in this line as one
				i += n - 1;
			}
		}
		g.disableScissor();
		ui.scroll.draw(g, bodyX + bodyW + 3, bodyY, bodyH, mx, my);

		endFrame(g, mx, my);
	}

	private ItemStack icon;

	/** The header's controls, from the right: to the normal menu, and - once there are favourites - whether only those are shown. Returns how wide they are. */
	private int controls(GuiGraphicsExtractor g, int right, int y, boolean favorites) {
		int h = OverlayStyle.CONTROL, w = font.width("Edit") + 16, x = right - w;
		OverlayStyle.button(g, font, x, y, w, h, "Edit", false, anim.toward("edit", hovered(x, y, w, h)));
		addHit(x, y, w, h).onClick((b, s, c) -> vanilla = true);
		if (!favorites) return w;
		int fw = 20, fx = x - 6 - fw;
		boolean over = hovered(fx, y, fw, h);
		OverlayStyle.button(g, font, fx, y, fw, h, "", false, anim.toward("favs", over));
		Glass.text(g, font, HEART_SIGN, fx + (fw - font.width(HEART_SIGN)) / 2, y + 4, favMode ? Glass.argb(0xFF, HEART) : Glass.argb(0xC0, 0xB8C4D6));
		Hit hit = addHit(fx, y, fw, h).onClick((b, s, c) -> {
			ui.showAll = !ui.showAll;
			ui.scroll.top();
		});
		if (over) hit.tip(List.of(Component.literal(favMode ? "Show all" : "Show favorites only")));
		return w + 6 + fw;
	}

	private void toggleFavorite(Card c) {
		boolean wasAllView = !favMode;
		if (!GlassConfig.get().toggleFavorite(mode.prefix, c.number())) {
			setStatus("Max " + GlassConfig.MAX_FAVORITES + " favorites");
		} else if (wasAllView) {
			ui.showAll = true; // keep the full view while picking favourites; it contracts when the menu is opened next time
		}
	}

	private void drawCard(GuiGraphicsExtractor g, View v, int x, int y, int w, int h, int cell) {
		float pop = v.popped == 0 ? 0f : Math.max(0f, 1f - (System.currentTimeMillis() - v.popped) / 320f);
		float s = appear(v.c.number()) * (1f + 0.07f * (float) Math.sin(pop * Math.PI));
		boolean hov = hovered(bodyX, bodyY, bodyW, bodyH) && hovered(x, y, w, h);
		float lift = GlassConfig.get().menuMoments && dev.skyglass.gui.Fx.light() ? anim.toward(v.lift, hov) * 2f : 0f; // the card under the mouse rises a little
		boolean scaled = s != 1f || lift > 0.01f;
		if (scaled) {
			g.pose().pushMatrix();
			g.pose().translate(0, -lift);
			g.pose().translate(x + w / 2f, y + h / 2f);
			g.pose().scale(s, s);
			g.pose().translate(-(x + w / 2f), -(y + h / 2f));
		}
		v.x = x;
		v.y = y;
		v.w = w;
		v.h = h;
		try {
			drawCardInner(g, v, x, y, w, h, cell);
		} finally {
			if (scaled) g.pose().popMatrix();
		}
	}

	private void drawCardInner(GuiGraphicsExtractor g, View v, int x, int y, int w, int h, int cell) {
		GlassConfig cfg = GlassConfig.get();
		Card c = v.c;
		boolean fav = v.fav;
		boolean inBody = hovered(bodyX, bodyY, bodyW, bodyH);
		boolean hov = inBody && hovered(x, y, w, h);
		float hv = anim.toward(v.light, hov);
		boolean equipped = v.st == Status.EQUIPPED, column = c.look() == Look.COLUMN, nothing = v.nothing;
		boolean figure = column && mode == Mode.WARDROBE && PlayerFigure.available();
		int shine = v.shine;
		if (nothing && !equipped) OverlayStyle.blank(g, x, y, w, h, hv);
		else OverlayStyle.card(g, x, y, w, h, hv, equipped, Math.max(0, shine)); // the one you wear is green, the others light up in their rarity

		// the card itself is registered first, so heart and symbols on top of it win the hover
		Hit hit = visibleHit(x, y, w, h).onClick(v.click);

		Look look = c.look();
		switch (look) {
			case COLUMN -> {
				int gx = x + (w - tileW) / 2, gy = y + header;
				if (nothing) {
					String t = "Empty";
					if (font.width(t) <= w - 4) Glass.text(g, font, t, x + (w - font.width(t)) / 2, y + h / 2 - 4, Glass.lerp(OverlayStyle.quiet(0x60B8C4D6), 0xC0FFFFFF, hv));
				} else if (figure) {
					int fh = 4 * cell + 3 * CARD_GAP, top = gy + (fh - PlayerFigure.tall(w - 4, fh)) / 2;
					if (shine >= 0) OverlayStyle.stage(g, x, y, w, h, top + PlayerFigure.tall(w - 4, fh) - y, shine);
					drawFigure(g, v, x + 2, gy, w - 4, fh, false, inBody, hit);
					if (!equipped && cfg.rarityBackground) OverlayStyle.foot(g, x + 9, y + h - 5, w - 18, v.colors);
				} else {
					for (int i = 0; i < 4; i++) {
						ItemStack piece = i < c.pieces().size() ? c.pieces().get(i) : ItemStack.EMPTY;
						int cy = gy + i * (cell + CARD_GAP);
						boolean over = inBody && hovered(gx, cy, tileW, cell);
						drawSymbolCell(g, gx, cy, tileW, cell, piece, false, over);
						visibleHit(gx, cy, tileW, cell).onClick(hit.action).tip(piece);
					}
				}
			}
			case TRIPLE -> drawTriple(g, v, x, y, cell, inBody, hit);
			case TILE -> {
				drawStack(g, c.icon(), x + (w - 24) / 2, y + 14, 24);
				int ly = y + 42;
				for (int i = 0; i < Math.min(2, v.name.size()); i++) {
					int lw = font.width(v.name.get(i));
					g.text(font, v.name.get(i), x + (w - lw) / 2, ly, equipped ? 0xFFFFFFFF : 0xFFD4DCE8, true);
					ly += 9;
				}
			}
		}

		if (equipped) { // the one clear mark besides its light, over the lower edge
			String tag = OverlayStyle.labelW(font, "EQUIPPED") <= w + 2 ? "EQUIPPED" : "ON";
			OverlayStyle.label(g, font, tag, x + (w - OverlayStyle.labelW(font, tag)) / 2f, y + h - 5, GREEN);
		}

		// its number or name, and behind it the heart: red on a favourite, on the others only under the mouse
		int hw = heartW, hx, hy = compact ? y + header + 2 : y + 3;
		if (v.title != null) {
			Glass.text(g, font, v.title, x + 6, y + 3, equipped ? 0xFFFFFFFF : Glass.lerp(OverlayStyle.quiet(nothing ? 0x70C2CCDA : 0xD8C2CCDA), 0xFFFFFFFF, hv));
			hx = Math.min(x + 6 + v.titleW + 4, x + w - hw - 3);
		} else {
			hx = x + w - hw - (compact ? 3 + (look == Look.TRIPLE ? CARD_PAD_X : (w - tileW) / 2) : 5);
		}
		boolean overHeart = (fav || hov) && inBody && hovered(hx - 2, hy - 2, hw + 4, 12);
		if (fav || hov) {
			Glass.text(g, font, HEART_SIGN, hx, hy, fav ? Glass.argb(0xFF, HEART) : Glass.argb(overHeart ? 0xF0 : 0x80, 0xB8C4D6));
			v.hx = hx;
			v.hy = hy;
			Hit heartHit = visibleHit(hx - 2, hy - 2, hw + 4, 12).onClick(v.heart);
			if (overHeart) heartHit.tip(List.of(Component.literal(fav ? "Remove favorite" : "Favorite")));
		}

		if (hov && !overHeart) {
			if (look == Look.TILE) {
				hit.tip(c.icon());
			} else if (look == Look.TRIPLE) {
				List<Component> tip = new ArrayList<>();
				tip.add(Component.literal(c.label() + (equipped ? " - Active" : "")));
				for (String line : c.loadout().extras()) if (line != null) tip.add(Component.literal(line));
				hit.tip(tip);
			} else {
				List<Component> tip = new ArrayList<>();
				tip.add(Component.literal(c.label() + (equipped ? " - Active" : "")));
				double worth = 0;
				for (ItemStack s : c.pieces()) {
					tip.add(s.isEmpty() ? CommonComponents.EMPTY : s.getHoverName());
					if (!s.isEmpty()) worth += dev.skyglass.data.ItemValue.stack(s);
				}
				// 6.12.2026 (docs/PHASES-53.md phase 1): what the whole set is worth, from the same values as the item tooltips
				if (worth > 0) tip.add(Component.literal("Set worth: " + dev.skyglass.data.Prices.fmt(worth)).withStyle(net.minecraft.ChatFormatting.GOLD));
				hit.tip(tip);
			}
		}
	}

	/**
	 * The words on top of a card that fit into maxW: a set's number (1 to 9 are the keys that pick it); a loadout's number and name if possible, then a
	 * shortened name, then just the number. Never a stump like "Slo..." - a number alone is always readable.
	 */
	private String fitTitle(Card c, int maxW) {
		if (maxW < font.width("0")) return null;
		String num = String.valueOf(c.number());
		if (mode != Mode.LOADOUTS) return font.width(num) <= maxW ? num : null;
		String name = c.label() == null ? "" : c.label().strip();
		boolean empty = name.isEmpty() || name.equalsIgnoreCase("empty loadout");
		if (empty) {
			String full = "Loadout " + num;
			return font.width(full) <= maxW ? full : (font.width(num) <= maxW ? num : null);
		}
		String shortName = name.replaceFirst("(?i)\\s*loadout\\s*$", "").strip();
		if (shortName.isEmpty()) shortName = name;
		for (String n : new String[] {name, shortName}) {
			String full = num + "  " + n;
			if (font.width(full) <= maxW) return full;
		}
		String prefix = num + "  ";
		int room = maxW - font.width(prefix);
		// worth showing only if at least ~3 letters of the name survive the ellipsis
		if (room >= font.width("WWW") + font.width("...")) return prefix + Glass.ellipsize(font, shortName, room);
		return font.width(num) <= maxW ? num : null;
	}

	/** Loadout: equipment (4) | armor (4) | HOTM, HOTF, power stone, tuning - three columns of four small symbols. */
	private void drawTriple(GuiGraphicsExtractor g, View v, int x, int y, int cs, boolean inBody, Hit card) {
		Loadout lo = v.c.loadout();
		List<ItemStack> equip = v.equipment, armor = v.armor;
		int gx = x + CARD_PAD_X;
		int gy = y + header;
		boolean figure = PlayerFigure.available();
		for (int col = 0; col < 3; col++) {
			if (col == 1 && figure) {
				int fx = gx + tileW + colGap, fh = 4 * cs + 3 * CARD_GAP;
				drawFigure(g, v, fx, gy, tileW, fh, true, inBody, card);
				if (armor.isEmpty() && inBody && hovered(fx, gy, tileW, fh)) {
					String t = lo.armorSlot() > 0 ? "Armor set " + lo.armorSlot() + " - open the Wardrobe once to show it" : "Armor set not found in this loadout's text (Ctrl+Shift+D dumps the menu)";
					visibleHit(fx, gy, tileW, fh).onClick(card.action).tip(List.of(Component.literal(t)));
				}
				continue;
			}
			for (int row = 0; row < 4; row++) {
				int cx = gx + col * (tileW + colGap), cy = gy + row * (cs + CARD_GAP);
				boolean over = inBody && hovered(cx, cy, tileW, cs);
				Hit hit = visibleHit(cx, cy, tileW, cs).onClick(card.action);
				if (col < 2) {
					List<ItemStack> src = col == 0 ? equip : armor;
					ItemStack piece = row < src.size() ? src.get(row) : ItemStack.EMPTY;
					drawSymbolCell(g, cx, cy, tileW, cs, piece, false, over);
					if (over) {
						if (!piece.isEmpty()) hit.tip(piece);
						else {
							int slot = col == 0 ? lo.equipmentSlot() : lo.armorSlot();
							String what = col == 0 ? "Equipment set" : "Armor set";
							hit.tip(List.of(Component.literal(slot > 0 ? what + " " + slot + " - open " + (col == 0 ? "Equipment Sets" : "the Wardrobe") + " once to show it" : what + " not found in the loadout")));
						}
					}
				} else {
					String line = lo.extras()[row];
					drawSymbolCell(g, cx, cy, tileW, cs, extraIcons()[row], line == null, over);
					if (over) hit.tip(List.of(Component.literal(line != null ? line : EXTRA_NAMES[row] + " - not set")));
				}
			}
		}
	}

	/** The rarity most of these pieces have, -1 for none. */
	private static int shine(List<ItemStack> pieces) {
		int best = -1, most = 0;
		for (ItemStack a : pieces) {
			int rgb = Rarity.colorOf(a), n = 0;
			if (rgb < 0) continue;
			for (ItemStack b : pieces) if (Rarity.colorOf(b) == rgb) n++;
			if (n > most) {
				most = n;
				best = rgb;
			}
		}
		return best;
	}

	/** The player wearing the pieces - {@code tile}: on a dark tile of their own, else on the card as it is; hovering a part of the body shows that piece. */
	private void drawFigure(GuiGraphicsExtractor g, View v, int gx, int gy, int w, int h, boolean tile, boolean inBody, Hit card) {
		List<ItemStack> pieces = v.armor;
		boolean over = inBody && hovered(gx, gy, w, h);
		if (tile) OverlayStyle.slot(g, gx, gy, w, h, over ? 0.6f : 0f);
		if (!PlayerFigure.hasPieces(pieces)) return; // nothing known (empty slot / page not seen yet)
		// the box is a little wider than the tile: a figure that turns to the mouse is never cut off
		int bx1 = gx - 4, bx2 = gx + w + 4, by1 = gy + 1, by2 = gy + h - 1;
		int tall = PlayerFigure.tall(w, h), top = gy + (h - tall) / 2;
		float lookX = over ? mouseX : (bx1 + bx2) / 2f;
		float lookY = over ? mouseY : (by1 + by2) / 2f - 6f;
		if (!PlayerFigure.draw(g, over ? null : v.figure, pieces, bx1, by1, bx2, by2, PlayerFigure.scale(w, h), lookX, lookY)) return;
		if (tile && GlassConfig.get().rarityBackground) OverlayStyle.foot(g, gx + 4, gy + h - 3, w - 8, v.colors);
		// head, chest, legs, boots: one hover zone each; the first and the last reach to the edge of the tile
		float[] cut = {0f, 0.27f, 0.58f, 0.84f, 1f};
		for (int i = 0; i < 4; i++) {
			int zy = i == 0 ? gy : top + Math.round(cut[i] * tall), zh = (i == 3 ? gy + h : top + Math.round(cut[i + 1] * tall)) - zy;
			ItemStack piece = i < pieces.size() ? pieces.get(i) : ItemStack.EMPTY;
			Hit zone = visibleHit(gx, zy, w, zh).onClick(card.action);
			if (!piece.isEmpty() && hovered(gx, zy, w, zh)) zone.tip(piece);
		}
	}

	/** Where the sets of a page stand that has not been opened yet, as one quiet field; a click goes to that page, then they are there. */
	private void drawUnseen(GuiGraphicsExtractor g, int page, int x, int y, int w, int h) {
		boolean hov = hovered(bodyX, bodyY, bodyW, bodyH) && hovered(x, y, w, h);
		float hv = anim.toward("page" + page + "@" + y, hov);
		OverlayStyle.blank(g, x, y, w, h, hv);
		String name = "Page " + page, more = "Click to load";
		boolean both = font.width(more) <= w - 8;
		int ty = y + h / 2 - (both ? 10 : 4);
		if (font.width(name) <= w - 4) Glass.text(g, font, name, x + (w - font.width(name)) / 2, ty, Glass.lerp(OverlayStyle.quiet(0xC0C2CCDA), 0xFFFFFFFF, hv));
		if (both) Glass.text(g, font, more, x + (w - font.width(more)) / 2, ty + 12, Glass.lerp(OverlayStyle.quiet(0x70B8C4D6), 0xD0FFFFFF, hv));
		Hit hit = visibleHit(x, y, w, h).onClick((b, s, c) -> loadPage(page));
		if (hov && !both) hit.tip(List.of(Component.literal("Load page " + page)));
	}

	/** Hit rectangle clipped to the scroll body; an unregistered dummy when fully outside. */
	private Hit visibleHit(int x, int y, int w, int h) {
		int x1 = Math.max(x, bodyX), y1 = Math.max(y, bodyY);
		int x2 = Math.min(x + w, bodyX + bodyW), y2 = Math.min(y + h, bodyY + bodyH);
		if (x2 <= x1 || y2 <= y1) return new Hit(0, 0, 0, 0);
		return addHit(x1, y1, x2 - x1, y2 - y1);
	}

	// ------------------------------------------------------------------------------------------ input ------------

	@Override
	protected Scroll scroll() {
		return ui.scroll;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (GlassConfig.get().wardrobeHotkeys) {
			int d = dev.skyglass.util.Mc.digit(e);
			if (d >= 1 && d <= 9) {
				for (int p = 1; p <= pages; p++) {
					List<Card> cs = cards(p);
					if (cs == null) continue;
					for (Card c : cs) {
						if (c.look() != Look.TILE && c.number() == d) {
							activate(c, 0);
							return true;
						}
					}
				}
			}
		}
		return super.keyPressed(e);
	}
}
