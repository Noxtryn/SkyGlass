package dev.skyglass.look;

import dev.skyglass.board.SlayerCalc;
import dev.skyglass.combat.Alerts;
import dev.skyglass.combat.EndHud;
import dev.skyglass.combat.Ghosts;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.garden.Crop;
import dev.skyglass.garden.FarmIcons;
import dev.skyglass.mining.PowderLoot;
import dev.skyglass.mmm.MoneyCards;
import dev.skyglass.mmm.MoneyRecords;
import dev.skyglass.mmm.MoneySession;
import dev.skyglass.ui.Bands;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * The HUD's cards beside each other, for the pictures of their look (7.12.2026: card after card in the look of the scoreboard). Their own code
 * builds them; what it reads - the items, the prices, the counters - is put there from outside and made up.
 */
final class Cards {
	private Cards() {
	}

	private static Object get(Class<?> c, Object of, String name) throws ReflectiveOperationException {
		return Stage.field(c, name).get(of);
	}

	private static void put(Object of, String name, Object v) throws ReflectiveOperationException {
		Class<?> c = of.getClass();
		if (c.getSimpleName().equals("GemGrind")) c = c.getSuperclass();
		Stage.field(c, name).set(of, v);
	}

	/** id, name, how many, coins for one. */
	private record Item(String id, String name, long count, double price) {
	}

	private static final Item[] MINED = {new Item("FINE_TOPAZ_GEM", "Fine Topaz Gemstone", 322, 30_000), new Item("GLOSSY_GEMSTONE", "Glossy Gemstone", 7, 1_407_000),
			new Item("FINE_ONYX_GEM", "Fine Onyx Gemstone", 201, 38_400), new Item("FINE_PERIDOT_GEM", "Fine Peridot Gemstone", 64, 38_400), new Item("ENCHANTED_TITANIUM", "Enchanted Titanium", 98, 17_200),
			new Item("ENCHANTED_TUNGSTEN", "Enchanted Tungsten", 83, 13_100), new Item("FLAWED_ONYX_GEM", "Flawed Onyx Gemstone", 692, 480), new Item("ENCHANTED_GLACITE", "Enchanted Glacite", 452, 810)};
	private static final Item[] GEMS = {MINED[0], MINED[1], MINED[2], MINED[3], MINED[6], new Item("ROUGH_ONYX_GEM", "Rough Onyx Gemstone", 5_120, 6)};
	private static final Item[] SLAIN = {new Item("SUMMONING_EYE", "Summoning Eye", 2, 1_050_000), new Item("ENCHANTED_ENDER_PEARL", "Enchanted Ender Pearl", 61, 8_200),
			new Item("NULL_SPHERE", "Null Sphere", 1_204, 190), new Item("ENCHANTED_EYE_OF_ENDER", "Enchanted Eye of Ender", 12, 4_300)};
	private static final Item[] GHOSTLY = {new Item("SORROW", "Sorrow", 14, 1_220_000), new Item("PLASMA", "Plasma", 6, 290_000), new Item("VOLTA", "Volta", 22, 98_000),
			new Item("FINE_JADE_GEM", "Fine Jade Gemstone", 41, 30_000), new Item("FLAWED_AMBER_GEM", "Flawed Amber Gemstone", 310, 410), new Item("ROUGH_RUBY_GEM", "Rough Ruby Gemstone", 4_120, 5)};

	@SuppressWarnings("unchecked")
	private static void prices(Item... items) throws ReflectiveOperationException {
		Field f = Stage.field(Prices.class, "bazaar");
		Map<String, double[]> m = new LinkedHashMap<>((Map<String, double[]>) f.get(null));
		for (Item i : items) m.put(i.id(), new double[] {i.price() * 1.05, i.price()});
		f.set(null, m);
	}

	/** Filled, and its number already there. */
	private static void fill(MoneySession m, long activeMs, double bestHour, Item... items) throws ReflectiveOperationException {
		Map<String, Long> n = new LinkedHashMap<>();
		Map<String, String> names = new LinkedHashMap<>();
		for (Item i : items) {
			n.put(i.id(), i.count());
			names.put(i.id(), i.name());
		}
		MoneyRecords.of(m.name).bestHour = bestHour;
		m.start(n, names, 0);
		m.update(activeMs, true);
		var past = (java.util.ArrayDeque<Double>) get(MoneySession.class, m, "minutes");
		for (int i = 0; i < 26; i++) past.add(3e5 * (1.3 + Math.sin(i * 0.55) + 0.5 * Math.sin(i * 1.7)));
		put(m, "goal", goalOf(m.profit()));
		for (long t = 1; t < 400; t++) m.shownText(t * 100);
		put(m, "shownFrame", 0L);
	}

	private static int goalOf(double profit) throws ReflectiveOperationException {
		double[] goals = (double[]) get(MoneySession.class, null, "GOALS");
		int g = 0;
		while (g < goals.length && profit >= goals[g]) g++;
		return g;
	}

