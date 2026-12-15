package dev.skyglass.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The Chocolate Factory's menu in the texts of the wiki and the SkyHanni-REPO's patterns (not a recording: the owner has none yet). */
class FactoryStateTest {
	private static FactoryState.Item item(int slot, String name, String... lore) {
		return new FactoryState.Item(slot, name, List.of(lore));
	}

	private static FactoryState.Item employee(int slot, String who, int level, String cost) {
		return item(slot, "§aRabbit " + who + "§8 - §7[" + level + "§7] §aEmployee", "§8§oLegend", "", "§a§lPROMOTE §8➜ §7[" + (level + 1) + "§7] §aEmployee", "§7Cost",
				"§6" + cost + " Chocolate", "", "§eClick to promote!");
	}

	private static List<FactoryState.Item> menu(String tower) {
		List<FactoryState.Item> l = new ArrayList<>();
		l.add(item(13, "§e1,000,000 §6Chocolate", "§7Chocolate Production", "§61,000.0 §8per second", "", "§7Total Multiplier: §62x", "§7All-time Chocolate: §650,000,000"));
		l.add(item(27, "§6Chocolate Factory II", "§7Max Chocolate: §61.2B", "§7Time Tower: §c§lLOCKED", "§7Chocolate this Prestige: §6400,000,000", "§7§cRequires 1B Chocolate this", "§cPrestige!",
				"§8▶ §7Max Chocolate: §8150M ➜ §61B"));
		l.add(employee(28, "Bro", 40, "900,000"));
		l.add(employee(29, "Dog", 21, "2,000,000"));
		l.add(item(30, "§cRabbit Sis§8 - §cUnemployed", "§a§lHIRE §8➜ §7[1§7] §fIntern", "§7Cost", "§6800,000 Chocolate"));
		l.add(item(34, "§aRabbit Barn LXXX", "§7Your Barn: §c179§7/§a180 Rabbits", "§7Cost", "§65,000 Chocolate"));
		l.add(item(39, "§dTime Tower III", "§7Charges: §a1§7/§a3", tower, "§7Next Charge: §a5h", "§7Cost", "§611,000,000 Chocolate"));
		l.add(item(42, "§6Coach Jackrabbit V", "§7Cost", "§613,000,000 Chocolate"));
		l.add(item(51, "§cRabbit Hitman", "§7Available eggs: §a3", "§7Purchased slots: §e6§7/§a28", "§7All slots in: §a7h 10m"));
		l.add(item(52, "§dChocolate Factory Ranking", "§7You are §8#§b1,234 §7in all-time"));
		l.add(item(53, "§6Chocolate Factory Milestones", "§7§aYou have 2 unclaimed rewards!"));
		return l;
	}

	@Test
	void readsTheMenu() {
		FactoryState s = FactoryState.read(menu("§7Status: §c§lINACTIVE"));
		assertEquals(1_000_000, s.chocolate);
		assertEquals(1000, s.perSecond);
		assertEquals(2, s.multiplier);
		assertEquals(50_000_000, s.allTime);
		assertEquals(1_200_000_000L, s.max, "the prestige's own line is not taken");
		assertEquals(400_000_000, s.prestige);
		assertEquals(1_000_000_000, s.prestigeNeeds);
		assertEquals(179, s.barn);
		assertEquals(34, s.barnSlot);
		assertEquals(1, s.charges);
		assertFalse(s.towerActive);
		assertEquals(6 * 3_600_000L, s.nextCharge, "\"5h\" may be nearly six");
		assertEquals(3, s.eggs);
		assertEquals(6, s.eggSlots);
		assertEquals("7h 10m", s.eggsFull);
		assertEquals("#1,234", s.place);
		assertEquals(List.of(53), s.claims);
	}

	@Test
	void theBestUpgradePaysForItselfFirst() {
		FactoryState s = FactoryState.read(menu("§7Status: §c§lINACTIVE"));
		// Dog: 2,000,000 / (7 x 2) = 143k s; Bro: 900,000 / 2 = 450k s; Sis: 800,000 / 6 = 133k s; Coach: 13M / 5 = 2.6M s; tower: 11M / 6.25
		assertEquals("Rabbit Sis", s.best.name());
		assertEquals(0, s.best.level());
		assertEquals(s.best, s.bestNow);
		assertEquals(800_000 / 6.0, s.best.payback(), 0.01);
		FactoryState.Upgrade dog = s.upgrades.stream().filter(u -> u.name().equals("Rabbit Dog")).findFirst().orElseThrow();
		assertEquals(14, dog.gain(), 1e-9);
		assertEquals(1_000_000, s.until(dog.cost()), "1,000,000 more at 1,000 a second");
		assertEquals(0, s.upgrades.stream().filter(u -> u.kind() == FactoryState.Kind.BARN).findFirst().orElseThrow().gain(), "a barn makes no chocolate");
	}

	@Test
	void theTimeTowerRunsOut() {
		FactoryState s = FactoryState.read(menu("§7Status: §a§lACTIVE §f59m58s"));
		assertTrue(s.towerActive);
		assertEquals(59 * 60_000 + 58_000, s.towerLeft);
		assertEquals(1.7, s.upgrades.stream().filter(u -> u.name().equals("Rabbit Bro")).findFirst().orElseThrow().gain(), 1e-9, "without the tower's 0.3x");
		assertEquals(-1, FactoryState.millis("NOW"));
	}

	@Test
	void strays() {
		FactoryState s = FactoryState.read(List.of(item(3, "§e§lCLICK ME!"), item(4, "§6§lGolden Rabbit §8- §aSide Dish"),
				item(5, "§aAlfie §d§lCAUGHT!", "§7You caught a stray §aAlfie §7and", "§7gained §6+12,345 Chocolate§7!")));
		assertEquals(List.of(3, 4), s.strays);
		assertEquals(List.of(4), s.golden);
		assertEquals(12_345, s.caught.get(0).chocolate());
		assertNull(s.best);
	}

	@Test
	void collectionAndMilestones() {
		assertEquals(1, ChocolateFactory.menu("(1/21) Hoppity's Collection"));
		assertEquals(2, ChocolateFactory.menu("Chocolate Shop Milestones"));
		assertEquals(0, ChocolateFactory.menu("Chocolate Factory"));
		assertEquals(0, ChocolateFactory.mark(1, List.of("§7Found!")));
		assertEquals(0xFF6A5C, ChocolateFactory.mark(1, List.of("§c✖ §7Requirement §e3§7/§a15", "§cYou cannot find this rabbit until you")));
		assertEquals(0x6BE68A, ChocolateFactory.mark(1, List.of("§a✔ §7Requirement", "§cYou have not found this rabbit yet!")));
		assertEquals(0xFFB454, ChocolateFactory.mark(1, List.of("§cYou have not found this rabbit yet!")));
		assertEquals(0x6BE68A, ChocolateFactory.mark(2, List.of("§eClick to claim!")));
		assertNotNull(FactoryState.read(List.of()));
	}
}
