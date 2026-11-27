package dev.skyglass.data;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.gui.GlassKit;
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
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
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

	private record Row(String name, String search, double price, int xp, boolean bazaar) {
	}

	public static void init() {
		file = GlassConfig.dir().resolve("museum.json");
		load();
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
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

	/** Whether an item of this name was seen in the museum menus (false when not, or when they were never opened). */
	public static boolean donated(String name) {
		return !donated.isEmpty() && donated.contains(norm(name));
	}

	private static String norm(String s) {
		return s.replaceAll("§.", "").replaceAll("^\\[Lvl \\d+] ", "").strip().toLowerCase(Locale.ROOT);
	}

	private static void learn(AbstractContainerScreen<?> s) {
		List<Slot> slots = s.getMenu().slots;
		int chest = Math.max(0, slots.size() - 36);
		for (int i = 0; i < chest; i++) {
			ItemStack st = slots.get(i).getItem();
			if (st.isEmpty() || ItemUtil.isFiller(st) || st.is(Items.DYE.gray()) || st.is(Items.BARRIER) || st.is(Items.ARROW)) continue;
			String n = norm(ItemUtil.name(st));
			if (n.isEmpty() || n.startsWith("go back") || n.startsWith("close") || n.contains("page")) continue;
			if (donated.add(n)) {
				dirty = true;
				rowsAt = 0;
			}
		}
	}

	private static List<Row> rows() {
		if (System.currentTimeMillis() - rowsAt < 2000) return rows;
		rowsAt = System.currentTimeMillis();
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
			if (donated.contains(norm(m.name()))) continue;
			double p = price(m.id());
			if (p <= 0) continue;
			out.put(m.id(), new Row(m.name(), m.name(), p, m.xp(), Prices.bazaar(m.id()) != null));
		}
		for (Map.Entry<String, double[]> e : setPrice.entrySet()) {
			if (e.getValue()[1] > 0 || e.getValue()[0] <= 0) continue;
			String name = titleCase(e.getKey().replace('_', ' ')) + " Armor";
			if (donated.contains(norm(name)) || donated.contains(norm(titleCase(e.getKey().replace('_', ' '))))) continue;
			out.put("set:" + e.getKey(), new Row(name, titleCase(e.getKey().replace('_', ' ')), e.getValue()[0], setXp.getOrDefault(e.getKey(), 0), false));
		}
		List<Row> l = new ArrayList<>(out.values());
		l.sort(Comparator.comparingDouble(Row::price));
		rows = l.size() > 14 ? l.subList(0, 14) : l;
		return rows;
	}

	private static double price(String id) {
		double[] b = Prices.bazaar(id);
		if (b != null) return b[0];
		Double v = Prices.bin(id);
		return v == null ? 0 : v;
	}

	private static String titleCase(String s) {
		StringBuilder b = new StringBuilder();
		for (String w : s.toLowerCase(Locale.ROOT).split(" +")) {
			if (w.isEmpty()) continue;
			if (b.length() > 0) b.append(' ');
			b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
		}
		return b.toString();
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
		GlassKit.pane(g, r[0], r[1], r[2], r[3], Math.max(4, GlassConfig.get().cornerRadius));
		Glass.text(g, font, "Museum: not donated", r[0] + 7, r[1] + 6, 0xFFFFFFFF);
		String sub = "cheapest first, click to search";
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
			String right = Prices.fmt(row.price()) + (row.xp() > 0 ? "  +" + row.xp() + " XP" : "");
			Glass.text(g, font, Glass.ellipsize(font, row.name(), r[2] - 18 - font.width(right)), r[0] + 7, y + 1, 0xFFE4EAF4);
			Glass.text(g, font, right, r[0] + r[2] - 7 - font.width(right), y + 1, 0xFFFFD76B);
			y += 12;
		}
	}

	private static boolean click(Screen s, double mx, double my) {
		List<Row> l = rows;
		int[] r = rect(s, l.size());
		int y = r[1] + 31;
		for (Row row : l) {
			if (mx >= r[0] + 3 && mx < r[0] + r[2] - 3 && my >= y - 1 && my < y + 11) {
				var conn = Minecraft.getInstance().getConnection();
				if (conn != null) conn.sendCommand((row.bazaar() ? "bz " : "ahs ") + row.search());
				return true;
			}
			y += 12;
		}
		return false;
	}

	private static void load() {
		if (!Files.exists(file)) return;
		try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			Set<String> s = new Gson().fromJson(r, new TypeToken<Set<String>>() { }.getType());
			if (s != null) donated = new HashSet<>(s);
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