	/** The card of a grind; {@code rows}: what the tracker would add below its items (null: its own). */
	private static Widget card(Font f, String which, boolean all, long ms, double bestHour, dev.skyglass.mmm.Grind.Rows rows, Item... items) throws ReflectiveOperationException {
		Class<?> grind = dev.skyglass.mmm.Grind.class;
		Object of = get(Class.forName("dev.skyglass.mmm.Grinds"), null, which);
		var s = (dev.skyglass.mmm.Grind.Spec) get(grind, of, "spec");
		var spec = new dev.skyglass.mmm.Grind.Spec(s.key(), s.title(), s.sign(), s.tint(), s.activity(), s.place(), s.on(), rows == null ? s.rows() : rows);
		boolean gems = which.equals("GEMS");
		Object g = Stage.make(gems ? "dev.skyglass.mmm.GemGrind" : grind.getName(), spec);
		fill((MoneySession) get(grind, g, all ? "total" : "money"), ms, bestHour, items);
		put(g, "begun", true);
		put(g, all ? "totalMs" : "activeMs", ms);
		put(g, "lastGainAt", System.currentTimeMillis());
		return (Widget) Stage.on(grind, g, "build", System.currentTimeMillis(), f, all);
	}

	/** A vein of Onyx, broken for a while. */
	/** The gemstone card in a mineshaft instead of on the way to one. */
	static boolean shaft;

	@SuppressWarnings("unchecked")
	private static void gemstones() throws ReflectiveOperationException {
		Class<?> focus = dev.skyglass.mining.GemFocus.class;
		Object pace = Stage.field(focus, "PACE").get(null);
		var add = pace.getClass().getDeclaredMethod("add", long.class);
		add.setAccessible(true);
		for (int i = 0; i < 74; i++) add.invoke(pace, System.currentTimeMillis() - i * 700L);
		Stage.set(focus, "gem", "Onyx");
		Stage.set(focus, "gemAt", System.currentTimeMillis());
		Stage.field(Stage.field(dev.skyglass.mining.ShaftHunt.class, "state").get(null).getClass(), "in").setBoolean(Stage.field(dev.skyglass.mining.ShaftHunt.class, "state").get(null), false);
		dev.skyglass.mining.ShaftHunt.reset();
		((java.util.Map<String, double[]>) Stage.field(dev.skyglass.mining.CorpseProfit.class, "SESSION").get(null)).put("UMBER", new double[] {5, 4.6e6, 810e3, 3});
		Object hunt = Stage.field(dev.skyglass.mining.ShaftHunt.class, "state").get(null);
		long now = System.currentTimeMillis();
		String[] names = {"found", "missed", "visits"};
		int[] counts = {4, 1, 3};
		for (int i = 0; i < names.length; i++) Stage.field(hunt.getClass(), names[i]).setInt(hunt, counts[i]);
		Stage.field(hunt.getClass(), "allSearchMs").setLong(hunt, 44 * 60_000L);
		Stage.field(hunt.getClass(), "all").setDouble(hunt, 8.7e6);
		Stage.field(hunt.getClass(), "last").setDouble(hunt, 3.4e6);
		Stage.field(hunt.getClass(), "best").setDouble(hunt, 3.4e6);
		Stage.field(hunt.getClass(), "foundAt").setLong(hunt, now - 12_000);
		Stage.field(hunt.getClass(), "open").setBoolean(hunt, true);
		var search = hunt.getClass().getDeclaredMethod("search", String.class, long.class, boolean.class, double.class);
		search.setAccessible(true);
		search.invoke(hunt, "Onyx", 0L, true, 0.0);
		search.invoke(hunt, "Onyx", 180_000L, true, 426.0);
		search.invoke(hunt, "Topaz", 180_000L, true, 760.0);
		Class<?> log = Class.forName("dev.skyglass.mining.ShaftLog"), sums = Class.forName("dev.skyglass.mining.ShaftLog$Data"), sum = Class.forName("dev.skyglass.mining.ShaftLog$Sum");
		var fresh = sums.getDeclaredConstructor();
		fresh.setAccessible(true);
		Object d = fresh.newInstance();
		for (String n : new String[] {"search", "corpses"}) {
			Object one = Stage.field(sums, n).get(d);
			Stage.field(sum, "n").setInt(one, 4);
			Stage.field(sum, "ms").setLong(one, 44 * 60_000L);
			Stage.field(sum, "coins").setDouble(one, n.equals("search") ? 26e6 : 34e6);
		}
		Stage.set(log, "data", d);
		if (!shaft) return;
		var began = hunt.getClass().getDeclaredMethod("began", long.class);
		began.setAccessible(true);
		began.invoke(hunt, now - 95_000);
		dev.skyglass.mining.ShaftHunt.gain("FINE_ONYX_GEM", 2.14e6);
	}

