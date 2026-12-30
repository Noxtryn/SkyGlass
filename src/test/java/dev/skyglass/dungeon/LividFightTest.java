package dev.skyglass.dungeon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.dungeon.LividFight.Trait;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import org.junit.jupiter.api.Test;

class LividFightTest {
	/** A ceiling: a red pattern of 60 blocks, and 200 white and red ones around it that never change. */
	private static Map<BlockPos, DyeColor> arena(DyeColor pattern) {
		Map<BlockPos, DyeColor> m = new HashMap<>();
		for (int i = 0; i < 60; i++) m.put(new BlockPos(i % 10, 100, i / 10), pattern);
		for (int i = 0; i < 200; i++) m.put(new BlockPos(i % 20, 90, 30 + i / 20), i % 2 == 0 ? DyeColor.RED : DyeColor.WHITE);
		return m;
	}

	@Test
	void theCeilingShowsTheRealOne() {
		LividFight f = new LividFight();
		f.begin(arena(DyeColor.RED));
		assertFalse(f.look(arena(DyeColor.RED)::get, false, 0));
		assertNull(f.real());
		assertTrue(f.look(arena(DyeColor.MAGENTA)::get, true, 330));
		assertEquals(Trait.CROSSED, f.real());
		assertFalse(f.look(arena(DyeColor.MAGENTA)::get, true, 334));
	}

	@Test
	void inMasterModeHeChanges() {
		LividFight f = new LividFight();
		f.begin(arena(DyeColor.RED));
		f.look(arena(DyeColor.LIME)::get, true, 330);
		assertEquals(Trait.SMILE, f.real());
		assertTrue(f.look(arena(DyeColor.RED)::get, true, 500)); // back to the red it had at first: still a change
		assertEquals(Trait.HOCKEY, f.real());
	}

	@Test
	void aRedOneIsKnownBecauseNothingChanges() {
		LividFight f = new LividFight();
		f.begin(arena(DyeColor.RED));
		assertFalse(f.look(arena(DyeColor.RED)::get, false, 300));
		assertFalse(f.look(arena(DyeColor.RED)::get, true, 330));
		assertFalse(f.look(arena(DyeColor.RED)::get, true, 360));
		assertTrue(f.look(arena(DyeColor.RED)::get, true, 372));
		assertEquals(Trait.HOCKEY, f.real());
		assertTrue(f.look(arena(DyeColor.BLUE)::get, true, 420)); // the ceiling was only late
		assertEquals(Trait.SCREAM, f.real());
	}

	@Test
	void aFewBlocksAreNoPattern() {
		LividFight f = new LividFight();
		f.begin(arena(DyeColor.RED));
		Map<BlockPos, DyeColor> now = arena(DyeColor.RED);
		for (int i = 0; i < 5; i++) now.put(new BlockPos(i, 100, 0), DyeColor.BLUE);
		assertFalse(f.look(now::get, false, 100));
		assertNull(f.real());
	}

	@Test
	void whileItChangesNothingIsSaid() {
		LividFight f = new LividFight();
		f.begin(arena(DyeColor.RED));
		Map<BlockPos, DyeColor> half = arena(DyeColor.RED);
		for (int i = 0; i < 30; i++) half.put(new BlockPos(i % 10, 100, i / 10), i % 2 == 0 ? DyeColor.BLUE : DyeColor.LIME);
		assertFalse(f.look(half::get, false, 100));
		assertTrue(f.look(arena(DyeColor.LIME)::get, true, 102));
		assertEquals(Trait.SMILE, f.real());
	}

	@Test
	void withoutTheStartNothingIsGuessed() {
		LividFight f = new LividFight();
		assertFalse(f.look(arena(DyeColor.BLUE)::get, true, 1000));
		assertNull(f.real());
	}

	private static Set<Trait> without(Trait... t) {
		Set<Trait> s = EnumSet.allOf(Trait.class);
		s.removeAll(List.of(t));
		return s;
	}

	@Test
	void theOneNobodyCopiesIsCalledBeforeTheCeiling() {
		LividFight f = new LividFight();
		f.begin(arena(DyeColor.RED));
		assertFalse(f.call(without(Trait.SCREAM, Trait.FROG, Trait.SMILE))); // they arrive one after the other
		assertFalse(f.call(without(Trait.SCREAM)));
		assertFalse(f.call(without(Trait.SCREAM)));
		assertNull(f.called());
		assertTrue(f.call(without(Trait.SCREAM)));
		assertEquals(Trait.SCREAM, f.called());
		assertNull(f.real()); // the ceiling has the last word
		assertFalse(f.call(without(Trait.FROG)));
		assertTrue(f.look(arena(DyeColor.BLUE)::get, true, 350));
		assertEquals(Trait.SCREAM, f.real());
		for (int i = 0; i < 5; i++) assertFalse(f.call(without(Trait.FROG))); // it is known: nothing to call any more
	}

