package dev.skyglass.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.settings.OtherMods.Mod;
import dev.skyglass.settings.OtherMods.Part;
import dev.skyglass.settings.OtherMods.Table;
import dev.skyglass.settings.OtherMods.Topic;
import dev.skyglass.settings.OtherMods.Twice;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 8.12.2026: what other SkyBlock mods show as well - the list, reading their settings, leaving things to them and taking them back. */
class OtherModsTest {
	private static JsonObject start;

	@BeforeAll
	static void minecraft() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		GlassConfig.essentials = Catalog::applyEssentials;
		start = GlassConfig.startJson();
	}

	private static GlassConfig fresh() {
		return GlassConfig.fromJson(start.deepCopy());
	}

	/** Settings files by name, as another mod would have written them. */
	private static Function<String, JsonElement> files(String... nameAndJson) {
		Map<String, JsonElement> m = new HashMap<>();
		for (int i = 0; i < nameAndJson.length; i += 2) m.put(nameAndJson[i], OtherMods.parse(new java.io.StringReader(nameAndJson[i + 1])));
		return m::get;
	}

	private static Table table(String mods, String twice) {
		return OtherMods.table(JsonParser.parseString("{\"mods\":{" + mods + "},\"twice\":[" + twice + "]}").getAsJsonObject());
	}

	// ------------------------------------------------------------------------------------------------ the list

	/** Every setting of the list is one switch of the catalog, none of the soft cheats, and stands there once. */
	@Test
	void everySettingIsASwitch() {
		Map<String, Opt> byField = new TreeMap<>();
		Map<String, Part> parts = new LinkedHashMap<>();
		List<String> wrong = new ArrayList<>();
		for (Topic t : OtherMods.table().topics()) for (Part p : t.parts()) if (parts.put(p.field(), p) != null) wrong.add(p.field() + ": twice in the list");
		GlassConfig c = fresh();
		for (Opt o : Catalog.all()) {
			if (o.kind != Opt.Kind.SWITCH || o.aggregate) continue;
			try {
				boolean on = o.isOn.test(c);
				Map<String, Boolean> before = new HashMap<>();
				for (String f : parts.keySet()) before.put(f, OtherMods.get(c, f));
				o.setOn.accept(c, !on);
				List<String> changed = new ArrayList<>();
				for (String f : parts.keySet()) if (OtherMods.get(c, f) != before.get(f)) changed.add(f);
				o.setOn.accept(c, on);
				for (String f : parts.keySet()) OtherMods.set(c, f, before.get(f));
				if (changed.size() == 1) byField.putIfAbsent(changed.get(0), o);
			} catch (RuntimeException | LinkageError e) { // a switch of the game itself (packs): not one of the list
			}
		}
		assertTrue(parts.size() > 150, "only " + parts.size());
		Catalog.searching = true; // a closed section shows its rows
		for (Part p : parts.values()) {
			Opt o = byField.get(p.field());
			if (o == null) {
				wrong.add(p.field() + ": no switch in the catalog");
				continue;
			}
			if (o.soft) wrong.add(p.field() + ": a soft cheat");
			// what the catalog shows it with is what it needs
			String[] needs = p.needs().isEmpty() ? new String[0] : p.needs().split("\\|");
			GlassConfig with = fresh(), without = fresh();
			for (String n : needs) {
				OtherMods.set(with, n, true);
				OtherMods.set(without, n, false);
				if (!OtherMods.get(with, n)) wrong.add(p.field() + ": needs " + n + ", which is no setting");
			}
			if (o.when != null && !o.when.test(with)) wrong.add(p.field() + ": not shown although " + p.needs() + " is on");
			if (needs.length > 0 && (o.when == null || o.when.test(without))) wrong.add(p.field() + ": does not need " + p.needs());
			if (needs.length == 0 && o.when != null) {
				for (String f : parts.keySet()) { // another setting of the list switches it off with itself
					GlassConfig other = fresh();
					OtherMods.set(other, f, false);
					if (!f.equals(p.field()) && !o.when.test(other)) wrong.add(p.field() + ": needs " + f);
				}
			}
		}
		Catalog.searching = false;
		assertEquals(List.of(), wrong);
	}

	@Test
	void everyPlaceBelongsToAModAndReads() {
		Table t = OtherMods.table();
		Set<String> ids = new java.util.HashSet<>();
		for (Mod m : t.mods()) ids.add(m.id());
		assertTrue(ids.containsAll(Set.of("skyhanni", "skyblocker", "skyocean")));
		List<String> wrong = new ArrayList<>();
		for (Topic topic : t.topics()) {
			assertFalse(topic.what().isBlank());
			for (Part p : topic.parts()) {
				if (p.theirs().isEmpty()) wrong.add(p.field() + ": nobody shows it");
				for (var e : p.theirs().entrySet()) {
					if (!ids.contains(e.getKey())) wrong.add(p.field() + ": " + e.getKey());
					for (String place : e.getValue()) if (!place.matches("(more:)?[^=&]+(=on)?( & [^=&]+(=on)?)*") || place.contains("..")) wrong.add(p.field() + ": " + place);
				}
			}
		}
		assertEquals(List.of(), wrong);
		// the rows of a group stand together
		List<String> groups = new ArrayList<>();
		for (Topic topic : t.topics()) if (groups.isEmpty() || !groups.getLast().equals(topic.group())) groups.add(topic.group());
		assertEquals(groups.size(), Set.copyOf(groups).size(), groups.toString());
	}

	// ------------------------------------------------------------------------------------------------ their settings

	@Test
	void whatTheirSettingsSay() {
		Mod m = new Mod("x", "X", "x.json", "y.json");
		Function<String, JsonElement> f = files("x.json", "{/* a comment */\"a\":{\"on\":true,\"off\":false,\"mode\":\"ENABLED\",\"none\":\"NONE\",\"list\":[\"A\"],\"empty\":[]},\"Two Words\":{\"b\":true}} // end",
				"y.json", "{\"hub\":{\"hud\":{\"widgets\":{}}},\"mine\":{\"hud\":{\"widgets\":{\"commissions\":{}, \"x\":{\"s\":1}}}}}");
		assertTrue(OtherMods.shows(m, List.of("a.on"), f));
		assertFalse(OtherMods.shows(m, List.of("a.off"), f));
		assertFalse(OtherMods.shows(m, List.of("a.off=on"), f), "what the file says counts, not how it starts");
		assertTrue(OtherMods.shows(m, List.of("a.off", "a.mode"), f));
		assertFalse(OtherMods.shows(m, List.of("a.none"), f));
		assertTrue(OtherMods.shows(m, List.of("a.list"), f));
		assertFalse(OtherMods.shows(m, List.of("a.empty"), f));
		assertTrue(OtherMods.shows(m, List.of("Two Words.b"), f));
		assertTrue(OtherMods.shows(m, List.of("a.on & a.mode"), f));
		assertFalse(OtherMods.shows(m, List.of("a.on & a.off"), f));
		// not in the file: how the mod starts
		assertFalse(OtherMods.shows(m, List.of("a.new"), f));
		assertTrue(OtherMods.shows(m, List.of("a.new=on"), f));
		assertTrue(OtherMods.shows(m, List.of("a.on.deeper=on"), f));
		// a second file, any name on the way
		assertTrue(OtherMods.shows(m, List.of("more:*.hud.widgets.x"), f));
		assertFalse(OtherMods.shows(m, List.of("more:*.hud.widgets.other"), f));
		// no files at all
		assertFalse(OtherMods.shows(m, List.of("a.on"), n -> null));
		assertTrue(OtherMods.shows(m, List.of("a.on=on"), n -> null));
	}

	/** A widget that is placed counts, whatever it holds. */
	@Test
	void aPlacedWidgetCounts() {
		Mod m = new Mod("x", "X", "x.json", "y.json");
		Function<String, JsonElement> f = files("y.json", "{\"configs\":{\"mining_3\":{\"hud\":{\"widgets\":{\"commissions\":{\"config\":{\"scale\":1}}}}}}}");
		assertTrue(OtherMods.shows(m, List.of("more:configs.*.hud.widgets.commissions"), f));
	}

	// ------------------------------------------------------------------------------------------------ leaving and taking

	private static final String MODS = "\"a\":{\"name\":\"Alpha\",\"file\":\"a.json\"},\"b\":{\"name\":\"Beta\",\"file\":\"b.json\"}";

	@Test
	void onlyWhatIsThereTwice() {
		Table t = table(MODS, "{\"group\":\"G\",\"what\":\"Board\",\"ours\":{\"boardEnabled\":{\"a\":\"board\",\"b\":\"board\"}}},"
				+ "{\"group\":\"G\",\"what\":\"Tab\",\"ours\":{\"tabGlass\":{\"a\":\"tab\"}}},"
				+ "{\"group\":\"G\",\"what\":\"Bars\",\"ours\":{\"hudBars\":{\"b\":\"bars\"},\"hudSkillBar\":{\"needs\":\"hudBars\",\"b\":\"skill\"}}}");
		Function<String, JsonElement> f = files("a.json", "{\"board\":true,\"tab\":false}", "b.json", "{\"board\":false,\"bars\":true,\"skill\":true}");
		GlassConfig c = fresh();
		List<Twice> twice = OtherMods.twice(t, c, t.mods(), f);
		assertEquals(2, twice.size());
		assertEquals("Board", twice.get(0).topic().what());
		assertEquals("[Alpha]", twice.get(0).by().stream().map(Mod::name).toList().toString());
		assertEquals(2, twice.get(1).parts().size());

		// off in SkyGlass: nothing is there twice
		c.boardEnabled = false;
		assertEquals(1, OtherMods.twice(t, c, t.mods(), f).size());
		// its bars are off: the skill bar on them shows nothing
		c.hudBars = false;
		assertEquals(0, OtherMods.twice(t, c, t.mods(), f).size());
		// only the mods asked about
		assertEquals(0, OtherMods.twice(t, fresh(), List.of(t.mods().get(0)), files("a.json", "{\"board\":false}")).size());
	}

	@Test
	void leftToTheOthersAndBack() {
		Table t = table(MODS, "{\"group\":\"G\",\"what\":\"Board\",\"ours\":{\"boardEnabled\":{\"a\":\"board\",\"b\":\"board\"}}},"
				+ "{\"group\":\"G\",\"what\":\"Enchantments\",\"ours\":{\"enchantColors\":{\"a\":\"ench\"},\"enchantNumbers\":{\"needs\":\"enchantColors\",\"a\":\"ench\"},\"slotText\":{\"a\":\"ench\"}}}");
		Function<String, JsonElement> f = files("a.json", "{\"board\":true,\"ench\":true}", "b.json", "{\"board\":true}");
		GlassConfig c = fresh();
		assertTrue(c.boardEnabled && c.enchantColors && c.enchantNumbers && !c.slotText);
		List<Twice> twice = OtherMods.twice(t, c, t.mods(), f);
		for (Twice x : twice) OtherMods.leave(c, x);
		assertFalse(c.boardEnabled || c.enchantColors || c.enchantNumbers);
		assertEquals("{boardEnabled=a,b, enchantColors=a, enchantNumbers=a}", c.leftToOthers.toString());
		assertEquals(0, OtherMods.twice(t, c, t.mods(), f).size());

		// in the settings they are there to choose; what was off before stays off when one is taken back
		c = GlassConfig.fromJson(GlassConfig.toJson(c)); // saved and read again
		List<Twice> both = OtherMods.both(t, c, fresh(), t.mods(), f);
		assertEquals(2, both.size());
		assertFalse(both.get(1).on(c));
		OtherMods.take(c, both.get(1));
		assertTrue(c.enchantColors && c.enchantNumbers);
		assertFalse(c.slotText, "it was off all along");
		assertEquals("{boardEnabled=a,b}", c.leftToOthers.toString());

		// one of the two that show the scoreboard goes: still left to the other
		c.otherModsAsked.addAll(List.of("a", "b"));
		assertTrue(OtherMods.comeBack(c, Set.of("b")));
		assertFalse(c.boardEnabled);
		assertEquals("[b]", c.otherModsAsked.toString());
		assertFalse(OtherMods.comeBack(c, Set.of("b")));
		// both gone: SkyGlass shows it again
		assertTrue(OtherMods.comeBack(c, Set.of()));
		assertTrue(c.boardEnabled);
		assertTrue(c.leftToOthers.isEmpty() && c.otherModsAsked.isEmpty());
	}

	/** Switched on again by hand: no longer left to anyone. A setting that does not exist any more is forgotten. */
	@Test
	void whatThePlayerChangedStays() {
		GlassConfig c = fresh();
		c.leftToOthers.put("tabGlass", "a");
		c.leftToOthers.put("goneInALaterVersion", "a");
		c.tabGlass = true;
		assertTrue(OtherMods.comeBack(c, Set.of("a")));
		assertEquals("{goneInALaterVersion=a}", c.leftToOthers.toString());
		c.tabGlass = false;
		assertTrue(OtherMods.comeBack(c, Set.of()));
		assertFalse(c.tabGlass);
		assertTrue(c.leftToOthers.isEmpty());
	}

	/** A new player with SkyHanni alone, before it has written anything: plenty is there twice, and the look of SkyGlass stays. */
	@Test
	void besideSkyHanniTheLookStays() {
		Table t = OtherMods.table();
		Mod hanni = t.mods().get(0);
		assertEquals("SkyHanni", hanni.name());
		GlassConfig c = fresh();
		List<Twice> twice = OtherMods.twice(t, c, List.of(hanni), n -> null);
		assertTrue(twice.size() > 30, "only " + twice.size());
		for (Twice x : twice) OtherMods.leave(c, x);
		assertTrue(c.boardEnabled && c.tabGlass && c.hudBars && c.chatOverlay && c.glassInventory && c.glassTooltips && c.storageOverlay && c.wardrobeOverlay && c.marketOverlay);
		assertFalse(c.pestHud || c.slayerMoneyCard || c.enchantColors);
	}

	@Test
	void modsWithAListOfFeatures() { // NoammAddons and Odin: a name and a switch each, in one of them inside "config"
		String list = "[{\"name\":\"Tick Timers\",\"enabled\":true},{\"name\":\"Livid Solver\",\"enabled\":%s,\"settings\":{}}]";
		for (String form : new String[] {"%s", "{\"version\":1,\"config\":%s,\"hud\":[]}"}) {
			assertTrue(OtherMods.listed(JsonParser.parseString(String.format(form, String.format(list, "true"))), "Livid Solver"));
			assertFalse(OtherMods.listed(JsonParser.parseString(String.format(form, String.format(list, "false"))), "Livid Solver"));
			assertFalse(OtherMods.listed(JsonParser.parseString(String.format(form, String.format(list, "true"))), "Livid"));
		}
		for (String other : new String[] {"{}", "[]", "3", "{\"config\":{}}", "[1,{\"name\":4},{\"name\":\"Livid Solver\"},{\"name\":\"Livid Solver\",\"enabled\":\"yes\"}]"})
			assertFalse(OtherMods.listed(JsonParser.parseString(other), "Livid Solver"), other);
		assertFalse(OtherMods.listed(null, "Livid Solver")); // no file
	}

	@Test
	void names() {
		List<Mod> m = new ArrayList<>();
		for (String s : new String[] {"A", "B", "C", "D", "E"}) m.add(new Mod(s, s, "", ""));
		assertEquals("A", OtherMods.names(m.subList(0, 1)));
		assertEquals("A and B", OtherMods.names(m.subList(0, 2)));
		assertEquals("A, B and C", OtherMods.names(m.subList(0, 3)));
		assertEquals("A, B and 2 more", OtherMods.names(m.subList(0, 4)));
		assertEquals("A, B and 3 more", OtherMods.names(m));
	}
}