	static List<Widget> profit(Font f) throws ReflectiveOperationException {
		GlassConfig cfg = GlassConfig.get();
		int rows = cfg.profitItems;
		boolean goals = cfg.mmmGoals;
		cfg.profitItems = 5;
		cfg.mmmGoals = true;
		Field bazaar = Stage.field(Prices.class, "bazaar");
		Object before = bazaar.get(null);
		List<Widget> out = new ArrayList<>();
		try {
			prices(MINED);
			prices(SLAIN);
			prices(GHOSTLY);
			out.add(card(f, "MINING", true, 17_040_000, 74.7e6, null, MINED));
			gemstones();
			out.add(card(f, "GEMS", false, 2_520_000, 9e6, null, GEMS));
			out.add(card(f, "GEMS", true, 17_040_000, 9e6, null, GEMS));
			out.add(card(f, "MINING", false, 2_520_000, 20e6, (w, m, all) -> {
				w.band(Signs.PICKAXE, "This session", Hues.MINING);
				w.row("Commissions", "12").sign(Signs.CHECK, Hues.COMMISSIONS);
				w.row(null, "Lapis ×3", 0xFF5B8CFF, "+1.2M", "").sign(Signs.SKULL);
				w.row(null, "Tungsten ×2", 0xFFA0A8B4, "+3.4M", "-810k keys").sign(Signs.SKULL);
			}, MINED));
			out.add(card(f, "SLAYER", false, 1_500_000, 9e6, (w, m, all) -> {
				w.band(Signs.SKULL, "Quest", Hues.SLAYER);
				w.bar(null, "Quest", Ui.FIELD, "62%", "", 0.62f, Hues.SLAYER).sign(Signs.SWORD);
				w.row("Level 7", "41 bosses", "to next").sign(Signs.CHART, MoneyCards.GOLD);
				w.row("Bosses", "18", "43/h").sign(Signs.SKULL);
				w.row(null, "Quest costs", Ui.FIELD, "-1.8M", "", 0xFF000000 | Hues.BAD).sign(Signs.COIN);
				w.row(null, "After costs", Ui.FIELD, "1.12M", "", 0xFF000000 | Hues.GOOD).sign(Signs.COIN);
			}, SLAIN));
			int kills = Alerts.zealotKills, since = Alerts.sinceSpecial, specials = Alerts.specials;
			Alerts.zealotKills = 812;
			Alerts.sinceSpecial = 133;
			Alerts.specials = 2;
			Stage.set(EndHud.class, "kills", 12_044);
			Stage.set(EndHud.class, "startKills", 11_232);
			out.add(card(f, "ZEALOTS", false, 1_860_000, 5e6, null, SLAIN));
			Alerts.zealotKills = kills;
			Alerts.sinceSpecial = since;
			Alerts.specials = specials;
			Stage.set(EndHud.class, "kills", -1);
			out.add(ghosts(f));
			out.add(powder(f));
			out.add(diana(f));
		} finally {
			bazaar.set(null, before);
			cfg.profitItems = rows;
			cfg.mmmGoals = goals;
		}
		return out;
	}

