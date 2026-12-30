package dev.skyglass.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** SkyGlass 7: Quiet, Normal, Full - and that no package ever costs the player a choice of their own or switches a soft cheat. */
class PacksTest {
	@BeforeAll static void minecraft() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		Catalog.all();
	}

	private final Map<Opt, Boolean> was = new java.util.LinkedHashMap<>();

	@org.junit.jupiter.api.BeforeEach void keep() {
		for (Opt o : Catalog.all()) if (o.feature) was.put(o, o.isOn.test(GlassConfig.get()));
	}

	/** The next test finds the settings as they were. */
	@org.junit.jupiter.api.AfterEach void back() {
		GlassConfig c = GlassConfig.get();
		was.forEach((o, on) -> {
			if (o.isOn.test(c) != on) o.setOn.accept(c, on);
		});
		c.packMine.clear();
	}

	private static Map<String, Boolean> state() {
		Map<String, Boolean> out = new TreeMap<>();
		GlassConfig c = GlassConfig.get();
		for (Opt o : Catalog.all()) if (o.feature) out.put(o.owner().title + "/" + o.title, o.isOn.test(c));
		return out;
	}

	@Test void yoursComesBackAsItWas() {
		GlassConfig c = GlassConfig.get();
		java.util.Random r = new java.util.Random(3);
		for (Packs.Pack p : Packs.all) {
			c.packMine.clear();
			for (Opt o : p.switches) o.setOn.accept(c, r.nextBoolean());
			if (p.level(c) != Packs.YOURS) continue;
			Map<String, Boolean> before = state();
			for (int l : List.of(Packs.FULL, Packs.QUIET, Packs.NORMAL, Packs.FULL)) p.set(c, l);
			p.set(c, Packs.YOURS);
			assertEquals(before, state(), p.page.title);
		}
	}

	@Test void aPackageOnlyTouchesItsOwnHarmlessSwitches() {
		GlassConfig c = GlassConfig.get();
		for (Packs.Pack p : Packs.all) for (int l = Packs.QUIET; l <= Packs.FULL; l++) {
			Map<String, Boolean> before = state();
			p.set(c, l);
			Map<String, Boolean> after = state();
			List<String> mine = p.switches.stream().map(o -> p.page.title + "/" + o.title).toList();
			for (String k : before.keySet()) assertTrue(before.get(k).equals(after.get(k)) || mine.contains(k), p.page.title + " changed " + k);
			for (Opt o : p.switches) {
				assertFalse(o.soft || o.playersOwn || o.apart, o.title);
				assertEquals(p.wants(o, l), o.isOn.test(c), p.page.title + ": " + o.title);
			}
		}
	}

	@Test void eachStepAddsAndNoneIsEmpty() {
		assertTrue(Packs.all.size() >= 20, "only " + Packs.all.size());
		int rows = 0;
		for (Packs.Pack p : Packs.all) {
			rows += p.switches.size();
			long was = 0;
			for (int l : p.levels) {
				long on = p.switches.stream().filter(o -> p.wants(o, l)).count();
				assertTrue(on > was, p.page.title + " " + Packs.NAMES[l]);
				was = on;
			}
			System.out.println("SKYPACK " + p.page.title + " " + p.levels.stream().map(l -> Packs.NAMES[l] + " " + p.switches.stream().filter(o -> p.wants(o, l)).count()).toList());
		}
		System.out.println("SKYPACK " + Packs.all.size() + " packages for " + rows + " switches");
	}

	@Test void thePackageStandsOverItsSwitches() {
		Page chat = Catalog.page("Chat");
		GlassConfig c = GlassConfig.get();
		List<Opt> seen = new ArrayList<>();
		for (Group g : chat.groups) for (Opt o : g.opts()) if (o.visible() && o.kind != Opt.Kind.LINK) seen.add(o);
		assertEquals("Package", seen.getFirst().title);
		assertTrue(seen.size() > 6, "and nothing is put away");
		// the row offers "Yours" once there is something of one's own
		Packs.Pack p = Packs.all.stream().filter(x -> x.page == chat).findFirst().orElseThrow();
		p.set(c, Packs.FULL);
		c.packMine.clear();
		assertEquals("Full", seen.getFirst().valueText());
		assertFalse(List.of(seen.getFirst().options()).contains("Yours"));
		p.switches.getFirst().toggle();
		assertEquals("Yours", seen.getFirst().valueText());
	}

	@Test void allOfThemAtOnce() {
		Opt every = Catalog.page("Packages").groups.getFirst().opts().getFirst();
		for (int l = 0; l < 3; l++) {
			every.pick(l);
			assertEquals(l, every.index(), Packs.NAMES[l]);
		}
	}
}
