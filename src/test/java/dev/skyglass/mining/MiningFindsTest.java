package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import dev.skyglass.board.Island;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Phase 4 of the mining sprint: pity per block, the mineshafts of all time, the best finds, and the fossil solver's next tile. */
class MiningFindsTest {
	@Test
	void gemstoneSoundOnlyWhereTheGlassIsMineable() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		var ruby = Blocks.STAINED_GLASS.red().defaultBlockState();
		var onyx = Blocks.STAINED_GLASS_PANE.black().defaultBlockState();
		assertTrue(PityBlock.gemstone(ruby, Island.HOLLOWS, 0));
		for (var gem : java.util.List.of(Blocks.STAINED_GLASS.black(), Blocks.STAINED_GLASS.blue(), Blocks.STAINED_GLASS.brown(), Blocks.STAINED_GLASS.green(),
				Blocks.STAINED_GLASS_PANE.black(), Blocks.STAINED_GLASS_PANE.blue(), Blocks.STAINED_GLASS_PANE.brown(), Blocks.STAINED_GLASS_PANE.green())) {
			assertTrue(PityBlock.gemstone(gem.defaultBlockState(), Island.MINESHAFT, 0));
			assertTrue(PityBlock.gemstone(gem.defaultBlockState(), Island.DWARVEN, CommissionGuide.TUNNELS_MIN_Z + 10));
		}
		assertTrue(PityBlock.gemstone(onyx, Island.MINESHAFT, 0));
		assertTrue(PityBlock.gemstone(onyx, Island.DWARVEN, CommissionGuide.TUNNELS_MIN_Z));
		assertFalse(PityBlock.gemstone(onyx, Island.DWARVEN, CommissionGuide.TUNNELS_MIN_Z - 1));
		assertFalse(PityBlock.gemstone(ruby, Island.HUB, 0));
		assertFalse(PityBlock.gemstone(Blocks.GLASS.defaultBlockState(), Island.HOLLOWS, 0));
		assertFalse(PityBlock.gemstone(Blocks.STAINED_GLASS.gray().defaultBlockState(), Island.HOLLOWS, 0));
	}

	@Test
	void pityPerBlock() {
		PityBlock.Ore umber = new PityBlock.Ore("Umber", 4, true);
		assertEquals(90, PityBlock.left(umber, 1640, 2000));
		assertEquals("+4 · 90 left", PityBlock.row(umber, 1640, 2000)[1]);
		assertEquals("25 left · 32% Umber", PityBlock.row(umber, 1900, 2000)[1]);
		assertEquals("+4 · 25 left", PityBlock.row(new PityBlock.Ore("Glacite", 4, false), 1900, 2000)[1], "no mineshaft of Glacite");
		assertEquals(0, PityBlock.left(umber, 2000, 2000));
	}

	@Test
	void mineshaftsOfAllTime() {
		ShaftStats.Saved s = new ShaftStats.Saved();
		assertEquals(1, ShaftStats.lines(s).size());
		ShaftStats.count(s, "FAIR", '1');
		ShaftStats.count(s, "JADE", '1');
		ShaftStats.count(s, "RUBY", 'C');
		ShaftStats.count(s, "JADE", '1');
		assertEquals(3, ShaftStats.ago(s, "FAIR"));
		assertEquals(0, ShaftStats.ago(s, "JADE"));
		assertEquals(-1, ShaftStats.ago(s, "ONYX"));
		List<String> l = ShaftStats.lines(s);
		assertEquals("Your mineshafts: 4, 1 with a Gemstone Crystal", l.get(0));
		assertEquals("Jade: 2 · the last one", l.get(1));
	}

	@Test
	void bestFinds() {
		Finds.reset();
		Finds.add("☘ Fine Citrine Gemstone x2", 60_000);
		Finds.add("☘ Flawed Citrine Gemstone x20", 8_000);
		Finds.add("Glacite Powder x1,500", 0);
		Finds.add("Ugly Fossil", 0);
		Finds.add("+4 Enchanted Umber", 50_000);
		List<Finds.Find> b = Finds.best();
		assertEquals(List.of("Ugly Fossil", "Fine Citrine Gemstone", "Enchanted Umber"), b.stream().map(f -> f.name).toList());
		assertEquals(2, b.get(1).count);
		assertEquals(4, b.get(2).count);
		Finds.reset();
		assertEquals(1500, Excavations.amount("Glacite Powder x1,500"));
		assertEquals(20, Excavations.amount("Fossil Essence x20"));
	}

	/** Digs every fossil in every place: {average clicks, most clicks}. */
	private static double[] dig(boolean plain) {
		List<FossilSolver.Placement> all = FossilSolver.all();
		double sum = 0, weight = 0;
		int most = 0;
		for (FossilSolver.Placement hidden : all) {
			List<FossilSolver.Placement> fits = new ArrayList<>(all);
			boolean[] dirt = new boolean[FossilSolver.COLS * FossilSolver.ROWS], piece = new boolean[dirt.length];
			java.util.Arrays.fill(dirt, true);
			for (int c : hidden.cells()) piece[c] = true;
			int found = 0, clicks = 0;
			while (found < hidden.cells().length) {
				int at = plain ? likeliest(fits, dirt) : FossilSolver.pick(fits, dirt);
				assertTrue(at >= 0 && dirt[at], "there is always a tile to dig");
				dirt[at] = false;
				clicks++;
				if (piece[at]) found++;
				boolean hit = piece[at], first = hit && found == 1;
				fits.removeIf(p -> {
					boolean in = false;
					for (int c : p.cells()) if (c == at) in = true;
					return in != hit || first && p.kind() != hidden.kind(); // the first piece tells the size, so the kind
				});
			}
			sum += clicks * hidden.weight();
			weight += hidden.weight();
			most = Math.max(most, clicks);
		}
		return new double[] {sum / weight, most};
	}

	/** As it was: the first of the likeliest tiles. */
	private static int likeliest(List<FossilSolver.Placement> fits, boolean[] dirt) {
		double[] sum = new double[dirt.length];
		for (FossilSolver.Placement p : fits) for (int c : p.cells()) if (dirt[c]) sum[c] += p.weight();
		int best = -1;
		for (int i = 0; i < sum.length; i++) if (sum[i] > 0 && (best < 0 || sum[i] > sum[best])) best = i;
		return best;
	}

	@Test
	void theSolverNeedsNoMoreClicks() {
		double[] old = dig(true), now = dig(false);
		String all = "first of the likeliest " + old[0] + " / " + old[1] + "; ties looked ahead " + now[0] + " / " + now[1];
		System.out.println("Fossil solver: " + all);
		assertTrue(now[0] <= old[0] + 1e-9 && now[1] <= old[1], all);
	}
}