	/** The Garden as the demo has it (pests, visitors, the composter), the composter's menu, and what needs a contest or a rank made by hand as their code does it. */
	static List<Widget> farming(Font f) throws Exception {
		List<Widget> out = new ArrayList<>();
		Class<?> g = Class.forName("dev.skyglass.garden.GardenHud");
		Crop[] crops = {Crop.CACTUS, Crop.SUGAR_CANE, Crop.MOONFLOWER};
		Widget contest = Widget.of("contest", Signs.MEDAL, 0xFFD76B, "Jacob's contest", 156).picture(FarmIcons.pic(FarmIcons.CONTEST)).trailing("12:41 left", 0xFF000000 | Hues.GOOD);
		contest.row(null, "Cactus 12m 41s", 0xFFFFD76B, "", "").pic(FarmIcons.pic(Crop.CACTUS)).row(null, "GOLD with 412,300", 0xFFFFD76B, "", "").pic(FarmIcons.pic(FarmIcons.CONTEST)).band(Signs.WHEAT, "Crops", Hues.FARMING);
		for (int i = 0; i < 3; i++) {
			contest.row(null, crops[i].label(), 0xFF000000 | Bands.readable(crops[i].color()), i == 2 ? "" : "4.1M/h", i == 0 ? "bonus" : "").pic(FarmIcons.pic(crops[i]));
			if (i == 0) contest.extraColor(0xFF000000 | Hues.GOOD);
		}
		out.add(contest);
		out.add(Widget.of("weight", Signs.TROPHY, 0xFFD76B, "Farming weight", 156).picture(FarmIcons.pic(FarmIcons.WEIGHT)).trailing("Ironman").hero("12,480.2", "#1,204").heroColor(0xFFFFD76B)
				.band(Signs.TROPHY, "Who is next", 0xFFD76B).row("Next", "someone").pic(FarmIcons.pic(FarmIcons.RANKS)).row("Behind", "4.12 · 3m 10s").pic(FarmIcons.pic(FarmIcons.COOLDOWN))
				.row(null, "Cactus", 0xFF000000 | Bands.readable(Crop.CACTUS.color()), "#812", "").pic(FarmIcons.pic(Crop.CACTUS)).foot("eliteskyblock.com"));
		dev.skyglass.board.BoardDemo.set("garden");
		try {
			Thread.sleep(130); // the tab list is read ten times a second at most
			dev.skyglass.board.BoardReader.state();
			for (String card : new String[] {"pests", "visitors", "composter"}) {
				Widget w = (Widget) Stage.call(g, card, Minecraft.getInstance());
				if (w != null) out.add(w);
			}
		} finally {
			dev.skyglass.board.BoardDemo.set("off");
		}
		GlassConfig cfg = GlassConfig.get();
		boolean bz = cfg.priceBazaar;
		Field bazaar = Stage.field(Prices.class, "bazaar");
		Object before = bazaar.get(null);
		cfg.priceBazaar = true;
		try {
			prices(new Item("ENCHANTED_CARROT", "", 0, 310), new Item("ENCHANTED_SUGAR", "", 0, 420), new Item("ENCHANTED_CACTUS_GREEN", "", 0, 520), new Item("ENCHANTED_BREAD", "", 0, 130), new Item("OIL_BARREL", "", 0, 21_000),
					new Item("BIOFUEL", "", 0, 5_900));
			out.add((Widget) Stage.call(Class.forName("dev.skyglass.garden.ComposterCard"), "build"));
		} finally {
			bazaar.set(null, before);
			cfg.priceBazaar = bz;
		}
		int pink = 0xFF7AD9;
		out.add(Widget.of("hoppity", Signs.EGG, pink, "Hoppity's Hunt", 150).trailing("1/3").row(null, "Breakfast", Ui.LABEL, "found", "", 0xFF000000 | Hues.GOOD).sign(Signs.CHECK)
				.row(null, "Lunch", Ui.LABEL, "find it", "", 0xFF000000 | pink).sign(Signs.EGG).row(null, "Dinner", Ui.SECONDARY, "", "").sign(Signs.EGG).band(Signs.PAW, "Rabbits", Hues.MONEY)
				.row("New", "4").sign(Signs.SPARKLE, Hues.GOOD).row("Duplicates", "19", "+12.4M").sign(Signs.COOKIE));
		return out;
	}

