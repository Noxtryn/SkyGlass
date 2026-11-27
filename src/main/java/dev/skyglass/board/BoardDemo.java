package dev.skyglass.board;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Sample boards for {@code /skyglass board demo <kind>}. Most of them run live: purse and powder go up, mobs die, the slayer quest
 * moves on - so the rates, the kill estimate and the pop-ups can be seen without being on Hypixel. The formats follow what Hypixel
 * sends (see docs/scoreboard-research.md); the widget contents marked "unverified" there are guesses.
 */
public final class BoardDemo {
	private BoardDemo() {
	}

	public static final String[] KINDS = {"hub", "slayer", "mines", "hollows", "mineshaft", "garden", "foraging", "fishing", "end", "crimson", "kuudra", "dungeon", "rift", "island", "votes", "carnival", "jacob", "auction", "winter", "magma", "dojo", "off"};

	private static final String Z = "ቸ"; // one of the hidden symbols Hypixel appends
	private static final String WWW = "§ewww.hypixel.net";

	private static final Mayor.Info MAYOR = new Mayor.Info("Diana", List.of("Lucky!", "Mythological Ritual", "Pet XP Buff", "Sharing is Caring"), "Cole", "Mining XP Buff");

	private static long t0;
	private static final Set<String> fired = new HashSet<>();

	public static boolean set(String kind) {
		if (kind.equals("off")) {
			BoardReader.setDemo(null, false);
			return true;
		}
		if (kind.equals("hub2")) { // the same hub a moment later: shows the gain pop-up
			BoardReader.setDemo(hub(true), true);
			return true;
		}
		java.util.function.DoubleFunction<BoardReader.Demo> scene = switch (kind) {
			case "hub" -> BoardDemo::hubScene;
			case "slayer" -> BoardDemo::slayerScene;
			case "mines" -> BoardDemo::minesScene;
			case "hollows" -> BoardDemo::hollowsScene;
			case "mineshaft" -> BoardDemo::mineshaftScene;
			case "garden" -> BoardDemo::gardenScene;
			case "foraging" -> BoardDemo::foragingScene;
			case "torrhus" -> BoardDemo::torrhusScene;
			case "fishing" -> BoardDemo::fishingScene;
			case "end" -> BoardDemo::endScene;
			case "crimson" -> BoardDemo::crimsonScene;
			case "kuudra" -> BoardDemo::kuudraScene;
			case "dungeon" -> BoardDemo::dungeonScene;
			case "rift" -> BoardDemo::riftScene;
			case "island" -> BoardDemo::islandScene;
			case "votes" -> BoardDemo::votesScene;
			case "carnival" -> BoardDemo::carnivalScene;
			case "jacob" -> BoardDemo::jacobScene;
			case "auction" -> BoardDemo::auctionScene;
			case "winter" -> BoardDemo::winterScene;
			case "magma" -> BoardDemo::magmaScene;
			case "dojo" -> BoardDemo::dojoScene;
			default -> throw new IllegalArgumentException(kind);
		};
		t0 = Rates.now();
		fired.clear();
		BoardReader.setLive(() -> scene.apply((Rates.now() - t0) / 1000.0));
		seed(kind);
		return true;
	}

	/** What the player "already has" in this demo (kept in memory only). */
	private static void seed(String kind) {
		BoardTracker.selectProfile("Pear");
		switch (kind) {
			case "slayer", "hub" -> BoardTracker.slayer.setKnownXp(SlayerCalc.Type.REVENANT, 18_000);
			case "mines", "hollows", "mineshaft" -> BoardTracker.setHotm(HotmCalc.totalFor(6, 0.4), "demo");
			case "end" -> BoardTracker.slayer.setKnownXp(SlayerCalc.Type.VOID, 1_800);
			case "crimson" -> BoardTracker.slayer.setKnownXp(SlayerCalc.Type.INFERNO, 4_200);
			case "island" -> seedMaxwell();
			default -> {
			}
		}
	}

	/** Power, tunings and quiver as the menus would have delivered them. */
	private static void seedMaxwell() {
		java.util.Map<Integer, MenuData.Item> m = new java.util.HashMap<>();
		m.put(20, new MenuData.Item("Sighted Power", List.of("Stats", "Power is selected!")));
		m.put(48, new MenuData.Item("Accessory Power", List.of("Total: 419 Accessory Power")));
		m.put(51, new MenuData.Item("Stats Tuning", List.of("Your tuning:", "+34❁ Strength", "+12☠ Crit Damage", "+60⚔ Attack Speed", "")));
		BoardTracker.onThaumaturgy(m);
		BoardTracker.onQuiver(List.of("Active Arrow: Flint Arrow (2,880)"));
	}

