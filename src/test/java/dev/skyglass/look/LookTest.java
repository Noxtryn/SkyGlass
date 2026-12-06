package dev.skyglass.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.BoardSample;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.garden.FarmIcons;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Theme;
import dev.skyglass.settings.SettingsScreen;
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
		for (var p : net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(net.minecraft.data.registries.VanillaRegistries.createLookup())) p.apply();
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
		return Widget.of("a", Symbols.LEAF, Ui.YELLOW, "Farming", 150).trailing("Wheat").hero("4.96M", "crops/h").row("Coins / h", "8.3M", "NPC")
				.bar(null, "Blocks / s", Ui.FIELD, "19.7", "", 0.98f, 0x6BE68A).row("Yaw / pitch", "-90.0 / 3.0");
	}

	private static Widget milestone() {
		return Widget.of("b", Symbols.LEAF, 0x6BE68A, "Wheat", 156).picture(FarmIcons.pic(0)).trailing("46 +331").hero("62.4%", "to 46 +332").caption("Crop milestone")
				.bar(null, "Crops left", Ui.FIELD, "301k", "", 0.624f, 0x6BE68A).pic(FarmIcons.pic(0)).row("Time left", "43s").pic(FarmIcons.pic(FarmIcons.COOLDOWN))
				.row("Crops / min", "413k").pic(FarmIcons.pic(FarmIcons.HOE)).row("Weight / h", "49.6").pic(FarmIcons.pic(FarmIcons.WEIGHT)).row("Fortune", "1,540 +327").pic(FarmIcons.pic(FarmIcons.FORTUNE))
				.row("Tool level", "45 · 81%").pic(FarmIcons.pic(FarmIcons.TOOL_LEVEL)).row("Blocks today", "84.2k").pic(FarmIcons.pic(FarmIcons.GARDEN)).rule()
				.row("Carrot", "12m 4s").pic(FarmIcons.pic(1)).row("Pumpkin", "38m 20s").pic(FarmIcons.pic(4)).row("Nether Wart", "1h 9m").pic(FarmIcons.pic(9)).foot("Cropie 38 · Squash 4 · Dung 2");
	}

	private static Widget pests() {
		return Widget.of("c", Symbols.EYE, 0xFF5A4E, "Pests", 156).picture(FarmIcons.pic(FarmIcons.PEST)).trailing("3 alive", 0xFFFF5A4E)
				.bar(null, "Cooldown", Ui.FIELD, "10s", "", 0.96f, 0xFFC94A).pic(FarmIcons.pic(FarmIcons.COOLDOWN)).row(null, "Loadout", Ui.FIELD, "→ Pest", "", 0xFFC77DFF).pic(FarmIcons.pic(FarmIcons.LOADOUT))
				.row(null, "Plots", Ui.FIELD, "4, 12", "", 0xFFFF5A4E).pic(FarmIcons.pic(FarmIcons.GARDEN)).row("Last pests", "3m 2s ago").pic(FarmIcons.pic(FarmIcons.PEST))
				.row("Spray", "Compost 12m").pic(FarmIcons.pic(FarmIcons.SPRAY));
	}

	private static Widget profit() {
		return Widget.of("d", Symbols.CHART, Ui.GREEN, "Garden", 196).trailing("1h 12m").hero("9.84M", "coins").caption("8.2M per hour")
				.chips(List.of(new Widget.Chip(null, "Farming", "9.84M", true), new Widget.Chip(null, "Combat", "120k", false))).rule()
				.row("Wheat", "6.1M", "1,842,300x").row("Enchanted Hay Bale", "1.9M", "42x").row("Cropie", "940k", "38x").row(null, "+ 3 more", Ui.SECONDARY, "", "");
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
			e.pose().pushMatrix().translate(0, 292); // commissions never stand beside the farming cards: below them for the picture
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
			s.extractBackground(e, 700, 260, 0);
			boolean was = dev.skyglass.gui.Letters.begin(); // in the game the window's own hooks do it
			try {
				s.extractRenderState(e, 700, 260, 0);
			} finally {
				dev.skyglass.gui.Letters.end(was);
			}
			Thread.sleep(12);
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

	private static void both(String name, java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> make) throws Exception {
		assertTrue(window("glassy", name, make).differs(window("classic", name, make)) > 20_000, name);
	}

	private static Easel storage(String id) throws Exception {
		cfg.theme = id;
		Easel e = Easel.of(W, H);
		e.world();
		boolean was = dev.skyglass.gui.Letters.begin();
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
		e.save("settings-" + id + (page == null ? "" : "-" + page.toLowerCase(java.util.Locale.ROOT)));
		return e;
	}

	@Test
	void theSettingsInBothThemes() throws Exception {
		for (String page : new String[] {null, "Look", "Farming"}) assertTrue(settings("glassy", page).differs(settings("classic", page)) > 200_000, page);
	}
}