	/** Fighting: a slayer quest, The End, the bestiary (made by hand: it lives from the tab list), the Crimson Isle's faction, the Crown of Avarice. */
	@SuppressWarnings({"unchecked", "rawtypes"})
	static List<Widget> combat(Font f) throws Exception {
		List<Widget> out = new ArrayList<>();
		long now = System.currentTimeMillis();
		GlassConfig cfg = GlassConfig.get();
		Class<?> slayer = Class.forName("dev.skyglass.combat.SlayerHelper");
		SlayerCalc.Type type = null;
		for (SlayerCalc.Type t : SlayerCalc.Type.values()) if (t.boss.startsWith("Voidgloom")) type = t;
		var in = new SlayerCalc.Info(type, 4, SlayerCalc.Phase.GRIND, 1_490, 2_400, false, 910, 35, 26, 11, 142_000, -1, 0, 18, 14.2, 210_000, 500, 100_000, 1_800_000, 9_000, 7_100, 312_000, 7, 188_000, 376,
				37_600_000, false);
		Object[][] was = {{"lastDrop", get(slayer, null, "lastDrop")}, {"lastDropAt", get(slayer, null, "lastDropAt")}, {"rngXp", get(slayer, null, "rngXp")}};
		Stage.set(slayer, "lastDrop", "Summoning Eye");
		Stage.set(slayer, "lastDropAt", now - 60_000);
		Stage.set(slayer, "rngXp", "412k/550k");
		try {
			out.add((Widget) Stage.call(slayer, "buildSession", f, cfg, in, now));
		} finally {
			for (Object[] o : was) Stage.set(slayer, (String) o[0], o[1]);
		}
		Widget goal = Widget.of("slayersession", Signs.SKULL, 0x5FC85F, "Revenant Horror V", 176).trailing("LVL 8").bar(null, "Boss is up", Ui.LABEL, "14s", "", 1f, 0xFF5555).sign(Signs.SKULL, 0xFF5555)
				.row("Bosses", "41", "22/h").sign(Signs.SKULL).band(Signs.FLAG, "Goal", Hues.MONEY)
				.bar(new ItemStack(Items.DIAMOND_HELMET), "Warden Helmet", 0xFFFFC93A, "61%", "", 0.61f, 0xFFC93A).bar(new ItemStack(Items.ROTTEN_FLESH), "Revenant Viscera", Ui.LABEL, "19/32", "", 0.59f, 0x5FC85F)
				.bar(new ItemStack(Items.PLAYER_HEAD), "Warden Heart", 0xFF5BEA6A, "✔", "", 1f, 0x5BEA6A).row("Bosses to go", "~1.2k", "~54h").sign(Signs.SKULL, 0x5FC85F);
		out.add(goal);
		int kills = Alerts.zealotKills, since = Alerts.sinceSpecial, specials = Alerts.specials;
		Alerts.zealotKills = 812;
		Alerts.sinceSpecial = 433;
		Alerts.specials = 2;
		Object[][] end = {{"kills", 12_044L, -1L}, {"startKills", 11_232L, -1L}, {"startedAt", now - 1_800_000L, 0L}, {"pieces", 4, 0}, {"nodes", 31, 0}, {"nodesSince", now - 1_800_000L, 0L}};
		for (Object[] o : end) Stage.set(EndHud.class, (String) o[0], o[1]);
		out.add((Widget) Stage.call(EndHud.class, "build", f, now));
		for (Object[] o : end) Stage.set(EndHud.class, (String) o[0], o[2]);
		Alerts.zealotKills = kills;
		Alerts.sinceSpecial = since;
		Alerts.specials = specials;
		out.add(Widget.of("bestiary", Signs.PAW, Ui.MINT, "Bestiary", 176).trailing("Island").row(new ItemStack(Items.ENDER_PEARL), "Zealot", Ui.LABEL, "2,410/2,500", "Lv. 14").fill(0.96, Hues.MONEY)
				.row(new ItemStack(Items.ENDER_EYE), "Enderman", Ui.LABEL, "6,120/10k", "Lv. 12").fill(0.61, Ui.MINT).row(new ItemStack(Items.OBSIDIAN), "Obsidian Defender", Ui.LABEL, "88/250", "Lv. 6").fill(0.35, Ui.MINT)
				.row(new ItemStack(Items.SPIDER_EYE), "Watcher", Ui.LABEL, "41/100", "Lv. 5").fill(0.41, Ui.MINT).row(new ItemStack(Items.DRAGON_BREATH), "Voidling", Ui.SECONDARY, "—", "Lv. —"));
		Class<?> rep = Class.forName("dev.skyglass.board.CrimsonReputation"), status = Class.forName("dev.skyglass.board.CrimsonReputation$QuestStatus"), faction = Class.forName("dev.skyglass.board.CrimsonReputation$Faction");
		Object state = Stage.make("dev.skyglass.board.CrimsonReputation$State"), side = faction.getEnumConstants()[0];
		put(state, "faction", side);
		put(state, "boardFaction", side);
		((Map) get(state.getClass(), state, "totals")).put(side, 5_400);
		Object[] st = status.getEnumConstants();
		Map board = (Map) get(state.getClass(), state, "townBoard");
		String[][] quests = {{"Fetch", "Collect 8 Spectre Dust"}, {"Miniboss", "Defeat Bladesoul"}, {"Dojo", "Achieve a score of A in Test of Force"}, {"Fishing", "Catch 10 Magmafish"}};
		for (int i = 0; i < quests.length; i++) board.put(i, Stage.make("dev.skyglass.board.CrimsonReputation$Quest", quests[i][0], quests[i][1], 60, st[i == 1 ? st.length - 1 : 0]));
		out.add((Widget) Stage.call(rep, "build", state));
		Class<?> crown = Class.forName("dev.skyglass.hud.CrownAvariceHud");
		Stage.set(crown, "coins", 3_412_044L);
		Object crowned = get(crown, null, "session");
		Stage.on(crowned.getClass(), crowned, "observe", "crown", 3_400_000L, now - 600_000);
		Stage.on(crowned.getClass(), crowned, "observe", "crown", 3_412_044L, now - 5_000);
		try {
			out.add((Widget) Stage.call(crown, "makeCard", now));
		} finally {
			Stage.set(crown, "coins", -1L);
		}
		return out;
	}

