package dev.skyglass.look;

import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Theme;
import dev.skyglass.ui.Widget;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 31.12.2026: the Gemstone Shafting card beside the mining card, over snow and in a cave, in both themes. */
class GemCardLook {
	@BeforeAll static void boot() {
		LookTest.boot();
	}

	@AfterEach void clean() throws Exception {
		Cards.shaft = false;
		dev.skyglass.mining.ShaftHunt.reset();
		dev.skyglass.mining.CorpseProfit.reset();
		Stage.set(Class.forName("dev.skyglass.mining.ShaftLog"), "data", null);
		on("");
		Theme.hud = false;
		LookTest.back();
		dev.skyglass.mining.GemFocus.reset();
	}

	@Test void besideTheMiningCard() throws Exception {
		GlassConfig cfg = GlassConfig.get();
		for (String theme : new String[] {"glassy", "classic"}) for (String world : new String[] {"snow", "cave"}) {
			cfg.theme = theme;
			Cards.shaft = false;
			Easel e = Easel.of(600, 345);
			e.world = world;
			e.world();
			Theme.hud = true;
			on("Dwarven Mines");
			List<Widget> tunnels = Cards.profit(e.font()); // mining of all time, gemstones of the session, gemstones of all time
			on("Mineshaft");
			Cards.shaft = true;
			List<Widget> cards = List.of(tunnels.get(1), Cards.profit(e.font()).get(1), tunnels.get(2));
			for (int i = 0; i < 3; i++) {
				System.out.println(theme + " " + i + " height " + cards.get(i).height());
				assertTrue(cards.get(i).height() < 330, "it fits the screen " + cards.get(i).height());
				cards.get(i).show(e, e.font(), 8 + 196 * i, 8);
			}
			Theme.hud = false;
			e.save("gemshaft-" + theme + "-" + world);
		}
	}

	private static void on(String island) throws Exception {
		Stage.call(Class.forName("dev.skyglass.board.ModApi"), "location", "mini7F", "SKYBLOCK", "", island);
	}
}
