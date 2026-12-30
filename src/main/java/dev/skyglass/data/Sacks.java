package dev.skyglass.data;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/**
 * What is in your sacks and what it is worth - shown always, not only while a sack is open. Every sack you open is read ("Stored: 1,234/
 * 20,160", gemstones by quality) and remembered in config/skyglass/sacks.json; the "[Sacks] +12 items" messages keep it up to date in
 * between. The value is the NPC sell price by default (Bazaar in the settings), the most valuable item on top. In a sack menu the list
 * stands left of it.
 */
public final class Sacks {
	private Sacks() {
	}

	private static final Pattern STORED = Pattern.compile("Stored: ([\\d.,]+[kKmMbB]?)/");
	private static final Pattern GEM_NAME = Pattern.compile("^(?:. )?(?:(?:Rough|Flawed|Fine) )?(\\w+) Gemstones?$");
	private static final Pattern GEM_LINE = Pattern.compile("^\\s*(Rough|Flawed|Fine): ([\\d.,]+[kKmMbB]?)");
	private static Map<String, Long> stored = new HashMap<>();
	private static Path file;
	private static boolean dirty;
	private static long readAt;
	private static long savedAt;

	/** The sack menu that is open and the panel beside it. */
	private static net.minecraft.client.gui.screens.Screen panelIn;
	private static SackPanel open;

