package dev.skyglass.dungeon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.dungeon.ProfessorFight.Attack;
import dev.skyglass.dungeon.ProfessorFight.Kind;
import dev.skyglass.dungeon.ProfessorFight.Timer;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The lines are the ones Hypixel sends (the public wiki has them), the times the measured ones. */
class ProfessorFightTest {
	private static final String BEATEN = "[BOSS] The Professor: Oh? You found my Guardians' one weakness?", NEXT = "[BOSS] The Professor: Even if you took my barrier down, I can still fight.",
			ULTIMATE = "[BOSS] The Professor: I see. You have forced me to use my ultimate technique.";

	private static Timer timer(ProfessorFight f, double now, double ping) {
		return f.timer(now, ProfessorFight.LANDING, ping, 0, true, true);
	}

	@Test
	void theCastComesFourSecondsAfterHisLineLessThePing() {
		ProfessorFight f = new ProfessorFight(true);
		assertNull(timer(f, 990, 0));
		f.line(BEATEN, 1000);
		Timer t = timer(f, 1000, 0);
		assertEquals(Kind.CAST, t.kind());
		assertEquals(4.0, t.left(), 1e-9);
		assertEquals(4.0, t.of(), 1e-9);
		assertEquals(3.9, timer(f, 1000, 2).left(), 1e-9); // 100 ms ping: a tenth earlier
		// cast in that moment, it freezes him 5 ticks after his landing - whatever the ping is
		for (double ping : new double[] {0, 1.6, 4}) {
			double click = 1000 + f.castIn(1000, ProfessorFight.LANDING, ping, 0), arrives = click + ping; // his line and your click: one round trip
			assertEquals(1000 + 180, arrives + 100, 1e-9);
		}
	}

	@Test
	void whatYouAddMakesItEarlierOrLater() {
		ProfessorFight f = new ProfessorFight(true);
		f.line(BEATEN, 0);
		assertEquals(76, f.castIn(0, 175, 0, 4), 1e-9);
		assertEquals(84, f.castIn(0, 175, 0, -4), 1e-9);
	}

	@Test
	void hisSecondLineIsEnoughAndNeverStartsItAgain() {
		ProfessorFight f = new ProfessorFight(false);
		f.line(NEXT, 1061);
		assertEquals(80 - 61, f.castIn(1061, 175, 0, 0), 1e-9);
		ProfessorFight g = new ProfessorFight(false);
		g.line(BEATEN, 1000);
		g.line(NEXT, 1070); // he spoke a little later this time: the first line counts
		assertEquals(80, g.castIn(1000, 175, 0, 0), 1e-9);
	}

	@Test
	void afterTheCastTheFreezeIsCountedAndHowLongItLasts() {
		ProfessorFight f = new ProfessorFight(true);
		f.line(BEATEN, 0);
		f.cast(78);
		Timer t = timer(f, 78, 2);
		assertEquals(Kind.CHARGING, t.kind());
		assertEquals(5.1, t.left(), 1e-9);
		t = timer(f, 181, 2);
		assertEquals(Kind.FROZEN, t.kind());
		assertEquals(9.95, t.left(), 1e-9);
		assertNull(timer(f, 381, 2));
	}

	@Test
	void aClickThatDidNothingDoesNotCount() {
		ProfessorFight f = new ProfessorFight(true);
		f.line(BEATEN, 0);
		f.cast(50);
		f.line("This ability is on cooldown for 3s.", 52);
		assertEquals(Kind.CAST, timer(f, 53, 0).kind());
		f.cast(80);
		f.line("You do not have enough mana to do this!", 82);
		assertEquals(Kind.CAST, timer(f, 83, 0).kind());
		f.cast(84);
		assertEquals(Kind.CHARGING, timer(f, 85, 0).kind());
		f.cast(120); // again while it charges: the first one counts
		assertEquals(184, f.freezeAt(0), 1e-9);
	}

	@Test
	void aCastTooFarAwaySaysSo() {
		ProfessorFight f = new ProfessorFight(true);
		f.line(BEATEN, 0);
		f.cast(80);
		f.missed();
		assertEquals(Kind.MISSED, timer(f, 185, 0).kind());
		assertNull(timer(f, 215, 0));
	}

	@Test
	void theGiantHasItsOwnCountdown() {
		ProfessorFight f = new ProfessorFight(true);
		f.line(BEATEN, 0);
		f.cast(80);
		f.line(ULTIMATE, 264); // the freeze still lasts, but he is another one now
		Timer t = timer(f, 264, 0);
		assertEquals(Kind.GIANT, t.kind());
		assertEquals(8.7, t.left(), 1e-9);
		assertNull(timer(f, 264 + 174, 0));
	}

