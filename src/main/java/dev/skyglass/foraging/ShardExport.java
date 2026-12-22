package dev.skyglass.foraging;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.util.Rx;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The shard export (6.12.2026, the owner - for his own build only, it runs where his private parts are loaded): started once with
 * {@code /sg shards export}, it opens the Attribute Menu; you turn its pages, and when every page was seen a text file is written - per
 * skill (the Attribute Menu's own filters: Combat, Farming, Fishing, Foraging ...) every shard with its level, how many you have, how
 * many it still takes to level 10 (the level table of its rarity, minus the shards you have) and where to get it. For the owner's co-op
 * mate, who gets him the shards. The shards and their skills are SkyAttribute's list; the levels are read from the menu as you turn it;
 * what you have is SkyAttribute's count of your Hunting Box.
 */
public final class ShardExport {
	private ShardExport() {
	}

	/** "(3/12) Attribute Menu", or "Attribute Menu" with one page. */
	private static final Pattern PAGE = Pattern.compile("^(?:\\((\\d+)/(\\d+)\\) )?Attribute Menu$");
	/** The skills in the order the file lists them (the rest after them, Global last). */
	static final List<String> ORDER = List.of("Combat", "Farming", "Fishing", "Foraging", "Hunting", "Mining", "Taming", "Enchanting", "Alchemy");
	/** Shards per level from 1 to 10 by rarity, when SkyAttribute's list cannot be read (the same numbers as its data). */
	static final Map<String, int[]> TABLES = Map.of(
			"COMMON", new int[] {1, 3, 5, 6, 7, 8, 10, 14, 18, 24},
			"UNCOMMON", new int[] {1, 2, 3, 4, 5, 6, 7, 8, 12, 16},
			"RARE", new int[] {1, 2, 3, 3, 4, 4, 5, 6, 8, 12},
			"EPIC", new int[] {1, 1, 2, 2, 3, 3, 4, 4, 5, 7},
			"LEGENDARY", new int[] {1, 1, 1, 2, 2, 2, 3, 3, 4, 5});
	private static final long GIVE_UP = 10 * 60_000;

	/** One shard of SkyAttribute's list. */
	record Info(String name, String rarity, String skill, boolean syphonable) {
	}

	/** One line of the file. {@code level} -1: never seen in the menu and not known to SkyAttribute. */
	record Row(String name, String skill, String rarity, int level, int have, int need, String where, boolean syphonable, boolean read) {
	}

	private static boolean running;
	private static long startedAt;
	private static boolean hinted;
	private static int pagesTotal = -1;
	private static final Set<Integer> PAGES = new HashSet<>();
	/** Shard name -> level, as the menu shows it (a locked one: 0). */
	private static final Map<String, Integer> LEVELS = new HashMap<>();

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(ShardExport::tick);
	}

	/** /sg shards export. Only in the owner's own build. */
	public static String start() {
		if (!dev.skyglass.Addons.owner()) return "The shard export is only for SkyGlass's owner.";
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return "Join SkyBlock first.";
		running = true;
		startedAt = System.currentTimeMillis();
		hinted = false;
		pagesTotal = -1;
		PAGES.clear();
		LEVELS.clear();
		mc.player.connection.sendCommand("attributemenu");
		return "Shard export: turn every page of the Attribute Menu (filter on All) - the file is written after the last one.";
	}

	/** /sg shards export stop. */
	public static String stop() {
		running = false;
		return "Shard export stopped.";
	}

	private static void tick(Minecraft mc) {
		if (!running || mc.player == null) return;
		long now = System.currentTimeMillis();
		if (now - startedAt > GIVE_UP) {
			running = false;
			LuckShow.say("Shard export stopped - /sg shards export starts it again", 0xC9A2FF);
			return;
		}
		if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> s)) {
			if (!hinted && PAGES.isEmpty() && now - startedAt > 4000) { // the command did not open it: the way by hand
				hinted = true;
				LuckShow.say("Open your Attribute Menu (Hunting Box ➜ Attribute Menu)", 0xC9A2FF);
			}
			return;
		}
		Matcher m = PAGE.matcher(Rx.noCodes(s.getTitle().getString()).strip());
		if (!m.matches()) return;
		int page = m.group(1) == null ? 1 : Integer.parseInt(m.group(1)), total = m.group(2) == null ? 1 : Integer.parseInt(m.group(2));
		boolean any = false;
		for (Slot slot : s.getMenu().slots) {
			if (slot.container == mc.player.getInventory()) continue;
			ItemStack st = slot.getItem();
			if (st.isEmpty()) continue;
			ShardNeeds.Attr a = ShardNeeds.attribute(ItemUtil.lore(st));
			if (a == null) continue;
			LEVELS.put(a.shard(), a.level());
			any = true;
		}
		if (!any) return; // the page's items have not come yet
		pagesTotal = total;
		if (PAGES.add(page) && PAGES.size() < total) LuckShow.say("Shard export: " + PAGES.size() + " of " + total + " pages", 0xC9A2FF);
		if (PAGES.size() >= pagesTotal) finish();
	}

	private static void finish() {
		running = false;
		try {
			Path f = write();
			LuckShow.say("Shard export written: config/skyglass/" + f.getFileName(), 0x6BE68A);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Shard export could not be written", e);
			LuckShow.say("Shard export could not be written: " + e.getMessage(), 0xFF6A5C);
		}
	}

	private static Path write() throws Exception {
		Map<String, int[]> tables = new HashMap<>(TABLES);
		List<Info> infos = skyAttributeList(tables);
		Map<String, Object[]> bridge = bridge();
		List<Row> rows = rows(infos, LEVELS, bridge, tables);
		String when = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"));
		String text = text(rows, when, PAGES.size(), pagesTotal, LEVELS.size(), !bridge.isEmpty());
		Path f = GlassConfig.dir().resolve("shard-export.txt");
		Files.writeString(f, text, StandardCharsets.UTF_8);
		Files.writeString(GlassConfig.dir().resolve("shard-export-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm")) + ".txt"), text,
				StandardCharsets.UTF_8);
		return f;
	}

	/** SkyAttribute's list of every shard (name, rarity, skill), and its level tables into {@code tables}; empty without SkyAttribute. */
	private static List<Info> skyAttributeList(Map<String, int[]> tables) {
		List<Info> out = new ArrayList<>();
		var path = FabricLoader.getInstance().getModContainer("skyattribute").flatMap(c -> c.findPath("assets/skyattribute/data/shards.json.gz"));
		if (path.isEmpty()) return out;
		try (InputStream in = new GZIPInputStream(Files.newInputStream(path.get()))) {
			JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			if (root.has("levels")) {
				for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("levels").entrySet()) {
					JsonArray a = e.getValue().getAsJsonArray();
					int[] t = new int[a.size()];
					for (int i = 0; i < t.length; i++) t[i] = a.get(i).getAsInt();
					tables.put(e.getKey(), t);
				}
			}
			for (JsonElement el : root.getAsJsonArray("shards")) {
				JsonObject o = el.getAsJsonObject();
				out.add(new Info(o.get("name").getAsString(), o.get("rarity").getAsString(), o.has("skill") ? o.get("skill").getAsString() : "Global",
						!o.has("syphonable") || o.get("syphonable").getAsBoolean()));
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("SkyAttribute's shard list could not be read: {}", e.toString());
		}
		return out;
	}

	/** Per shard name {level, have, where} from SkyAttribute ("shard-needs"); empty when it is not there. */
	private static Map<String, Object[]> bridge() {
		Map<String, Object[]> out = new HashMap<>();
		dev.skyglass.ai.AiTools.Tool t = dev.skyglass.ai.AiTools.of("skyattribute");
		if (t == null) return out;
		try {
			if (t.bridge().apply("shard-needs") instanceof List<?> all) {
				for (Object o : all) {
					if (!(o instanceof Map<?, ?> m) || !(m.get("name") instanceof String n)) continue;
					out.put(n, new Object[] {num(m.get("level")), num(m.get("owned")), m.get("where") instanceof String w ? w : ""});
				}
			}
		} catch (RuntimeException | LinkageError e) {
			dev.skyglass.debug.DebugLog.error("foraging.ShardExport.bridge", e);
		}
		return out;
	}

	private static int num(Object o) {
		return o instanceof Number n ? n.intValue() : 0;
	}

	/**
	 * The lines: every shard of the list (or, without it, every one read from the menu), its level from the menu - else SkyAttribute's -,
	 * what you have, and what level 10 still takes: the levels from yours up to 10 of its rarity's table, minus what you have.
	 */
	static List<Row> rows(List<Info> infos, Map<String, Integer> read, Map<String, Object[]> bridge, Map<String, int[]> tables) {
		Map<String, Info> all = new LinkedHashMap<>();
		for (Info i : infos) all.put(i.name(), i);
		for (String n : read.keySet()) all.putIfAbsent(n, new Info(n, "", "Other", true)); // a shard SkyAttribute does not know (yet)
		List<Row> out = new ArrayList<>();
		for (Info i : all.values()) {
			Object[] b = bridge.get(i.name());
			Integer menu = read.get(i.name());
			int level = menu != null ? menu : b != null ? (int) b[0] : -1;
			int have = b != null ? (int) b[1] : 0;
			int[] t = tables.get(i.rarity().toUpperCase(Locale.ROOT));
			int rest = 0;
			if (t != null) for (int k = Math.max(0, level); k < t.length; k++) rest += t[k];
			int need = t == null ? -1 : Math.max(0, rest - have);
			out.add(new Row(i.name(), i.skill(), i.rarity(), level, have, need, b != null ? (String) b[2] : "", i.syphonable(), menu != null));
		}
		out.sort(Comparator.comparingInt((Row r) -> skillOrder(r.skill())).thenComparing(Row::skill).thenComparing(r -> r.name().toLowerCase(Locale.ROOT)));
		return out;
	}

	static int skillOrder(String skill) {
		int i = ORDER.indexOf(skill);
		if (i >= 0) return i;
		return skill.equals("Global") ? 100 : 50;
	}

	private static String rarityWord(String r) {
		return r.isEmpty() ? "?" : r.charAt(0) + r.substring(1).toLowerCase(Locale.ROOT);
	}

	/** The file: a head, then per skill a table (tab-separated, one shard a line). */
	static String text(List<Row> rows, String when, int pages, int pagesTotal, int read, boolean haveKnown) {
		StringBuilder b = new StringBuilder();
		b.append("SkyGlass - shards still needed to max every attribute (level 10)\n");
		b.append("Written ").append(when).append(" · Attribute Menu: ").append(pages).append(" of ").append(Math.max(pages, pagesTotal))
				.append(" pages read, ").append(read).append(" attributes\n");
		b.append("Still needed = what the levels from yours up to 10 cost, minus the shards you have")
				.append(haveKnown ? " (your Hunting Box, as SkyAttribute counts it)" : " (SkyAttribute was not there: what you have is not counted)").append(".\n");
		b.append("Level - : not seen in the menu. Max: level 10.\n");
		String skill = null;
		int start = 0;
		for (int i = 0; i <= rows.size(); i++) {
			if (i < rows.size() && rows.get(i).skill().equals(skill)) continue;
			if (skill != null) section(b, skill, rows.subList(start, i));
			if (i < rows.size()) {
				skill = rows.get(i).skill();
				start = i;
			}
		}
		return b.toString();
	}

	private static void section(StringBuilder b, String skill, List<Row> rows) {
		long need = rows.stream().filter(r -> r.need() > 0).mapToLong(Row::need).sum();
		long maxed = rows.stream().filter(r -> r.level() >= 10).count();
		b.append("\n## ").append(skill).append(" · ").append(rows.size()).append(" shards · ").append(maxed).append(" maxed · ").append(need)
				.append(" still needed\n");
		b.append("Shard\tRarity\tLevel\tHave\tStill needed\tWhere\n");
		for (Row r : rows) {
			b.append(r.name()).append('\t').append(rarityWord(r.rarity())).append('\t').append(r.level() < 0 ? "-" : r.level() >= 10 ? "Max" : String.valueOf(r.level()))
					.append('\t').append(r.have()).append('\t').append(r.need() < 0 ? "?" : String.valueOf(r.need()))
					.append('\t').append(r.syphonable() ? r.where() : "cannot be syphoned").append('\n');
		}
	}
}
