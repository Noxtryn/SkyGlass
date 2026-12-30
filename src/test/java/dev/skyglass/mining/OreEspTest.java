package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import dev.skyglass.board.Island;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Which ores and gemstones can be chosen for the ESP, and where each of them shows. */
class OreEspTest {
	@BeforeAll
	static void minecraft() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		assumeFalse(OreEsp.KINDS.isEmpty(), "the legit edition has no ore ESP");
	}

	private static List<OreEsp.Kind> of(String name) {
		return OreEsp.KINDS.stream().filter(k -> k.name().equals(name)).toList();
	}

	@Test
	void everyKindHasItsOwnSwitch() {
		Set<String> keys = new HashSet<>(), rows = new HashSet<>();
		for (OreEsp.Kind k : OreEsp.KINDS) {
			assertTrue(keys.add(k.key()), k.key());
			assertTrue(rows.add(k.area() + " " + k.name()), k.name() + " twice in a group");
		}
	}

	/** Eight gemstones are chosen for the Crystal Hollows and for the Glacite Tunnels with their mineshafts, for each place on its own. */
	@Test
	void theHollowsGemstonesInTheTunnelsToo() {
		Block[] glass = {Blocks.STAINED_GLASS.red(), Blocks.STAINED_GLASS.orange(), Blocks.STAINED_GLASS.purple(), Blocks.STAINED_GLASS.lime(),
				Blocks.STAINED_GLASS.lightBlue(), Blocks.STAINED_GLASS.yellow(), Blocks.STAINED_GLASS.magenta(), Blocks.STAINED_GLASS.white()};
		Block[] panes = {Blocks.STAINED_GLASS_PANE.red(), Blocks.STAINED_GLASS_PANE.orange(), Blocks.STAINED_GLASS_PANE.purple(),
				Blocks.STAINED_GLASS_PANE.lime(), Blocks.STAINED_GLASS_PANE.lightBlue(), Blocks.STAINED_GLASS_PANE.yellow(),
				Blocks.STAINED_GLASS_PANE.magenta(), Blocks.STAINED_GLASS_PANE.white()};
		String[] names = {"Ruby", "Amber", "Amethyst", "Jade", "Sapphire", "Topaz", "Jasper", "Opal"};
		for (int i = 0; i < names.length; i++) {
			List<OreEsp.Kind> both = of(names[i]);
			assertEquals(List.of(OreEsp.HOLLOWS, OreEsp.TUNNELS), both.stream().map(OreEsp.Kind::area).toList(), names[i]);
			OreEsp.Kind hollows = both.get(0), tunnels = both.get(1);
			assertEquals(hollows.color(), tunnels.color(), names[i]);
			for (OreEsp.Kind k : both) {
				assertTrue(k.blocks().test(glass[i].defaultBlockState()) && k.blocks().test(panes[i].defaultBlockState()), names[i]);
				assertFalse(k.blocks().test(Blocks.STAINED_GLASS.brown().defaultBlockState()), names[i]);
			}
			int past = CommissionGuide.TUNNELS_MIN_Z;
			assertTrue(OreEsp.belongs(tunnels, Island.DWARVEN, past) && OreEsp.belongs(tunnels, Island.MINESHAFT, 0), names[i]);
			assertFalse(OreEsp.belongs(tunnels, Island.DWARVEN, past - 1), "the Base Camp's glass is decoration");
			assertFalse(OreEsp.belongs(tunnels, Island.HOLLOWS, past) || OreEsp.belongs(hollows, Island.DWARVEN, past) || OreEsp.belongs(hollows, Island.MINESHAFT, 0), names[i]);
		}
	}

	/** Every gemstone {@code /sg goto} leads to in the tunnels can be shown there by the ESP too. */
	@Test
	void whatTheWayLeadsToCanBeShown() {
		for (TunnelOres.Ore o : java.util.stream.Stream.concat(TunnelOres.ORES.stream(), TunnelOres.UNLISTED.stream()).toList()) {
			assertTrue(of(o.name()).stream().anyMatch(k -> k.area() == OreEsp.TUNNELS || k.area() == OreEsp.DWARVEN), o.name());
		}
	}
}
