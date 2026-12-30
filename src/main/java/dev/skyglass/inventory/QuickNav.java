package dev.skyglass.inventory;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.ItemPictures;
import dev.skyglass.ui.Ui;
import java.util.List;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A row of shortcuts above your inventory and SkyBlock's menus (1.52), like a small dock: storage, wardrobe, equipment, pets, skills,
 * crafting, calendar and the Heart of the Mountain. A click sends the menu's command (as you would type it, with the usual pause between
 * commands); the menu that is open is marked. Not over SkyGlass's own overlays, and only on SkyBlock.
 */
public final class QuickNav {
	private QuickNav() {
	}

	/** One shortcut; its picture is made on first use (an ItemStack cannot be made while the mod starts: the game is not ready then). */
	private record Tab(String label, String command, String title, Item item, ItemStack[] icon) {
		Tab(String label, String command, String title, Item item) {
			this(label, command, title, item, new ItemStack[1]);
		}

		ItemStack stack() {
			if (icon[0] == null) icon[0] = new ItemStack(item);
			return icon[0];
		}
	}

	private static final List<Tab> TABS = List.of(
			new Tab("Storage", "storage", "Storage", Items.CHEST),
			new Tab("Wardrobe", "wardrobe", "Wardrobe", Items.LEATHER_CHESTPLATE),
			new Tab("Equipment", "eq", "Your Equipment", Items.GOLDEN_HELMET),
			new Tab("Pets", "pets", "Pets", Items.BONE),
			new Tab("Skills", "skills", "Your Skills", Items.DIAMOND_SWORD),
			new Tab("Crafting", "craft", "Craft Item", Items.CRAFTING_TABLE),
			new Tab("Calendar", "calendar", "Calendar", Items.CLOCK),
			new Tab("Heart of the Mountain", "hotm", "Heart of the Mountain", Items.PRISMARINE_CRYSTALS));
	private static final int TILE = 20, GAP = 2;
	private static long lastCommand;

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof InventoryScreen) && !(screen instanceof ContainerScreen)) return;
			dev.skyglass.gui.UnderTooltip.register(screen, (s, g, mx, my, pt) -> {
				if (shown(s)) draw(g, mc.font, s, mx, my);
			});
			ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> !shown(s) || !click(s, e.x(), e.y()));
		});
	}

	/** On SkyBlock, switched on, and the menu is not one of SkyGlass's overlays (those use the whole screen). */
	private static boolean shown(Screen s) {
		if (!GlassConfig.get().quickNav || !(s instanceof GlassContainers.Access)) return false;
		BoardState st = BoardReader.state();
		if ((st == null || !st.skyblock) && !BoardReader.isDemo()) return false;
		return !dev.skyglass.overlay.OverlayManager.covers(s);
	}

	/** Where the row starts: x, y (above the menu, or under it when there is no room above). */
	private static int[] spot(Screen s) {
		int[] box = dev.skyglass.overlay.OverlayManager.box(s);
		int total = TABS.size() * TILE + (TABS.size() - 1) * GAP;
		int x = box[0] + (box[2] - total) / 2;
		int y = box[1] - TILE - 6;
		if (y < 2) y = box[1] + box[3] + 6;
		return new int[] {x, y, total};
	}

	private static boolean current(Screen s, Tab t) {
		return dev.skyglass.util.Rx.noCodes(s.getTitle().getString()).contains(t.title());
	}

	private static void draw(GuiGraphicsExtractor g, Font font, Screen s, int mx, int my) {
		int[] p = spot(s);
		int x = p[0], y = p[1], total = p[2];
		int accent = Ui.accent();
		int hovered = -1;
		Glass.begin();
		try {
			GlassKit.sheet(g, x - 4, y - 3, total + 8, TILE + 6, 9);
			for (int i = 0; i < TABS.size(); i++) {
				int tx = x + i * (TILE + GAP);
				boolean here = current(s, TABS.get(i)), hover = mx >= tx && my >= y && mx < tx + TILE && my < y + TILE;
				if (hover) hovered = i;
				if (here) {
					Glass.round(g, tx, y, TILE, TILE, 6, Ui.argb(0x55, accent));
					Glass.outline(g, tx, y, TILE, TILE, 6, Ui.argb(0xD0, accent));
				} else if (hover) Glass.round(g, tx, y, TILE, TILE, 6, 0x26FFFFFF);
			}
		} finally {
			Glass.end(g);
		}
		for (int i = 0; i < TABS.size(); i++) ItemPictures.item(g, TABS.get(i).stack(), x + i * (TILE + GAP) + 2, y + 2);
		if (hovered >= 0) { // the name of the hovered shortcut, just above (or below) the row
			String label = TABS.get(hovered).label();
			int lw = font.width(label), lx = x + hovered * (TILE + GAP) + TILE / 2 - lw / 2 - 5;
			int ly = y - 17 < 2 ? y + TILE + 6 : y - 17;
			GlassKit.sheet(g, lx, ly, lw + 10, 12, 6);
			g.text(font, label, lx + 5, ly + 2, Ui.LABEL, false);
		}
	}

	/** A click on a shortcut: true when it was one (the menu behind must not get it). */
	private static boolean click(Screen s, double mx, double my) {
		int[] p = spot(s);
		int x = p[0], y = p[1];
		if (my < y || my >= y + TILE || mx < x || mx >= x + p[2]) return false;
		int i = (int) ((mx - x) / (TILE + GAP));
		if (i < 0 || i >= TABS.size() || mx - x - i * (TILE + GAP) >= TILE) return true; // the gap between two: nothing, but not the menu either
		Tab t = TABS.get(i);
		Minecraft mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		if (current(s, t) || mc.player == null || now - lastCommand < GlassConfig.get().commandCooldownMs) return true;
		lastCommand = now;
		dev.skyglass.sound.Tones.play(SoundEvents.UI_BUTTON_CLICK.value(), 0.22f, 1.1f);
		if (s instanceof ContainerScreen cs && dev.skyglass.DemoScreens.isDemo(cs.getMenu())) dev.skyglass.DemoScreens.onCommand(t.command()); // the demo menus answer it themselves
		else mc.player.connection.sendCommand(t.command());
		return true;
	}
}