	/** Water and wood: fishing, foraging, the Critter Safari; the shards and the Hunting Box made by hand as their code does it. */
	@SuppressWarnings("unchecked")
	static List<Widget> wild(Font f) throws Exception {
		List<Widget> out = new ArrayList<>();
		long now = System.currentTimeMillis();
		Minecraft mc = Minecraft.getInstance();
		Stage.set();
		try {
			Class<?> sea = dev.skyglass.fishing.SeaCreatures.class;
			out.add((Widget) Stage.call(sea, "build", get(sea, null, "session"), GlassConfig.get(), now, get(sea, null, "NEARBY")));
		} finally {
			Stage.clear();
			Easel.set(Minecraft.class, mc, "player", null);
		}
		Class<?> wood = Class.forName("dev.skyglass.foraging.Foraging");
		Object[][] put = {{"tree", "Fig", ""}, {"treePct", 72, -1}, {"felled", 41, 0}, {"felledAt", now, 0L}, {"felledFrom", now - 1_200_000, 0L}, {"gifts", 12, 0}, {"giftsFrom", now - 1_200_000, 0L}, {"lastGiftAt", now, 0L},
				{"giftRewards", 4_120L, 0L}, {"sweep", "412", ""}, {"sweepAt", now, 0L}, {"toughType", "Fig", ""}, {"tough", "3.5", ""}, {"logs", "38", ""}, {"whispersStart", 1_000L, -1L}, {"whispersNow", 7_400L, -1L},
				{"whispersFrom", now - 1_200_000, 0L}};
		for (Object[] o : put) number(wood, (String) o[0], o[1]);
		try {
			out.add((Widget) Stage.call(wood, "buildCard", mc, now, true, 0.72f));
		} finally {
			for (Object[] o : put) number(wood, (String) o[0], o[2]);
		}
		Class<?> safari = Class.forName("dev.skyglass.foraging.SafariRun");
		var caught = (java.util.Set<String>) get(safari, null, "CAUGHT");
		for (Object c : (java.util.Collection<?>) get(Class.forName("dev.skyglass.foraging.SafariData"), null, "ALL")) if (caught.size() < 17) caught.add((String) Stage.on(c.getClass(), c, "name"));
		number(safari, "since", now - 1_000_000);
		number(safari, "capsules", 23);
		number(safari, "captured", 31);
		try {
			out.add((Widget) Stage.call(safari, "build", now));
		} finally {
			caught.clear();
			number(safari, "since", 0L);
			number(safari, "capsules", -1);
			number(safari, "captured", -1);
		}
		int ice = 0x4FE0F0;
		out.add(Widget.of("shards", Signs.SHARD, ice, "Shards", 164).hero("48", "shards").heroColor(0xFF6FE8F5).row(null, "Per hour", Ui.FIELD, "71", "", 0xFF000000 | Hues.GOOD).sign(Signs.UP)
				.row(null, "Worth", Ui.FIELD, "3.1M", "", 0xFF000000 | MoneyCards.GOLD).sign(Signs.COIN).band(Signs.SHARD, "What came", ice).row(new ItemStack(Items.PLAYER_HEAD), "Mudwurm", Ui.LABEL, "×22", "")
				.row(new ItemStack(Items.PLAYER_HEAD), "Cinderbat", Ui.LABEL, "×14", "").row(new ItemStack(Items.PLAYER_HEAD), "Drowned", Ui.LABEL, "×12", ""));
		out.add(Widget.of("huntingbox", Signs.SHARD, ice, "Hunting Box", 180).hero("41.2M", "coins").heroSign(Signs.COIN).heroColor(0xFF000000 | MoneyCards.GOLD).band(Signs.SHARD, "On this page", ice, "214 shards")
				.row(new ItemStack(Items.PLAYER_HEAD), "Cinderbat ×14", Ui.LABEL, "9.8M", "+2 · 1.4M").row(new ItemStack(Items.PLAYER_HEAD), "Mudwurm ×22", Ui.LABEL, "4.1M", "+10 · 1.9M").foot("12 more on this page").foot("+: what the next level needs"));
		return out;
	}

	/** Sets a number whatever its size. */
	private static void number(Class<?> c, String name, Object v) throws ReflectiveOperationException {
		Field f = Stage.field(c, name);
		f.set(null, v instanceof Number n ? f.getType() == int.class ? (Object) n.intValue() : f.getType() == long.class ? (Object) n.longValue() : f.getType() == double.class ? (Object) n.doubleValue() : (Object) n.floatValue() : v);
	}

	/** What stands beside a menu: a minion's next tier, what a shop is worth, the composter, the fossil solver, the Hunting Box. */
	static List<Widget> menus(Font f) throws Exception {
		List<Widget> out = new ArrayList<>();
		out.add((Widget) Stage.call(Class.forName("dev.skyglass.inventory.MinionCard"), "build", "Wheat Minion", 6));
		Widget shop = Widget.of("shopvalue", Signs.CHART, Hues.MONEY, "Copper value", 176).trailing("market").band(Signs.COIN, "Coins per Copper", Hues.MONEY, "best first");
		Object[][] offers = {{"Green Thumb I", Items.ENCHANTED_BOOK, 4_100d}, {"Cultivating I", Items.ENCHANTED_BOOK, 2_950d}, {"Pest Repellent", Items.POTION, 1_204d}, {"Spray-Can", Items.IRON_INGOT, 610d}};
		for (Object[] o : offers) shop.row(new ItemStack((net.minecraft.world.item.Item) o[1]), (String) o[0], Ui.LABEL, Prices.fmt((Double) o[2]), "", 0xFF000000 | Hues.COINS).fill((Double) o[2] / 4_100d, Hues.MONEY);
		out.add(shop);
		for (Widget w : farming(f)) if (w.id.equals("composter") && w.width > 160) out.add(w);
		for (Widget w : mining(f)) if (w.id.equals("fossilsolver")) out.add(w);
		for (Widget w : wild(f)) if (w.id.equals("huntingbox")) out.add(w);
		out.add(Widget.of("accessories", Signs.SPARKLE, Ui.PURPLE, "Accessories", 120).hero("1,795", "AP").caption("56 accessories · 5 AP to the next point"));
		return out;
	}

