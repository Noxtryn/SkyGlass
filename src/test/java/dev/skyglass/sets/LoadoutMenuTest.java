package dev.skyglass.sets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.DemoScreens;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.PageStore;
import dev.skyglass.look.Easel;
import dev.skyglass.overlay.ScreenKind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 25.12.2026: all loadouts in one menu. One click of yours is one click in the real menu, and a loadout stands at the same spot whichever page is open. */
class LoadoutMenuTest {
	private static final int W = 480, H = 270;
	private static GlassConfig cfg;
	private static String theme;
	private static int tint, accent;
	private final List<String> sent = new ArrayList<>();
	private Easel easel;
	private int[] size = {W, H};

	@BeforeAll
	static void game() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		var all = net.minecraft.data.registries.VanillaRegistries.createLookup(); // #mc26.2
		//#mc26.3 var all = net.minecraft.data.registries.VanillaRegistries.createWorldLookup();
		for (var p : BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(all)) p.apply();
		cfg = GlassConfig.get();
		theme = cfg.theme;
		tint = cfg.tint;
		accent = cfg.accent;
		cfg.loadoutAllPages = true;
		cfg.tint = 0x14101C;
		cfg.accent = 0x62C4FF;
	}

	@AfterAll
	static void back() {
		cfg.theme = theme;
		cfg.tint = tint;
		cfg.accent = accent;
		cfg.loadoutAllPages = false;
		Easel.leave();
	}

	@BeforeEach
	void someone() throws Exception {
		Easel.set(LoadoutMenu.class, null, "lightsAt", 0L);
		var worn = DemoScreens.class.getDeclaredField("selectedLoadout");
		worn.setAccessible(true);
		((int[]) worn.get(null))[0] = 3;
		easel = Easel.of(size[0], size[1]);
		Easel.player(0, 70, 0, 0);
		Player p = Minecraft.getInstance().player;
		var level = Easel.bare(net.minecraft.client.multiplayer.ClientLevel.class);
		Easel.set(net.minecraft.world.level.Level.class, level, "registryAccess", RegistryAccess.EMPTY);
		var server = Easel.bare(net.minecraft.client.multiplayer.ClientPacketListener.class); // what an item's tooltip asks for
		Easel.set(net.minecraft.client.multiplayer.ClientPacketListener.class, server, "enabledFeatures", net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS);
		Easel.set(net.minecraft.client.multiplayer.ClientLevel.class, level, "connection", server);
		Easel.set(net.minecraft.world.entity.LivingEntity.class, p, "attributes", new net.minecraft.world.entity.ai.attributes.AttributeMap(Player.createAttributes().build()));
		Easel.set(net.minecraft.world.entity.Entity.class, p, "level", level);
		Easel.set(Player.class, p, "cooldowns", new ItemCooldowns());
		Easel.set(Minecraft.class, Minecraft.getInstance(), "deltaTracker", Easel.bare(net.minecraft.client.DeltaTracker.Timer.class));
		Easel.set(Minecraft.class, Minecraft.getInstance(), "options", Easel.bare(net.minecraft.client.Options.class));
		Inventory inv = new Inventory(p, new EntityEquipment());
		for (int i = 0; i < 9; i++) inv.setItem(i, new ItemStack(new net.minecraft.world.item.Item[] {Items.DIAMOND_PICKAXE, Items.IRON_SWORD, Items.BOW, Items.HAY_BLOCK, Items.POPPY,
				Items.GOLDEN_SWORD, Items.STICK, Items.DIAMOND_SWORD, Items.NETHER_STAR}[i]));
		inv.setItem(9, new ItemStack(Items.COAL, 16));
		Easel.set(Player.class, p, "inventory", inv);
		Easel.set(net.minecraft.client.player.LocalPlayer.class, p, "permissions", net.minecraft.server.permissions.PermissionSet.NO_PERMISSIONS);
		Easel.set(Minecraft.class, Minecraft.getInstance(), "gameMode", Easel.bare(net.minecraft.client.multiplayer.MultiPlayerGameMode.class));
		assertTrue(DemoScreens.open("loadouts"));
		sent.clear();
	}

	@AfterEach
	void leave() {
		PageStore.get().exitDemo();
		Minecraft.getInstance().gui.setScreen(null);
		DemoScreens.tick(Minecraft.getInstance());
	}

	/** The menu over the demo's open page, as the game would open it. */
	/** The wheel and the arrow keys are one press of the arrow each. */
	@Test
	void theWheelTurnsOnePage() throws Exception {
		var at = LoadoutMenu.class.getDeclaredField("wheelAt");
		at.setAccessible(true);
		at.setLong(null, 0);
		int[] here = at(1, 0);
		Shown m = open();
		m.mouseScrolled(here[0], here[1], 0, 1);
		assertTrue(sent.isEmpty(), "there is no page before the first");
		at.setLong(null, 0);
		m.mouseScrolled(here[0], here[1], 0, -1);
		open().mouseScrolled(here[0], here[1], 0, -1);
		assertEquals(List.of("44/0/PICKUP"), sent, "one turn of the wheel does not run through all pages");
		at.setLong(null, 0);
		open().mouseScrolled(here[0], here[1], 0, 1);
		assertEquals(List.of("44/0/PICKUP", "17/0/PICKUP"), sent);
	}

	private Shown open() {
		ContainerScreen s = (ContainerScreen) Minecraft.getInstance().gui.screen();
		Easel.set(Screen.class, s, "width", easel.guiWidth());
		Easel.set(Screen.class, s, "height", easel.guiHeight());
		return new Shown(s);
	}

	private final class Shown extends LoadoutMenu {
		Shown(ContainerScreen s) {
			super(s, ScreenKind.detect(s.getTitle().getString()));
		}

		@Override
		protected void sendClick(int slot, int button, ContainerInput type) {
			sent.add(slot + "/" + button + "/" + type);
			if (button == 0) super.sendClick(slot, button, type); // the practice menu answers a right click in chat, and there is none here
		}

		List<Component> tooltip(int x, int y) {
			Hit h = hitAt(x, y);
			return h == null ? List.of() : h.tipLines != null ? h.tipLines : h.tip.isEmpty() ? List.of() : Screen.getTooltipFromItem(mc, h.tip);
		}
	}

	private void click(LoadoutMenu m, int x, int y, int button) {
		m.extract(easel, x, y);
		press(m, x, y, button);
	}

	private static void press(LoadoutMenu m, int x, int y, int button) {
		m.mouseClicked(at(x, y, button));
	}

	/** 0 is the left button, 1 the right one. */
	private static MouseButtonEvent at(double x, double y, int button) {
		return new MouseButtonEvent(x, y, new MouseButtonInfo(button == 0 ? InputConstants.MOUSE_BUTTON_LEFT : InputConstants.MOUSE_BUTTON_RIGHT, 0));
	}

	private static net.minecraft.client.input.KeyEvent key(int key) {
		return new net.minecraft.client.input.KeyEvent(key, 0, 0); // #mc<26.4
		//#mc26.4 return new net.minecraft.client.input.KeyEvent(key, 0, 0, false);
	}

	/** The middle of a loadout's place: its page from 1, its place there from 0. */
	private int[] at(int page, int place) {
		LoadoutMenu.Layout l = layout(3, easel.guiWidth(), easel.guiHeight());
		return new int[] {l.pageX(page) + place % 3 * l.cell() + l.cell() / 2, l.pageY(page) + place / 3 * l.cell() + l.cell() / 2};
	}

	/** The menu as it stands in the theme of right now. */
	private static LoadoutMenu.Layout layout(int pages, int width, int height) {
		return LoadoutMenu.layout(pages, 4, width, height, cfg.glassInventory && !dev.skyglass.gui.Theme.classic());
	}

	private static String title() {
		return Minecraft.getInstance().gui.screen().getTitle().getString();
	}

	@Test
	void oneClickOnTheOpenPageTwoOnAnother() {
		LoadoutMenu first = open();
		int[] here = at(1, 4), there = at(2, 4);
		click(first, here[0], here[1], 0);
		assertEquals(List.of("24/0/PICKUP"), sent, "a loadout of the open page: the click on it");
		sent.clear();

		LoadoutMenu again = open();
		click(again, there[0], there[1], 0);
		assertEquals(List.of("44/0/PICKUP"), sent, "of the next page: the arrow, once");
		assertEquals("(2/3) Loadouts", title());
		again.removed();
		LoadoutMenu second = open();
		click(second, there[0], there[1], 0);
		assertEquals(List.of("44/0/PICKUP", "24/0/PICKUP"), sent, "the next click at the same spot: the loadout itself");
		sent.clear();

		LoadoutMenu back = open();
		click(back, here[0], here[1], 0);
		assertEquals(List.of("17/0/PICKUP"), sent, "and back the same way");
		assertEquals("(1/3) Loadouts", title());
		click(open(), here[0], here[1], 1);
		assertEquals(List.of("17/0/PICKUP", "24/1/PICKUP"), sent, "a right click arrives as a right click");
	}

	/** Asked for: two pages. The third one is not there, and neither the wheel nor an arrow key leads to it. */
	@Test
	void twoPagesUnlessAllAreWanted() throws Exception {
		var wheel = LoadoutMenu.class.getDeclaredField("wheelAt");
		wheel.setAccessible(true);
		cfg.loadoutAllPages = false;
		try {
			assertEquals(List.of(1, 2, 2, 2, 3), List.of(LoadoutMenu.shown(1, 1), LoadoutMenu.shown(1, 2), LoadoutMenu.shown(1, 3), LoadoutMenu.shown(2, 3), LoadoutMenu.shown(3, 3)),
					"and never less than up to the open one");
			LoadoutMenu.Layout l = layout(2, W, H);
			assertTrue(l.w() < layout(3, W, H).w());
			int x = l.pageX(2) + l.cell() / 2, y = l.pageY(2) + l.cell() / 2;
			Shown one = open();
			assertEquals(l.w(), one.box()[2]);
			click(one, x, y, 0);
			one.removed();
			click(open(), x, y, 0);
			assertEquals(List.of("44/0/PICKUP", "14/0/PICKUP"), sent, "the other page as ever: a click turns to it, the next one picks");
			sent.clear();
			Shown two = open();
			assertEquals(l.w(), two.box()[2]);
			wheel.setLong(null, 0);
			two.mouseScrolled(x, y, 0, -1);
			two.keyPressed(key(InputConstants.KEY_RIGHT));
			assertTrue(sent.isEmpty(), "there is no way to the third page");
			two.keyPressed(key(InputConstants.KEY_LEFT));
			assertEquals(List.of("17/0/PICKUP"), sent, "but one back");
			cfg.loadoutAllPages = true;
			for (int i = 0; i < 2; i++) {
				Shown m = open();
				m.keyPressed(key(InputConstants.KEY_RIGHT));
				m.removed();
			}
			assertEquals("(3/3) Loadouts", title());
			cfg.loadoutAllPages = false;
			assertEquals(layout(3, W, H).w(), open().box()[2], "a page that is open is never hidden");
		} finally {
			cfg.loadoutAllPages = true;
		}
	}

	@Test
	void aClickThatComesTooEarlyTurnsNoSecondPage() {
		LoadoutMenu m = open();
		int[] far = at(3, 0), here = at(1, 0);
		click(m, far[0], far[1], 0);
		for (int i = 0; i < 5; i++) press(m, far[0], far[1], 0); // the old window is still open: its page is on the way
		press(m, here[0], here[1], 0);
		assertEquals(List.of("44/0/PICKUP"), sent, "nothing is pressed twice, and nothing is kept for later");
		assertEquals("(2/3) Loadouts", title());
		LoadoutMenu two = open();
		two.tick();
		two.extract(easel, 0, 0);
		assertEquals(1, sent.size(), "SkyGlass alone clicks nothing");
		click(two, far[0], far[1], 0);
		assertEquals("(3/3) Loadouts", title(), "two pages away: one arrow for each click");
		click(open(), at(3, 1)[0], at(3, 1)[1], 0);
		assertEquals(List.of("44/0/PICKUP", "44/0/PICKUP", "15/0/PICKUP"), sent);
	}

	@Test
	void everythingElseIsTheMenusOwn() throws Exception {
		everythingElse();
		sent.clear();
		size = new int[] {960, 600}; // the same with a page on each card
		someone();
		everythingElse();
	}

	private void everythingElse() {
		int width = easel.guiWidth(), height = easel.guiHeight();
		LoadoutMenu.Layout l = layout(3, width, height);
		click(open(), l.cards() ? l.keyX(0) + 9 : l.x() + l.w() / 2, l.y() + l.foot() + 9, 0);
		assertEquals(List.of("49/0/PICKUP"), sent, "Close");
		sent.clear();
		click(open(), l.x() + l.left() + l.cell() * 3 / 2, l.y() + l.top() + l.cell() / 2, 0);
		assertEquals(List.of("10/0/PICKUP"), sent, "the necklace you wear");
		sent.clear();
		click(open(), l.pageX(2) + 27, l.pageY(2) - 9, 0);
		assertEquals(List.of("44/0/PICKUP"), sent, "the number over a page is its arrow");
		sent.clear();
		LoadoutMenu m = open();
		assertFalse(m.mouseClicked(at(l.x() + 20, l.y() - 12, 0)), "the shortcuts above the menu get their clicks");
		assertFalse(m.mouseReleased(at(l.x() + 20, l.y() - 12, 0)));
		assertTrue(m.mouseClicked(at(width / 2.0, l.y() + (l.cards() ? 3 : l.h() + 1), 0)), "the hidden slots of the game's own menu get none");
		assertTrue(m.mouseReleased(at(2, 2, 0)), "pressed here and let go beside it: the game must not drop what the mouse carries");
		assertTrue(sent.isEmpty());
	}

	@Test
	void everyPageStandsWhereItAlwaysStands() {
		for (boolean glass : new boolean[] {true, false}) for (int pages = 2; pages <= 6; pages++)
			for (int[] size : new int[][] {{427, 240}, {480, 270}, {640, 360}, {960, 540}, {960, 600}, {320, 240}}) {
				LoadoutMenu.Layout l = LoadoutMenu.layout(pages, 4, size[0], size[1], glass);
				String at = pages + " pages in " + size[0] + "x" + size[1] + (glass ? " on glass" : "");
				int c = l.cell();
				assertTrue(l.x() >= 0 && l.x() + l.w() <= size[0], at);
				assertTrue(l.w() >= 176, "never smaller than the game's own: its slots lie under it");
				if (pages <= 3) assertTrue(l.y() >= 0 && l.y() + l.h() <= size[1] && l.inventory() > 0, at);
				if (l.cards()) assertTrue(l.y() >= 28, at + ": the shortcuts stand above it");
				for (int p = 1; p <= pages; p++) {
					assertTrue(l.pageX(p) >= l.x() + l.left() + 4 * c && l.pageX(p) + 3 * c <= l.x() + l.w() - 7, at);
					assertTrue(l.pageY(p) + 4 * c <= l.y() + l.foot(), at);
					for (int q = 1; q < p; q++) assertTrue(l.pageX(p) != l.pageX(q) || Math.abs(l.pageY(p) - l.pageY(q)) >= 4 * c, at);
				}
			}
		assertEquals(36, LoadoutMenu.layout(3, 4, 960, 600, true).cell(), "room for big ones");
		assertEquals(18, LoadoutMenu.layout(3, 4, 480, 270, true).cell(), "a small screen");
		assertFalse(LoadoutMenu.layout(3, 4, 960, 600, false).cards(), "Minecraft's own menu has no cards");
	}

	@Test
	void theTooltipSaysHowManyClicks() {
		Shown m = open();
		String[] want = {"1st click: page 2", "2nd click: equip"};
		int[] other = at(2, 1), far = at(3, 5), here = at(1, 0);
		m.extract(easel, other[0], other[1]);
		List<String> tip = m.tooltip(other[0], other[1]).stream().map(Component::getString).toList();
		assertEquals(List.of(want), tip.subList(tip.size() - 2, tip.size()));
		assertTrue(tip.stream().noneMatch(s -> s.startsWith("Left-click") || s.startsWith("Right-click")), "there is nothing to equip or to edit before its page is open: " + tip);
		m.extract(easel, far[0], far[1]);
		assertEquals(List.of("Page 3 - not seen yet", "1st click: page 2", "2nd click: page 3"), m.tooltip(far[0], far[1]).stream().map(Component::getString).toList());
		m.extract(easel, here[0], here[1]);
		tip = m.tooltip(here[0], here[1]).stream().map(Component::getString).toList();
		assertTrue(tip.contains("Left-click to equip!") && tip.contains("Right-click to edit"), "on the open page Hypixel's own words: " + tip);

		assertEquals(List.of("1st click: page 2", "2nd click: equip"), LoadoutMenu.way(1, 2, true));
		assertEquals(List.of("1st click: page 2", "2nd click: page 1", "3rd click: equip"), LoadoutMenu.way(3, 1, true));
		assertEquals(List.of("1st click: page 2"), LoadoutMenu.way(1, 2, false), "a place without a loadout");
	}

	@Test
	void theArrowsAreFoundByTheirNames() {
		ContainerScreen s = (ContainerScreen) Minecraft.getInstance().gui.screen();
		assertEquals(44, dev.skyglass.inventory.PageFlip.arrow(s.getMenu(), true).index);
		assertNull(dev.skyglass.inventory.PageFlip.arrow(s.getMenu(), false), "page 1 has no way back");
		assertNotNull(PageStore.get().page("loadout:2"));
		assertNull(PageStore.get().page("loadout:3"), "never open");
	}

	/** The pictures: build/look/loadouts-*.png. */
	@Test
	void howItLooksInBothThemes() throws Exception {
		for (String id : new String[] {"glassy", "classic"}) {
			cfg.theme = id;
			Easel quiet = paint(W, H, 1, false);
			quiet.save("loadouts-" + id);
			assertEquals(0, quiet.pose().m20(), "the pose is back where it was");
			LoadoutMenu.Layout l = layout(3, W, H);
			assertTrue(quiet.at(l.x() + 50, l.y() + 12) != quiet.at(4, 4), id + ": there is a panel");
			paint(640, 300, 1, true).save("loadouts-first-click-" + id);
			paint(640, 300, 2, true).save("loadouts-second-click-" + id);
			paint(960, 600, 1, false).save("loadouts-big-" + id);
			paint(960, 600, 1, true).save("loadouts-big-first-click-" + id);
			paint(960, 600, 2, true).save("loadouts-big-second-click-" + id);
		}
	}

	/** The menu with that page open, the mouse on a loadout of page 2 or nowhere. */
	private Easel paint(int w, int h, int page, boolean mouse) throws Exception {
		size = new int[] {w, h};
		someone(); // a fresh canvas
		var world = Easel.class.getDeclaredMethod("world");
		world.setAccessible(true);
		world.invoke(easel);
		int[] at = at(2, 7);
		int mx = mouse ? at[0] : 0, my = mouse ? at[1] : 0;
		if (page == 2) {
			LoadoutMenu one = open();
			click(one, mx, my, 0);
			one.removed();
			world.invoke(easel);
		}
		Shown m = open();
		m.extract(easel, mx, my); // the light under the mouse comes on, then the picture itself
		for (int i = 0; i < 2; i++) {
			Thread.sleep(110);
			world.invoke(easel);
			m.extract(easel, mx, my);
		}
		dev.skyglass.tooltip.Tips.draw(easel, m.tooltip(mx, my), ItemStack.EMPTY, mx, my);
		return easel;
	}
}
