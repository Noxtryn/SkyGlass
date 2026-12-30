package dev.skyglass.coach;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.ai.Markdown;
import dev.skyglass.events.SbEvents;
import dev.skyglass.nav.Npcs;
import dev.skyglass.planner.ForgeData;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * 24.12.2026: every file of the coach can be read and everything it names is there - items, pets, NPCs, warps, events, mayors, guides and
 * numbers. A guide nobody dated or sourced does not get in.
 */
class CoachDataTest {
	private static final Set<String> MAYORS = Set.of("Aatrox", "Cole", "Diana", "Diaz", "Finnegan", "Foxy", "Marina", "Paul", "Derpy", "Jerry", "Scorpius");
	private static final Set<String> WARPS = Set.of("hub", "barn", "park", "galatea", "torrhus", "spider", "gold", "deep", "mines", "base", "ch", "end", "crimson",
			"dungeon_hub", "bayou", "lotus", "workshop", "rift", "garden");

	private static CoachData d;
	private static Set<String> pets, npcs, events;
	private final List<String> bad = new ArrayList<>();

	@BeforeAll
	static void read() throws Exception {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		d = CoachData.get();
		pets = new HashSet<>();
		try (BufferedReader in = new BufferedReader(new InputStreamReader(CoachDataTest.class.getResourceAsStream("/assets/skyglass/data/sbrepo_pets.tsv"), StandardCharsets.UTF_8))) {
			for (String l = in.readLine(); l != null; l = in.readLine()) pets.add(l.substring(0, Math.max(0, l.indexOf('\t'))));
		}
		npcs = new HashSet<>();
		for (Npcs.Npc n : Npcs.all()) npcs.add(n.name());
		events = new HashSet<>(Set.of("Bingo"));
		for (SbEvents.Event e : SbEvents.ALL) events.add(e.name());
	}

	private void need(String where, Need n) {
		for (String r : n.refs()) {
			int c = r.indexOf(' ');
			String kind = r.substring(0, c), key = r.substring(c + 1);
			boolean ok = switch (kind) {
				case "num" -> CoachKeys.known(key);
				case "item" -> ForgeData.known(key);
				case "line" -> ForgeData.all().stream().anyMatch(id -> id.startsWith(key));
				case "pet" -> pets.contains(key);
				case "been" -> CoachKeys.isIsland(key);
				case "event" -> events.contains(key);
				case "mayor" -> MAYORS.contains(key);
				case "tick" -> key.matches("[a-z0-9-]+");
				default -> false;
			};
			if (!ok) bad.add(where + ": " + r);
		}
	}

	private void go(String where, String go) {
		if (go.isEmpty() || go.equals("do:enigma")) return;
		boolean ok = go.startsWith("npc:") ? npcs.contains(go.substring(4)) : go.startsWith("warp:") ? WARPS.contains(go.substring(5)) : go.matches("cmd:(cf|is)");
		if (!ok) bad.add(where + ": go " + go);
	}

	private void guide(String where, String id) {
		if (!id.isEmpty() && !d.guides.containsKey(id)) bad.add(where + ": no guide " + id);
	}

	private void text(String where, String s, int max) {
		if (s.isBlank()) bad.add(where + ": empty");
		if (s.length() > max) bad.add(where + ": " + s.length() + " letters, at most " + max + ": " + s);
	}

	private void allGood() {
		assertTrue(bad.isEmpty(), () -> bad.size() + " problems\n" + String.join("\n", bad));
	}

	@Test
	void everyGuideHasItsHeadAndASource() {
		// every guide of the index is there (the window leaves out one it cannot read)
		int index = com.google.gson.JsonParser.parseString(CoachData.text("index.json")).getAsJsonArray().size();
		assertEquals(index, d.guides.size(), "guides that can be read");
		assertTrue(index >= 60, index + " guides");
		for (CoachData.Guide g : d.guides.values()) {
			text(g.id() + " title", g.title(), 40);
			if (g.area() == null || g.from() == null || g.to() == null) bad.add(g.id() + ": area or stage");
			if (g.sources().isEmpty()) bad.add(g.id() + ": no source");
			for (String s : g.sources()) if (!s.startsWith("https://")) bad.add(g.id() + ": source " + s);
			if (g.checked().isBefore(LocalDate.of(2026, 12, 1))) bad.add(g.id() + ": checked " + g.checked());
			if (!g.body().startsWith("**In short:** ")) bad.add(g.id() + ": does not start with the short answer");
			for (String l : g.body().split("\n")) {
				if (l.startsWith("|") && l.chars().filter(c -> c == '|').count() > 7) bad.add(g.id() + ": more than six columns: " + l);
			}
			if (Markdown.parse(g.body()).size() < 4) bad.add(g.id() + ": hardly any text");
		}
		for (Area a : Area.values()) assertFalse(d.guides(a, Stage.MID).isEmpty(), a + " has a guide");
		allGood();
	}