	// ------------------------------------------------------------------------------------------------ helpers ---

	private static String n(double v) {
		return String.format(Locale.ROOT, "%,d", Math.round(v));
	}

	/** Runs {@code r} once per demo run. */
	private static void once(String id, Runnable r) {
		if (fired.add(id)) r.run();
	}

	private static void chat(String s) {
		BoardTracker.onMessage(s, false);
	}

	private static void bar(String s) {
		BoardTracker.onMessage(s, true);
	}

	private static List<String> side(String lobby, String date, String time, String place, List<String> middle) {
		List<String> l = new ArrayList<>();
		l.add("11/25/26 " + lobby + Z);
		l.add(" ");
		l.add(" " + date);
		l.add(" " + time);
		l.add(" " + place + " " + Z);
		l.add("  ");
		l.addAll(middle);
		l.add("    ");
		l.add(WWW);
		return l;
	}

	private static BoardReader.Demo demo(String title, List<String> side, List<String> tab) {
		return new BoardReader.Demo(title, side, tab, MAYOR);
	}

	/** Tab list: widget titles are headings, the lines below them are indented by one space. */
	private static final class Tab {
		final List<String> l = new ArrayList<>();
		String profile = "Pear";
		int players = 17;

		Tab head(String title) {
			l.add(TabInfo.HEADING + title);
			return this;
		}

		Tab sub(String... lines) {
			for (String s : lines) l.add(" " + s);
			return this;
		}

		Tab gap() {
			l.add("");
			return this;
		}

		Tab base(String area, String server) {
			head("Players (" + players + ")").sub("[MVP+] Steve", "Notch").gap();
			head("Info").sub("Area: " + area, "Server: " + server);
			// Area and Server are title lines too in the real list: keep them unindented as well
			l.set(l.size() - 2, "Area: " + area);
			l.set(l.size() - 1, "Server: " + server);
			gap();
			head("Account Info");
			l.add("Profile: " + profile);
			l.add("SB Level: [172] 45/100 XP");
			l.add("Bank: 12.5M");
			return gap();
		}
	}

	// -------------------------------------------------------------------------------------------------- hub ---

	private static BoardReader.Demo hub(boolean later) {
		Tab t = new Tab().base("Hub", "mini22A");
		t.head("Pet").sub("[Lvl 100] Golden Dragon").gap().head("Cookie Buff").sub("3d 12h").gap().head("Essence").sub("Wither: 1,203", "Dragon: 40", "Diamond: 5,100");
		return demo("§e§lSKYBLOCK", side("m113B", "Late Autumn 14th", "10:40pm ☽", "§a⏣ §aVillage",
				List.of("Purse: §6" + (later ? "1,234,817" : "1,234,567"), "Bits: §b12,430", "   ", "§eSlayer Quest", "§cRevenant Horror III", "§e(120/500) §7Combat XP")), t.l);
	}

	private static BoardReader.Demo hubScene(double s) {
		Tab t = new Tab().base("Hub", "mini22A");
		t.head("Pet").sub("[Lvl 100] Golden Dragon").gap().head("Cookie Buff").sub("3d 12h").gap().head("Skills").sub("Combat 31: " + String.format(Locale.ROOT, "%.1f", 40 + s / 8) + "%");
		return demo("§e§lSKYBLOCK", side("m113B", "Late Autumn 14th", "10:40pm ☽", "§a⏣ §aVillage",
				List.of("Purse: §6" + n(1_234_567 + Math.floor(s / 2) * 190), "Bits: §b12,430")), t.l);
	}

	// ------------------------------------------------------------------------------------------------- slayer ---

