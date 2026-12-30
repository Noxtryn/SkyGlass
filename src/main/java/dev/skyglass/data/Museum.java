package dev.skyglass.data;

import dev.skyglass.pace.Beat;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.util.Rx;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The museum helper: while a Museum menu is open, a glass list next to it shows the museum items you have not donated yet, cheapest first
 * (lowest BIN or Bazaar), with the SkyBlock XP each gives; a click searches it on the Auction House (or the Bazaar). Which items are donated
 * is learned from the museum menus themselves (every real item shown in them counts as donated; gray dye place-holders do not) and kept in
 * config/skyglass/museum.json - so browse your museum pages once. Armor counts as a set.
 */
public final class Museum {
	private Museum() {
	}

	private static Set<String> donated = new HashSet<>();
	private static Path file;
	private static boolean dirty;
	private static List<Row> rows = List.of();
	private static long rowsAt;

	/** One missing item (or armor set): {@code id} null for a set, {@code have} how many you have (inventory, storage, sacks). */
	private record Row(String name, String search, String id, double price, int xp, boolean bazaar, long have) {
	}

	public static void init() {
		file = GlassConfig.dir().resolve("museum.json");
		load();
		Beat.end("data.Museum", mc -> {
			if (mc.gui.screen() instanceof AbstractContainerScreen<?> s && isMuseum(s)) learn(s);
			if (dirty) save();
		});
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?> s) || !isMuseum(s)) return;
			dev.skyglass.gui.UnderTooltip.register(screen, (sc, g, mx, my, pt) -> render(sc, g, mx, my));
			ScreenMouseEvents.allowMouseClick(screen).register((sc, e) -> !click(sc, e.x(), e.y()));
		});
	}

	private static boolean isMuseum(Screen s) {
		return GlassConfig.get().museumHelper && s.getTitle().getString().toLowerCase(Locale.ROOT).contains("museum");
	}

	/** Whether the museum was ever read (before that nothing is known about what you donated). */
	public static boolean known() {
		index();
		return knownNow;
	}

	/**
	 * Whether the item with this SkyBlock id was seen in the museum menus (false when not, when it is no museum item, or when they were
	 * never opened) - looked up the way the list beside the museum does it: by the item list's name, armor as its set (1.56.29: the
	 * tooltip asked with the shown name, "Heroic Hyperion ✪✪✪✪✪" or one piece of a set, and so said "not donated" for donated items).
	 */
	public static boolean donatedId(String id) {
		if (id == null || donated.isEmpty()) return false;
		index();
		Prices.MuseumItem m = Prices.museum().get(id);
		if (m == null) return false;
		return m.set().isEmpty() ? donated.contains(nameKey(m)) : setDonated(m.set());
	}

	/**
	 * What you own and SkyGlass did not see in your Museum (24.12.2026, the coach): {how many, their SkyBlock XP}; an armor set only with
	 * all its pieces. {0, 0} before the museum was read. {@code owned}: whether you have the item with this id.
	 */
	public static int[] open(java.util.function.Predicate<String> owned) {
		if (!known()) return new int[] {0, 0};
		int n = 0, xp = 0;
		Map<String, int[]> sets = new LinkedHashMap<>(); // set -> {1 while every piece is there, its XP}
		for (Prices.MuseumItem m : Prices.museum().values()) {
			if (!m.set().isEmpty()) {
				int[] s = sets.computeIfAbsent(m.set(), k -> new int[] {1, 0});
				if (!owned.test(m.id())) s[0] = 0;
				s[1] = Math.max(s[1], m.xp());
			} else if (owned.test(m.id()) && !donated.contains(nameKey(m))) {
				n++;
				xp += m.xp();
			}
		}
		for (Map.Entry<String, int[]> e : sets.entrySet()) {
			if (e.getValue()[0] == 0 || setDonated(e.getKey())) continue;
			n++;
			xp += e.getValue()[1];
		}
		return new int[] {n, xp};
	}

	/** The SkyBlock XP of everything SkyGlass saw in your Museum, and of everything there is: {yours, all}; {0, 0} before it was read. */
	public static int[] worth() {
		if (!known()) return new int[] {0, 0};
		int have = 0, all = 0;
		Set<String> sets = new HashSet<>();
		for (Prices.MuseumItem m : Prices.museum().values()) {
			if (!m.set().isEmpty() && !sets.add(m.set())) continue;
			all += m.xp();
			if (m.set().isEmpty() ? donated.contains(nameKey(m)) : setDonated(m.set())) have += m.xp();
		}
		return new int[] {have, all};
	}

	/** Without colour codes and a pet's "[Lvl 100] ", lower case: how names are compared (no regular expression, 1.56.29). */
	private static String norm(String s) {
		String n = Rx.noCodes(s);
		if (n.startsWith("[Lvl ")) n = LVL.matcher(n).replaceFirst("");
		return n.strip().toLowerCase(Locale.ROOT);
	}

	private static final java.util.regex.Pattern LVL = java.util.regex.Pattern.compile("^\\[Lvl \\d+] ");

	// The item list's museum names, normalised once per item list (1.56.29: two regular expressions for every museum item every two
	// seconds); knownNow: a name of the list was seen in the museum menus
	private static Map<String, Prices.MuseumItem> indexFor;
	private static Map<String, String> nameKeys = Map.of();
	private static Map<String, String[]> setKeys = Map.of();
	private static Set<String> listNames = Set.of();
	private static boolean knownNow;

	private static void index() {
		Map<String, Prices.MuseumItem> list = Prices.museum();
		if (list == indexFor) return;
		Map<String, String> names = new java.util.HashMap<>();
		Map<String, String[]> sets = new java.util.HashMap<>();
		Set<String> all = new HashSet<>();
		for (Prices.MuseumItem m : list.values()) {
			if (m.set().isEmpty()) {
				String k = norm(m.name());
				names.put(m.id(), k);
				all.add(k);
			} else if (!sets.containsKey(m.set())) {
				String[] k = setNames(m.set());
				sets.put(m.set(), k);
				all.add(k[0]);
				all.add(k[1]);
			}
		}
		nameKeys = names;
		setKeys = sets;
		listNames = all;
		indexFor = list;
		knownNow = false;
		for (String n : donated) {
			if (listNames.isEmpty() || listNames.contains(n)) {
				knownNow = true;
				break;
			}
		}
	}

	private static String nameKey(Prices.MuseumItem m) {
		String k = nameKeys.get(m.id());
		return k != null ? k : norm(m.name());
	}

	/** The two names the museum may show an armor set under ("superior dragon armor", "superior dragon"). */
	private static String[] setNames(String set) {
		String base = ItemUtil.title(set);
		return new String[] {norm(base + " Armor"), norm(base)};
	}

	private static boolean setDonated(String set) {
		String[] k = setKeys.get(set);
		if (k == null) k = setNames(set);
		return donated.contains(k[0]) || donated.contains(k[1]);
	}

	private static void learn(AbstractContainerScreen<?> s) {
		index();
		List<Slot> slots = s.getMenu().slots;
		int chest = Math.max(0, slots.size() - 36);
		for (int i = 0; i < chest; i++) {
			ItemStack st = slots.get(i).getItem();
			if (st.isEmpty() || ItemUtil.isFiller(st) || st.is(Items.DYE.gray()) || st.is(Items.BARRIER) || st.is(Items.ARROW)) continue;
			String n = norm(ItemUtil.name(st));
			if (n.isEmpty() || n.startsWith("go back") || n.startsWith("close") || n.contains("page")) continue;
			// only names of museum items and sets (1.56.29: the main page's buttons - "Weapons", "Armor Sets" ... - were kept as donated
			// items, so the museum counted as read after its first page); everything while the item list is not there yet
			if (!listNames.isEmpty() && !listNames.contains(n)) continue;
			if (donated.add(n)) {
				dirty = true;
				rowsAt = 0;
				knownNow = true;
			}
		}
	}

	private static List<Row> rows() {
		if (System.currentTimeMillis() - rowsAt < 2000) return rows;
		rowsAt = System.currentTimeMillis();
		index();
		// 1.57.0: on Ironman the markets are closed - the list shows what you have first (donate it), then the most XP, and a click shows
		// the recipe instead of searching the Bazaar or the auction house
		boolean iron = GlassConfig.get().ironman();
		Map<String, Row> out = new LinkedHashMap<>();
		Map<String, double[]> setPrice = new LinkedHashMap<>();
		Map<String, Integer> setXp = new LinkedHashMap<>();
		for (Prices.MuseumItem m : Prices.museum().values()) {
			if (!m.set().isEmpty()) {
				double[] acc = setPrice.computeIfAbsent(m.set(), k -> new double[] {0, 0});
				double p = price(m.id());
				if (p > 0) acc[0] += p;
				else acc[1] = 1; // a piece without a price
				setXp.put(m.set(), m.xp());
				continue;
			}
			if (donated.contains(nameKey(m))) continue;
			double p = price(m.id());
			if (p <= 0 && !iron) continue;
			out.put(m.id(), new Row(m.name(), m.name(), m.id(), p, m.xp(), Prices.bazaar(m.id()) != null, dev.skyglass.planner.Stock.seen(m.id())));
		}
		for (Map.Entry<String, double[]> e : setPrice.entrySet()) {
			if (!iron && (e.getValue()[1] > 0 || e.getValue()[0] <= 0)) continue;
			if (setDonated(e.getKey())) continue;
			String base = ItemUtil.title(e.getKey());
			out.put("set:" + e.getKey(), new Row(base + " Armor", base, null, e.getValue()[0], setXp.getOrDefault(e.getKey(), 0), false, 0));
		}
		List<Row> l = new ArrayList<>(out.values());
		if (iron) l.sort(Comparator.comparing((Row r) -> r.have() <= 0).thenComparing(Comparator.comparingInt(Row::xp).reversed()).thenComparing(Row::name));
		else l.sort(Comparator.comparingDouble(Row::price));
		rows = l.size() > 14 ? l.subList(0, 14) : l;
		return rows;
	}

	private static double price(String id) {
		return ItemValue.unit(id); // 1.57.0: on Ironman what the NPC pays
	}

	private static final int W = 196;

	private static int[] rect(Screen s, int n) {
		int[] box = ((GlassContainers.Access) s).skyglass$box();
		int h = 32 + Math.max(1, n) * 12;
		int x = box[0] + box[2] + 6;
		if (x + W > s.width - 2) x = box[0] - W - 6;
		return new int[] {x, box[1], W, h};
	}

	private static void render(Screen s, GuiGraphicsExtractor g, int mx, int my) {
		Font font = Minecraft.getInstance().font;
		List<Row> l = rows();
		int[] r = rect(s, l.size());
		if (r[0] < 2) return;
		GlassKit.sheet(g, r[0], r[1], r[2], r[3], Math.max(4, GlassConfig.get().cornerRadius));
		Glass.text(g, font, "Museum: not donated", r[0] + 7, r[1] + 6, 0xFFFFFFFF);
		boolean iron = GlassConfig.get().ironman();
		String sub = iron ? "yours first, then most XP · click: recipe" : "cheapest first, click to search";
		Glass.text(g, font, sub, r[0] + 7, r[1] + 17, 0xFF8A94A6);
		g.fill(r[0] + 7, r[1] + 27, r[0] + r[2] - 7, r[1] + 28, Glass.argb(0x55, GlassConfig.get().accent));
		int y = r[1] + 31;
		if (l.isEmpty()) {
			Glass.text(g, font, Prices.museum().isEmpty() ? "Item list loads on Hypixel" : "Nothing missing that has a price", r[0] + 7, y + 1, 0xFF8A94A6);
			return;
		}
		for (Row row : l) {
			boolean hover = mx >= r[0] + 3 && mx < r[0] + r[2] - 3 && my >= y - 1 && my < y + 11;
			if (hover) Glass.round(g, r[0] + 3, y - 1, r[2] - 6, 11, 3, 0x26FFFFFF);
			String xp = row.xp() > 0 ? "+" + row.xp() + " XP" : "";
			String right = iron ? (row.have() > 0 ? "have " + Prices.fmt(row.have()) + (xp.isEmpty() ? "" : "  ") : "") + xp
					: Prices.fmt(row.price()) + (xp.isEmpty() ? "" : "  " + xp);
			Glass.text(g, font, Glass.ellipsize(font, row.name(), r[2] - 18 - font.width(right)), r[0] + 7, y + 1, 0xFFE4EAF4);
			Glass.text(g, font, right, r[0] + r[2] - 7 - font.width(right), y + 1, 0xFFFFD76B);
			y += 12;
		}
	}

	private static boolean click(Screen s, double mx, double my) {
		List<Row> l = rows;
		int[] r = rect(s, l.size());
		if (r[0] < 2 || mx < r[0] || mx >= r[0] + r[2] || my < r[1] || my >= r[1] + r[3]) return false; // not on the list (or it is not drawn)
		int y = r[1] + 31;
		for (Row row : l) {
			if (mx >= r[0] + 3 && mx < r[0] + r[2] - 3 && my >= y - 1 && my < y + 11) {
				if (GlassConfig.get().ironman()) { // the markets are closed: how to make it instead
					if (row.id() != null) dev.skyglass.inventory.RecipePanel.open(s, row.id());
				} else {
					var conn = Minecraft.getInstance().getConnection();
					if (conn != null) conn.sendCommand((row.bazaar() ? "bz " : "ahs ") + row.search());
				}
				return true;
			}
			y += 12;
		}
		// 1.56.29: a click on the list's title or between its rows stays with it - the menu would take it for a click outside and drop
		// the item on the cursor
		return true;
	}

	private static void load() {
		if (!Files.exists(file)) return;
		try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			Set<String> s = new Gson().fromJson(r, new TypeToken<Set<String>>() { }.getType());
			if (s != null) donated = new HashSet<>(s);
			indexFor = null; // whether the museum counts as read is worked out again
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not read museum.json: {}", e.toString());
		}
	}

	private static void save() {
		dirty = false;
		try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
			new Gson().toJson(donated, w);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not save museum.json: {}", e.toString());
		}
	}
}
