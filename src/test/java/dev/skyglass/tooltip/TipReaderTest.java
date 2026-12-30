package dev.skyglass.tooltip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.data.Prices;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 25.12.2026: what the tooltip makes of Hypixel's lines. The items are made up (tooltip/Samples). */
class TipReaderTest {
	@BeforeAll
	static void game() throws Exception {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		var m = Class.forName("dev.skyglass.data.Enchants").getDeclaredMethod("bundled");
		m.setAccessible(true);
		m.invoke(null);
	}

	private static CompoundTag data(String s) {
		try {
			return TagParser.parseCompoundFully(s);
		} catch (Exception e) {
			throw new AssertionError(e);
		}
	}

	private static TipReader.Read read(String lines, String data, List<Prices.GemSlot> slots) {
		return TipReader.read(Samples.lines(lines), new TipReader.Known(data == null ? null : data(data), slots, false, false, true));
	}

	private static <T extends Part> List<T> all(TipReader.Read r, Class<T> c) {
		return r.parts().stream().filter(c::isInstance).map(c::cast).toList();
	}

	private static Prices.GemSlot slot(String type, long coins) {
		return new Prices.GemSlot(type, coins, List.of());
	}

	@Test
	void head() {
		TipReader.Read r = read(Samples.SWORD, Samples.SWORD_DATA, null);
		assertTrue(r.item());
		Part.Head h = (Part.Head) r.parts().getFirst();
		assertEquals("Heroic Moonblade", h.name().text);
		assertEquals("Mythic Dungeon Sword", h.kind());
		assertTrue(h.raised(), "the two a's: recombobulated");
		assertEquals(List.of(0xFF5555, 0xFF5555, 0xFF5555, 0xFFAA00, 0xFFAA00), java.util.Arrays.stream(h.stars()).boxed().toList(), "three master stars, two others");
		Part.Head pet = (Part.Head) read(Samples.PET, null, null).parts().getFirst();
		assertEquals("Paper Dragon", pet.name().text);
		assertEquals("Lvl 87", pet.level());
		assertEquals("Combat Pet", pet.under().getFirst().text);
		assertEquals("Legendary", pet.kind());
		assertFalse(read(Samples.MENU, null, null).item());
	}

	/** Asked for: the ultimate one first, the stacking one right behind it, then the highest levels. */
	@Test
	void enchantsInOrder() {
		List<Part.Enchants> lists = all(read(Samples.SWORD, Samples.SWORD_DATA, null), Part.Enchants.class);
		assertEquals(1, lists.size());
		List<Part.Ench> e = lists.getFirst().all();
		assertEquals(23, e.size());
		assertEquals("Ultimate Wise", e.get(0).name());
		assertTrue(e.get(0).ultimate());
		assertEquals("Champion", e.get(1).name());
		assertTrue(e.get(1).stacking());
		assertEquals(4812345, e.get(1).count());
		assertEquals(0, e.get(1).next(), "level 10 has no next one");
		for (int i = 3; i < e.size(); i++) assertTrue(e.get(i - 1).level() >= e.get(i).level());
		assertEquals("Giant Killer", e.get(2).name());
		assertTrue(e.get(2).max());
		assertTrue(e.stream().anyMatch(x -> x.name().equals("Luck")), "one the list does not know stays one");
	}

	@Test
	void stackingProgress() {
		Part.Ench compact = all(read(Samples.DRILL, Samples.DRILL_DATA, null), Part.Enchants.class).getFirst().all().getFirst();
		assertEquals("Compact", compact.name());
		assertEquals(23456, compact.count());
		assertEquals("blocks", compact.unit());
		assertTrue(compact.from() <= 23456 && 23456 < compact.next(), compact.from() + " .. " + compact.next());
	}

	@Test
	void gemstones() {
		List<Part.Socket> s = all(read(Samples.SWORD, Samples.SWORD_DATA, List.of(slot("SAPPHIRE", 0), slot("COMBAT", 250000))), Part.Sockets.class).getFirst().all();
		assertEquals(List.of(new Part.Socket("SAPPHIRE", "PERFECT", false), new Part.Socket("JASPER", "FLAWLESS", false)), s);
		// Hypixel's item list is not there yet: what the lines and the item's data say
		s = all(read(Samples.SWORD, Samples.SWORD_DATA, null), Part.Sockets.class).getFirst().all();
		assertEquals(2, s.size());
		assertEquals("SAPPHIRE", s.get(0).kind());
		assertEquals("PERFECT", s.get(0).quality());
		assertEquals("JASPER", s.get(1).kind());
		// without any data: from the colours
		s = all(read(Samples.BOOTS, null, null), Part.Sockets.class).getFirst().all();
		assertEquals(new Part.Socket("RUBY", "FINE", false), s.get(0));
		assertNull(s.get(1).kind());
		assertTrue(s.get(1).locked());
	}