	private static BoardReader.Demo slayerScene(double s) {
		double c = s % 100;
		int kills = (int) Math.floor(c / 2.5);
		double need = 1_500;
		double cur = Math.min(need, 1_180 + kills * 24.0);
		boolean grind = cur < need;
		double boss = c - ((need - 1_180) / 24.0) * 2.5;
		int cycle = (int) Math.floor(s / 100);
		List<String> mid = new ArrayList<>();
		mid.add("Purse: §6" + n(1_234_567 + Math.floor(s / 2) * 190));
		mid.add("Bits: §b12,430");
		mid.add("   ");
		mid.add("§eSlayer Quest");
		mid.add("§cRevenant Horror III");
		if (c < 1 || (cur == 1_180 && kills == 0)) once("start" + cycle, () -> chat("  SLAYER QUEST STARTED!"));
		if (grind && kills > 0 && fired.add("kill" + cycle + "-" + kills)) bar(String.format(Locale.ROOT, "+24.0 Combat (%.1f%%)", 40 + s / 8));
		if (grind) {
			mid.add("§e(" + n(cur) + "/" + n(need) + ") §7Combat XP");
		} else if (boss < 22) {
			mid.add("§eSlay the boss!");
		} else {
			mid.add("§aBoss slain!");
			once("done" + cycle, () -> {
				chat("  SLAYER QUEST COMPLETE!");
				chat("   Revenant Horror LVL 5 - Next LVL in 2,000 XP");
			});
		}
		Tab t = new Tab().base("Hub", "mini22A");
		t.head("Pet").sub("[Lvl 100] Golden Dragon").gap().head("Skills").sub("Combat 31: " + String.format(Locale.ROOT, "%.1f", 40 + s / 8) + "%");
		return demo("§e§lSKYBLOCK", side("m113B", "Late Autumn 14th", "10:40pm ☽", "§a⏣ §aGraveyard", mid), t.l);
	}

	// ------------------------------------------------------------------------------------------------- mining ---

	private static void miningBars(double s) {
		int step = (int) Math.floor(s / 3);
		if (step > 0 && fired.add("sk" + step)) bar(String.format(Locale.ROOT, "+14.8 Mining (%.1f%%)", 45.6 + step * 0.18));
		if (s > 8) once("comm", () -> chat("  Mithril Miner Commission Complete! Visit the King to claim your rewards!"));
		if (s > 20) once("gob", () -> chat("  A Golden Goblin has spawned!"));
	}

	/** For the dev harness: other commissions in the mining demos ("Name: 45%" each). */
	public static String[] commissions;

	private static Tab minesTab(String area, double s) {
		Tab t = new Tab().base(area, "mini7F");
		t.head("Powders").sub("Mithril: " + n(183_402 + Math.floor(s / 2) * 11), "Gemstone: " + n(52_118 + Math.floor(s / 2) * 3), "Glacite: " + n(1_204 + Math.floor(s / 2) * 5)).gap();
		t.head("Commissions").sub(commissions != null ? commissions : new String[] {"Mithril Miner: 45%", "Titanium Miner: DONE", "Goblin Raid Slayer: 12%", "Glacite Walker Slayer: 80%"}).gap();
		t.head("Pickaxe Ability").sub((s % 30 < 12 ? "Mining Speed Boost: " + (12 - (int) (s % 30)) + "s" : "Mining Speed Boost: READY")).gap();
		t.head("Forges").sub("1) Refined Titanium: 3h 4m", "2) Mithril Plate: 41m", "3) EMPTY").gap();
		t.head("Event").sub("Mining Event: Raffle", "Ends in: 12m").gap();
		t.head("Stats").sub("Mining Speed: 2,150", "Mining Fortune: 410", "Breaking Power: 9");
		return t;
	}

	private static BoardReader.Demo minesScene(double s) {
		miningBars(s);
		Tab t = minesTab("Glacite Tunnels", s);
		t.gap().head("Pity").sub("Glacite Mineshafts: 123/2,000").gap().head("Frozen Corpses").sub("Lapis: LOOTED", "Tungsten: not looted", "Umber: not looted", "Vanguard: not looted").gap().head("Scrap").sub("1/2").gap().head("Trophy Fish").sub("Bronze: 12", "Silver: 3", "Gold: 1");
		double cold = -12 - Math.floor(s / 6);
		return demo("§e§lSKYBLOCK", side("m22A", "Early Winter 3rd", "3:10am ☽", "⏣ Glacite Tunnels",
				List.of("Purse: " + n(3_402_110 + Math.floor(s / 2) * 410), "Bits: 5,000", "Gems: 1,200", "   ", "᠅ Mithril Powder: " + n(183_402 + Math.floor(s / 2) * 11),
						"᠅ Gemstone Powder: " + n(52_118 + Math.floor(s / 2) * 3), "᠅ Glacite Powder: " + n(1_204 + Math.floor(s / 2) * 5), "Cold: " + (int) cold + "❄")), t.l);
	}