	@Test
	void everyGearLadderNamesRealThings() {
		for (CoachData.Line l : d.gear) {
			String where = l.area() + " " + l.name();
			if (l.area() == null) bad.add(where + ": area");
			guide(where, l.guide());
			if (l.guide().isEmpty()) bad.add(where + ": no guide");
			if (l.tiers().size() < 2) bad.add(where + ": one rung");
			for (CoachData.Tier t : l.tiers()) {
				List<String> ids = new ArrayList<>(t.also());
				ids.add(t.id());
				for (String id : ids) if (id.startsWith("PET:") ? !pets.contains(id.substring(4)) : !ForgeData.known(id)) bad.add(where + ": " + id);
				if (t.need() != null) need(where, t.need());
				text(where + " " + t.id() + " name", t.name(), 40);
				text(where + " " + t.id() + " how", t.how(), 90);
			}
		}
		allGood();
	}

	@Test
	void everyGoalHasItsParts() {
		assertTrue(d.goals.size() >= 60, d.goals.size() + " goals");
		for (CoachData.Goal g : d.goals.values()) {
			if (g.area() == null || g.from() == null || g.to() == null) bad.add(g.id() + ": area or stage");
			text(g.id() + " title", g.title(), 40);
			text(g.id() + " why", g.why(), 110);
			guide(g.id(), g.guide());
			if (g.guide().isEmpty()) bad.add(g.id() + ": no guide");
			for (Need n : g.done()) need(g.id(), n);
			if (!g.icon().isEmpty() && !g.icon().startsWith("PET:") && !ForgeData.known(g.icon())) bad.add(g.id() + ": icon " + g.icon());
			if (g.parts().size() < 2) bad.add(g.id() + ": hardly any parts");
			for (CoachData.Part p : g.parts()) {
				text(g.id() + " part", p.text(), 60);
				for (Need n : p.need()) need(g.id() + " " + p.text(), n);
				guide(g.id() + " " + p.text(), p.guide());
			}
		}
		allGood();
	}

	@Test
	void everyStepCanBeDone() {
		Set<String> ids = new HashSet<>(), areas = new HashSet<>();
		for (CoachData.Step s : d.steps) {
			if (!ids.add(s.id())) bad.add(s.id() + " twice");
			if (s.area() == null || s.from() == null || s.to() == null || s.from().compareTo(s.to()) > 0) bad.add(s.id() + ": area or stage");
			else areas.add(s.area().key());
			text(s.id() + " title", s.title(), 44);
			text(s.id() + " why", s.why(), 100);
			if (s.value() < 1 || s.value() > 10) bad.add(s.id() + ": value " + s.value());
			for (Need n : s.when()) need(s.id(), n);
			for (Need n : s.done()) need(s.id(), n);
			go(s.id(), s.go());
			guide(s.id(), s.guide());
			if (s.guide().isEmpty()) bad.add(s.id() + ": no guide");
			// a step has to end some day: something says it is done, it can be ticked, or its event is over
			if (s.done().isEmpty() && s.when().stream().noneMatch(Need::season)) bad.add(s.id() + ": never done");
		}
		assertEquals(Area.values().length, areas.size(), "every area has a step");
		allGood();
	}

	@Test
	void everyDailyIsThere() {
		for (CoachData.Daily x : d.daily) {
			assertNotNull(x.area(), x.id());
			text(x.id() + " title", x.title(), 40);
			for (Need n : x.when()) need(x.id(), n);
			go(x.id(), x.go());
			guide(x.id(), x.guide());
		}
		allGood();
	}

	@Test
	void theSearchFindsTheRightGuide() {
		for (String[] q : new String[][] {{"scatha", "crystal-hollows"}, {"kat", "pets"}, {"hyperion", "hyperion"}, {"trophy", "trophy-fishing"}, {"visitors", "garden"}, {"bingo", "bingo"},
				{"magic find", "magic-find"}, {"timecharm", "rift"}, {"composter", "garden-machines"}, {"necron", "floor-7"}}) {
			List<CoachData.Guide> found = d.search(q[0]);
			assertTrue(found.stream().limit(4).anyMatch(g -> g.id().equals(q[1])), q[0] + " -> " + found.stream().limit(6).map(CoachData.Guide::id).toList());
		}
		assertTrue(d.search("xyzzy").isEmpty());
	}
}
