package dev.skyglass.sets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.DemoScreens;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.PageStore;
import dev.skyglass.look.Easel;
import dev.skyglass.overlay.Overlay;
import dev.skyglass.overlay.ScreenKind;
import dev.skyglass.storage.StorageOverlay;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import dev.skyglass.data.Prices;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 25.12.2026: storage, wardrobe, equipment and loadouts as they stand on the screen, over the practice menus ({@code build/look/overlay-*.png}). */
class OverlayLookTest {
	private static GlassConfig cfg;
	private static String theme;
	private static int tint, accent;
	private static float density, items, wide;
	private static int rows;
	private Easel easel;
	/** The overlay that was painted last. */
	private Overlay now;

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
		density = cfg.glassOpacity;
		items = cfg.itemScale;
		wide = cfg.widthScale;
		rows = cfg.storageRows;
		cfg.tint = 0x120C1C;
		cfg.accent = 0xFF7AB6;
		cfg.glassOpacity = 0.75f;
		cfg.itemScale = 0.6f;
		cfg.widthScale = 1.3f;
		cfg.storageRows = 3;
		PlayerFigure.painter = OverlayLookTest::figure;
	}

	@AfterAll
	static void back() {
		cfg.theme = theme;
		cfg.tint = tint;
		cfg.accent = accent;
		cfg.glassOpacity = density;
		cfg.itemScale = items;
		cfg.widthScale = wide;
		cfg.storageRows = rows;
		PlayerFigure.painter = null;
		Easel.leave();
	}

	@AfterEach
	void leave() {
		PageStore.get().exitDemo();
		Minecraft.getInstance().gui.setScreen(null);
		DemoScreens.tick(Minecraft.getInstance());
	}

	/** Somebody from the front, in what they wear: the game's own pictures, put together flat. */
	private static void figure(net.minecraft.client.gui.GuiGraphicsExtractor g, List<ItemStack> pieces, int x1, int y1, int x2, int y2, int scale) {
		float px = scale / 16f, x = (x1 + x2) / 2f - 8 * px, y = (y1 + y2) / 2f - 16 * px;
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(px, px);
		layer(g, "textures/entity/player/wide/steve.png", 64, 0, true, true, true, true);
		String[] of = new String[4];
		for (int i = 0; i < 4 && i < pieces.size(); i++) {
			String id = BuiltInRegistries.ITEM.getKey(pieces.get(i).getItem()).getPath();
			of[i] = pieces.get(i).isEmpty() ? null : id.startsWith("golden") ? "gold" : id.startsWith("turtle") ? "turtle_scute" : id.substring(0, Math.max(0, id.indexOf('_')));
		}
		if (of[2] != null) layer(g, "textures/entity/equipment/humanoid_leggings/" + of[2] + ".png", 32, 0.25f, false, false, true, false);
		if (of[3] != null) layer(g, "textures/entity/equipment/humanoid/" + of[3] + ".png", 32, 0.5f, false, false, false, true);
		if (of[1] != null) layer(g, "textures/entity/equipment/humanoid/" + of[1] + ".png", 32, 0.5f, false, true, false, false);
		if (of[0] != null) layer(g, "textures/entity/equipment/humanoid/" + of[0] + ".png", 32, 0.5f, true, false, false, false);
		g.pose().popMatrix();
	}

	private static void layer(net.minecraft.client.gui.GuiGraphicsExtractor g, String picture, int high, float grow, boolean head, boolean chest, boolean legs, boolean feet) {
		var id = net.minecraft.resources.Identifier.withDefaultNamespace(picture);
		if (head) part(g, id, high, 4, 0, 8, 8, 8, 8, grow);
		if (chest) {
			part(g, id, high, 4, 8, 20, 20, 8, 12, grow);
			part(g, id, high, 0, 8, 44, 20, 4, 12, grow);
			part(g, id, high, 12, 8, high == 64 ? 36 : 44, high == 64 ? 52 : 20, 4, 12, grow);
		}
		if (legs && high == 32) part(g, id, high, 4, 8, 20, 20, 8, 12, grow);
		if (legs || feet) {
			part(g, id, high, 4, 20, 4, 20, 4, 12, grow);
			part(g, id, high, 8, 20, high == 64 ? 20 : 4, high == 64 ? 52 : 20, 4, 12, grow);
		}
	}

	private static void part(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.resources.Identifier id, int high, int x, int y, int u, int v, int w, int h, float grow) {
		g.pose().pushMatrix();
		g.pose().translate(x - grow, y - grow);
		g.pose().scale((w + 2 * grow) / w, (h + 2 * grow) / h);
		g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, id, 0, 0, u, v, w, h, w, h, 64, high, 0xFFFFFFFF);
		g.pose().popMatrix();
	}

	/** A canvas, and somebody with a full bag who can open menus. */
	private void someone(int w, int h) throws Exception {
		easel = Easel.of(w, h);
		easel.world = over;
		var world = Easel.class.getDeclaredMethod("world");
		world.setAccessible(true);
		world.invoke(easel);
		Easel.player(0, 70, 0, 0);
		Player p = Minecraft.getInstance().player;
		var level = Easel.bare(net.minecraft.client.multiplayer.ClientLevel.class);
		Easel.set(net.minecraft.world.level.Level.class, level, "registryAccess", RegistryAccess.EMPTY);
		var server = Easel.bare(net.minecraft.client.multiplayer.ClientPacketListener.class); // what an item's tooltip asks for
		Easel.set(net.minecraft.client.multiplayer.ClientPacketListener.class, server, "enabledFeatures", net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS);
		Easel.set(net.minecraft.client.multiplayer.ClientLevel.class, level, "connection", server);
		Easel.set(net.minecraft.world.entity.LivingEntity.class, p, "attributes", new net.minecraft.world.entity.ai.attributes.AttributeMap(Player.createAttributes().build()));
		Easel.set(net.minecraft.world.entity.LivingEntity.class, p, "equipment", new EntityEquipment());
		Easel.set(net.minecraft.world.entity.Entity.class, p, "level", level);
		Easel.set(Player.class, p, "cooldowns", new ItemCooldowns());
		Easel.set(Minecraft.class, Minecraft.getInstance(), "deltaTracker", Easel.bare(net.minecraft.client.DeltaTracker.Timer.class));
		Easel.set(Minecraft.class, Minecraft.getInstance(), "options", Easel.bare(net.minecraft.client.Options.class));
		Inventory inv = new Inventory(p, new EntityEquipment());
		Item[] bag = {Items.DIAMOND_PICKAXE, Items.IRON_SWORD, Items.BOW, Items.HAY_BLOCK, Items.POPPY, Items.GOLDEN_SWORD, Items.STICK, Items.DIAMOND_SWORD, Items.NETHER_STAR,
				Items.COAL, Items.AIR, Items.EMERALD, Items.AIR, Items.AIR, Items.REDSTONE, Items.STRING, Items.AIR, Items.BREAD, Items.AIR, Items.AIR, Items.DIAMOND, Items.ENDER_PEARL};
		for (int i = 0; i < bag.length; i++) inv.setItem(i, new ItemStack(bag[i], i < 9 ? 1 : 1 + i * 3 % 60));
		Easel.set(Player.class, p, "inventory", inv);
		Easel.set(net.minecraft.client.player.LocalPlayer.class, p, "permissions", net.minecraft.server.permissions.PermissionSet.NO_PERMISSIONS);
	}

	/** One practice menu with its overlay, the mouse at a spot: some frames that nobody sees, for what moves, then the one that is kept. */
	private Easel paint(String demo, int w, int h, int mx, int my) throws Exception {
		someone(w, h);
		boolean cards = demo.equals("cards"); // the older look of the loadouts, every one on a card
		assertTrue(DemoScreens.open(cards ? "loadouts" : demo.equals("overview") ? "storage" : demo));
		if (demo.equals("overview")) overview();
		ContainerScreen s = (ContainerScreen) Minecraft.getInstance().gui.screen();
		Easel.set(Screen.class, s, "width", w);
		Easel.set(Screen.class, s, "height", h);
		ScreenKind.Match m = ScreenKind.detect(s.getTitle().getString());
		Overlay o = switch (m.kind()) {
			case ENDER_CHEST, BACKPACK, STORAGE_OVERVIEW -> new StorageOverlay(s, m);
			case WARDROBE -> new SetsOverlay(s, m, SetsOverlay.Mode.WARDROBE);
			case EQUIPMENT_SETS -> new SetsOverlay(s, m, SetsOverlay.Mode.EQUIPMENT_SETS);
			case LOADOUTS -> cards ? new SetsOverlay(s, m, SetsOverlay.Mode.LOADOUTS) : new LoadoutMenu(s, m);
			case EQUIPMENT -> new EquipmentOverlay(s, m);
		};
		frames(o, mx, my);
		return easel;
	}

	private void frames(Overlay o, int mx, int my) throws Exception {
		now = o;
		easel.mouse(mx, my);
		dev.skyglass.gui.Tone.begin(Minecraft.getInstance().gui.screen());
		int was = dev.skyglass.gui.Letters.begin();
		try {
			for (int i = 0; i < 40; i++) {
				easel.blind = i < 39;
				o.extract(easel, mx, my);
				Thread.sleep(easel.blind ? 18 : 0);
			}
		} finally {
			dev.skyglass.gui.Tone.end();
			dev.skyglass.gui.Letters.end(was);
		}
		assertEquals(0, easel.pose().m20(), "the pose is back where it was");
	}

	/** The menu behind /storage as Hypixel builds it: ender chest pages in its second row, backpacks in its fourth and fifth, the way back in the last. */
	private static void overview() {
		var box = new net.minecraft.world.SimpleContainer(54);
		for (int i = 0; i < 9; i++) box.setItem(9 + i, named(Items.ENDER_CHEST, i < 7 ? "Ender Chest Page " + (i + 1) : "Locked Page"));
		for (int i = 0; i < 18; i++) box.setItem(27 + i, named(Items.PLAYER_HEAD, i < 6 ? "Backpack Slot " + (i + 1) : i < 12 ? "Empty Backpack Slot " + (i + 1) : "Locked Backpack Slot " + (i + 1)));
		box.setItem(48, named(Items.ARROW, "Go Back"));
		box.setItem(49, named(Items.BARRIER, "Close"));
		Inventory inv = Minecraft.getInstance().player.getInventory();
		Minecraft.getInstance().gui.setScreen(new ContainerScreen(net.minecraft.world.inventory.ChestMenu.sixRows(1, inv, box), inv, net.minecraft.network.chat.Component.literal("Storage")));
	}

	private static ItemStack named(Item item, String name) {
		ItemStack s = new ItemStack(item);
		s.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal(name));
		return s;
	}

	/** A practice menu in both themes. */
	private void both(String demo, String name, int w, int h, int mx, int my) throws Exception {
		for (String id : new String[] {"glassy", "classic"}) {
			cfg.theme = id;
			paint(demo, w, h, mx, my).save("overlay-" + name + "-" + id);
		}
	}

	@Test
	void theStorage() throws Exception {
		both("storage", "storage", 960, 600, 430, 214);
	}

	/** The way in: no page is open yet, the locked ones are not there. */
	@Test
	void theOverview() throws Exception {
		both("overview", "storage-overview", 960, 600, 0, 0);
	}

	@Test
	void theSearch() throws Exception {
		StorageOverlay.search("diamond");
		both("storage", "storage-search", 960, 600, 0, 0);
		StorageOverlay.search("");
	}

	@Test
	void aSmallScreen() throws Exception {
		both("storage", "storage-small", 480, 300, 0, 0);
	}

	@Test
	void theWardrobe() throws Exception {
		both("wardrobe", "wardrobe", 960, 600, 0, 0);
	}

	/** 26.12.2026: the bar at the right of the storage is pulled down with the mouse, by the way the clicks take in the game. */
	@Test
	void theBarAtTheRight() throws Exception {
		for (String id : new String[] {"glassy", "classic"}) {
			cfg.theme = id;
			paint("storage", 480, 300, 0, 0);
			int x, y = 150; // the first place from the right where a press takes hold of it
			var bar = now.getClass().getDeclaredMethod("scroll");
			bar.setAccessible(true);
			var scroll = (dev.skyglass.overlay.Scroll) bar.invoke(now);
			assertEquals(0, scroll.at());
			var left = new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0);
			var held = dev.skyglass.overlay.Scroll.class.getDeclaredMethod("held");
			held.setAccessible(true);
			for (x = 479; x > 240; x--) {
				now.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x, y, left));
				if ((Boolean) held.invoke(scroll)) break;
			}
			assertTrue(x > 240, "there is a bar to take hold of");
			now.mouseDragged(new net.minecraft.client.input.MouseButtonEvent(x - 5, 299, left), 0, 149);
			for (int i = 0; i < 40; i++) {
				easel.blind = i < 39;
				now.extract(easel, x - 5, 200);
				Thread.sleep(easel.blind ? 12 : 0);
			}
			int down = scroll.at();
			assertTrue(down > 60, "it went down: " + down);
			easel.save("overlay-storage-bar-" + id);
			now.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(x, 299, left));
			now.mouseDragged(new net.minecraft.client.input.MouseButtonEvent(x, 10, left), 0, -200);
			now.extract(easel, 0, 0);
			assertEquals(down, scroll.at(), "let go: it stays");
			now.mouseScrolled(3, 3, 0, 100);
			for (int i = 0; i < 60; i++) {
				easel.blind = true;
				now.extract(easel, 0, 0);
				Thread.sleep(8);
			}
			assertEquals(0, scroll.at(), "the wheel works wherever the mouse is");
		}
	}

	/** The overlay as it stands now, on a new canvas; every movement in it has ended. */
	private Easel still(Overlay o, int w, int h) throws Exception {
		var mc = Minecraft.class.getDeclaredField("instance");
		Minecraft game = Minecraft.getInstance();
		Easel e = Easel.of(w, h); // it brings a game of its own, but the overlay belongs to this one
		Easel.set(Minecraft.class, null, mc.getName(), game);
		Easel.set(net.minecraft.client.gui.GuiGraphicsExtractor.class, e, "minecraft", game);
		int was = dev.skyglass.gui.Letters.begin();
		try {
			for (int i = 0; i < 30; i++) {
				e.blind = i < 29;
				o.extract(e, 0, 0);
				Thread.sleep(e.blind ? 24 : 0);
			}
		} finally {
			dev.skyglass.gui.Letters.end(was);
		}
		return e;
	}

	/** One change after the other in an open overlay: it is seen, and the overlay looks like one that was only just opened. */
	private void noticed(int w, int h, java.util.function.Supplier<Overlay> fresh, java.util.LinkedHashMap<String, Runnable> changes) throws Exception {
		Overlay open = now;
		Easel before = still(open, w, h);
		for (var c : changes.entrySet()) {
			c.getValue().run();
			open.tick();
			Easel after = still(open, w, h);
			assertTrue(before.differs(after) > 0, c.getKey() + ": it shows");
			assertEquals(0, after.differs(still(fresh.get(), w, h)), c.getKey() + ": as in one just opened");
			before = after;
		}
	}

	private static void page(String key, String like, String title, int page, int pages) {
		PageStore store = PageStore.get();
		var from = store.page(like);
		store.getOrCreate(key, from.rows).update(from.stacks.clone(), title, page, pages, from.rows);
		store.markDirty();
	}

	/** 26.12.2026: the cards of all of them are only laid out again when something on them is another - then at once. */
	@Test
	void nothingOldStaysInTheWardrobe() throws Exception {
		cfg.theme = "classic"; // flat and quick to paint
		paint("wardrobe", 480, 300, 0, 0);
		ContainerScreen s = (ContainerScreen) Minecraft.getInstance().gui.screen();
		ScreenKind.Match m = ScreenKind.detect(s.getTitle().getString());
		List<Integer> hearts = cfg.favoriteSets.get("wardrobe");
		boolean labels = cfg.cardLabels;
		try {
			var changes = new java.util.LinkedHashMap<String, Runnable>();
			changes.put("a piece in the menu", () -> s.getMenu().getSlot(0).set(new ItemStack(Items.TURTLE_HELMET)));
			changes.put("a page that was not there", () -> page("wardrobe:3", "wardrobe:1", "Wardrobe (3/3)", 3, 3));
			changes.put("the numbers", () -> cfg.cardLabels = !cfg.cardLabels);
			changes.put("the width", () -> cfg.widthScale = 1f);
			changes.put("another theme", () -> cfg.theme = "glassy");
			changes.put("a favourite", () -> cfg.favoriteSets.put("wardrobe", new java.util.ArrayList<>(List.of(3))));
			noticed(480, 300, () -> new SetsOverlay(s, m, SetsOverlay.Mode.WARDROBE), changes);
		} finally {
			cfg.cardLabels = labels;
			cfg.widthScale = 1.3f;
			if (hearts == null) cfg.favoriteSets.remove("wardrobe");
			else cfg.favoriteSets.put("wardrobe", hearts);
		}
	}

	@Test
	void nothingOldStaysInTheStorage() throws Exception {
		cfg.theme = "classic";
		paint("storage", 960, 600, 0, 0); // on a small one there is no room for another size
		ContainerScreen s = (ContainerScreen) Minecraft.getInstance().gui.screen();
		ScreenKind.Match m = ScreenKind.detect(s.getTitle().getString());
		var hearts = cfg.favoritePages;
		int columns = cfg.storageColumns;
		try {
			var changes = new java.util.LinkedHashMap<String, Runnable>();
			changes.put("an item in the menu", () -> s.getMenu().getSlot(20).set(new ItemStack(Items.TURTLE_HELMET)));
			changes.put("another page", () -> page("ec:2", "ec:1", "Ender Chest (2/9)", 2, 9));
			changes.put("a page that was not there", () -> page("bp:18", "bp:1", "Backpack (Slot #18)", 18, 18)); // far below, but they are counted at the top
			changes.put("the columns", () -> cfg.storageColumns = 2);
			changes.put("the size", () -> cfg.itemScale = 0.8f);
			changes.put("a search", () -> StorageOverlay.search("diamond"));
			changes.put("another theme", () -> cfg.theme = "glassy");
			changes.put("a favourite", () -> cfg.favoritePages = new java.util.ArrayList<>(List.of("ec:2")));
			noticed(960, 600, () -> new StorageOverlay(s, m), changes);
		} finally {
			StorageOverlay.search("");
			cfg.favoritePages = hearts;
			cfg.storageColumns = columns;
			cfg.itemScale = 0.6f;
		}
	}

	@Test
	void nothingOldStaysInTheLoadouts() throws Exception {
		cfg.theme = "glassy"; // in Classic nothing is kept there
		paint("loadouts", 480, 300, 0, 0);
		ContainerScreen s = (ContainerScreen) Minecraft.getInstance().gui.screen();
		ScreenKind.Match m = ScreenKind.detect(s.getTitle().getString());
		try {
			var changes = new java.util.LinkedHashMap<String, Runnable>();
			changes.put("a loadout in the menu", () -> s.getMenu().getSlot(12).set(s.getMenu().getSlot(12).getItem().isEmpty() ? new ItemStack(Items.TURTLE_HELMET) : ItemStack.EMPTY));
			changes.put("the page beside it", () -> page("loadout:2", "loadout:1", "(2/3) Loadouts", 2, 3));
			changes.put("the accent", () -> cfg.accent = 0x4FA8FF);
			noticed(480, 300, () -> new LoadoutMenu(s, m), changes);
		} finally {
			cfg.accent = 0xFF7AB6;
		}
	}

	/** 26.12.2026: with the switch on the window's light wanders, the pieces on it stay where they are. */
	@Test
	void inFlowingLight() throws Exception {
		var clock = dev.skyglass.ui.Lux.clock;
		int effects = cfg.effects;
		try {
			cfg.theme = "glassy";
			cfg.effects = 1;
			for (String demo : new String[] {"wardrobe", "storage"}) {
				cfg.flowingLight = true;
				dev.skyglass.look.Easel[] at = new dev.skyglass.look.Easel[2];
				for (int i = 0; i < 2; i++) {
					long now = 60_000L + i * 5_000L;
					dev.skyglass.ui.Lux.clock = () -> now;
					at[i] = paint(demo, 960, 600, 0, 0);
					at[i].save("overlay-" + demo + "-flow-" + (i + 1));
				}
				org.junit.jupiter.api.Assertions.assertTrue(at[0].differs(at[1]) > 20_000, demo + ": it wanders");
			}
		} finally {
			cfg.effects = effects;
			cfg.flowingLight = false;
			dev.skyglass.ui.Lux.clock = clock;
		}
	}

	@Test
	void theEquipmentSets() throws Exception {
		both("eqsets", "eqsets", 960, 600, 0, 0);
	}

	@Test
	void theLoadoutCards() throws Exception {
		both("cards", "loadouts", 960, 600, 0, 0);
	}

	@Test
	void theLoadouts() throws Exception {
		both("loadouts", "loadoutsmenu", 960, 600, 0, 0);
	}

	@Test
	void underTheMouse() throws Exception {
		both("wardrobe", "wardrobe-hover", 960, 600, 324, 150);
		both("equipment", "equipment-hover", 960, 600, 330, 300);
	}

	@Test
	void theSetsOnASmallScreen() throws Exception {
		both("wardrobe", "wardrobe-small", 480, 300, 0, 0);
		both("eqsets", "eqsets-small", 480, 300, 0, 0);
	}

	@Test
	void theRestOnASmallScreen() throws Exception {
		both("cards", "loadouts-small", 480, 300, 0, 0);
		both("equipment", "equipment-small", 427, 240, 0, 0);
	}

	@Test
	void theEquipment() throws Exception {
		both("equipment", "equipment", 960, 600, 0, 0);
	}

	/** The auction house and the bazaar: a menu of offers, and one that asks yes or no. */
	private Easel market(String title, boolean ask, int w, int h) throws Exception {
		return market(title, ask, w, h, false);
	}

	private Easel market(String title, boolean ask, int w, int h, boolean priced) throws Exception {
		someone(w, h);
		var box = new net.minecraft.world.SimpleContainer(54);
		for (int i = 0; i < 54; i++) box.setItem(i, named(Items.GLASS_PANE, " "));
		if (ask) {
			box.setItem(11, named(Items.EMERALD_BLOCK, "Confirm"));
			box.setItem(13, named(Items.DIAMOND_SWORD, "Practice Blade"));
			box.setItem(15, named(Items.REDSTONE_BLOCK, "Cancel"));
		} else {
			Item[] some = {Items.DIAMOND_SWORD, Items.EMERALD, Items.GOLD_INGOT, Items.BOW, Items.REDSTONE, Items.ENDER_PEARL, Items.IRON_PICKAXE};
			for (int r = 1; r < 5; r++) for (int c = 2; c < 8; c++) box.setItem(r * 9 + c, named(some[(r * 5 + c) % some.length], "Practice Offer " + (r * 6 + c)));
			box.setItem(49, named(Items.BARRIER, "Close"));
		}
		int mx = 0, my = 0;
		if (priced) {
			easel.words = new java.util.ArrayList<>();
			ItemStack stack = named(Items.EMERALD, "Practice Gem");
			stack.setCount(8);
			var tag = new net.minecraft.nbt.CompoundTag();
			tag.putString("id", "PRACTICE_ITEM");
			stack.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
			String label = title.startsWith("Bazaar") ? "Buy price" : "Buy it now";
			stack.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(
					Component.literal(label + ": 1,250,000 coins"), Component.literal("EPIC ITEM"))));
			box.setItem(11, stack);
			int cell = Math.clamp((h - 72) / 10, 14, 30);
			mx = (w - 386) / 2 + 4 + 2 * 42 + 5;
			my = Math.max(2, (h - 63 - 10 * cell) / 2) + 38 + 4 + cell + 5;
		}
		Inventory inv = Minecraft.getInstance().player.getInventory();
		var s = new ContainerScreen(net.minecraft.world.inventory.ChestMenu.sixRows(1, inv, box), inv, net.minecraft.network.chat.Component.literal(title));
		Minecraft.getInstance().gui.setScreen(s);
		Easel.set(Screen.class, s, "width", w);
		Easel.set(Screen.class, s, "height", h);
		var made = Class.forName("dev.skyglass.overlay.MarketOverlay").getDeclaredConstructor(ContainerScreen.class, String.class);
		made.setAccessible(true);
		frames((Overlay) made.newInstance(s, title.startsWith("Bazaar") ? "Bazaar" : "Auction House"), mx, my);
		return easel;
	}

	@Test
	void marketPrices() throws Exception {
		boolean inventory = cfg.marketInventory, prices = cfg.marketPrices;
		try {
			cfg.marketInventory = cfg.marketPrices = true;
			for (String id : List.of("glassy", "classic")) for (String world : List.of("snow", "cave"))
				for (int w : new int[]{480, 960}) for (boolean bazaar : new boolean[]{true, false}) {
					cfg.theme = id;
					over = world;
					int h = w == 480 ? 270 : 600;
					Easel e = market(bazaar ? "Bazaar" : "Auctions Browser", false, w, h, true);
					String name = "prices-" + (bazaar ? "bazaar-" : "auction-") + id + "-" + world + "-" + w;
					e.save(name);
					String price = Prices.fmt(1250000);
					assertTrue(e.words.stream().anyMatch(t -> t.text().equals((bazaar ? "Buy " : "BIN ") + price)), name + " caption");
					var card = e.words.stream().filter(t -> t.x() >= (w + 386) / 2).toList();
					for (String label : List.of(bazaar ? "Buy price" : "Buy it now", price, "each", Prices.fmt(156250)))
						assertTrue(card.stream().anyMatch(t -> t.text().equals(label)), name + " " + card);
					for (var t : e.words) assertTrue(t.x() >= 0 && t.y() >= 0 && t.right() <= w && t.bottom() <= h, name + " " + t);
					for (var f : e.faint.headMap(3.0).entrySet())
						assertTrue(f.getValue().matches("[0-9]+ #.*"), name + " " + f);
				}
		} finally {
			over = "";
			cfg.marketInventory = inventory;
			cfg.marketPrices = prices;
		}
	}

	@Test
	void theMarkets() throws Exception {
		for (String id : new String[] {"glassy", "classic"}) {
			cfg.theme = id;
			market("Auctions Browser", false, 960, 600).save("overlay-auctions-" + id);
			market("Bazaar", false, 480, 300).save("overlay-bazaar-small-" + id);
			market("Confirm Purchase", true, 960, 600).save("overlay-confirm-" + id);
		}
	}

	/** The world the next picture is painted over. */
	private String over = "";

	/** Without a frame around them the overlays must be readable over snow and in a cave (menus with items have no light mode). */
	private void readable(String demo) throws Exception {
		int accent = cfg.accent;
		cfg.theme = "glassy";
		cfg.accent = 0x0A6CDC;
		var all = new java.util.ArrayList<String>();
		try {
			for (String world : new String[] {"snow", "cave"}) {
				over = world;
				Easel e = demo.equals("market") ? market("Auctions Browser", false, 960, 600) : demo.equals("confirm") ? market("Confirm Purchase", true, 960, 600) : paint(demo, 960, 600, 0, 0);
				e.save("overlay-" + world + "-" + demo);
				for (var f : e.faint.headMap(3.0).entrySet()) if (!f.getValue().matches("[\\d.kM]+ #.*")) all.add(String.format("%s %.2f %s", world, f.getKey(), f.getValue())); // how many lie in a slot is written on the item
			}
			assertTrue(all.isEmpty(), demo + ": " + String.join(" | ", all));
		} finally {
			over = "";
			cfg.accent = accent;
		}
	}

	@Test
	void readableStorage() throws Exception {
		readable("storage");
	}

	@Test
	void readableSets() throws Exception {
		readable("wardrobe");
	}

	@Test
	void readableEquipment() throws Exception {
		readable("equipment");
		readable("loadouts");
	}

	@Test
	void readableMarkets() throws Exception {
		readable("market");
		readable("confirm");
	}
}