	/** And what is always there: what is to do today, what the sacks are worth. */
	static List<Widget> always(Font f) throws Exception {
		List<Widget> out = new ArrayList<>();
		out.add(Widget.of("today", Signs.CHECK, Hues.ISLAND, "Today", 168).trailing("4 open").row(null, "Claim the forge", 0xFFFF6B6B, "", "").sign(Signs.FLAG).row(null, "Cookie: 2 days left", 0xFFE4EAF4, "", "").sign(Signs.CHECK)
				.row(null, "Use 3 HotM tokens", 0xFFFFC94A, "", "").sign(Signs.PICKAXE));
		Widget sacks = Widget.of("sacks", Signs.BAG, Hues.MONEY, "Sacks", 172).trailing("NPC").hero("412.3M", "coins").heroSign(Signs.COIN).heroColor(0xFF000000 | MoneyCards.GOLD);
		MoneyCards.item(sacks, "FINE_ONYX_GEM", "Fine Onyx Gemstone", 4_120, 158.2e6, 412.3e6);
		MoneyCards.item(sacks, "ENCHANTED_MITHRIL", "Enchanted Mithril", 18_204, 91.4e6, 412.3e6);
		MoneyCards.item(sacks, "ENCHANTED_FIG_LOG", "Enchanted Fig Log", 6_043, 40.1e6, 412.3e6);
		out.add(sacks.foot("+ 88 more items"));
		return out;
	}

	/** The mines: the Crystal Nucleus, Scatha farming, the fossil solver (the commissions draw themselves). */
	static List<Widget> mining(Font f) throws ReflectiveOperationException {
		List<Widget> out = new ArrayList<>();
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = Easel.bare(LocalPlayer.class);
		Stage.field(Entity.class, "position").set(p, new Vec3(610, 92, 388));
		Easel.set(net.minecraft.world.entity.player.Player.class, p, "inventory", new net.minecraft.world.entity.player.Inventory(p, new net.minecraft.world.entity.EntityEquipment()));
		Easel.set(Minecraft.class, mc, "player", p);
		Class<?> n = Class.forName("dev.skyglass.mining.NucleusHelper");
		Object[] state = (Object[]) get(n, null, "STATE"), was = state.clone();
		Object[] all = state[0].getClass().getEnumConstants();
		try {
			state[0] = all[2];
			state[1] = all[1];
			state[4] = all[2];
			Stage.set(n, "runs", 3);
			Stage.set(n, "lastRunMs", 1_124_000L);
			out.add((Widget) Stage.call(n, "build", mc));
		} finally {
			System.arraycopy(was, 0, state, 0, state.length);
			Stage.set(n, "runs", 0);
			Stage.set(n, "lastRunMs", 0L);
			Easel.set(Minecraft.class, mc, "player", null);
		}
		Class<?> worms = Class.forName("dev.skyglass.mining.WormTracker");
		long now = System.currentTimeMillis();
		Object[][] put = {{"worms", 41}, {"scathas", 6}, {"pets", 1}, {"lastSpawn", now - 18_000}, {"lastScatha", now - 412_000}, {"fishWorms", 14}};
		for (Object[] o : put) Stage.set(worms, (String) o[0], o[1]);
		out.add((Widget) Stage.call(worms, "build", GlassConfig.get(), true, true, now));
		out.add((Widget) Stage.call(worms, "build", GlassConfig.get(), false, true, now));
		for (Object[] o : put) Stage.set(worms, (String) o[0], o[1] instanceof Long ? (Object) 0L : (Object) 0);
		Class<?> fossil = Class.forName("dev.skyglass.mining.FossilSolver");
		double[] kind = (double[]) get(fossil, null, "KIND");
		kind[0] = 0.58;
		kind[2] = 0.31;
		kind[3] = 0.11;
		Stage.set(fossil, "best", 12);
		Stage.set(fossil, "bestChance", 0.74);
		Stage.set(fossil, "status", "3 pieces found");
		try {
			Stage.call(fossil, "finish", 0, 3, 14);
			out.add((Widget) get(fossil, null, "card"));
		} finally {
			java.util.Arrays.fill(kind, 0);
			Stage.set(fossil, "best", -1);
			Stage.set(fossil, "card", null);
		}
		return out;
	}