	public static void init() {
		dev.skyglass.util.Typing.field(s -> s == panelIn && open != null && open.typing());
		file = GlassConfig.dir().resolve("sacks.json");
		try {
			if (Files.exists(file)) {
				Map<String, Long> m = new Gson().fromJson(Files.readString(file, StandardCharsets.UTF_8), new TypeToken<Map<String, Long>>() { }.getType());
				if (m != null) {
					stored = m;
					// names saved before 1.56.10 with the glyph of Hypixel's font in front of a gemstone: the menu's own number counts
					for (String k : new java.util.ArrayList<>(stored.keySet())) {
						String c = Icons.clean(k);
						if (c.equals(k)) continue;
						Long v = stored.remove(k);
						if (!c.isEmpty()) stored.putIfAbsent(c, v);
					}
				}
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Sacks could not be read: {}", e.toString());
		}
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?> cs)) return;
			if (!menu(screen)) return;
			boolean one = title(screen).endsWith("Sack"); // one sack is read and shown; the list of all sacks shows it
			SackPanel panel = new SackPanel(one); // the tall panel left of the menu: search, scroll, this sack or all
			panelIn = screen;
			open = panel;
			ScreenEvents.remove(screen).register(s -> {
				if (s != panelIn) return;
				panelIn = null;
				open = null;
			});
			dev.skyglass.gui.UnderTooltip.register(screen, (s, g, mx, my, pt) -> {
				if (mc.player == null) return;
				long now = System.currentTimeMillis();
				if (one && now - readAt > 400) {
					readAt = now;
					read(mc, cs, panel.here);
				}
				if (GlassConfig.get().sackValue) panel.draw(g, mc.font, s, mx, my);
			});
			net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> !GlassConfig.get().sackValue || !panel.clicked(e.x(), e.y()));
			net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, sx, sy) -> !GlassConfig.get().sackValue || !panel.scrolled(mx, my, sy));
			net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents.allowKeyPress(screen).register((s, e) -> !GlassConfig.get().sackValue || !panel.key(e.key()));
			net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents.allowCharType(screen).register((s, e) -> !GlassConfig.get().sackValue || !panel.typed(e));
		});
	}

	/** The small card beside a sack menu (when there is no room for the panel). */
	static void drawCard(GuiGraphicsExtractor g, Font font, int x, int y) {
		draw(g, font, x, y, 150, false);
	}

	/** Prices or contents changed: work the rows out again in the next frame. */
	static void refresh() {
		rowsCache = null;
		card = null;
	}

	private static long num(String s) {
		String t = s.replace(",", "").toLowerCase(Locale.ROOT);
		double mul = 1;
		if (t.endsWith("k")) mul = 1e3;
		else if (t.endsWith("m")) mul = 1e6;
		else if (t.endsWith("b")) mul = 1e9;
		if (mul > 1) t = t.substring(0, t.length() - 1);
		try {
			return Math.round(Double.parseDouble(t) * mul);
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	/** An open sack: each item's "Stored" line (gemstones: one line per quality). */
	private static void read(Minecraft mc, AbstractContainerScreen<?> cs, java.util.Set<String> here) {
		boolean changed = false;
		for (Slot slot : cs.getMenu().slots) {
			if (slot.container == mc.player.getInventory() || !slot.hasItem()) continue;
			ItemStack st = slot.getItem();
			ItemLore lore = st.get(DataComponents.LORE);
			if (lore == null) continue;
			String name = dev.skyglass.util.Rx.noCodes(st.getHoverName().getString()).strip();
			Matcher gem = GEM_NAME.matcher(name);
			for (Component line : lore.lines()) {
				String l = dev.skyglass.util.Rx.noCodes(line.getString()).strip();
				Matcher m = STORED.matcher(l);
				if (m.find() && !gem.matches()) {
					changed |= put(name, num(m.group(1)));
					here.add(name);
					break;
				}
				Matcher gl = GEM_LINE.matcher(l);
				if (gem.matches() && gl.find()) {
					String key = gl.group(1) + " " + gem.group(1) + " Gemstone";
					changed |= put(key, num(gl.group(2)));
					here.add(key);
				}
			}
		}
		if (changed) {
			save();
			rowsCache = null; // the panel shows the new counts at once
		}
	}

	private static boolean put(String name, long n) {
		Long old = stored.put(name, n);
		boolean changed = old == null || old != n;
		if (changed) version++;
		toldAt.put(name, System.currentTimeMillis());
		return changed;
	}

	/** When the game last told an item's count (an open sack, a "[Sacks]" line): newer than what the Hypixel API may still say. */
	private static final Map<String, Long> toldAt = new HashMap<>();

	/**
	 * What the Hypixel API says is in your sacks (14.12.2026, with your API key): {@code byName} by the name SkyBlock shows. The API is a
	 * few minutes behind the game, so an item the game told about in the last five minutes keeps the game's count; the rest - also every
	 * sack you never opened - takes the API's.
	 */
	public static void fromApi(Map<String, Long> byName) {
		long now = System.currentTimeMillis();
		boolean changed = false;
		for (Map.Entry<String, Long> e : byName.entrySet()) {
			Long told = toldAt.get(e.getKey());
			if (told != null && now - told < 300_000) continue;
			Long old = stored.put(e.getKey(), e.getValue());
			if (old == null || !old.equals(e.getValue())) changed = true;
		}
		if (changed) {
			version++;
			rowsCache = null;
			save();
		}
	}

	/** Goes up whenever what is stored changes (for the planners: work out again only then). */
	private static int version;

	public static int version() {
		return version;
	}

	/** What the sacks hold, by the name SkyBlock shows ("Mithril", "Rough Ruby Gemstone"); read only. */
	public static Map<String, Long> stored() {
		return java.util.Collections.unmodifiableMap(stored);
	}

	private static String title(net.minecraft.client.gui.screens.Screen s) {
		return dev.skyglass.util.Rx.noCodes(s.getTitle().getString()).strip();
	}

	/** Whether this is a sack's menu ("Agronomy Sack", "Large Enchanted Mining Sack") or the list of them ("Sacks", "Sack of Sacks"). */
	public static boolean menu(net.minecraft.client.gui.screens.Screen s) {
		String t = title(s);
		return t.endsWith("Sack") || t.endsWith("Sacks");
	}

	/** When a "[Sacks]" message last came (the HUD card shows while your sacks fill). */
	private static long changedAt;

	/** A "[Sacks]" message line: +12 or -3 of an item. */
	public static void change(String name, long delta) {
		stored.merge(name, delta, (a, b) -> Math.max(0, a + b));
		toldAt.put(name, System.currentTimeMillis());
		dev.skyglass.combat.SlayerGoal.onSack(name, delta);
		changedAt = System.currentTimeMillis();
		version++;
		dirty = true;
		if (System.currentTimeMillis() - savedAt > 10_000) save();
	}

	private static void save() {
		dirty = false;
		savedAt = System.currentTimeMillis();
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, new Gson().toJson(stored), StandardCharsets.UTF_8);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Sacks could not be saved: {}", e.toString());
		}
	}

	private static Map<String, String> byName;

	/** The id of a sack item by its name (prices' names, the item list, else the name in capitals). */
	public static String idFor(String name) {
		return idOf(name);
	}

	private static String idOf(String name) {
		if (byName == null || byName.isEmpty()) {
			byName = new HashMap<>();
			for (Map.Entry<String, String> e : Prices.names().entrySet()) byName.putIfAbsent(e.getValue().toLowerCase(Locale.ROOT), e.getKey());
		}
		String id = byName.get(name.toLowerCase(Locale.ROOT));
		if (id == null) id = Icons.idOf(name);
		return id != null ? id : name.toUpperCase(Locale.ROOT).replace(' ', '_');
	}

	/** One unit at the chosen price: NPC sell (default) or Bazaar sell. */
	private static double unit(String id) {
		if (GlassConfig.get().sackBazaar) {
			double[] bz = Prices.bazaar(id);
			if (bz != null && bz[1] > 0) return bz[1];
		}
		Double npc = Prices.npc(id);
		return npc == null ? 0 : npc;
	}

	/** One stored item: its name, SkyBlock id, how many and what they are worth at the chosen price. */
	record Row(String name, String id, long count, double value) {
	}

	private static List<Row> rowsCache;
	private static long rowsAt;

	/** The rows, most valuable first, worked out at most once a second (prices and sack contents change slowly). */
	static List<Row> rows() {
		long now = System.currentTimeMillis();
		if (rowsCache != null && now - rowsAt < 1000) return rowsCache;
		rowsCache = rowsNow();
		rowsAt = now;
		return rowsCache;
	}

	private static List<Row> rowsNow() {
		List<Row> out = new ArrayList<>();
		for (Map.Entry<String, Long> e : stored.entrySet()) {
			if (e.getValue() <= 0) continue;
			String id = idOf(e.getKey());
			out.add(new Row(e.getKey(), id, e.getValue(), unit(id) * e.getValue()));
		}
		out.sort((a, b) -> Double.compare(b.value(), a.value()));
		return out;
	}

	/** The card on the HUD: at home and in the Hub, and elsewhere for two minutes after something went into your sacks. */
	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (dirty && System.currentTimeMillis() - savedAt > 10_000) save();
		if (!cfg.sackValue || !cfg.sackHud || mc.player == null || mc.gui.screen() != null) return;
		dev.skyglass.board.Island here = dev.skyglass.board.BoardReader.island();
		boolean home = here == dev.skyglass.board.Island.PRIVATE || here == dev.skyglass.board.Island.HUB;
		if (!home && (here.run() || System.currentTimeMillis() - changedAt > 120_000)) return;
		if (rows().isEmpty()) return; // nothing read yet: no card that only asks to open the sacks
		draw(g, mc.font, 6, Math.round(g.guiHeight() * 0.10f), 172, true);
	}

	private static dev.skyglass.ui.Widget card;
	private static List<Row> cardFor;
	private static boolean cardBazaar;
	private static int cardRows;

	/** The sacks as a widget: the total value big, then the most valuable items (count in grey, value on the right). */
	private static void draw(GuiGraphicsExtractor g, Font font, int x, int y, int w, boolean hud) {
		GlassConfig cfg = GlassConfig.get();
		List<Row> rows = rows();
		if (card == null || rows != cardFor || cardBazaar != cfg.sackBazaar || cardRows != cfg.sackRows) { // once a second at most (rows() is cached)
			cardFor = rows;
			cardBazaar = cfg.sackBazaar;
			cardRows = cfg.sackRows;
			double total = 0;
			for (Row r : rows) total += r.value();
			dev.skyglass.ui.Widget wd = dev.skyglass.ui.Widget.of("sacks", dev.skyglass.ui.Signs.BAG, dev.skyglass.ui.Hues.MONEY, "Sacks", w).trailing(cfg.sackBazaar ? "Bazaar" : "NPC");
			if (rows.isEmpty()) wd.foot("Open your sacks once - SkyGlass remembers them.");
			else wd.hero(Prices.fmt(total), "coins").heroSign(dev.skyglass.ui.Signs.COIN).heroColor(0xFF000000 | dev.skyglass.mmm.MoneyCards.GOLD);
			int shown = Math.min(cfg.sackRows, rows.size());
			for (int i = 0; i < shown; i++) {
				Row r = rows.get(i);
				dev.skyglass.mmm.MoneyCards.item(wd, r.id(), r.name(), r.count(), r.value(), total);
			}
			if (rows.size() > shown) wd.foot("+ " + (rows.size() - shown) + " more items");
			card = wd.layout(font);
		}
		if (hud) card.show(g, font, x, y);
		else card.draw(g, font, x, y);
	}
}
