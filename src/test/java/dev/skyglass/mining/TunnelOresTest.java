package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import dev.skyglass.SkyGlassGoto;
import dev.skyglass.nav.IslandGraph;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 7.12.2026: /sg goto jade - which ore is meant and which of its places comes next. */
class TunnelOresTest {
	private static String match(String typed) {
		return String.join(",", TunnelOres.match(typed).stream().map(TunnelOres.Ore::name).toList());
	}

	@Test
	void theNameAsItIsTyped() {
		assertEquals("Jade", match("jade"));
		assertEquals("Jade", match(" JADE  Gemstone"));
		assertEquals("Umber", match("umber ore"));
		assertEquals("Aquamarine", match("aqua"));
		assertEquals("Amber,Amethyst", match("am"), "two start so");
		assertEquals("Topaz", match("topas"));
		assertEquals("Sapphire", match("saphir"));
		assertEquals("Ruby", match("rubin"));
		assertEquals("Amethyst", match("amethist"));
		assertEquals("Titanium", match("titan"));
		assertEquals("Jasper", match("jasper"), "no list has a place of it, but it can be asked for");
		assertEquals("Jasper", match("jaspis"));
		assertEquals("Opal", match("opal gemstone"));
		assertEquals("", match("diamond"));
		assertEquals("", match("coal"));
		assertEquals("", match("gemstone"));
		assertEquals("", match("xy"));
	}

	private static IslandGraph.Walk place(int x, double blocks) {
		return new IslandGraph.Walk(new Vec3(x, 0, 0), blocks);
	}

	@Test
	void theNearestPlaceThenTheNextOne() {
		List<IslandGraph.Walk> l = List.of(place(1, 40), place(2, 90), place(3, 200));
		Set<Vec3> skipped = new HashSet<>();
		Map<Vec3, Long> been = new HashMap<>();
		long now = 10_000_000;
		assertEquals(l.get(0), TunnelOres.next(l, skipped, been, now));
		skipped.add(l.get(0).to()); // asked once more on the way
		assertEquals(l.get(1), TunnelOres.next(l, skipped, been, now));
		skipped.add(l.get(1).to());
		skipped.add(l.get(2).to());
		assertEquals(l.get(0), TunnelOres.next(l, skipped, been, now), "once round: the nearest again");
	}

	@Test
	void aPlaceYouWereAtIsLeftOutUntilItsGemsAreBack() {
		List<IslandGraph.Walk> l = List.of(place(1, 5), place(2, 90), place(3, 200));
		Map<Vec3, Long> been = new HashMap<>();
		long now = 10_000_000;
		assertEquals(l.get(1), TunnelOres.next(l, Set.of(), been, now), "you stand at the first");
		been.put(l.get(1).to(), now - 60_000);
		assertEquals(l.get(2), TunnelOres.next(l, Set.of(), been, now), "mined a minute ago");
		been.put(l.get(1).to(), now - 200_000);
		assertEquals(l.get(1), TunnelOres.next(l, Set.of(), been, now), "back after three minutes");
		been.put(l.get(1).to(), now - 100_000);
		been.put(l.get(2).to(), now - 20_000);
		assertEquals(l.get(1), TunnelOres.next(l, Set.of(), been, now), "all of them: the one longest ago");
		been.put(l.get(1).to(), now);
		been.put(l.get(2).to(), now);
		assertEquals(l.get(1), TunnelOres.next(l, Set.of(), been, now), "never the one you stand at");
	}

	@Test
	void aVeinKeepsItsPlaceWhicheverBlockIsTheNearest() {
		List<Vec3> known = new java.util.ArrayList<>();
		Vec3 first = new Vec3(10.5, 120, 300.5), other = new Vec3(40.5, 120, 300.5);
		assertEquals(first, TunnelOres.vein(known, first));
		assertEquals(first, TunnelOres.vein(known, new Vec3(14.5, 123, 296.5)), "another block of it");
		assertEquals(other, TunnelOres.vein(known, other), "30 blocks on: another vein");
		assertEquals(List.of(first, other), known);
	}

	@Test
	void whatNoListKnowsIsSuggestedToo() {
		assertEquals(List.of("jasper", "opal"), TunnelOres.lookedFor());
		assertEquals(TunnelOres.names().size() + 2, TunnelOres.suggestions().size());
		assertEquals(-1, TunnelOres.names().indexOf("jasper"));
	}

	@Test
	void threeNumbersAreAPointEverythingElseAName() {
		CommandDispatcher<FabricClientCommandSource> d = new CommandDispatcher<>();
		d.register(SkyGlassGoto.command());
		assertEquals(Set.of("x", "y", "z"), arguments(d, "goto 12 70 -30"), "the [Go] button of coordinates in the chat");
		assertEquals(Set.of("ore"), arguments(d, "goto jade gemstone"));
		assertEquals(Set.of("ore"), arguments(d, "goto Topaz"));
		assertEquals(Set.of(), arguments(d, "goto stop"));
	}

	private static Set<String> arguments(CommandDispatcher<FabricClientCommandSource> d, String line) {
		ParseResults<FabricClientCommandSource> r = d.parse(line, null);
		assertEquals("", r.getReader().getRemaining(), line);
		return r.getContext().getArguments().keySet();
	}
}
