package dev.skyglass.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.BoardSample;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.garden.FarmIcons;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Theme;
import dev.skyglass.mmm.MoneyCards;
import dev.skyglass.settings.SettingsScreen;
import net.minecraft.client.gui.screens.Screen;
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
		return hud(id, "hud-" + id);
	}

	private static Easel hud(String id, String name) throws Exception {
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
		e.save(name);
		return e;
	}

	@Test
	void densityChangesHudSheetsAndSettingsBelowTheirOldFloor() throws Exception {
		cfg.theme = "glassy";
		float old = cfg.glassOpacity;
		try {
			for (int kind = 0; kind < 3; kind++) {
				Easel previous = null;
				for (float density : new float[] {0.4f, 0.6f, 0.75f, 1f}) {
					cfg.glassOpacity = density;
					Easel e = Easel.of(160, 90);
					e.world = "snow";
					e.world();
					if (kind == 0) GlassKit.pane(e, 8, 8, 140, 70, 8);
					else if (kind == 1) GlassKit.sheet(e, 8, 8, 140, 70, 8);
					else {
						Glass.begin();
						Glass.pane(e, 8, 8, 140, 70, 8, 1f, false);
						Glass.end(e);
					}
					if (previous != null) assertTrue(previous.differs(e) > 5000, "glass " + kind + " at " + density);
					previous = e;
				}
			}
		} finally {
			cfg.glassOpacity = old;
		}
	}

	@Test
	void glassyUsesTheStorageTypefaceAndLeavesTheWorldBetweenGroupsClear() throws Exception {
		cfg.theme = "glassy";
		Theme.hud = true;
		var font = dev.skyglass.gui.Letters.of(net.minecraft.network.chat.FontDescription.DEFAULT);
		Theme.hud = false;
		int before = dev.skyglass.gui.Letters.begin();
		try {
			assertEquals(font, dev.skyglass.gui.Letters.of(net.minecraft.network.chat.FontDescription.DEFAULT));
		} finally {
			dev.skyglass.gui.Letters.end(before);
		}
		Easel e = Easel.of(220, 230);
		e.world = "snow";
		e.world();
		Easel world = Easel.of(220, 230);
		world.world = "snow";
		world.world();
		Theme.hud = true;
		profit().layout(e.font()).draw(e, e.font(), 6, 8);
		boolean gap = false;
		for (int y = 44; y < 106; y++) {
			if (e.at(95, y) == world.at(95, y) && e.at(95, y - 6) != world.at(95, y - 6)
					&& e.at(95, y + 6) != world.at(95, y + 6)) gap = true;
		}
		assertTrue(gap, "profit and items have separate glass surfaces");
	}

	@Test
	void hudAtDefaultDensity() throws Exception {
		float saved = cfg.glassOpacity;
		try {
			cfg.glassOpacity = 0.25f;
			measureCards("-default");
		} finally {
			cfg.glassOpacity = saved;
		}
	}

	@Test
	void hudCardsStayReadable() throws Exception {
		measureCards("");
	}

	private void measureCards(String suffix) throws Exception {
		cfg.theme = "glassy";
		Theme.hud = true;
		boolean dark = cfg.visualDarkMode;
		int effects = cfg.effects, anchor = cfg.boardAnchor;
		var board = cfg.hudPos.remove("board");
		cfg.boardAnchor = 1;
		cfg.effects = 0;
		var failures = new java.util.ArrayList<String>();
		try {
			for (boolean darker : new boolean[] {false, true}) {
				cfg.visualDarkMode = darker;
				for (String world : List.of("snow", "cave")) {
					Easel e = Easel.of(720, 390);
					Theme.hud = true;
					e.world = world;
					e.world();
					e.measureHud = true;
					var f = e.font();
					farming().layout(f).draw(e, f, 6, 8);
					profit().layout(f).draw(e, f, 6, 110);
					milestone().layout(f).draw(e, f, 205, 8);
					pests().layout(f).draw(e, f, 205, 246);
					e.blind = true;
					e.measureHud = false;
					for (int i = 0; i < FRAMES; i++) {
						BoardSample.paint(e, f, cfg, i == 0);
						Thread.sleep(12);
					}
					e.blind = false;
					e.measureHud = true;
					BoardSample.paint(e, f, cfg, false);
					String name = world + (darker ? "-dark" : "");
					e.save("hud-contrast-" + name + suffix);
					e.faint.headMap(3.0).forEach((ratio, word) -> failures.add(String.format("%s %.2f %s", name, ratio, word)));
				}
			}
			assertTrue(failures.isEmpty(), String.join(" | ", failures));
		} finally {
			cfg.visualDarkMode = dark;
			cfg.effects = effects;
			cfg.boardAnchor = anchor;
			if (board != null) cfg.hudPos.put("board", board);
			BoardSample.off();
		}
	}

	/** 28.12.2026: tint, darker glass and the flowing light reach the HUD's cards, the overlays' panes and the menus' ground alike; and the rarities as glass. */
	@Test
	void theLookSettingsReachEveryGlass() throws Exception {
		int tint = cfg.tint, effects = cfg.effects;
		boolean dark = cfg.visualDarkMode, move = cfg.visualDarkAnimation, flow = cfg.flowingLight;
		String theme = cfg.theme;
		var clock = dev.skyglass.ui.Lux.clock;
		try {
			cfg.theme = "glassy";
			cfg.visualDarkAnimation = false;
			cfg.effects = 1;
			dev.skyglass.ui.Lux.clock = () -> 40_000L;
			Easel[] all = new Easel[5];
			for (int i = 0; i < 5; i++) {
				cfg.tint = i == 1 ? 0x0C1C16 : i == 2 ? 0x120C1C : 0x050507;
				cfg.visualDarkMode = i == 3;
				cfg.flowingLight = i == 4;
				all[i] = hud("glassy", "tint-hud-" + i);
				int grey = Theme.body(0x3A4350), r = grey >> 16 & 255, g = grey >> 8 & 255, b = grey & 255;
				if (i == 1) assertTrue(g > r + 12 && g > b, "green glass");
				if (i == 2) assertTrue(b > g + 12 && r > g, "violet glass");
				if (i == 3) assertTrue(Math.max(r, Math.max(g, b)) < 0x32, "dark glass");
				if (i > 0) assertTrue(all[0].differs(all[i]) > 20_000, "the HUD, " + i);
			}
			for (int kind = 0; kind < 3; kind++) {
				Easel[] at = new Easel[5];
				for (int i = 0; i < 5; i++) {
					cfg.tint = i == 1 ? 0x0C1C16 : i == 2 ? 0x120C1C : 0x050507;
					cfg.visualDarkMode = i == 3;
					cfg.flowingLight = i == 4;
					Easel e = at[i] = Easel.of(300, 200);
					e.world();
					if (kind == 0) GlassKit.pane(e, 20, 20, 240, 150, 9);
					else if (kind == 1) GlassKit.sheet(e, 20, 20, 240, 150, 9);
					else {
						Glass.begin();
						Glass.pane(e, 20, 20, 240, 150, 9, 1f, false);
						Glass.end(e);
					}
					if (i > 0) assertTrue(at[0].differs(e) > 15_000, "glass " + kind + ", setting " + i + ": " + at[0].differs(e));
				}
			}
		} finally {
			cfg.tint = tint;
			cfg.effects = effects;
			cfg.visualDarkMode = dark;
			cfg.visualDarkAnimation = move;
			cfg.flowingLight = flow;
			cfg.theme = theme;
			dev.skyglass.ui.Lux.clock = clock;
		}
	}

	/** 26.12.2026: the light behind the cards wanders when asked to - at three moments of its way; standing still it is the same picture every time. */
	@Test
	void theHudInFlowingLight() throws Exception {
		var clock = dev.skyglass.ui.Lux.clock;
		int effects = cfg.effects;
		try {
			cfg.effects = 1;
			cfg.flowingLight = true;
			Easel[] at = new Easel[3];
			for (int i = 0; i < 3; i++) {
				long now = 40_000L + i * 4_000L;
				dev.skyglass.ui.Lux.clock = () -> now;
				at[i] = hud("glassy", "flow-hud-" + (i + 1));
			}
			assertTrue(at[0].differs(at[1]) > 20_000 && at[1].differs(at[2]) > 20_000, "it wanders");
			cfg.flowingLight = false;
			assertTrue(at[0].differs(hud("glassy", "flow-hud-off")) > 20_000, "and only when asked to");
		} finally {
			cfg.effects = effects;
			cfg.flowingLight = false;
			dev.skyglass.ui.Lux.clock = clock;
		}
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
		int effects = cfg.effects;
		cfg.effects = 0; // it stands: a card that just came is still on its way in (ui/Flow)
		try {
			built.show(early, f, 4, 190);
			profit().layout(f).show(late, f, 4, 190);
		} finally {
			cfg.effects = effects;
		}
		assertEquals(0, early.differs(late));
	}

	/** The co-op title is small and stands higher; SkyGlass 7: a title that matters more takes its place - never two at once. */
	@Test
	void theCoopTitleStandsHigherAndAlone() throws Exception {
		dev.skyglass.gui.Titles.TURN.drop(c -> true);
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
		both.save("coop-title-then-done");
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
				dev.skyglass.gui.Titles.TURN.drop(c -> true);
				dev.skyglass.events.DianaLook.shared(dev.skyglass.events.DianaLook.RARE[i]);
				Thread.sleep(420);
				dev.skyglass.gui.Titles.render(all[i]);
				all[i].save("diana-title-" + i + "-" + id);
				for (int k = 0; k < i; k++) assertTrue(all[i].differs(all[k]) > 400);
			}
		}
		cfg.theme = "glassy";
		dev.skyglass.gui.Titles.TURN.drop(c -> true);
		dev.skyglass.events.DianaLook.down("Sphinx");
		Thread.sleep(420);
		Easel down = Easel.of(W, H);
		down.world();
		dev.skyglass.gui.Titles.render(down);
		down.save("diana-title-down");
	}

	/** 24.12.2026: your slayer boss is there - a big title whose small line counts the way down, until another title takes its place. */
	@Test
	void theBossAlert() throws Exception {
		for (String id : new String[] {"glassy", "classic"}) {
			cfg.theme = id;
			Easel far = Easel.of(W, H), near = Easel.of(W, H);
			far.world();
			near.world();
			dev.skyglass.gui.Titles.alarm("BOSS", "Voidgloom Seraph IV", 0xD070FF);
			Thread.sleep(420);
			assertTrue(dev.skyglass.gui.Titles.sub("BOSS", "Voidgloom Seraph IV  18m \u2197"));
			dev.skyglass.gui.Titles.render(far);
			assertTrue(dev.skyglass.gui.Titles.sub("BOSS", "Voidgloom Seraph IV  6m \u2191"));
			dev.skyglass.gui.Titles.render(near);
			far.save("boss-alert-" + id);
			assertTrue(far.differs(near) > 20, "the distance counts down");
			dev.skyglass.gui.Titles.news("DONE", "Mithril Miner", 0xFF7AD9);
			assertTrue(dev.skyglass.gui.Titles.sub("BOSS", "x"), "what you must act on keeps its place");
			dev.skyglass.gui.Titles.TURN.drop(c -> true);
			assertTrue(!dev.skyglass.gui.Titles.sub("BOSS", "x"), "it is gone");
		}
		cfg.theme = "glassy";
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

	/** 26.12.2026: the minimap in a Glacite Mineshaft, with its mobs, corpses and the way out: from close to far, turning and with north up. */
	@Test
	void theMinimapInAMineshaft() throws Exception {
		Easel[] both = new Easel[2];
		for (int i = 0; i < 2; i++) {
			cfg.theme = i == 0 ? "glassy" : "classic";
			Easel e = both[i] = Easel.of(560, 146);
			e.world();
			Theme.hud = true;
			for (int k = 0; k < 4; k++) dev.skyglass.map.MapStage.shaft(e, e.font(), 8 + 136 * k, 8, 110, k == 3 ? 1 : k, k < 3);
			Theme.hud = false;
			assertEquals(0, e.pose().m20(), "the pose is back where it was");
			e.save("minimap-mineshaft-" + cfg.theme);
		}
		assertTrue(both[0].differs(both[1]) > 20_000);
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

	/** 24.12.2026: the way you are led and your waypoints on the minimap, turning and with north up. */
	@Test
	void theWayOnTheMinimap() throws Exception {
		int accent = cfg.accent;
		cfg.accent = 0x62C4FF;
		try {
			for (String id : new String[] {"glassy", "classic"}) {
				cfg.theme = id;
				Easel e = Easel.of(560, 146);
				e.world();
				Theme.hud = true;
				var hub = dev.skyglass.board.Island.HUB;
				dev.skyglass.map.MapStage.led(e, e.font(), 8, 8, hub, -20, 70, -60, 120, 1, true, "Castle");
				dev.skyglass.map.MapStage.led(e, e.font(), 144, 8, hub, -20, 70, -60, 120, 1, false, "Castle");
				dev.skyglass.map.MapStage.led(e, e.font(), 280, 8, hub, -20, 70, -60, 30, 0, true, "Forest");
				dev.skyglass.map.MapStage.led(e, e.font(), 416, 8, hub, -20, 70, -60, 120, 2, true, "Crypt");
				Theme.hud = false;
				e.save("minimap-way-" + id);
			}
		} finally {
			dev.skyglass.map.MapStage.leave();
			cfg.accent = accent;
		}
	}

	/** 24.12.2026: the big map - all of an island, closer, with the search open, on the way to something, in a cave, in a small window, light; your own island. */
	@Test
	void theBigMap() throws Exception {
		int was = cfg.accent, tint = cfg.tint, effects = cfg.effects;
		cfg.accent = 0x62C4FF;
		cfg.tint = 0x120C1C;
		cfg.effects = 0; // nothing moves: everything is where it goes to at once
		var hub = dev.skyglass.board.Island.HUB;
		var mines = dev.skyglass.board.Island.DWARVEN;
		String[] names = {"glassy", "classic", "light", "small", "search", "way", "cave", "tip", "none", "classic-near", "crimson", "small-search", "private"};
		try {
			for (int i = 0; i < names.length; i++) {
				cfg.lightMode = i == 2;
				cfg.theme = i == 1 || i == 9 ? "classic" : "glassy";
				boolean small = i == 3 || i == 11, large = i < 2;
				int w = small ? 427 : large ? 960 : 640, h = small ? 240 : large ? 540 : 360;
				Easel e = Easel.of(w, h);
				e.mouse(1, 1);
				var is = i == 5 || i == 10 ? dev.skyglass.board.Island.CRIMSON : i == 6 ? mines : i == 8 ? dev.skyglass.board.Island.CATACOMBS : i == 12 ? dev.skyglass.board.Island.PRIVATE : hub;
				double[] at = is == mines ? new double[] {0, 149, -40} : is == hub ? new double[] {-20, 70, -60} : i == 12 ? new double[] {7, 100, 7} : new double[] {-360, 80, -430};
				var s = dev.skyglass.map.MapStage.big(is, at[0], at[1], at[2], 120, w, h, i != 8 && i != 12);
				if (i > 3 && i != 8 && i != 10 && i != 12) blind(e, s);
				if (i == 4 || i == 11) dev.skyglass.map.MapStage.type(s, "ba");
				if (i == 5) {
					dev.skyglass.map.MapStage.type(s, "dojo");
					dev.skyglass.map.MapStage.key(s, com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
					s = dev.skyglass.map.MapStage.again(s);
				}
				if (i == 7 || i == 9) for (int k = 0; k < 5; k++) s.mouseScrolled(w / 2.0 + 40, h / 2.0 - 10, 0, 1);
				if (i == 7) {
					blind(e, s);
					int[] on = dev.skyglass.map.MapStage.spot(s, is, "Hub");
					e.mouse(on[0], on[1]);
				}
				open(e, s, i == 7 || i == 9 ? 5 : 4, i == 7 || i == 9 ? 45 : 0);
				e.save("bigmap-" + names[i]);
				assertEquals(0, e.pose().m20(), "the pose is back where it was");
			}
		} finally {
			dev.skyglass.map.MapStage.leave();
			cfg.lightMode = false;
			cfg.accent = was;
			cfg.tint = tint;
			cfg.effects = effects;
			cfg.theme = "glassy";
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
		open(e, s, FRAMES, 12);
	}

	/** The first frames are blind, {@code wait} milliseconds between them; the last one is painted. */
	private static void open(Easel e, net.minecraft.client.gui.screens.Screen s, int frames, int wait) throws InterruptedException {
		for (int i = 1; i < frames; i++) {
			blind(e, s);
			Thread.sleep(wait);
		}
		e.blind = false;
		e.world();
		frame(e, s);
	}

	/** One frame that nobody sees. */
	private static void blind(Easel e, net.minecraft.client.gui.screens.Screen s) {
		e.blind = true;
		frame(e, s);
	}

	static void frame(Easel e, net.minecraft.client.gui.screens.Screen s) {
		dev.skyglass.gui.Tone.begin(s);
		s.extractBackground(e, e.mouseX(), e.mouseY(), 0); // #mc<26.4
		//#mc26.4 s.extractBackground(e);
		int was = dev.skyglass.gui.Letters.begin(); // in the game the window's own hooks do it
		try {
			s.extractRenderState(e, e.mouseX(), e.mouseY(), 0); // #mc<26.4
			//#mc26.4 s.extractRenderState(e);
		} finally {
			dev.skyglass.gui.Letters.end(was);
			dev.skyglass.gui.Tone.end();
		}
	}

	private static Screen sampleWindow(String name, int w, int h) throws Exception {
		Screen s = switch (name) {
			case "coach" -> dev.skyglass.coach.CoachStage.screen("home", 0, w, h);
			case "planner" -> new dev.skyglass.planner.DashboardScreen(null);
			case "ai" -> new dev.skyglass.ai.AiScreen(null);
			case "routes" -> new dev.skyglass.nav.RouteScreen(null);
			case "party" -> dev.skyglass.party.PartyStage.screen(0, w, h);
			case "roles" -> dev.skyglass.roles.RolesStage.screen(0, w, h);
			case "npcs" -> new dev.skyglass.nav.NpcScreen(null, "");
			case "finder" -> new dev.skyglass.finder.ItemFinderScreen(null, "drill");
			case "items" -> new dev.skyglass.inventory.ItemBrowserScreen(null, "drill");
			case "ranks" -> new dev.skyglass.garden.RanksScreen(null);
			case "greenhouse" -> (Screen) Stage.make("dev.skyglass.garden.GreenhouseScreen", (Object) null);
			case "diana" -> {
				var type = dev.skyglass.events.DianaProfileScreen.class;
				Screen viewer = (Screen) Stage.make(type.getName(), (Object) null);
				var data = com.google.gson.JsonParser.parseString("""
						{"name":"Practice","skyblock":{"status":"ok","profiles":[{"name":"Pear","level":145,"mythos":{"trail":80,"combat":42,"treasure":12,"kills":35,"chains":22}}]}}
						""").getAsJsonObject();
				Object profile = Stage.call(Class.forName("dev.skyglass.events.DianaProfile"), "read", data);
				Stage.field(type, "requested").set(viewer, "Practice");
				Stage.field(type, "pending").set(viewer, java.util.concurrent.CompletableFuture.completedFuture(profile));
				yield viewer;
			}
			default -> throw new IllegalArgumentException(name);
		};
		s.width = w;
		s.height = h;
		if (name.equals("npcs") || name.equals("routes") || name.equals("diana")) Stage.on(s.getClass(), s, "init");
		return s;
	}

	@Test
	void readableWindows() throws Exception {
		boolean light = cfg.lightMode, online = cfg.rolesOnline;
		String old = cfg.theme;
		var failures = new java.util.LinkedHashSet<String>();
		try {
			cfg.rolesOnline = true;
			// Repaint the same buffer for all views of a given size.
			for (int w : new int[]{640, 480}) {
				int h = w * 9 / 16;
				Easel e = Easel.of(w, h);
				for (String name : List.of("diana", "npcs", "greenhouse", "coach", "planner", "ai", "routes", "finder", "items", "ranks", "party", "roles")) {
					for (String theme : List.of("glassy", "classic")) for (boolean day : new boolean[]{false, true}) {
						cfg.theme = theme;
						cfg.lightMode = day;
						Screen s = sampleWindow(name, w, h);
						for (String world : List.of("snow", "cave")) {
							e.faint.clear();
							e.world = world;
							open(e, s, world.equals("snow") ? 24 : 1, 16);
							String id = name + "-" + theme + (day ? "-light-" : "-dark-") + world + "-" + w;
							e.save("window-" + id);
							if (!e.faint.isEmpty() && e.faint.firstKey() < 3.0)
								failures.add(id + " " + e.faint.firstEntry());
						}
					}
				}
				dev.skyglass.party.PartyStage.clear();
				dev.skyglass.roles.RolesStage.clear();
			}
			assertTrue(failures.isEmpty(), failures.toString());
		} finally {
			dev.skyglass.party.PartyStage.clear();
			dev.skyglass.roles.RolesStage.clear();
			cfg.rolesOnline = online;
			cfg.lightMode = light;
			cfg.theme = old;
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

	/** 24.12.2026: the coach - its dashboard, every kind of page, both themes, the light mode, a small window and a player nobody knows anything about. */
	@Test
	void theCoach() throws Exception {
		int was = cfg.accent, tint = cfg.tint;
		cfg.accent = 0x62C4FF;
		cfg.tint = 0x120C1C;
		String[][] all = {{"home", "home"}, {"home-down", "home@400"}, {"classic", "home"}, {"light", "home"}, {"small", "home"}, {"new", "home"}, {"area", "area:mining"},
				{"area-down", "area:slayer@400"}, {"goals", "goals"}, {"goals-down", "goals@400"}, {"goal", "goal:aotv"}, {"gear", "gear"}, {"gear-down", "gear@700"}, {"guides", "guides"},
				{"guide", "guide:hotm"}, {"guide-down", "guide:slayer-bosses@300"}, {"level", "level"}, {"steps", "steps"}, {"find", "find:drill"}, {"classic-goal", "goal:terminator"},
				{"classic-guide", "guide:pets"}, {"light-goal", "goal:terminator"}, {"light-gear", "gear"}, {"small-guide", "guide:hotm"}, {"small-goals", "goals"}, {"large", "home"},
				{"large-area", "area:mining"}, {"large-goals", "goals"}, {"large-gear", "gear"}, {"large-guide", "guide:hyperion"}};
		String only = System.getProperty("look.only", "");
		// newer than the table in the jar: the game learns these from Hypixel's list, until then the area's sign stands there
		List<String> young = List.of("HELIX_CHOPPER", "HELIXIS", "HELIX_ARMOR_CHESTPLATE", "LARGE_POCKET_BLACK_HOLE", "RIFT_TROPHY_CHICKEN_N_EGG");
		assertEquals(List.of(), dev.skyglass.coach.CoachStage.missing().stream().filter(id -> !young.contains(id)).toList(), "items, pets and goals of the coach without a picture");
		try {
			for (String[] one : all) {
				if (!only.isEmpty() && !List.of(only.split(",")).contains(one[0])) continue;
				boolean small = one[0].startsWith("small"), large = one[0].startsWith("large");
				cfg.theme = one[0].startsWith("classic") ? "classic" : "glassy";
				cfg.lightMode = one[0].startsWith("light");
				int w = small ? 427 : large ? 960 : 640, h = small ? 240 : large ? 540 : 360;
				Easel e = Easel.of(w, h);
				open(e, dev.skyglass.coach.CoachStage.screen(one[1], one[0].equals("new") ? 3 : one[1].contains("terminator") || large ? 1 : 0, w, h));
				e.save("coach-" + one[0]);
			}
		} finally {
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
			dev.skyglass.gui.StatsSample.draw(e[k], e[k].font(), 8, 196);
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
		for (String page : new String[] {null, "now:DWARVEN", "now:HUB", "Mining", "Look", "Farming", "Packages", "HUD & Widgets"}) assertTrue(settings("glassy", page).differs(settings("classic", page)) > 200_000, page);
	}

	/** A small window (or a large GUI scale): one column, the areas without their pictures, and nothing of the top bar over another. */
	@Test
	void theSettingsInASmallWindow() throws Exception {
		for (String id : new String[] {"glassy", "classic"}) {
			cfg.theme = id;
			Easel e = Easel.of(480, 270);
			SettingsScreen s = new SettingsScreen(null);
			s.width = 480;
			s.height = 270;
			dev.skyglass.settings.SettingsSample.open(s, "now:GARDEN");
			open(e, s);
			e.save("settings-small-" + id);
			int mode = dev.skyglass.gui.Letters.begin();
			try {
				dev.skyglass.settings.SettingsSample.checkLabels(e.font());
			} finally {
				dev.skyglass.gui.Letters.end(mode);
			}
		}
	}

	/** Over snow, sand and in a cave: clear glass must stay readable wherever one opens it. */
	@Test
	void theSettingsOverBrightAndDarkWorlds() throws Exception {
		cfg.theme = "glassy";
		boolean light = cfg.lightMode;
		int accent = cfg.accent; // what stands on the player's own colour is his choice
		cfg.accent = 0x0A6CDC;
		var all = new java.util.ArrayList<String>();
		try {
			for (String world : new String[] {"snow", "cave"}) for (String page : new String[] {"now:DWARVEN", "Mining", "Look", "Pests & Loadout", "HUD & Widgets", "profiles", "search:title"}) for (boolean day : new boolean[] {false, true}) {
				cfg.lightMode = day;
				Easel e = Easel.of(W, H);
				e.world = world;
				SettingsScreen s = new SettingsScreen(null);
				s.width = W;
				s.height = H;
				dev.skyglass.settings.SettingsSample.open(s, page);
				open(e, s);
				e.save("settings-" + world + "-" + page.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z]+", "-") + (day ? "-light" : ""));
				var bad = e.faint.headMap(3.0).entrySet().stream().map(x -> String.format("%.2f %s", x.getKey(), x.getValue())).toList();
				if (!bad.isEmpty()) all.add(world + " " + page + (day ? " light: " : " dark: ") + bad.stream().map(x -> x.length() > 34 ? x.substring(0, 34) : x).toList());
			}
			assertTrue(all.isEmpty(), String.join(" | ", all));
		} finally {
			cfg.accent = accent;
			cfg.lightMode = light;
		}
	}

	/** In the picture of the HUD a card is dragged to its place, and a click on it opens what one can change. */
	@Test
	void aCardOfTheHudIsMovedAndOpenedInThePicture() throws Exception {
		var before = new java.util.HashMap<>(cfg.hudPos);
		try {
			for (String id : new String[] {"glassy", "classic"}) {
				cfg.theme = id;
				Easel e = Easel.of(W, H);
				// drawn in the game a moment ago, whatever the tests before this one had on the screen
				dev.skyglass.hud.HudLayout.begin(e, "commissions", 6, 40, 150, 70);
				dev.skyglass.hud.HudLayout.end(e);
				SettingsScreen s = new SettingsScreen(null);
				s.width = W;
				s.height = H;
				dev.skyglass.settings.SettingsSample.open(s, "HUD & Widgets");
				open(e, s);
				float at = dev.skyglass.settings.SettingsSample.card(s, "commissions", 0);
				open(e, s);
				e.save("settings-hudcard-" + id);
				float to = dev.skyglass.settings.SettingsSample.card(s, "commissions", 40);
				assertTrue(to > at + 40, at + " -> " + to);
				open(e, s);
				e.save("settings-undo-" + id);
				dev.skyglass.settings.SettingsSample.undo(s);
				var element = dev.skyglass.hud.HudLayout.ELEMENTS.stream().filter(c -> c.id().equals("commissions")).findFirst().orElseThrow();
				assertEquals(at, dev.skyglass.hud.HudLayout.shown(element, W, H).x(), 0.01f); // the picture is smaller than the screen: the card goes further than the mouse
			}
		} finally {
			cfg.hudPos.clear();
			cfg.hudPos.putAll(before);
		}
	}

	/** A category on its way out of its tile: the first page still shows around it. */
	@Test
	void aCategoryGrowsOutOfItsTile() throws Exception {
		cfg.theme = "glassy";
		Easel e = Easel.of(W, H);
		SettingsScreen s = new SettingsScreen(null);
		s.width = W;
		s.height = H;
		dev.skyglass.settings.SettingsSample.open(s, "now:DWARVEN");
		open(e, s);
		dev.skyglass.settings.SettingsSample.opening(s, "Combat");
		open(e, s, 1, 0);
		e.save("settings-opening");
	}

	/** The window in its other states: sliders and keys, a sub page with its way back, the search, the profiles, an open menu, a question. */
	@Test
	void theSettingsInTheirOtherStates() throws Exception {
		for (String state : new String[] {"Visuals", "Keys", "Pests & Loadout", "search:title", "search:sound pack", "profiles", "menu", "dialog", "edit", "builder"})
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