	@SuppressWarnings("unchecked")
	private static Widget ghosts(Font f) throws ReflectiveOperationException {
		Object was = get(Ghosts.class, null, "session"), wasTotal = get(Ghosts.class, null, "total");
		Object s = Stage.make("dev.skyglass.combat.Ghosts$Stats"), t = Stage.make("dev.skyglass.combat.Ghosts$Stats");
		for (Object o : new Object[] {s, t}) {
			put(o, "kills", 4_312L);
			put(o, "activeMs", 5_400_000L);
			put(o, "bags", 3L);
			put(o, "coins", 3_000_000L);
			put(o, "mithrilPowder", 21_840L);
			put(o, "mfSum", 4_120L);
			put(o, "mfCount", 10L);
			put(o, "bestCombo", 1_204L);
			put(o, "fastestSorrow", 88L);
			put(o, "sinceSorrow", 211L);
			((Map<String, Long>) get(o.getClass(), o, "drops")).putAll(Map.of("Sorrow", 14L, "Plasma", 6L, "Volta", 22L));
		}
		Stage.set(Ghosts.class, "session", s);
		Stage.set(Ghosts.class, "total", t);
		Stage.set(Ghosts.class, "bestMinute", 61);
		MoneySession money = (MoneySession) get(Ghosts.class, null, "MONEY");
		try {
			fill(money, 5_400_000, 14e6, GHOSTLY);
			return (Widget) Stage.call(Ghosts.class, "build", System.currentTimeMillis(), f, false);
		} finally {
			money.reset();
			Stage.set(Ghosts.class, "session", was);
			Stage.set(Ghosts.class, "total", wasTotal);
			Stage.set(Ghosts.class, "bestMinute", 0);
		}
	}

	@SuppressWarnings("unchecked")
	private static Widget powder(Font f) throws ReflectiveOperationException {
		Object loot = get(PowderLoot.class, null, "SESSION");
		Map<String, Object> items = (Map<String, Object>) get(loot.getClass(), loot, "items");
		Object[][] got = {{"Fine Ruby Gemstone", 12L}, {"Goblin Egg", 41L}, {"Flawed Jade Gemstone", 320L}, {"Treasurite", 18L}, {"Ascension Rope", 9L}, {"Wishing Compass", 22L}, {"Oil Barrel", 14L}};
		try {
			prices(new Item("FINE_RUBY_GEM", "", 0, 30_000), new Item("GOBLIN_EGG", "", 0, 5_200), new Item("FLAWED_JADE_GEM", "", 0, 400), new Item("TREASURITE", "", 0, 6_100));
			for (Object[] g : got) {
				Object it = Stage.make("dev.skyglass.mining.PowderLoot$Item", g[0]);
				put(it, "count", g[1]);
				items.put((String) g[0], it);
			}
			put(loot, "chests", 214);
			put(loot, "gemstone", 1_204_300L);
			put(loot, "activeMs", 3_960_000L);
			Stage.set(PowderLoot.class, "lastAt", System.currentTimeMillis());
			return (Widget) Stage.call(PowderLoot.class, "build", f, System.currentTimeMillis(), false);
		} finally {
			Stage.on(loot.getClass(), loot, "clear");
			Stage.set(PowderLoot.class, "lastAt", 0L);
		}
	}

	@SuppressWarnings("unchecked")
	private static Widget diana(Font f) throws ReflectiveOperationException {
		Class<?> d = Class.forName("dev.skyglass.events.Diana");
		Object was = get(d, null, "total");
		Object t = Stage.make("dev.skyglass.events.Diana$Stats");
		put(t, "burrows", 1_912L);
		put(t, "mobs", 1_403L);
		put(t, "coins", 18_400_000d);
		put(t, "activeMs", 9_300_000L);
		((Map<String, Long>) get(t.getClass(), t, "rare")).putAll(Map.of("Minos Inquisitor", 14L, "King Minos", 2L));
		((Map<String, Long>) get(t.getClass(), t, "since")).putAll(Map.of("Minos Inquisitor", 61L, "King Minos", 402L));
		((Map<String, Long>) get(t.getClass(), t, "loot")).putAll(Map.of("GRIFFIN_FEATHER", 61L, "DAEDALUS_STICK", 1L, "ANCIENT_CLAW", 4_173L, "ENCHANTED_ANCIENT_CLAW", 6L));
		prices(new Item("GRIFFIN_FEATHER", "", 0, 24_000), new Item("DAEDALUS_STICK", "", 0, 9_800_000), new Item("ANCIENT_CLAW", "", 0, 510), new Item("ENCHANTED_ANCIENT_CLAW", "", 0, 81_000));
		Stage.set(d, "total", t);
		Stage.set(d, "chainNow", 3);
		Stage.set(d, "chainMax", 4);
		Stage.set(d, "chainAt", System.currentTimeMillis());
		try {
			return (Widget) Stage.call(Class.forName("dev.skyglass.events.DianaCard"), "build", System.currentTimeMillis(), f);
		} finally {
			Stage.set(d, "total", was);
			Stage.set(d, "chainNow", 0);
			Stage.set(d, "chainMax", 0);
			Stage.set(d, "chainAt", 0L);
		}
	}
}
