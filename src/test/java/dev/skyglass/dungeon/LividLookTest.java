package dev.skyglass.dungeon;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.dungeon.BossFights.Sign;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.look.Easel;
import org.junit.jupiter.api.Test;

/** What stands around the crosshair in Livid's fight, in both themes: the signs, and the arcs of the shadows that come at you. The pictures lie in build/look. */
class LividLookTest {
	@Test
	void theSignsAndTheArcs() throws Exception {
		GlassConfig c = GlassConfig.get();
		String theme = c.theme;
		boolean hides = c.hudHideOnTab;
		c.hudHideOnTab = false;
		Sign[] all = {new Sign(LividAim.with("WRONG", LividAim.LEFT), "Step left", -1, 0xFF5C5C), new Sign(LividAim.with("DODGE", LividAim.RIGHT), "Wither Skull", -1, 0xFF5C5C), new Sign("HOLD", "He is changing", -1, 0xFFB454),
				new Sign("STOP", "Frog is nearly dead", -1, 0xFFB454), new Sign(LividAim.BACK, "He comes there", -1, LividFight.Trait.SCREAM.rgb), null};
		float[][] shadows = {{-70, 3}, {25, 9}, {180, 5}, {130, 14}};
		try {
			for (String id : new String[] {"glassy", "classic"}) {
				c.theme = id;
				Easel e = Easel.of(960, 600);
				e.world();
				Theme.hud = true;
				float cx = e.guiWidth() / 2f, cy = e.guiHeight() / 2f;
				for (int i = 0; i < all.length; i++) {
					e.pose().pushMatrix();
					e.pose().translate(-150 + i % 3 * 150, i / 3 * 130 - 70);
					Glass.begin();
					Glass.rect(e, (int) cx - 4, (int) cy, (int) cx + 5, (int) cy + 1, 0xFFFFFFFF);
					Glass.rect(e, (int) cx, (int) cy - 4, (int) cx + 1, (int) cy + 5, 0xFFFFFFFF);
					for (int k = 0; k < (i == 1 ? 1 : shadows.length); k++) LividEsp.arc(e, cx, cy, shadows[k][0], shadows[k][1]);
					Glass.end(e);
					if (all[i] != null) BossFights.draw(e, e.font(), all[i]);
					e.pose().popMatrix();
				}
				e.save("livid-" + id);
			}
		} finally {
			Theme.hud = false;
			c.theme = theme;
			c.hudHideOnTab = hides;
		}
	}
}
