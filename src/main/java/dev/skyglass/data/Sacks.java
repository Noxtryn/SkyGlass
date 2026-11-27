package dev.skyglass.data;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.hud.HudLayout;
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

	public static void init() {
		file = GlassConfig.dir().resolve("sacks.json");
		try {
			if (Files.exists(file)) {
				Map<String, Long> m = new Gson().fromJson(Files.readString(file, StandardCharsets.UTF_8), new TypeToken<Map<String, Long>>() { }.getType());
				if (m != null) stored = m;
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Sacks could not be read: {}", e.toString());
		}
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?> cs)) return;
			String title = screen.getTitle().getString().replaceAll("§.", "").strip();
			// one sack ("Agronomy Sack", "Large Enchanted Mining Sack") is read and shown; the list of all sacks ("Sacks", "Sack of Sacks") shows it
			boolean one = title.endsWith("Sack"), list = title.endsWith("Sacks");
			if (!one && !list) return;
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, pt) -> {
				if (mc.player == null) return;
				long now = System.currentTimeMillis();
				if (one && now - readAt > 400) {
					readAt = now;
					read(mc, cs);
				}
				if (GlassConfig.get().sackValue) {
					int left = (s.width - 176) / 2;
					int pw = 150;
					draw(g, mc.font, Math.max(4, left - pw - 6), Math.max(4, (s.height - 166) / 2), pw, false);
				}
			});
		});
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
	private static void read(Minecraft mc, AbstractContainerScreen<?> cs) {
		boolean changed = false;
		for (Slot slot : cs.getMenu().slots) {
			if (slot.container == mc.player.getInventory() || !slot.hasItem()) continue;
			ItemStack st = slot.getItem();
			ItemLore lore = st.get(DataComponents.LORE);
			if (lore == null) continue;
			String name = st.getHoverName().getString().replaceAll("§.", "").strip();
			Matcher gem = GEM_NAME.matcher(name);
			for (Component line : lore.lines()) {
				String l = line.getString().replaceAll("§.", "").strip();
				Matcher m = STORED.matcher(l);
				if (m.find() && !gem.matches()) {
					changed |= put(name, num(m.group(1)));
					break;
				}
				Matcher gl = GEM_LINE.matcher(l);
				if (gem.matches() && gl.find()) changed |= put(gl.group(1) + " " + gem.group(1) + " Gemstone", num(gl.group(2)));
			}
		}
		if (changed) save();
	}

	private static boolean put(String name, long n) {
		Long old = stored.put(name, n);
		boolean changed = old == null || old != n;
		if (changed) version++;
		return changed;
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

	/** When a "[Sacks]" message last came (the HUD card shows while your sacks fill). */
	private static long changedAt;

	/** A "[Sacks]" message line: +12 or -3 of an item. */
	public static void change(String name, long delta) {
		stored.merge(name, delta, (a, b) -> Math.max(0, a + b));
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

	private record Row(String name, String id, long count, double value) {
	}

	private static List<Row> rowsCache;
	private static long rowsAt;

	/** The rows, worked out at most once a second (prices and sack contents change slowly). */
	private static List<Row> rows() {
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
		if (!home && System.currentTimeMillis() - changedAt > 120_000) return;
		if (rows().isEmpty()) return; // nothing read yet: no card that only asks to open the sacks
		draw(g, mc.font, 6, Math.round(g.guiHeight() * 0.10f), 150, true);
	}

	private static void draw(GuiGraphicsExtractor g, Font font, int x, int y, int w, boolean hud) {
		GlassConfig cfg = GlassConfig.get();
		List<Row> rows = rows();
		double total = 0;
		for (Row r : rows) total += r.value();
		int shown = Math.min(cfg.sackRows, rows.size());
		int h = 20 + Math.max(1, shown) * 11 + (rows.size() > shown ? 9 : 0) + 4;
		if (hud) HudLayout.begin(g, "sacks", x, y, w, h);
		try {
			GlassKit.pane(g, x, y, w, h, Math.max(4, cfg.cornerRadius));
			Glass.text(g, font, "Sacks", x + 7, y + 5, 0xFFE4EAF4);
			String mode = cfg.sackBazaar ? "BZ" : "NPC";
			int mw = font.width(mode) + 8;
			Glass.round(g, x + 7 + font.width("Sacks") + 5, y + 4, mw, 10, 5, cfg.sackBazaar ? 0x504FC3F7 : 0x50FFC94A);
			Glass.text(g, font, mode, x + 11 + font.width("Sacks") + 5, y + 5, cfg.sackBazaar ? 0xFF9BE3FF : 0xFFFFE08A);
			String t = Prices.fmt(total);
			g.text(font, t, x + w - 7 - font.width(t), y + 5, 0xFFFFC94A, true);
			g.fill(x + 6, y + 16, x + w - 6, y + 17, 0x30FFFFFF);
			if (rows.isEmpty()) {
				Glass.textScaled(g, font, "Open your sacks once", x + 8, y + 21, 0.8f, 0xFF8A94A6);
				return;
			}
			for (int i = 0; i < shown; i++) {
				Row r = rows.get(i);
				int ry = y + 20 + i * 11;
				// how much of the total this item is, behind its line
				if (total > 0) Glass.round(g, x + 6, ry - 1, Math.max(3, (int) Math.round((w - 12) * r.value() / total)), 10, 3, 0x22FFC94A);
				ItemStack icon = Icons.of(r.id());
				if (icon != null) {
					g.pose().pushMatrix();
					g.pose().translate(x + 8, ry);
					g.pose().scale(0.5f, 0.5f);
					g.item(icon, 0, 0);
					g.pose().popMatrix();
				}
				String val = Prices.fmt(r.value());
				String cnt = String.format(Locale.ROOT, "%,d", r.count());
				int nameMax = w - 22 - font.width(val) - 8;
				String nm = Glass.ellipsize(font, r.name(), Math.max(20, nameMax - (int) (font.width(cnt) * 0.7f) - 4));
				g.text(font, nm, x + 18, ry + 1, 0xFFE4EAF4, true);
				Glass.textScaled(g, font, cnt, x + 18 + font.width(nm) + 3, ry + 2, 0.7f, 0xFF8A94A6);
				g.text(font, val, x + w - 7 - font.width(val), ry + 1, 0xFFFFC94A, true);
			}
			if (rows.size() > shown) Glass.textScaled(g, font, "+ " + (rows.size() - shown) + " more", x + 18, y + 20 + shown * 11, 0.7f, 0xFF8A94A6);
		} finally {
			if (hud) HudLayout.end(g);
		}
	}
}
