package dev.skyglass.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardTracker;
import dev.skyglass.board.Rates;
import dev.skyglass.combat.SlayerHelper;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.events.Hoppity;
import dev.skyglass.fishing.SeaCreatures;
import dev.skyglass.hud.HudLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 27.12.2026: the slayer card lay over a dungeon's map. The sidebar of a dungeon does not show the quest, so SkyGlass went on counting it from the
 * combat XP in the action bar, and three kills in the dungeon were three for the quest. Here the whole way runs without the game - from the
 * sidebar and the action bar to the card - once where the quest is done and once where it is not.
 */
class SlayerCardTest {
	private static final String SPIDER = "§4Tarantula Broodfather V", WOLF = "§4Sven Packmaster IV";
	private long t = 1_000_000;
	private Easel paper;
	private boolean fishing, goal, tab;

	@BeforeAll
	static void minecraft() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		var all = net.minecraft.data.registries.VanillaRegistries.createLookup(); // #mc26.2
		//#mc26.3 var all = net.minecraft.data.registries.VanillaRegistries.createWorldLookup();
		for (var p : net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(all)) p.apply();
	}

	@BeforeEach
	void aPlayer() throws Exception {
		clock(() -> t);
		paper = Easel.of(960, 600);
		Easel.set(Minecraft.class, Minecraft.getInstance(), "player", Easel.bare(LocalPlayer.class));
		GlassConfig cfg = GlassConfig.get();
		fishing = cfg.fishingTracker;
		goal = cfg.slayerGoalRows;
		tab = cfg.hudHideOnTab;
		cfg.slayerGoalRows = false;
		cfg.hudHideOnTab = false; // that one asks the game's keys
		Stage.set(SlayerHelper.class, "failed", false);
		Stage.set(SlayerHelper.class, "lastDrop", "");
		// what another board left behind: its tab list says where it was, and that must not be where the next one is
		BoardReader.setDemo(new BoardReader.Demo("§e§lSKYBLOCK", List.of("§712/27/26 §8m7F", "§7⏣ §bDwarven Mines"), List.of("Area: Dwarven Mines"), null));
		BoardReader.state();
	}

	@AfterEach
	void leave() throws Exception {
		GlassConfig.get().fishingTracker = fishing;
		GlassConfig.get().slayerGoalRows = goal;
		GlassConfig.get().hudHideOnTab = tab;
		Stage.set(SlayerHelper.class, "lastDrop", "");
		Stage.set(SlayerHelper.class, "lastSlayAt", 0L);
		Stage.set(SeaCreatures.class, "lastCatch", 0L);
		Stage.set(Hoppity.class, "lastEggAt", 0L);
		Stage.set(dev.skyglass.events.Diana.class, "lastAt", 0L);
		BoardReader.slayerChat("SLAYER QUEST FAILED!"); // nothing is kept for the next test
		BoardReader.setDemo(null);
		on("");
		clock(System::currentTimeMillis);
		Easel.leave();
	}

	private static void clock(java.util.function.LongSupplier c) throws Exception {
		Stage.set(Rates.class, "clock", c);
	}

	/** What the Hypixel Mod API says: the island you are on. */
	private static void on(String island) throws Exception {
		Stage.call(Class.forName("dev.skyglass.board.ModApi"), "location", "mini7F", "SKYBLOCK", "", island);
	}

	/** The sidebar of now, read as the game's would be; {@code quest} the lines of the quest, or none where the game leaves them out. */
	private static void sidebar(String place, String clock, String... quest) {
		List<String> l = new ArrayList<>(List.of("§712/27/26 §8m7F", " ", "Late Winter 3rd", "§7" + clock, "§7⏣ §b" + place, "  ", "Purse: §61,234", "   "));
		l.addAll(List.of(quest));
		l.addAll(List.of("    ", "§ewww.hypixel.net"));
		BoardReader.setDemo(new BoardReader.Demo("§e§lSKYBLOCK", l, List.of(), null), true);
		BoardReader.state();
	}

	private static void quest(String place, String boss, int kills, int of) {
		sidebar(place, "11:50pm", "Slayer Quest", boss, "§7(§e" + kills + "§7/§c" + of + "§7) §7Kills");
	}

	/** So many mobs die where the sidebar says nothing of the quest: each gives combat XP, ten seconds apart. */
	private void killsWithout(String place, int n) {
		for (int i = 1; i <= n; i++) {
			t += 10_000;
			BoardTracker.onMessage("+80 Combat (" + (20 + i) + ".5%)", true);
			sidebar(place, "10:" + (10 + i) + "pm");
		}
	}

	private boolean visible(String card) throws Exception {
		((Map<?, ?>) Stage.field(HudLayout.class, "SEEN").get(null)).clear();
		Stage.set(SlayerHelper.class, "session", null);
		SlayerHelper.render(paper);
		SeaCreatures.render(paper);
		Hoppity.render(paper);
		return HudLayout.visible(card);
	}

	@Test
	void theCardStaysOutOfADungeon() throws Exception {
		for (String elsewhere : new String[] {"Catacombs", "Kuudra", "Mineshaft", "Garden", "Dungeon Hub"}) {
			on("Spider's Den");
			quest("Spider's Den", SPIDER, 48, 300);
			assertFalse(visible("slayersession"), "an old quest says nothing");
			for (int i = 1; i <= 3; i++) {
				t += 10_000;
				quest("Spider's Den", SPIDER, 48 + i, 300);
			}
			assertTrue(visible("slayersession"), "three kills in the Den do");

			on(elsewhere);
			sidebar(elsewhere, "10:00pm");
			killsWithout(elsewhere, 12);
			assertFalse(SlayerHelper.slaying(), elsewhere);
			assertFalse(visible("slayersession"), elsewhere);

			on("Spider's Den"); // back again: the quest is where it was, and what died in between is no sign
			quest("Spider's Den", SPIDER, 51, 300);
			assertEquals(51, BoardReader.state().slayerCurrent);
			assertFalse(visible("slayersession"), "back from " + elsewhere);
			for (int i = 1; i <= 3; i++) {
				t += 10_000;
				quest("Spider's Den", SPIDER, 51 + i, 300);
			}
			assertTrue(visible("slayersession"), "and at it again");
			t += 600_000;
		}
	}

	/** Even where the game does show the quest: the kills of a dungeon are none for it. */
	@Test
	void norWhenTheSidebarShowsTheQuestThere() throws Exception {
		on("Catacombs");
		for (int i = 0; i <= 5; i++) {
			t += 10_000;
			quest("The Catacombs (F5)", SPIDER, 48 + i, 300);
		}
		assertFalse(visible("slayersession"));
		on("Crimson Isle"); // the Flaming Spiders of the Burning Desert
		for (int i = 0; i <= 5; i++) {
			t += 10_000;
			quest("Burning Desert", SPIDER, 60 + i, 300);
		}
		assertTrue(visible("slayersession"));
	}

	/** 1.57.13, and it has to stay: in the Park's caves the sidebar shows an objective instead, and the quest goes on. */
	@Test
	void inTheHowlingCaveTheQuestGoesOnWithoutTheSidebar() throws Exception {
		on("The Park");
		quest("Howling Cave", WOLF, 12, 55);
		sidebar("Howling Cave", "10:00pm", "Objective", "Reach the campfire");
		killsWithout("Howling Cave", 3);
		assertEquals(15, BoardReader.state().slayerCurrent);
		assertTrue(visible("slayersession"));
	}

	/** The Hub is every quest's, but its zombies are a Revenant's alone - and what Diana's burrows bring up is nobody's quest. */
	@Test
	void theHubCountsOnlyItsOwnMobs() throws Exception {
		on("Hub");
		quest("Village", SPIDER, 48, 300);
		sidebar("Graveyard", "10:00pm", "Objective", "Talk to somebody");
		killsWithout("Graveyard", 5);
		assertEquals(48, BoardReader.state().slayerCurrent, "no spiders there");
		assertFalse(visible("slayersession"));

		quest("Graveyard", "§4Revenant Horror IV", 48, 300);
		Stage.set(dev.skyglass.events.Diana.class, "lastAt", System.currentTimeMillis());
		killsWithout("Graveyard", 5);
		assertEquals(48, BoardReader.state().slayerCurrent, "Diana's mobs");
		assertFalse(visible("slayersession"));

		Stage.set(dev.skyglass.events.Diana.class, "lastAt", 0L);
		killsWithout("Graveyard", 5);
		assertEquals(53, BoardReader.state().slayerCurrent);
		assertTrue(visible("slayersession"));

		for (String nowhere : new String[] {"Private Island", "Somewhere New"}) { // not sure: nothing is counted
			on(nowhere);
			quest(nowhere, WOLF, 20, 55);
			killsWithout(nowhere, 5);
			assertEquals(20, BoardReader.state().slayerCurrent, nowhere);
			assertFalse(visible("slayersession"), nowhere);
		}
	}

	@Test
	void aDungeonsLootIsNoDropOfTheSlayer() throws Exception {
		on("Spider's Den");
		quest("Spider's Den", SPIDER, 48, 300);
		Stage.set(SlayerHelper.class, "lastSlayAt", System.currentTimeMillis()); // slaying a moment ago
		on("Catacombs");
		SlayerHelper.drop("Dented Cutlass", ItemStack.EMPTY, 0);
		assertEquals("", Stage.field(SlayerHelper.class, "lastDrop").get(null));
		on("Spider's Den");
		SlayerHelper.drop("Sticky Web", ItemStack.EMPTY, 0);
		assertEquals("Sticky Web", Stage.field(SlayerHelper.class, "lastDrop").get(null));
	}

	/** The cards of what you did a few minutes ago stay away in a run as well: they would lie on its map. */
	@Test
	void whatYouDidBeforeStaysOutsideOfARun() throws Exception {
		Stage.set();
		GlassConfig.get().fishingTracker = true;
		Stage.set(Hoppity.class, "lastEggAt", System.currentTimeMillis());
		for (String card : new String[] {"fishing", "hoppity"}) {
			for (String run : new String[] {"Catacombs", "Kuudra"}) {
				on(run);
				assertFalse(visible(card), card + ", " + run);
			}
			on("Backwater Bayou");
			assertTrue(visible(card), card);
		}
	}
}