	private static BoardReader.Demo hollowsScene(double s) {
		miningBars(s);
		Tab t = minesTab("Crystal Hollows", s);
		t.gap().head("Crystals").sub("Jade: FOUND", "Amber: not found", "Sapphire: not found");
		double heat = 18 + s * 0.8;
		return demo("§e§lSKYBLOCK", side("m14K", "Early Winter 3rd", "3:10am ☽", "⏣ Magma Fields",
				List.of("Purse: " + n(3_402_110 + Math.floor(s / 2) * 410), "Bits: 5,000", "   ", "᠅ Mithril Powder: " + n(183_402 + Math.floor(s / 2) * 11),
						"᠅ Gemstone Powder: " + n(52_118 + Math.floor(s / 2) * 3), "Heat: " + n(Math.min(95, heat)) + "♨", "   ", "Event: §bMITHRIL GOURMAND", "Remaining: 80 Tasty Mithril", "Your Tasty Mithril: " + n(70 + Math.floor(s / 4)) + " (+" + n(70 + Math.floor(s / 4)) + ")")), t.l);
	}

	private static BoardReader.Demo mineshaftScene(double s) {
		miningBars(s);
		Tab t = minesTab("Mineshaft", s);
		t.gap().head("Frozen Corpses").sub("Lapis: LOOTED", "Tungsten: LOOTED", "Umber: not looted", "Vanguard: not looted");
		return demo("§e§lSKYBLOCK", side("m22A", "Early Winter 3rd", "3:10am ☽", "⏣ Glacite Mineshafts",
				List.of("Purse: " + n(3_402_110 + Math.floor(s / 2) * 410), "Gems: 1,200", "   ", "᠅ Glacite Powder: " + n(1_204 + Math.floor(s / 2) * 25), "Cold: " + (int) (-30 - Math.floor(s / 3)) + "❄", "   ", "Not started...")), t.l);
	}

	// -------------------------------------------------------------------------------------------------- garden ---

	private static BoardReader.Demo gardenScene(double s) {
		int step = (int) Math.floor(s / 3);
		if (step > 0 && fired.add("sk" + step)) bar(String.format(Locale.ROOT, "+22.0 Farming (%.1f%%)", 12.3 + step * 0.04));
		if (s > 10) once("pest", () -> chat("  PEST! 2 Pests have spawned in Plot - 5!"));
		Tab t = new Tab().base("Garden", "mini77C");
		t.head("Garden Level: 11").gap();
		t.head("Pests").sub("Alive: 2", "Plots: 5, 9", "Cooldown: 4m 12s", "Spray: Compost (12m)").gap();
		t.head("Visitors: (4)").sub("Lumber Jack", "Spaceman", "Sirius", "Jerry").gap();
		t.head("Composter").sub("Organic Matter: 8,450/20,000", "Fuel: 3,000/10,000", "Time Left: 6m 40s").gap();
		t.head("Crop Milestones").sub("Wheat 22: 54.3%").gap();
		t.head("Jacob's Contest: 19m left").gap();
		t.head("Stats").sub("Farming Fortune: 1,540", "Bonus Pest Chance: 20");
		return demo("§e§lSKYBLOCK", side("m77C", "Summer 21st", "7:20am ☀", "⏣ The Garden",
				List.of("Purse: 88,100", "Copper: " + n(1_234 + Math.floor(s / 4) * 3), "Sowdust: 31.2k", "Gems: 140", "   ", "Plot - 5", "The Garden ⚠ x2")), t.l);
	}

	// ----------------------------------------------------------------------------------------------- foraging ---