	@Test
	void allNineOrTooFewAreNoCall() {
		LividFight f = new LividFight();
		f.begin(arena(DyeColor.RED));
		for (int i = 0; i < 2; i++) assertFalse(f.call(without(Trait.DOCTOR)));
		for (int i = 0; i < 10; i++) assertFalse(f.call(without())); // the ninth was only late
		for (int i = 0; i < 10; i++) assertFalse(f.call(without(Trait.DOCTOR, Trait.ARCADE)));
		assertNull(f.called());
	}

	@Test
	void theBlindnessOfHisShadowsAnnouncesAChange() {
		LividFight f = new LividFight();
		f.begin(arena(DyeColor.RED));
		assertFalse(f.blinded(0, 100, 50)); // some room before
		assertFalse(f.blinded(0, 40, 330));
		assertTrue(f.look(arena(DyeColor.BLUE)::get, true, 345));
		assertFalse(f.changing(346));
		assertFalse(f.blinded(0, 80, 400)); // Crossed Livid's own
		assertFalse(f.blinded(1, 40, 410));
		assertFalse(f.changing(411));
		assertTrue(f.blinded(0, 39, 500));
		assertTrue(f.changing(505));
		assertFalse(f.stayed(505));
		assertTrue(f.look(arena(DyeColor.LIME)::get, true, 516));
		assertTrue(f.announced());
		assertFalse(f.changing(517));
		assertFalse(f.stayed(700));
		assertTrue(f.blinded(0, 40, 800)); // and once he stays who he is
		assertFalse(f.changing(800 + LividFight.CHANGE));
		assertTrue(f.stayed(800 + LividFight.CHANGE));
		assertFalse(f.stayed(801 + LividFight.CHANGE));
		assertTrue(f.look(arena(DyeColor.RED)::get, true, 900));
		assertFalse(f.announced());
	}

	@Test
	void aNewBlindnessIsOneThatDoesNotRunDown() {
		LividFight f = new LividFight();
		assertFalse(f.freshlyBlind(0));
		assertTrue(f.freshlyBlind(40));
		for (int left = 39; left >= 0; left--) assertFalse(f.freshlyBlind(left), "left " + left);
		assertTrue(f.freshlyBlind(80)); // Crossed Livid's
		for (int left = 79; left > 50; left--) assertFalse(f.freshlyBlind(left));
		assertTrue(f.freshlyBlind(39)); // his, while that one still runs: it is shorter than what is left
		assertFalse(f.freshlyBlind(38));
		assertFalse(f.freshlyBlind(0)); // milk
	}

	@Test
	void whoComesLateKnowsHowFarHeIs() {
		assertEquals(0, LividFight.spoken("[BOSS] Livid: Welcome, you've arrived right on time. I am Livid, the Master of Shadows."));
		assertEquals(190, LividFight.spoken("[BOSS] Livid: I can now turn those Spirits into shadows of myself, identical to their creator."));
		assertEquals(260, LividFight.spoken("[BOSS] Livid: I respect you for making it to here, but I'll be your undoing."));
	}

	@Test
	void aTagTellsByItsColour() {
		assertEquals(Trait.SCREAM, Trait.coloured(Component.literal("\u00a7e\ufd3e \u00a79\u00a7lLivid\u00a7r \u00a7a600M\u00a7c\u2764 \u00a7e\ufd3f")));
		assertEquals(Trait.CROSSED, Trait.coloured(Component.literal("\u00a7dLivid \u00a7a600M")));
		Component styled = Component.empty().append(Component.literal("< ").withColor(0xFFFF55)).append(Component.literal("Livid ").withColor(0x00AA00)).append(Component.literal("600M"));
		assertEquals(Trait.FROG, Trait.coloured(styled));
		assertNull(Trait.coloured(Component.literal("Livid 600M")));
		assertNull(Trait.coloured(Component.literal("\u00a76Livid Dagger"))); // gold is none of the nine
		assertNull(Trait.coloured(Component.literal("\u00a7cZombie")));
	}

	@Test
	void namesAndDyes() {
		assertEquals(Trait.CROSSED, Trait.in("Crossed Livid"));
		assertEquals(Trait.ARCADE, Trait.in("﴾ Arcade Livid 600M❤ ﴿"));
		assertNull(Trait.in("Livid"));
		assertNull(Trait.in("Frog"));
		assertEquals(DyeColor.MAGENTA, LividFight.dye("magenta_terracotta"));
		assertEquals(DyeColor.LIGHT_GRAY, LividFight.dye("light_gray_concrete"));
		assertEquals(DyeColor.RED, LividFight.dye("red_stained_glass"));
		assertNull(LividFight.dye("red_mushroom_block"));
		assertNull(LividFight.dye("stone_bricks"));
		for (DyeColor d : DyeColor.values()) if (d != DyeColor.BLACK && d != DyeColor.BROWN && d != DyeColor.ORANGE) assertTrue(Trait.of(d) != null, d.getName());
	}
}