	private static final List<String> KINDS = List.of("JADE", "AMBER", "TOPAZ", "SAPPHIRE", "AMETHYST", "JASPER", "RUBY", "OPAL", "ONYX", "PERIDOT", "CITRINE", "AQUAMARINE");

	private static List<Part.Socket> relic(String lines, String data, boolean list) {
		List<Part.Sockets> all = all(read(lines, data, list ? KINDS.stream().map(k -> slot(k, 0)).toList() : null), Part.Sockets.class);
		assertEquals(1, all.size(), "one row, however many lines Hypixel needs");
		return all.getFirst().all();
	}

	/** 27.12.2026, seen in the game: the Onyx of a Relic of Power showed as an empty slot. Its sign is as grey as that of an empty one, only the brackets tell. */
	@Test
	void everyKindOfGemstoneShows() {
		List<String> quality = List.of("PERFECT", "FLAWLESS", "PERFECT", "FINE", "FLAWED", "PERFECT", "PERFECT", "ROUGH", "PERFECT", "PERFECT", "PERFECT", "PERFECT");
		for (String data : new String[] {Samples.RELIC_DATA, null}) for (boolean list : new boolean[] {true, false}) {
			List<Part.Socket> s = relic(Samples.RELIC, data, list);
			String where = (data == null ? "from the colours" : "from its data") + (list ? ", with the list of items" : "");
			assertEquals(KINDS, s.stream().map(Part.Socket::kind).toList(), where);
			assertEquals(quality, s.stream().map(Part.Socket::quality).toList(), where);
		}
		for (var q : Map.of("§f", "ROUGH", "§a", "FLAWED", "§9", "FINE", "§5", "FLAWLESS", "§6", "PERFECT").entrySet())
			assertEquals(new Part.Socket("ONYX", q.getValue(), false), relic(Samples.RELIC.replace("§6[§8☠§6]", q.getKey() + "[§8☠" + q.getKey() + "]"), null, false).get(8));
		// over all three lines together the item's own data is what counts
		assertEquals("FLAWLESS", relic(Samples.RELIC, Samples.RELIC_DATA.replace("ONYX_0:{quality:\"PERFECT\"", "ONYX_0:{quality:\"FLAWLESS\""), true).get(8).quality());
	}

	@Test
	void anEmptyOnyxSlotStaysEmpty() {
		String without = Samples.RELIC_DATA.replace("ONYX_0:{quality:\"PERFECT\",uuid:\"none\"},", "");
		for (String data : new String[] {without, null}) for (boolean list : new boolean[] {true, false})
			assertEquals(new Part.Socket(null, null, false), relic(Samples.RELIC.replace("§6[§8☠§6]", "§8[§7☠§8]"), data, list).get(8), "open and empty");
		for (String data : new String[] {without, null}) assertEquals(new Part.Socket(null, null, true), relic(Samples.RELIC.replace("§6[§8☠§6]", "§8[§8☠§8]"), data, false).get(8), "still shut");
	}

	/** Their row stands under the name, so the line that only announces them has nothing left to say; alone it is a line like any other. */
	@Test
	void noHeadingWithoutItsGemstones() {
		List<Part> p = read(Samples.RELIC, null, null).parts();
		assertEquals(List.of("Head", "Sockets", "Stat", "Stat", "Stat", "Gap", "Text", "Gap", "Text"), p.stream().map(x -> x.getClass().getSimpleName()).toList());
		assertTrue(((Part.Text) p.get(6)).line().text.startsWith("Gemstone Slots on"));
		List<Part> alone = read("§5Paper Relic\n§7Gemstones:\n§7None yet.\n\n§5§lEPIC ACCESSORY", null, null).parts();
		assertTrue(alone.stream().anyMatch(x -> x instanceof Part.Text t && t.line().text.startsWith("Gemstones:")));
	}