	private static BoardReader.Demo foragingScene(double s) {
		int step = (int) Math.floor(s / 3);
		if (step > 0 && fired.add("sk" + step)) bar(String.format(Locale.ROOT, "+31.0 Foraging (%.1f%%)", 30.0 + step * 0.2) + "      " + "FIG TREE " + Math.min(100, 20 + step * 6) + "%");
		Tab t = new Tab().base("Galatea", "mini31B");
		t.head("Salts").sub("Hunting Salt: 12", "Cleansing Salt: 3").gap();
		t.head("Shard Traps").sub("Trap 1: 14 shards", "Trap 2: READY").gap();
		t.head("Whispers: 17.5k").gap().head("Stats").sub("Foraging Fortune: 1,120", "Hunting Fortune: 85");
		return demo("§e§lSKYBLOCK", side("m31B", "Late Summer 9th", "2:50pm ☀", "⏣ Moonglade Marsh",
				List.of("Purse: 410,200", "Gems: 85", "   ", "Whispers: " + n(17_500 + Math.floor(s / 2) * 50) + " (+50)", "HOTF: " + n(28_000 + Math.floor(s / 3) * 35), "   ", "Agatha's Contest 5m28s")), t.l);
	}

	private static BoardReader.Demo torrhusScene(double s) {
		Tab t = new Tab().base("Galatea", "mini31B");
		t.head("Shard Traps").sub("Trap 1: 14 shards").gap();
		return demo("§e§lSKYBLOCK", side("m31B", "Late Summer 9th", "2:50pm ☀", "⏣ Torrhus Canyon", List.of("Purse: 410,200", "Gems: 85")), t.l);
	}

	// ------------------------------------------------------------------------------------------------- fishing ---

	private static BoardReader.Demo fishingScene(double s) {
		int step = (int) Math.floor(s / 4);
		if (step > 0 && fired.add("sk" + step)) bar(String.format(Locale.ROOT, "+41.0 Fishing (%.1f%%)", 70.2 + step * 0.31));
		if (s > 9) once("dh", () -> chat("  It's a Double Hook! Woot woot!"));
		if (s > 14) once("dh2", () -> chat("  It's a Double Hook! Woot woot!"));
		if (s > 20) once("gf", () -> chat("  You spot a Golden Fish surface from beneath the lava!"));
		Tab t = new Tab().base("Backwater Bayou", "mini12D");
		t.head("Stats").sub("Sea Creature Chance: 42", "Fishing Speed: 310", "Double Hook Chance: 12", "Treasure Chance: 9").gap();
		t.head("Trophy Fish").sub("Sulphur Skitter: 1,203", "Obfuscated 3: 40").gap();
		t.head("Island closes in: 1h 12m");
		return demo("§e§lSKYBLOCK", side("m12D", "Late Autumn 14th", "9:40pm ☽", "⏣ Backwater Bayou",
				List.of("Purse: 5,210,000", "Bits: 800", "Gems: 340")), t.l);
	}

	// ----------------------------------------------------------------------------------------------- combat ---

	private static BoardReader.Demo endScene(double s) {
		if (s > 14) once("drag", () -> chat("  SUPERIOR DRAGON DOWN!"));
		Tab t = new Tab().base("The End", "mini8E");
		t.head("Dragon: (Superior)").gap().head("Eyes placed: 7").gap().head("Protector: Spawning in 4m");
		double hp = Math.max(0, 80_000_000 - s * 3_100_000);
		return demo("§e§lSKYBLOCK", side("m8E", "Late Autumn 14th", "11:50pm ☽", "§5⏣ §5Dragon's Nest",
				List.of("Purse: 2,200,100", "Bits: 12,430", "   ", "Dragon HP: §a" + n(hp) + " §c❤", "Your Damage: §c" + n(439_753 + s * 21_000), "   ", "§eSlayer Quest", "§cVoidgloom Seraph III", "§e(420/1,500) §7Combat XP")), t.l);
	}

	private static BoardReader.Demo crimsonScene(double s) {
		Tab t = new Tab().base("Crimson Isle", "mini4C");
		t.head("Volcano: Dormant").gap().head("Barbarian Reputation").sub("Honored: 1,200").gap().head("Mage Reputation").sub("Neutral: 250");
		double cur = Math.min(500, 120 + Math.floor(s / 2.5) * 28);
		return demo("§e§lSKYBLOCK", side("m4C", "Late Autumn 14th", "11:50pm ☽", "§c⏣ §cBlazing Volcano",
				List.of("Purse: 2,200,100", "Bits: 12,430", "   ", "Boss: 45%", "Damage Soaked: 12M", "   ", "§eSlayer Quest", "§cInferno Demonlord II", "§e(" + n(cur) + "/500) §7Combat XP")), t.l);
	}

