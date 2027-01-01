package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.look.Easel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 28.12.2026: MINESHAFT, MINI-BOSS, DONE and READY come from their chat lines, whatever the effects are at. */
class TitlesStayTest {
	private final GlassConfig cfg = GlassConfig.get();
	private int effects;
	private String theme;
	private boolean mining, ready, slayer, portal, sounds;

	@BeforeEach
	void set() {
		effects = cfg.effects;
		theme = cfg.theme;
		mining = cfg.miningTitles;
		ready = cfg.pickaxeReadyTitle;
		slayer = cfg.slayerAlerts;
		portal = cfg.shaftPortal;
		sounds = cfg.luckSounds;
		cfg.theme = "glassy";
		cfg.miningTitles = cfg.pickaxeReadyTitle = cfg.slayerAlerts = cfg.shaftPortal = true;
		cfg.luckSounds = false;
		Titles.TURN.drop(c -> true);
	}

	@AfterEach
	void back() {
		cfg.effects = effects;
		cfg.theme = theme;
		cfg.miningTitles = mining;
		cfg.pickaxeReadyTitle = ready;
		cfg.slayerAlerts = slayer;
		cfg.shaftPortal = portal;
		cfg.luckSounds = sounds;
		Titles.useAt = 0;
		Titles.TURN.drop(c -> true);
	}

	/** 1.1.2027: USE ABILITY NOW says it all - READY neither stands in its way nor comes right after it. */
	@Test
	void useAbilityComesAlone() {
		Titles.onChat("Mining Speed Boost is now available!");
		assertEquals("READY", now());
		Titles.useAbility("Mining Speed Boost");
		assertEquals("USE ABILITY NOW", now());
		Titles.onChat("Mining Speed Boost is now available!");
		assertEquals("USE ABILITY NOW", now());
		assertEquals(0, Titles.TURN.waiting());
		Titles.TURN.drop(c -> true);
		Titles.useAt -= 6000; // later on READY is back
		Titles.onChat("Mining Speed Boost is now available!");
		assertEquals("READY", now());
	}

	private static String now() {
		var c = Titles.TURN.current(System.currentTimeMillis());
		return c == null ? "" : c.title;
	}

	@Test
	void doneAndReadyAreDrawn() throws Exception {
		for (int level = 0; level <= 2; level++) {
			cfg.effects = level;
			for (String[] t : new String[][] {{"DONE", "Mithril Miner Commission Complete! Visit the King to claim your rewards!"}, {"READY", "Mining Speed Boost is now available!"}}) {
				Titles.TURN.drop(c -> true);
				Titles.onChat(t[1]);
				assertEquals(t[0], now());
				Thread.sleep(250);
				Easel with = Easel.of(480, 270), empty = Easel.of(480, 270);
				Titles.render(with);
				assertTrue(empty.differs(with) > 200, t[0] + " at effects " + level);
			}
		}
	}

	@Test
	void whatYouMustActOnComesWithTheEffectsOff() {
		for (int level = 0; level <= 2; level++) {
			cfg.effects = level;
			Titles.TURN.drop(c -> true);
			LuckShow.alert("MINESHAFT", "a Glacite Mineshaft portal!", 0x55E6FF);
			assertEquals("MINESHAFT", now(), "effects " + level);
			Titles.TURN.drop(c -> true);
			LuckShow.alert("MINI-BOSS", "Revenant Champion", 0xFFA030);
			assertEquals("MINI-BOSS", now(), "effects " + level);
		}
	}

	@Test
	void doneIsNotCutByNewsAndComesAfterWhatMattersMore() throws Exception {
		cfg.effects = 0;
		Titles.onChat("Mithril Miner Commission Complete! Visit the King to claim your rewards!");
		Thread.sleep(950);
		Titles.news("BOSS SOON", "", 0xFFB454);
		assertEquals("DONE", now(), "it keeps its whole time");
		LuckShow.alert("MINESHAFT", "", 0x55E6FF);
		Titles.onChat("Mining Speed Boost is now available!");
		assertEquals("MINESHAFT", now());
		Thread.sleep(2300);
		assertEquals("READY", now(), "it waited");
	}
}