	/** Asked for: right under the name, wherever Hypixel writes them, and everything else keeps its order. */
	@Test
	void gemstonesUnderTheName() {
		for (String s : List.of(Samples.SWORD, Samples.DRILL, Samples.BOOTS)) {
			List<Part> p = read(s, null, null).parts();
			assertTrue(p.get(0) instanceof Part.Head && p.get(1) instanceof Part.Sockets && p.get(2) instanceof Part.Stat, "head, gemstones, stats: " + p.subList(0, 3));
			assertEquals(1, p.stream().filter(Part.Sockets.class::isInstance).count());
			for (int i = 1; i < p.size(); i++) assertFalse(p.get(i) instanceof Part.Gap && p.get(i - 1) instanceof Part.Gap, "two gaps in a row");
		}
		// behind the enchantments, in two lines; and as the very first line, with an empty one after it
		List<Part> late = read("§6Paper Blade\n§7Damage: §c+10\n\n§9Sharpness V\n§9[§c❤§9] §8[§8❈§8]\n§5[§b✎§5]\n\n§6§lLEGENDARY SWORD", null, null).parts();
		assertEquals(List.of("Head", "Sockets", "Stat", "Gap", "Enchants"), late.stream().map(x -> x.getClass().getSimpleName()).toList());
		assertEquals(java.util.Arrays.asList("RUBY", null, "SAPPHIRE"), ((Part.Sockets) late.get(1)).all().stream().map(Part.Socket::kind).toList());
		assertEquals("Sharpness", ((Part.Enchants) late.get(4)).all().getFirst().name());
		List<Part> first = read("§6Paper Blade\n§9[§c❤§9]\n\n§7Damage: §c+10\n\n§6§lLEGENDARY SWORD", null, null).parts();
		assertEquals(List.of("Head", "Sockets", "Stat"), first.stream().map(x -> x.getClass().getSimpleName()).toList());
	}

	@Test
	void stats() {
		List<Part.Stat> s = all(read(Samples.SWORD, null, null), Part.Stat.class);
		assertEquals(List.of("Gear Score", "Damage", "Strength", "Crit Damage", "Bonus Attack Speed", "Intelligence", "Ferocity"), s.stream().map(Part.Stat::name).toList());
		assertEquals("+210", s.get(2).value().text);
		assertEquals(List.of("+30", "+50", "+16", "+850.5"), s.get(2).from().stream().map(t -> t.text).toList());
		assertEquals(0x5555FF, s.get(2).from().get(1).color());
	}

	@Test
	void abilities() {
		TipReader.Read r = read(Samples.SWORD, null, null);
		Part.Title t = all(r, Part.Title.class).getFirst();
		assertEquals("Moonfall", t.name().text);
		assertEquals("RIGHT CLICK", t.key());
		assertEquals(List.of("150", "5s"), all(r, Part.Costs.class).getFirst().all().stream().map(p -> p.value().text).toList());
		assertTrue(all(r, Part.Text.class).stream().anyMatch(x -> x.line().text.equals(
				"Teleport 10 blocks ahead of you, dealing 25,850.5 damage to nearby enemies. Also reduces your damage taken and grants an absorption shield for 5 seconds.")));
		assertTrue(all(r, Part.Text.class).stream().anyMatch(x -> x.line().text.equals("Deals +50% damage to tired mobs. Grants +1 Damage and +2 Intelligence per Catacombs level.")));
		Part.Title set = all(read(Samples.BOOTS, null, null), Part.Title.class).getFirst();
		assertEquals("Full Set Bonus", set.what());
		assertEquals(2, set.worn());
		assertEquals(4, set.of());
	}

	@Test
	void small() {
		TipReader.Read r = read(Samples.BOOTS, null, null);
		assertEquals(List.of("Requires The Catacombs Floor VII Completion.", "Co-op Soulbound"), all(r, Part.Small.class).stream().map(x -> x.line().text).toList());
		assertEquals("Right-click to add this pet to your menu!", all(read(Samples.PET, null, null), Part.Action.class).getFirst().line().text);
	}

	@Test
	void bars() {
		Part.Bar pet = all(read(Samples.PET, null, null), Part.Bar.class).getFirst();
		assertEquals("Progress to Level 88", pet.name().text);
		assertEquals("41.3%", pet.value());
		assertEquals("412,345.6 / 998k", pet.numbers());
		assertEquals(0.413, pet.share(), 1e-6);
		Part.Bar menu = all(read(Samples.MENU, null, null), Part.Bar.class).getFirst();
		assertEquals("2,250,077.2 / 2.4M", menu.numbers());
		Part.Bar fuel = all(read(Samples.DRILL, null, null), Part.Bar.class).getFirst();
		assertEquals(0.75, fuel.share(), 1e-6);
	}

	@Test
	void prices() {
		TipReader.Read r = read(Samples.SHOP, null, null);
		List<Part.Pair> p = all(r, Part.Pair.class);
		assertEquals("Cost", p.get(0).name().text);
		assertEquals("Enchanted Pebble x64 ✖", p.get(0).value().text);
		assertTrue(p.get(1).name().text.isEmpty());
		assertEquals("50,000 Coins ✔", p.get(2).value().text);
		assertEquals("Est. value", p.get(3).name().text);
		assertEquals(new Part.Share("5 stars", "42M", "22.8%"), all(r, Part.Share.class).get(1));
	}

