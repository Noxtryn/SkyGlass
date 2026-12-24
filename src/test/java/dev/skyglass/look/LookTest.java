package dev.skyglass.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.BoardSample;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.garden.FarmIcons;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Theme;
import dev.skyglass.mmm.MoneyCards;
import dev.skyglass.settings.SettingsScreen;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * 6.12.2026 (asked for: two themes): the real drawing code of the HUD cards, the scoreboard, the bars and the settings window, run in both
 * themes without the game ({@link Easel}). The pictures land in {@code build/look}; what is tested is that nothing throws, that every part
 * leaves the drawing as it found it, and that the two themes have next to nothing in common.
 */
class LookTest {
	private static final int W = 960, H = 600, FRAMES = 40;
	private static GlassConfig cfg;
	private static String theme;
	private static int tint, accent;
	private static float density;
	private static boolean dark, tab, consent;

	@BeforeAll
	static void boot() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		// the items' own data, which the game binds when it joins a world: without it no item can be made
		var all = net.minecraft.data.registries.VanillaRegistries.createLookup(); // #mc26.2
		//#mc26.3 var all = net.minecraft.data.registries.VanillaRegistries.createWorldLookup();
		for (var p : net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(all)) p.apply();
		cfg = GlassConfig.get();
		theme = cfg.theme;
		tint = cfg.tint;
		accent = cfg.accent;
		density = cfg.glassOpacity;
		dark = cfg.visualDarkMode;
		tab = cfg.hudHideOnTab;
		consent = cfg.aiConsent;
		cfg.tint = 0x101010;
		cfg.accent = 0xFF7AB6;
		cfg.glassOpacity = 0.75f;
		cfg.visualDarkMode = true;
		cfg.visualDarkAnimation = false;
		cfg.hudHideOnTab = false;
		cfg.aiConsent = false; // painting asks nobody: not the AI's server, not the leaderboards'
		Easel.set(dev.skyglass.garden.EliteRanks.class, null, "quietUntil", Long.MAX_VALUE);
		var loader = net.fabricmc.loader.impl.FabricLoaderImpl.INSTANCE; // where the settings window looks for your profiles
		java.nio.file.Path run = java.nio.file.Path.of("build/look/run").toAbsolutePath();
		Easel.set(net.fabricmc.loader.impl.FabricLoaderImpl.class, loader, "gameDir", run);
		Easel.set(net.fabricmc.loader.impl.FabricLoaderImpl.class, loader, "configDir", run.resolve("config"));
	}

	@AfterEach
	void clean() {
		Theme.hud = false;
	}

	@AfterAll
	static void back() {
		cfg.theme = theme;
		cfg.tint = tint;
		cfg.accent = accent;
		cfg.glassOpacity = density;
		cfg.visualDarkMode = dark;
		cfg.hudHideOnTab = tab;
		cfg.aiConsent = consent;
		Easel.set(dev.skyglass.garden.EliteRanks.class, null, "quietUntil", 0L);
		Easel.leave();
		Easel.set(net.fabricmc.loader.impl.FabricLoaderImpl.class, net.fabricmc.loader.impl.FabricLoaderImpl.INSTANCE, "gameDir", null);
		Easel.set(net.fabricmc.loader.impl.FabricLoaderImpl.class, net.fabricmc.loader.impl.FabricLoaderImpl.INSTANCE, "configDir", null);
	}

	private static Widget farming() {
		return Widget.of("a", Signs.WHEAT, dev.skyglass.garden.Crop.WHEAT.color(), "Farming", 160).picture(FarmIcons.pic(0)).trailing("Wheat").hero("4.96M", "crops/h").heroColor(0xFF000000 | dev.skyglass.garden.Crop.WHEAT.color())
				.row(null, "Coins / h", Ui.FIELD, "≈ 8.3M", "NPC", 0xFF000000 | MoneyCards.GOLD).pic(FarmIcons.pic(FarmIcons.COINS))
				.bar(null, "Blocks / s", Ui.FIELD, "19.7", "", 0.98f, 0x6BE68A).pic(FarmIcons.pic(FarmIcons.HOE)).row("Yaw / pitch", "-90.0° / 3.0°").pic(FarmIcons.pic(FarmIcons.LANE));
	}

	private static Widget milestone() {
		int wheat = dev.skyglass.garden.Crop.WHEAT.color();
		return Widget.of("b", Signs.WHEAT, wheat, "Wheat", 156).picture(FarmIcons.pic(0)).trailing("46 +331").hero("62.4%", "to 46 +332").heroColor(0xFF000000 | wheat)
				.bar(null, "Crops left", Ui.FIELD, "301k", "", 0.624f, wheat).pic(FarmIcons.pic(0)).row("Time left", "43s").pic(FarmIcons.pic(FarmIcons.COOLDOWN))
				.row("Crops / min", "413k").pic(FarmIcons.pic(FarmIcons.HOE)).row("Weight / h", "49.6").pic(FarmIcons.pic(FarmIcons.WEIGHT)).rule().row("Fortune", "1,540 +327").pic(FarmIcons.pic(FarmIcons.FORTUNE))
				.row("Tool level", "45 · 81%").pic(FarmIcons.pic(FarmIcons.TOOL_LEVEL)).row("Blocks today", "84.2k").pic(FarmIcons.pic(FarmIcons.GARDEN))
				.band(Signs.CLOCK, "The other crops", Hues.MONEY).row(null, "Carrot", 0xFFFF9F43, "12m 4s", "").pic(FarmIcons.pic(1)).row(null, "Pumpkin", 0xFFFF8C2E, "38m 20s", "").pic(FarmIcons.pic(4))
				.row(null, "Nether Wart", 0xFF000000 | dev.skyglass.ui.Bands.readable(0xD8455A), "1h 9m", "").pic(FarmIcons.pic(9)).foot("Cropie 38 · Squash 4 · Dung 2");
	}

	private static Widget pests() {
		return Widget.of("c", Signs.BUG, 0xFF5A4E, "Pests", 156).picture(FarmIcons.pic(FarmIcons.PEST)).trailing("3 alive", 0xFFFF5A4E)
				.bar(null, "Cooldown", Ui.FIELD, "10s", "", 0.96f, 0xFFC94A).pic(FarmIcons.pic(FarmIcons.COOLDOWN)).row(null, "Loadout", Ui.FIELD, "→ Pest", "", 0xFFC77DFF).pic(FarmIcons.pic(FarmIcons.LOADOUT))
				.row(null, "Plots", Ui.FIELD, "4, 12", "", 0xFFFF5A4E).pic(FarmIcons.pic(FarmIcons.GARDEN)).row("Last pests", "3m 2s ago").pic(FarmIcons.pic(FarmIcons.PEST))
				.band(Signs.DROP, "Spray and traps", Hues.SKILL).row("Spray", "Compost 12m").pic(FarmIcons.pic(FarmIcons.SPRAY));
	}

	private static Widget profit() {
		Widget w = Widget.of("d", Signs.PICKAXE, Hues.MINING, "Mining", 184).trailing("all time · 4h 44m").hero("24,412,008", "coins").heroSign(Signs.COIN).heroColor(0xFF000000 | MoneyCards.GOLD);
		MoneyCards.pace(w, 5.2e6, 74.7e6, 0);
		w.band(Signs.BAG, "Items", Hues.MONEY);
		MoneyCards.item(w, "GLOSSY_GEMSTONE", "Glossy Gemstone", 7, 9.85e6, 24.4e6);
		MoneyCards.item(w, "FINE_TOPAZ_GEM", "Fine Topaz", 322, 9.66e6, 24.4e6);
		MoneyCards.item(w, "ENCHANTED_TITANIUM", "Enchanted Titanium", 98, 1.69e6, 24.4e6);
		MoneyCards.item(w, "ENCHANTED_TUNGSTEN", "Enchanted Tungsten", 83, 1.09e6, 24.4e6);
		return MoneyCards.rest(w, 22, 2.1e6).rule().bar(null, "Next goal 25M", MoneyCards.QUIET, "98%", "", 0.96f, Hues.MINING).sign(Signs.FLAG);
	}

	private static Easel hud(String id) throws Exception {
		cfg.theme = id;
		Easel e = Easel.of(W, H);
		e.world();
		var f = e.font();
		Theme.hud = true;
		farming().layout(f).show(e, f, 4, 61);
		profit().layout(f).show(e, f, 4, 190);
		milestone().layout(f).show(e, f, 206, 48);
		pests().layout(f).show(e, f, W - 162, 12);
		GlassKit.bar(e, 389, 546, 88, 10, 0.96f, 0xFF6B6B);
		GlassKit.bar(e, 483, 546, 88, 10, 0.8f, 0x6BC8FF);
		GlassKit.bar(e, 389, 562, 182, 8, 0.4f, 0x7CE08A);
		Theme.hud = false;
		for (int i = 0; i < FRAMES; i++) { // the board and the commissions open with a little movement: blind until they stand
			e.blind = i < FRAMES - 1;
			BoardSample.paint(e, f, cfg, i == 0);
			e.pose().pushMatrix().translate(196, 252); // commissions never stand beside the farming cards: under the crop card for the picture (not on the money card)
			dev.skyglass.mining.CommissionSample.paint(e, f, cfg);
			e.pose().popMatrix();
			Thread.sleep(12);
		}
		assertEquals(0, e.pose().m20(), "the pose is back where it was");
		e.save("hud-" + id);
		return e;
	}

	@Test
	void theHudInBothThemes() throws Exception {
		Easel glass = hud("glassy"), plain = hud("classic");
		assertTrue(glass.differs(plain) > 100_000, "two looks, not two shades of one");
		cfg.classicBox = true;
		Easel box = hud("classic");
		cfg.classicBox = false;
		box.save("hud-classic-box");
		plain.save("hud-classic");
		assertTrue(box.differs(plain) > 20_000, "with the background one sees it");
	}

	private static Easel stage(String id) throws Exception {
		cfg.theme = id;
		Easel e = Easel.of(W, H);
		e.world();
		Stage.set();
		Theme.hud = true;
		try {
			for (int i = 0; i < FRAMES; i++) { // the trophies open with a little movement: blind until they stand
				e.blind = i < FRAMES - 1;
				Stage.paint(e, e.font(), cfg);
				Thread.sleep(12);
			}
		} finally {
			Theme.hud = false;
			Stage.clear();
		}
		assertEquals(0, e.pose().m20(), "the pose is back where it was");
		e.save("hud2-" + id);
		return e;
	}

	/** The cards with a body of their own: fishing, trophies, the pet, the Hollows' map, a slayer's boss. */
	@Test
	void theCardsOfTheGamesStateInBothThemes() throws Exception {
		assertTrue(stage("glassy").differs(stage("classic")) > 60_000);
	}

	/** A card is often built in a tick and drawn later: it has to be measured in the letters it is drawn in, or the right column stands crooked. */
	@Test
	void aCardBuiltOutsideTheHudIsMeasuredInItsOwnLetters() {
		cfg.theme = "glassy";
		Easel early = Easel.of(W, H), late = Easel.of(W, H);
		var f = early.font();
		int game = f.width("Enchanted Hay Bale");
		Widget built = profit().layout(f); // in a tick: nothing of SkyGlass is being drawn
		Theme.hud = true;
		assertTrue(f.width("Enchanted Hay Bale") != game, "its letters are not the game's");
		built.show(early, f, 4, 190);
		profit().layout(f).show(late, f, 4, 190);
		assertEquals(0, early.differs(late));
	}

	/** 5.8.2: the co-op title stands above the place of the other titles, and both can be read at once. */
	@Test
	void theCoopTitleStandsAboveTheOthers() throws Exception {
		cfg.theme = "glassy";
		Easel one = Easel.of(W, H), both = Easel.of(W, H);
		one.world();
		both.world();
		dev.skyglass.gui.Titles.coop("New Coop Message", dev.skyglass.chat.CoopChat.COLOR);
		Thread.sleep(200);
		dev.skyglass.gui.Titles.render(one);
		dev.skyglass.gui.Titles.show("DONE", "Mithril Miner", 0xFF7AD9);
		Thread.sleep(200);
		dev.skyglass.gui.Titles.render(both);
		one.save("coop-title");
		both.save("coop-title-and-done");
		Easel empty = Easel.of(W, H);
		empty.world();
		assertTrue(empty.differs(one) > 200);
		assertTrue(one.differs(both) > 200);
	}

	/** 6.4: each of Diana's four rare mobs has a title in its own running colours, readable on every ground, and none looks like another. */
	@Test
	void dianasTitlesEachInTheirOwnColours() throws Exception {
		for (String id : new String[] {"glassy", "classic"}) {
			cfg.theme = id;
			Easel[] all = new Easel[dev.skyglass.events.DianaLook.RARE.length];
			for (int i = 0; i < all.length; i++) {
				all[i] = Easel.of(W, H);
				all[i].world();
				dev.skyglass.events.DianaLook.shared(dev.skyglass.events.DianaLook.RARE[i]);
				Thread.sleep(420);
				dev.skyglass.gui.Titles.render(all[i]);
				all[i].save("diana-title-" + i + "-" + id);
				for (int k = 0; k < i; k++) assertTrue(all[i].differs(all[k]) > 400);
			}
		}
		cfg.theme = "glassy";
		dev.skyglass.events.DianaLook.down("Sphinx");
		Thread.sleep(420);
		Easel down = Easel.of(W, H);
		down.world();
		dev.skyglass.gui.Titles.render(down);
		down.save("diana-title-down");
	}

	/** 24.12.2026: the minimap on some islands - close, medium and far, turning with you and with north up. */
	@Test
	void theMinimap() throws Exception {
		Easel[] both = new Easel[2];
		for (int i = 0; i < 2; i++) {
			cfg.theme = i == 0 ? "glassy" : "classic";
			Easel e = both[i] = Easel.of(560, 420);
			e.world();
			Theme.hud = true;
			var f = e.font();
			var hub = dev.skyglass.board.Island.HUB;
			var mines = dev.skyglass.board.Island.DWARVEN;
			dev.skyglass.map.MapStage.paint(e, f, 8, 8, hub, false, -20, 70, -60, 120, 1, true);
			dev.skyglass.map.MapStage.paint(e, f, 144, 8, mines, false, 0, 149, -40, 200, 1, true);
			dev.skyglass.map.MapStage.paint(e, f, 280, 8, dev.skyglass.board.Island.CRIMSON, false, -360, 80, -560, 90, 1, true);
			dev.skyglass.map.MapStage.paint(e, f, 416, 8, mines, true, 0, 128, 300, 250, 1, true); // the Glacite Tunnels
			dev.skyglass.map.MapStage.paint(e, f, 8, 144, hub, false, -20, 70, -60, 120, 0, true);
			dev.skyglass.map.MapStage.paint(e, f, 144, 144, hub, false, -20, 70, -60, 120, 2, true);
			dev.skyglass.map.MapStage.paint(e, f, 280, 144, dev.skyglass.board.Island.HOLLOWS, false, 512, 100, 512, 30, 2, true);
			dev.skyglass.map.MapStage.paint(e, f, 416, 144, dev.skyglass.board.Island.END, false, -580, 80, -280, 180, 1, true);
			dev.skyglass.map.MapStage.paint(e, f, 8, 280, hub, false, -20, 70, -60, 120, 1, false);
			dev.skyglass.map.MapStage.paint(e, f, 144, 280, dev.skyglass.board.Island.RIFT, false, -60, 72, -100, 0, 1, true);
			dev.skyglass.map.MapStage.paint(e, f, 280, 280, dev.skyglass.board.Island.SPIDER, false, -280, 90, -260, 45, 1, true);
			dev.skyglass.map.MapStage.paint(e, f, 416, 280, dev.skyglass.board.Island.GALATEA, false, -650, 80, 0, 300, 2, false);
			Theme.hud = false;
			assertEquals(0, e.pose().m20(), "the pose is back where it was");
			e.save("minimap-" + cfg.theme);
		}
		assertTrue(both[0].differs(both[1]) > 100_000);
	}

	/** Its ground turns exactly as what stands on it does: a red square on the ground is where an NPC in its middle is drawn, wherever you look. */
	@Test
	void theMinimapsGroundTurnsWithItsMarks() {
		for (String id : new String[] {"glassy", "classic"}) for (int zoom = 0; zoom < 3; zoom++) for (int yaw = -200; yaw <= 400; yaw += 40) for (boolean turns : new boolean[] {true, false}) {
			cfg.theme = id;
			Easel e = Easel.of(140, 140);
			Theme.hud = true;
			float[] at = dev.skyglass.map.MapStage.square(e, e.font(), 9, 9, yaw, zoom, turns);
			Theme.hud = false;
			int c = e.at(at[0], at[1]);
			assertTrue((c >> 16 & 255) > 150 && (c & 255) < 150, id + " " + zoom + " " + yaw + ": " + Integer.toHexString(c));
		}
	}

	/** Any window of SkyGlass, painted until its opening movement is over. */
	private static Easel window(String id, String name, java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> make) throws Exception {
		cfg.theme = id;
		Easel e = Easel.of(W, H);
		var s = make.get();
		s.width = W;
		s.height = H;
		open(e, s);
		e.save(name + "-" + id);
		return e;
	}

	/** A window opens with a little movement: blind until it stands, then painted once. */
	private static void open(Easel e, net.minecraft.client.gui.screens.Screen s) throws InterruptedException {
		for (int i = 0; i < FRAMES; i++) {
			e.blind = i < FRAMES - 1;
			if (!e.blind) e.world();
			dev.skyglass.gui.Tone.begin(s);
			s.extractBackground(e, Easel.MOUSE_X, Easel.MOUSE_Y, 0); // #mc<26.4
			//#mc26.4 s.extractBackground(e);
			int was = dev.skyglass.gui.Letters.begin(); // in the game the window's own hooks do it
			try {
				s.extractRenderState(e, Easel.MOUSE_X, Easel.MOUSE_Y, 0); // #mc<26.4
				//#mc26.4 s.extractRenderState(e);
			} finally {
				dev.skyglass.gui.Letters.end(was);
				dev.skyglass.gui.Tone.end();
			}
			Thread.sleep(12);
		}
	}

	/** 22.12.2026: the windows in the light mode, in both themes. */
	@Test
	void theWindowsInTheLightMode() throws Exception {
		int was = cfg.accent, tint = cfg.tint;
		cfg.lightMode = true;
		cfg.accent = 0x62C4FF; // the one SkyGlass starts with
		cfg.tint = 0x120C1C;
		try {
			for (String t : new String[] {"glassy", "classic"}) {
				window(t, "light-settings", () -> new SettingsScreen(null));
				window(t, "light-ranks", () -> new dev.skyglass.garden.RanksScreen(null));
				window(t, "light-dashboard", () -> new dev.skyglass.planner.DashboardScreen(null));
				window(t, "light-routes", () -> new dev.skyglass.nav.RouteScreen(null));
				window(t, "light-items", () -> new dev.skyglass.inventory.ItemBrowserScreen(null, "drill"));
				window(t, "light-ai", () -> new dev.skyglass.ai.AiScreen(null));
			}
		} finally {
			cfg.lightMode = false;
			cfg.accent = was;
			cfg.tint = tint;
		}
	}


	/** 6.4: your own picture on the Hub's map - its window with a picture and before one was chosen, dark and light. */
	@Test
	void theHubMapWindow() throws Exception {
		int was = cfg.accent, tint = cfg.tint;
		cfg.accent = 0x62C4FF;
		cfg.tint = 0x120C1C;
		try {
			for (int i = 0; i < 4; i++) {
				cfg.lightMode = i == 2;
				cfg.theme = i == 1 ? "classic" : "glassy";
				int w = i == 3 ? 427 : 640, h = i == 3 ? 240 : 360;
				Easel e = Easel.of(w, h);
				open(e, dev.skyglass.world.HubMapStage.screen(i != 3, w, h));
				e.save("hubmap-" + new String[] {"glassy", "classic", "light", "empty"}[i]);
			}
		} finally {
			cfg.lightMode = false;
			cfg.accent = was;
			cfg.tint = tint;
			cfg.hubMapImage = "";
		}
	}

	/** 6.4: SBO's party finder - all parties, with your numbers and a card open, one kind, nothing there yet. */
	@Test
	void thePartyFinder() throws Exception {
		int was = cfg.accent, tint = cfg.tint;
		cfg.accent = 0x62C4FF;
		cfg.tint = 0x120C1C;
		try {
			for (int i = 0; i < 6; i++) {
				cfg.lightMode = i == 4;
				cfg.theme = i == 2 ? "classic" : "glassy";
				int w = i == 5 ? 427 : 640, h = i == 5 ? 240 : 360;
				Easel e = Easel.of(w, h);
				open(e, dev.skyglass.party.PartyStage.screen(new int[] {0, 1, 1, 2, 1, 3}[i], w, h));
				e.save("party-" + new String[] {"all", "mine", "classic", "fishing", "light", "empty"}[i]);
			}
		} finally {
			dev.skyglass.party.PartyStage.clear();
			cfg.lightMode = false;
			cfg.accent = was;
			cfg.tint = tint;
			cfg.theme = "glassy";
		}
	}

	/** 6.4: the owner's list of users - the active ones, a version, giving a role - and your own role with the old and the faster numbers. */
	@Test
	void theRoles() throws Exception {
		int was = cfg.accent, tint = cfg.tint;
		boolean online = cfg.rolesOnline;
		cfg.accent = 0x62C4FF;
		cfg.tint = 0x120C1C;
		cfg.rolesOnline = true;
		try {
			for (int i = 0; i < 7; i++) {
				cfg.lightMode = i == 5;
				cfg.theme = i == 2 ? "classic" : "glassy";
				int w = i == 6 ? 427 : 640, h = i == 6 ? 240 : 400;
				Easel e = Easel.of(w, h);
				open(e, dev.skyglass.roles.RolesStage.screen(new int[] {0, 1, 2, 3, 4, 0, 0}[i], w, h));
				e.save("roles-" + new String[] {"active", "version", "classic-give", "mine", "mine-faster", "light", "small"}[i]);
			}
		} finally {
			dev.skyglass.roles.RolesStage.clear();
			cfg.rolesOnline = online;
			cfg.lightMode = false;
			cfg.accent = was;
			cfg.tint = tint;
			cfg.theme = "glassy";
		}
	}

	/** 22.12.2026: the title and the pause menu and the proxies' window, dark and light, large and small. */
	@Test
	void theMenus() throws Exception {
		int was = cfg.accent, tint = cfg.tint;
		cfg.accent = 0x62C4FF;
		cfg.tint = 0x120C1C;
		cfg.theme = "glassy";
		try {
			for (int i = 0; i < 6; i++) {
				cfg.lightMode = i % 2 == 1;
				cfg.theme = i >= 4 ? "classic" : "glassy";
				int w = i / 2 == 1 ? 427 : 960, h = i / 2 == 1 ? 240 : 540;
				String as = new String[] {"dark", "light", "small-dark", "small-light", "classic-dark", "classic-light"}[i];
				dev.skyglass.client.MenuStage.paint(w, h, as, LookTest::open);
			}
		} finally {
			cfg.lightMode = false;
			cfg.accent = was;
			cfg.tint = tint;
		}
	}

	@Test
	void theOtherWindowsInBothThemes() throws Exception {
		both("ranks", () -> new dev.skyglass.garden.RanksScreen(null));
		both("dashboard", () -> new dev.skyglass.planner.DashboardScreen(null));
		both("routes", () -> new dev.skyglass.nav.RouteScreen(null));
		both("items", () -> new dev.skyglass.inventory.ItemBrowserScreen(null, "drill"));
		both("finder", () -> new dev.skyglass.finder.ItemFinderScreen(null, "drill"));
		both("ai", () -> new dev.skyglass.ai.AiScreen(null));
		both("shortcut", dev.skyglass.settings.SettingsSample::shortcut);
	}

	/** 24.12.2026: an answer says which model wrote it, the owner reads in red what keeps Claude away, and who had allowed the AI before is asked once more. */
	@Test
	void whoAnswered() throws Exception {
		try {
			both("ai-member", dev.skyglass.ai.AiSample::member);
			both("ai-owner", dev.skyglass.ai.AiSample::owner);
			both("ai-asked-again", () -> dev.skyglass.ai.AiSample.askedAgain(cfg));
		} finally {
			dev.skyglass.ai.AiSample.back(cfg);
		}
	}

	/** 8.12.2026: other SkyBlock mods are there, too - the question at the first start, its list, the same from the settings, and beside all seven. */
	@Test
	void whoShowsWhat() throws Exception {
		try {
			both("others-question", () -> dev.skyglass.settings.OtherModsSample.of(cfg, true, false, "skyhanni"));
			both("others-list", () -> dev.skyglass.settings.OtherModsSample.of(cfg, true, true, "skyhanni", "skyblocker"));
			both("others-settings", () -> dev.skyglass.settings.OtherModsSample.of(cfg, false, false, "skyhanni", "skyblocker", "skyocean"));
			both("others-seven", () -> dev.skyglass.settings.OtherModsSample.of(cfg, true, false, "skyhanni", "skyblocker", "skyocean", "customscoreboard", "feesh", "sbo", "skysoft"));
		} finally {
			dev.skyglass.settings.OtherModsSample.back(cfg);
		}
	}

	/** The scoreboard on twelve islands beside each other, as a player sees it there (board/BoardDemo). */
	private static Easel boards(String id, String name) throws Exception {
		cfg.theme = id;
		int slot = 198, w = slot * BoardSample.SCENES.length / 2, h = 1080;
		Easel e = Easel.of(w, h);
		e.world();
		int anchor = cfg.boardAnchor;
		var moved = cfg.hudPos == null ? null : cfg.hudPos.remove("board"); // at the top of its slot, not where it stands on the screen
		cfg.boardAnchor = 1;
		try {
			for (int i = 0; i < BoardSample.SCENES.length; i++) {
				Runnable board = BoardSample.scene(e, e.font(), cfg, BoardSample.SCENES[i]);
				e.pose().pushMatrix().translate((i % 6 + 1) * slot - w, (i / 6) * h / 2f);
				for (int f = 0; f < FRAMES; f++) {
					e.blind = f < FRAMES - 1;
					board.run();
					Thread.sleep(8);
				}
				e.pose().popMatrix();
			}
		} finally {
			cfg.boardAnchor = anchor;
			if (moved != null) cfg.hudPos.put("board", moved);
			BoardSample.off();
		}
		e.save(name + "-" + id);
		return e;
	}

	@Test
	void theScoreboardOnTheIslands() throws Exception {
		assertTrue(boards("glassy", "boards").differs(boards("classic", "boards")) > 100_000);
	}

	/** The styles Full, Balanced and Compact beside each other, the full one with everything that can be switched on. */
	private static Easel boardStyles(String id) throws Exception {
		cfg.theme = id;
		int slot = 410;
		Easel e = Easel.of(slot * 3, 540);
		e.world();
		String was = new com.google.gson.Gson().toJson(cfg);
		var moved = cfg.hudPos == null ? null : cfg.hudPos.remove("board");
		int anchor = cfg.boardAnchor, mode = cfg.boardMode;
		boolean slim = cfg.boardCompact, isl = cfg.boardIsland, tab = cfg.boardTabInfo, other = cfg.boardOther, session = cfg.boardSession, foot = cfg.boardFooter;
		cfg.boardAnchor = 1;
		try {
			for (int i = 0; i < 3; i++) {
				cfg.boardMode = i;
				cfg.boardCompact = i == 2;
				cfg.boardIsland = cfg.boardTabInfo = cfg.boardOther = cfg.boardSession = cfg.boardFooter = true;
				Runnable board = BoardSample.scene(e, e.font(), cfg, "mines");
				e.pose().pushMatrix().translate((i + 1) * slot - 3 * slot, 0);
				for (int f = 0; f < FRAMES; f++) {
					e.blind = f < FRAMES - 1;
					board.run();
					Thread.sleep(8);
				}
				e.pose().popMatrix();
			}
		} finally {
			cfg.boardAnchor = anchor;
			cfg.boardMode = mode;
			cfg.boardCompact = slim;
			cfg.boardIsland = isl;
			cfg.boardTabInfo = tab;
			cfg.boardOther = other;
			cfg.boardSession = session;
			cfg.boardFooter = foot;
			if (moved != null) cfg.hudPos.put("board", moved);
			BoardSample.off();
		}
		assertEquals(was, new com.google.gson.Gson().toJson(cfg));
		e.save("boardstyles-" + id);
		return e;
	}

	@Test
	void theScoreboardInItsStyles() throws Exception {
		assertTrue(boardStyles("glassy").differs(boardStyles("classic")) > 60_000);
	}

	/** 7.12.2026: the cards beside a menu. They are never Classic's lines of text there, but the same build, flat. */
	@Test
	void theCardsBesideAMenu() throws Exception {
		Easel[] e = new Easel[2];
		for (int k = 0; k < 2; k++) {
			cfg.theme = k == 0 ? "glassy" : "classic";
			e[k] = Easel.of(4 * 194 + 8, 400);
			e[k].world();
			int[] y = new int[4];
			for (Widget w : Cards.menus(e[k].font())) {
				w.layout(e[k].font());
				int c = 0;
				for (int i = 1; i < 4; i++) if (y[i] < y[c]) c = i;
				w.draw(e[k], e[k].font(), 8 + c * 194, 8 + y[c]);
				y[c] += w.height() + 8;
			}
			e[k].save("cards-menu-" + cfg.theme);
		}
		assertTrue(e[0].differs(e[1]) > 60_000);
	}

	/** 7.12.2026: what is always there - today, the sacks, the numbers at the top, the way to somewhere. */
	@Test
	void theCardsThatAreAlwaysThere() throws Exception {
		Easel[] e = {deck("glassy", "cards-always", 4, Cards::always), deck("classic", "cards-always", 4, Cards::always)};
		for (int k = 0; k < 2; k++) {
			cfg.theme = k == 0 ? "glassy" : "classic";
			Theme.hud = true;
			Easel.set(dev.skyglass.gui.StatsHud.class, null, "SHOWN", new float[] {0.9f, 0.82f, 0.99f, 0.4f});
			Stage.call(dev.skyglass.gui.StatsHud.class, "pills", e[k], e[k].font(), new String[] {"FPS", "PING", "TPS", "CPS"}, new String[] {"241", "38ms", "19.9", "6"},
					new int[] {0xFF7AB6, 0x6BC8FF, 0x6BE68A, 0xFFB454}, 8, 200, 17, 8, 200, 6, 3);
			Stage.call(dev.skyglass.nav.Navigator.class, "capsule", e[k], e[k].font(), "↗", "Onyx  148m", 0xB48CFF, 8, 228, 100);
			Theme.hud = false;
			e[k].save("cards-always-" + cfg.theme);
		}
		assertTrue(e[0].differs(e[1]) > 20_000);
	}

	private interface Deck {
		List<Widget> cards(net.minecraft.client.gui.Font f) throws Exception;
	}

	/** Cards beside each other, each below the one that leaves the most room. */
	private static Easel deck(String id, String name, int columns, Deck deck) throws Exception {
		cfg.theme = id;
		Easel e = Easel.of(columns * 194 + 8, 600);
		e.world();
		Theme.hud = true;
		try {
			int[] y = new int[columns];
			for (Widget w : deck.cards(e.font())) {
				w.layout(e.font());
				int c = 0;
				for (int i = 1; i < columns; i++) if (y[i] < y[c]) c = i;
				w.draw(e, e.font(), 8 + c * 194, 8 + y[c]);
				y[c] += w.height() + 8;
			}
		} finally {
			Theme.hud = false;
		}
		e.save(name + "-" + id);
		return e;
	}

	/** 7.12.2026: what you make - the card of every grind, the ghosts, the powder chests and Diana's ritual. */
	@Test
	void theProfitCards() throws Exception {
		assertTrue(deck("glassy", "cards-profit", 4, Cards::profit).differs(deck("classic", "cards-profit", 4, Cards::profit)) > 60_000);
	}

	/** 7.12.2026: the Garden - what you farm, pests, the contest, your weight, visitors, the composter -, and Hoppity's Hunt. */
	@Test
	void theFarmingCards() throws Exception {
		Deck all = f -> {
			List<Widget> l = new java.util.ArrayList<>(List.of(farming(), milestone(), pests()));
			l.addAll(Cards.farming(f));
			return l;
		};
		assertTrue(deck("glassy", "cards-farming", 4, all).differs(deck("classic", "cards-farming", 4, all)) > 60_000);
	}

	/** 7.12.2026: what stands beside you when you fight (a slayer's boss itself is in the picture of the cards of the game's state). */
	@Test
	void theCombatCards() throws Exception {
		assertTrue(deck("glassy", "cards-combat", 4, Cards::combat).differs(deck("classic", "cards-combat", 4, Cards::combat)) > 50_000);
	}

	/** 7.12.2026: fishing, foraging, the safari and the shards. */
	@Test
	void theFishingAndForagingCards() throws Exception {
		assertTrue(deck("glassy", "cards-wild", 4, Cards::wild).differs(deck("classic", "cards-wild", 4, Cards::wild)) > 50_000);
	}

	/** 7.12.2026: what stands beside you in the mines, the commissions of the Dwarven Mines and of the Glacite Tunnels with it. */
	@Test
	void theMiningCards() throws Exception {
		Easel[] e = {deck("glassy", "cards-mining", 4, Cards::mining), deck("classic", "cards-mining", 4, Cards::mining)};
		for (int k = 0; k < 2; k++) {
			cfg.theme = k == 0 ? "glassy" : "classic";
			for (int i = 0; i < 2 * FRAMES; i++) {
				e[k].blind = i % FRAMES < FRAMES - 1;
				e[k].pose().pushMatrix().translate(i < FRAMES ? 0 : 210, 320 - 120);
				if (i < FRAMES) dev.skyglass.mining.CommissionSample.paint(e[k], e[k].font(), cfg);
				else dev.skyglass.mining.CommissionSample.tunnels(e[k], e[k].font(), cfg);
				e[k].pose().popMatrix();
				Thread.sleep(12);
			}
			e[k].save("cards-mining-" + cfg.theme);
		}
		assertTrue(e[0].differs(e[1]) > 60_000);
	}

	private static void both(String name, java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> make) throws Exception {
		assertTrue(window("glassy", name, make).differs(window("classic", name, make)) > 20_000, name);
	}

	private static Easel storage(String id) throws Exception {
		cfg.theme = id;
		Easel e = Easel.of(W, H);
		e.world();
		int was = dev.skyglass.gui.Letters.begin();
		try {
			dev.skyglass.overlay.OverlaySample.paint(e, e.font());
		} finally {
			dev.skyglass.gui.Letters.end(was);
		}
		e.save("storage-" + id);
		return e;
	}

	@Test
	void theStorageInBothThemes() throws Exception {
		assertTrue(storage("glassy").differs(storage("classic")) > 60_000);
	}

	private static Easel settings(String id, String page) throws Exception {
		cfg.theme = id;
		Easel e = Easel.of(W, H);
		SettingsScreen s = new SettingsScreen(null);
		s.width = W;
		s.height = H;
		if (page != null) dev.skyglass.settings.SettingsSample.open(s, page);
		open(e, s);
		if ("menu".equals(page)) {
			dev.skyglass.settings.SettingsSample.press(s);
			open(e, s);
		}
		e.save("settings-" + id + (page == null ? "" : "-" + page.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z]+", "-")));
		return e;
	}

	@Test
	void theSettingsInBothThemes() throws Exception {
		for (String page : new String[] {null, "Look", "Farming"}) assertTrue(settings("glassy", page).differs(settings("classic", page)) > 200_000, page);
	}

	/** The window in its other states: sliders and keys, a sub page with its way back, the search, the profiles, an open menu, a question. */
	@Test
	void theSettingsInTheirOtherStates() throws Exception {
		for (String state : new String[] {"Visuals", "Keys", "Pests & Loadout", "search:title", "profiles", "menu", "dialog"})
			assertTrue(settings("glassy", state).differs(settings("classic", state)) > 100_000, state);
	}

	@Test
	void miningScoreboard() throws Exception {
		var sample = new GlassConfig();
		sample.boardMode = 0;
		sample.boardCompact = false;
		sample.boardAnchor = 1;
		sample.accent = 0x65BBFF;
		String old = cfg.theme;
		try {
			Easel e = Easel.of(412, 374);
			e.world();
			for (int i = 0; i < 2; i++) {
				cfg.theme = sample.theme = i == 0 ? "glassy" : "classic";
				Runnable board = BoardSample.mining(e, e.font(), sample);
				e.pose().pushMatrix().translate(i == 0 ? -206 : 0, 0);
				for (int f = 0; f < FRAMES; f++) {
					e.blind = f < FRAMES - 1;
					board.run();
					Thread.sleep(8);
				}
				e.pose().popMatrix();
			}
			e.save("mining-scoreboard");
		} finally {
			cfg.theme = old;
			BoardSample.off();
		}
	}
}