	private static BoardReader.Demo kuudraScene(double s) {
		if (s > 18) once("kuudra", () -> chat("  KUUDRA DOWN!"));
		Tab t = new Tab().base("Kuudra's Hollow", "mini3K");
		int wave = 1 + (int) (s / 12) % 4;
		return demo("§e§lSKYBLOCK", side("m3K", "Late Autumn 14th", "11:50pm ☽", "§c⏣ §cKuudra's Hollow (T4)",
				List.of("Wave: " + wave + " - 0:" + String.format(Locale.ROOT, "%02d", 59 - (int) (s % 12)), "Tokens: 65", "Submerges In: 01m 00s")), t.l);
	}

	private static BoardReader.Demo dungeonScene(double s) {
		Tab t = new Tab();
		t.head("Players (5)").sub("[MVP+] Steve", "Notch").gap();
		t.head("Dungeon: Catacombs").gap();
		l(t, "Opened Rooms: 18").gap();
		t.head("Dungeon Stats").sub("Secrets Found: " + Math.min(8, (int) (6 + s / 30)) + "/8", "Crypts: 5", "Milestone: ☠ 2", "Deaths: 0").gap();
		t.head("Puzzles: (2)");
		double cleared = Math.min(100, 45 + s * 1.2);
		return demo("§e§lSKYBLOCK", side("m9F", "Late Autumn 14th", "11:50pm ☽", "§c⏣ §cThe Catacombs (F7)",
				List.of("Time Elapsed: " + (4 + (int) (s / 60)) + "m " + String.format(Locale.ROOT, "%02d", (int) (12 + s) % 60) + "s", "Cleared: " + n(cleared) + "% (123)", "Team Score: 280 (S)", "Keys: ■ ✓ ■ 2x", "[M] Steve 7,361❤")), t.l);
	}

	private static Tab l(Tab t, String line) {
		t.l.add(line);
		return t;
	}

	// ---------------------------------------------------------------------------------------------------- rift ---

	private static BoardReader.Demo riftScene(double s) {
		Tab t = new Tab();
		t.head("Players (3)").sub("[MVP+] Steve").gap();
		t.l.add("Area: Stillgore Château");
		t.l.add("Server: mini1R");
		t.gap();
		t.head("Good to know").sub("Wilted Berberis: 4 left", "Fireflies: 12").gap();
		t.head("Shen: (Active)");
		int mm = Math.max(0, 12 - (int) (s / 60));
		int ss = (int) (59 - s % 60);
		int bites = (int) Math.min(6, s / 4);
		return demo("§5§lTHE RIFT", side("m1", "Late Autumn 14th", "11:50pm ☽", "ф Stillgore Château",
				List.of("Motes: §d" + n(2_340 + Math.floor(s / 3) * 40), "Time Left: §a" + mm + "m " + ss + "s", "   ", "Effigies: §c⧯⧯§7⧯⧯⧯⧯", "   ", "§eSlayer Quest", "§cBloodfiend III", s < 51 ? "§e(" + (int) (3 + s / 3) + "/20) §7Kills" : "§eSlay the boss!")), t.l);
	}

	// ------------------------------------------------------------------------------------- Custom-Scoreboard set ---

	private static BoardReader.Demo islandScene(double s) {
		Tab t = new Tab();
		t.players = 4;
		t.profile = "Pear ♲";
		t.base("Private Island", "mini55P");
		t.head("Party (3)").sub("[MVP+] Steve", "Alex", "[VIP] Kim").gap();
		t.head("Cookie Buff").sub("3d 12h");
		int fl = Math.max(0, 600 - (int) s);
		return demo("§e§lSKYBLOCK", side("m55P", "Late Autumn 14th", "10:40pm ☽", "§a⏣ §bYour Island",
				List.of("Purse: §6" + n(1_234_567 + Math.floor(s / 2) * 190), "Bits: §b12,430", "Copper: §c0", "Soulflow: §3" + n(4_321 + Math.floor(s / 5)), "   ", "Cookie Buff", "§d3d 12h",
						"   ", "§a✌ (3/24)", "Flight Duration: §a" + fl / 60 + "m " + String.format(Locale.ROOT, "%02d", fl % 60) + "s", "Redstone: §c" + (int) Math.min(100, 23 + s / 4) + "%")), t.l);
	}

