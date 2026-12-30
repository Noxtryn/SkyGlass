package dev.skyglass.dungeon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.dungeon.BossFights.Sign;
import dev.skyglass.dungeon.ProfessorFight.Kind;
import dev.skyglass.dungeon.ProfessorFight.Timer;
import dev.skyglass.gui.Theme;
import dev.skyglass.look.Easel;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class BossFightsTest {
	@BeforeAll
	static void minecraft() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	@Test
	void whatIsThrownComesDownWhereTheGameLetsItFall() {
		// a block of TNT thrown up and forward over a floor at height 64
		Vec3 at = BossFights.land(new Vec3(0, 70, 0), new Vec3(0.4, 0.5, 0), 0.98, 0.04, 100, (a, b) -> {
			if (b.y > 64) return null;
			double t = (a.y - 64) / (a.y - b.y);
			return new Vec3(a.x + (b.x - a.x) * t, 64, a.z);
		});
		double y = 70, vy = 0.5, x = 0, vx = 0.4; // the same with numbers alone
		while (true) {
			vy -= 0.04;
			if (y + vy <= 64) break;
			x += vx;
			y += vy;
			vx *= 0.98;
			vy *= 0.98;
		}
		assertEquals(64, at.y, 1e-9);
		assertEquals(x + vx * (y - 64) / -vy, at.x, 1e-9);
		assertNull(BossFights.land(Vec3.ZERO, new Vec3(0, 1, 0), 0.99, 0.05, 100, (a, b) -> null), "nothing below: no ring");
	}

	@Test
	void theSpotBehindLividLeadsToThePortal() {
		Vec3 portal = new Vec3(0, 70, 0), him = new Vec3(10, 70, 0), spot = Livid.behind(him, portal);
		assertEquals(12.5, spot.x, 1e-9);
		assertEquals(0, spot.z, 1e-9);
		assertNull(Livid.behind(portal, portal));
		assertNull(Livid.behind(new Vec3(60, 70, 0), portal));
	}

	@Test
	void theSmallTimerSaysItShortly() {
		Sign s = Professor.sign(new Timer(Kind.CAST, "Fire Freeze", 2.46, 4));
		assertEquals("2.5", s.big());
		assertEquals(0.615, s.part(), 1e-9);
		assertEquals("NOW", Professor.sign(new Timer(Kind.CAST, "Fire Freeze", 0, 4)).big());
		assertEquals("4s", Professor.sign(new Timer(Kind.DOWN, "2 of 4 down", 4, 7)).big());
		assertTrue(Professor.sign(new Timer(Kind.MISSED, "", 0, 0)).part() < 0);
	}

	/** A line counts once, whether the network's thread sees it first or the game's alone (one inside a bundle). */
	@Test
	void aLineCountsOnce() throws Exception {
		var lines = BossFights.class.getDeclaredField("LINES");
		lines.setAccessible(true);
		var queue = (java.util.Queue<?>) lines.get(null);
		queue.clear();
		var said = new ClientboundSystemChatPacket(Component.literal("§c[BOSS] The Professor§f: Oh? You found my Guardians' one weakness?"), false);
		BossFights.said(said, false);
		BossFights.said(said, true);
		assertEquals(1, queue.size());
		BossFights.said(said, true);
		assertEquals(2, queue.size());
		BossFights.said(new ClientboundSystemChatPacket(Component.literal("[MVP+] someone: [BOSS] The Professor: hello"), false), false);
		BossFights.said(new ClientboundSystemChatPacket(Component.literal("[BOSS] The Professor: above the hotbar"), true), false);
		assertEquals(2, queue.size());
		queue.clear();
	}

	/** The timer in both themes: what it shows before the cast, in the moment, after it, and for the Guardians. The pictures lie in build/look. */
	@Test
	void theTimerInBothThemes() throws Exception {
		GlassConfig c = GlassConfig.get();
		String theme = c.theme;
		boolean hides = c.hudHideOnTab;
		c.hudHideOnTab = false;
		Timer[] all = {new Timer(Kind.CAST, "Fire Freeze", 2.4, 4), new Timer(Kind.CAST, "Fire Freeze", 0, 4), new Timer(Kind.CHARGING, "Freezes in", 3.1, 5), new Timer(Kind.FROZEN, "Frozen", 8.6, 10),
				new Timer(Kind.DOWN, "2 of 4 down", 4, 7), new Timer(Kind.GIANT, "Giant", 5.3, 8.7), new Timer(Kind.MISSED, "", 0, 0)};
		try {
			for (String id : new String[] {"glassy", "classic"}) {
				c.theme = id;
				Easel e = Easel.of(960, 600);
				e.world();
				Theme.hud = true;
				for (int i = 0; i < all.length + 1; i++) {
					e.pose().pushMatrix();
					e.pose().translate(-330 + i % 4 * 220, i / 4 * 90 - 60);
					BossFights.draw(e, e.font(), i < all.length ? Professor.sign(all[i]) : new Sign("WRONG", "A shadow is in the way", -1, 0xFF5C5C));
					e.pose().popMatrix();
				}
				e.save("boss-timer-" + id);
			}
		} finally {
			Theme.hud = false;
			c.theme = theme;
			c.hudHideOnTab = hides;
		}
	}
}