	/** A sentence with a colon is not a pair, a list keeps its lines, a heading does not swallow the text under it. */
	@Test
	void sentences() {
		TipReader.Read r = read("""
				§aTest Orb
				§5Shortbow: Instantly shoots!
				§7Choose one of these
				§7• Red
				§7• Blue
				§6Second Life
				§7Comes back once.

				§9§lRARE""", null, null);
		assertEquals(List.of("Shortbow: Instantly shoots!", "Choose one of these", "• Red", "• Blue", "Second Life", "Comes back once."),
				all(r, Part.Text.class).stream().map(x -> x.line().text).toList());
	}

	/** Efficiency V is the highest an axe or a shovel takes, on a pickaxe there is more. */
	@Test
	void axes() {
		for (String kind : List.of("AXE", "SHOVEL", "DUNGEON AXE", "PICKAXE")) {
			TipReader.Read r = read("§6Test Tool\n§9Efficiency V\n\n§6§lLEGENDARY " + kind, null, null);
			assertEquals(!kind.equals("PICKAXE"), all(r, Part.Enchants.class).getFirst().all().getFirst().max(), kind);
		}
	}

	/** Any other server's sword, and what F3 + H adds: every line where the game put it. */
	@Test
	void theGamesOwnItems() {
		TipReader.Read r = read("""
				§fDiamond Sword
				§7Sharpness V
				§7Unbreaking III

				§7When in Main Hand:
				§2 7 Attack Damage
				§2 1.6 Attack Speed
				§8minecraft:diamond_sword
				§818 component(s)""", null, null);
		assertFalse(r.item());
		assertEquals(List.of("Sharpness V", "Unbreaking III", "When in Main Hand:", " 7 Attack Damage", " 1.6 Attack Speed", "minecraft:diamond_sword", "18 component(s)"),
				all(r, Part.Text.class).stream().map(x -> x.line().text).toList());
	}

	private static final Pattern WORD = Pattern.compile("[\\p{L}\\d][\\p{L}\\d.,'%-]*");

	/** Nothing of what Hypixel says may get lost. */
	@Test
	void everyWordStays() {
		for (String s : List.of(Samples.SWORD, Samples.DRILL, Samples.BOOTS, Samples.RELIC, Samples.PET, Samples.MENU, Samples.BOOK, Samples.STONE, Samples.SHOP, Samples.CLOSE, Samples.BLOCK)) {
			Map<String, Integer> left = new HashMap<>();
			for (TipLine l : Samples.lines(s)) for (Matcher m = WORD.matcher(l.text); m.find();) left.merge(word(m), 1, Integer::sum);
			for (Matcher m = WORD.matcher(shown(read(s, null, null))); m.find();) left.merge(word(m), -1, Integer::sum);
			left.values().removeIf(n -> n <= 0);
			assertTrue(left.isEmpty(), "lost: " + left);
		}
	}

	private static String word(Matcher m) {
		return m.group().toLowerCase(Locale.ROOT).replaceAll("[.,]+$", "");
	}

	private static String shown(TipReader.Read r) {
		StringBuilder b = new StringBuilder();
		for (Part p : r.parts()) {
			b.append(switch (p) {
				case Part.Head h -> h.name().text + " " + h.level() + " " + h.kind() + (h.raised() ? " a a " : " ") + String.join(" ", h.under().stream().map(u -> u.text).toList());
				case Part.Stat s -> s.name() + " " + s.value().text + " " + String.join(" ", s.from().stream().map(u -> u.text).toList());
				case Part.Sockets s -> "gemstones";
				case Part.Enchants e -> String.join(" ", e.all().stream()
						.map(x -> x.name() + " " + dev.skyglass.data.EnchantColors.roman(x.level()) + " " + String.join(" ", x.about().stream().map(u -> u.text).toList())).toList());
				case Part.Title t -> (t.what() == null ? "ability" : t.what()) + " " + t.name().text + " " + t.key() + " " + t.worn() + " " + t.of();
				case Part.Costs c -> String.join(" ", c.all().stream().map(x -> x.name().text + " " + x.value().text).toList());
				case Part.Pair x -> x.name().text + " " + x.value().text;
				case Part.Share x -> x.name() + " " + x.coins() + " " + x.percent();
				case Part.Bar x -> x.name().text + " " + x.value() + " " + x.numbers();
				case Part.Text x -> x.line().text;
				case Part.Small x -> x.line().text;
				case Part.Action x -> x.line().text;
				case Part.Gap x -> "";
			}).append(' ');
		}
		return b.toString();
	}
}