	private static BoardReader.Demo votesScene(double s) {
		Tab t = new Tab().base("Hub", "mini22A");
		return demo("§e§lSKYBLOCK", side("m22A", "Late Winter 25th", "10:40pm ☽", "§a⏣ §aVillage",
				List.of("Purse: §6" + n(1_234_567), "Bits: §b12,430", "   ", "§bYear 357 Votes", "§a|||||||||| §7Aatrox", "§e||||| §7Diana", "§7Waiting for", "§7your vote...")), t.l);
	}

	private static BoardReader.Demo carnivalScene(double s) {
		Tab t = new Tab().base("Hub", "mini22A");
		int left = Math.max(0, 140 - (int) s);
		return demo("§e§lSKYBLOCK", side("m22A", "Early Summer 8th", "2:20pm ☀", "§a⏣ §aVillage",
				List.of("Purse: §6" + n(1_234_567), "   ", "§aCarnival 12:34", "§eCatch a Fish", "Carnival Tokens: §a240", "Time Left: §a" + left / 60 + ":" + String.format(Locale.ROOT, "%02d", left % 60), "Catch Streak: §a" + (int) (s / 5))), t.l);
	}

	private static BoardReader.Demo jacobScene(double s) {
		Tab t = new Tab().base("Farming Islands", "mini8F");
		return demo("§e§lSKYBLOCK", side("m8F", "Summer 21st", "7:20am ☀", "§a⏣ §aThe Farm",
				List.of("Purse: §6" + n(88_100), "Copper: §c0", "   ", "§eJacob's Contest", "§6Cactus", "§7Collected: §a" + n(43_210 + s * 30), "§6GOLD medals: §f5", "§fSILVER medals: §f11", "Pelts: §5 12", "§aTracker Mob Location:", "§bMushroom Gorge")), t.l);
	}

	private static BoardReader.Demo auctionScene(double s) {
		Tab t = new Tab().base("Dark Auction", "mini2D");
		int left = Math.max(0, 300 - (int) s);
		return demo("§e§lSKYBLOCK", side("m2D", "Late Autumn 14th", "9:00pm ☽", "§5⏣ §5Dark Auction",
				List.of("Purse: §6" + n(2_510_000), "Bits: §b12,430", "   ", "Time Left: §a" + left / 60 + ":" + String.format(Locale.ROOT, "%02d", left % 60), "Current Item:", "§dSpooky Cape")), t.l);
	}

	private static BoardReader.Demo winterScene(double s) {
		Tab t = new Tab().base("Jerry's Workshop", "mini6J");
		return demo("§e§lSKYBLOCK", side("m6J", "Early Winter 24th", "6:10pm ☽", "§b⏣ §bJerry's Workshop",
				List.of("Purse: §6" + n(75_300), "Gems: §a410", "   ", "Next Wave: §a" + (2 - (int) (s / 40) % 3) + ":" + String.format(Locale.ROOT, "%02d", 59 - (int) (s % 60)), "Magma Cubes Left: §c" + Math.max(0, 80 - (int) (s * 2)), "Your Total Damage: §c" + n(1_200 + s * 310))), t.l);
	}

	private static BoardReader.Demo magmaScene(double s) {
		Tab t = new Tab().base("Crimson Isle", "mini4C");
		int soak = (int) Math.min(10, 3 + s / 5);
		int kill = (int) Math.min(10, s / 6);
		return demo("§e§lSKYBLOCK", side("m4C", "Late Autumn 14th", "11:50pm ☽", "§c⏣ §cMagma Chamber",
				List.of("Purse: §6" + n(2_200_100), "Bits: §b12,430", "   ", "Boss: §c" + Math.max(0, 80 - (int) (s * 1.5)) + "%", "Damage Soaked:", "§e" + "▎".repeat(soak) + "§7" + "▎".repeat(10 - soak), "Kill the Magmas:", "§c" + "▎".repeat(kill) + "§7" + "▎".repeat(10 - kill))), t.l);
	}

	private static BoardReader.Demo dojoScene(double s) {
		Tab t = new Tab().base("Crimson Isle", "mini4C");
		return demo("§e§lSKYBLOCK", side("m4C", "Late Autumn 14th", "11:50pm ☽", "§c⏣ §cDojo",
				List.of("Purse: §6" + n(2_200_100), "   ", "Challenge: §aForce", "Difficulty: §eHard", "Points: §a" + n(310 + s * 12), "Time: §a" + (int) (s / 60) + ":" + String.format(Locale.ROOT, "%02d", (int) (s % 60)))), t.l);
	}
}