	@Test
	void theFirstGuardianThatComesBackIsCounted() {
		ProfessorFight f = new ProfessorFight(true);
		f.tags(List.of("☠ 06s ☠", "﴾ Chaos Guardian 98M❤ ﴿", "☠ 04s ☠", "Laser Guardian 81.9M❤"));
		Timer t = timer(f, 10, 0);
		assertEquals(Kind.DOWN, t.kind());
		assertEquals("2 of 4 down", t.label());
		assertEquals(4, t.left());
		f.tags(List.of("Chaos Guardian 98M❤"));
		assertNull(timer(f, 11, 0));
		f.tags(List.of("☠ 06s ☠"));
		f.line(BEATEN, 20); // all of them are beaten: now the staff
		assertEquals(Kind.CAST, timer(f, 20, 0).kind());
	}

	@Test
	void theBeamAndTheHealAreCounted() {
		ProfessorFight f = new ProfessorFight(true);
		f.tags(List.of("⚠ CHARGING BEAM 08s ⚠"));
		assertEquals("Focus Beam", timer(f, 0, 0).label());
		assertEquals(8, timer(f, 0, 0).left());
		f.tags(List.of());
		f.line("WARNING! The Healthy Guardian is preparing to heal its teammates with Giga Heal! Stop it quickly!", 100);
		assertEquals(8, timer(f, 100, 0).left(), 1e-9);
		assertEquals(10, heal(new ProfessorFight(false)).left(), 1e-9);
		assertNull(timer(f, 261, 0));
	}

	private static Timer heal(ProfessorFight f) {
		f.line("WARNING! The Healthy Guardian is preparing to heal its teammates with Giga Heal! Stop it quickly!", 0);
		return timer(f, 0, 0);
	}

	@Test
	void theWarningsAreKnown() {
		assertEquals(Attack.DISCHARGE, Attack.of("⚡ WARNING! The Chaos Guardian is preparing to use Discharge! Move away! ⚡"));
		assertEquals(Attack.HEAL, Attack.of("WARNING! The Healthy Guardian is preparing to heal its teammates with Giga Heal! Stop it quickly!"));
		assertEquals(Attack.TNT, Attack.of("WARNING! The Reinforced Guardian is preparing a volley of TNT! Move away!"));
		assertEquals(Attack.BEAM, Attack.of("⚠ The Laser Guardian is charging up their Focus Beam! ⚠"));
		assertNull(Attack.of("The Laser Guardian has overheated and is cooling down!"));
	}

	@Test
	void eachPartHasItsSwitch() {
		ProfessorFight f = new ProfessorFight(true);
		f.line(BEATEN, 0);
		assertNull(f.timer(0, 175, 0, 0, false, true));
		f.line(ULTIMATE, 100);
		assertNull(f.timer(100, 175, 0, 0, true, false));
		assertEquals(Kind.GIANT, f.timer(100, 175, 0, 0, false, true).kind());
	}

	@Test
	void hisLandingIsMeasured() {
		ProfessorFight.Landing l = new ProfessorFight.Landing();
		double found = Double.NaN;
		for (int t = 100; t < 230; t++) {
			double y = t < 161 ? 80 + 0.2 * Math.sin(t) : Math.max(70, 80 - 0.05 * (t - 160) * (t - 160)); // floats, falls, stands from tick 175 on
			double v = l.feed(t, y);
			if (v == v) {
				assertTrue(found != found, "only once");
				found = v;
			}
		}
		assertEquals(175, found, 1);
	}

	@Test
	void aTagThatOnlyFloatsOrFallsAtTheWrongTimeTeachesNothing() {
		ProfessorFight.Landing still = new ProfessorFight.Landing(), late = new ProfessorFight.Landing();
		for (int t = 100; t < 260; t++) {
			assertTrue(Double.isNaN(still.feed(t, 80)));
			assertTrue(Double.isNaN(late.feed(t, t < 215 ? 80 : 70)));
		}
	}

	@Test
	void theMiddleOfTheLastRunsCounts() {
		assertEquals(175, ProfessorFight.middle(List.of()));
		assertEquals(173, ProfessorFight.middle(List.of(171.0)));
		assertEquals(172, ProfessorFight.middle(List.of(171.0, 172.0)));
		assertEquals(172, ProfessorFight.middle(List.of(171.0, 172.0, 199.0)));
	}
}
