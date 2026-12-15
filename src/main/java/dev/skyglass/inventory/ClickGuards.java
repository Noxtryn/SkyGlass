package dev.skyglass.inventory;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.ItemValue;
import dev.skyglass.data.Prices;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Glass;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Guards against the wrong click (5.2, phase 1 of docs/PHASES-5X.md) - the mistakes that cost items:
 * <ul>
 * <li><b>In menus</b> the items of your inventory that do not belong there are dimmed: an accessory bag takes accessories only, an
 * auction no soulbound item, a trade none that is bound to you alone (a Co-op Soulbound item goes to your co-op - and in a trade no
 * click is ever held back, the owner's wish). And an item worth far more on the market than the shop pays is not sold to an NPC by a
 * plain click - it gets an amber frame, and Ctrl + click sells it anyway.</li>
 * <li><b>Items that ripen</b> (Bottle of Jyrre, Dark Cacao Truffle, Discrite, Moby Duck, a filled Rosewater Flask) are not used by one
 * right click: the first one only asks, a second one within three seconds does it.</li>
 * <li><b>On your own island</b> a right click with a pickaxe or drill does not fire the pickaxe ability.</li>
 * <li><b>In the Garden</b> a fishing rod in hand breaks no crop.</li>
 * <li><b>Quick crafting</b> (6.12.2026, docs/PHASES-53.md phase 1): in Craft Item an item that is seldom quick crafted - armour, a
 * weapon, an accessory: not in the SkyHanni-REPO's list - gets an amber frame in its quick crafting slot, and Ctrl + click crafts it.</li>
 * </ul>
 * A guard only ever withholds a click of yours; none makes one. What a menu is and what an item is are decided in the plain
 * functions at the top (tested); what was decided for an item is kept while its menu stays open, not worked out per frame.
 */
public final class ClickGuards {
	private ClickGuards() {
	}

	/** The menus this knows. */
	enum Menu {
		NONE, NPC_SELL, TRADE, AUCTION, ACCESSORY_BAG, SACK_OF_SACKS, POTION_BAG, FISHING_BAG, QUIVER
	}

	static final int FINE = 0, DIMMED = 1, GUARDED = 2;
	/** An item is guarded in an NPC shop when the market pays at least this much, and at least three times what the shop pays. */
	static final double WORTH = 100_000;

	private static final Set<String> RIPENING = Set.of("BOTTLE_OF_JYRRE", "NEW_BOTTLE_OF_JYRRE", "REFINED_BOTTLE_OF_JYRRE", "DARK_CACAO_TRUFFLE",
			"REFINED_DARK_CACAO_TRUFFLE", "DISCRITE", "MOBY_DUCK", "MOBY_DUCK_COLLECTOR_EDITION", "FILLED_ROSEWATER_FLASK");
	private static final Set<String> CROPS = Set.of("wheat", "carrots", "potatoes", "nether_wart", "cocoa", "melon", "pumpkin", "sugar_cane", "cactus",
			"red_mushroom", "brown_mushroom", "sunflower", "rose_bush");

	// ------------------------------------------------------------------------------------------------ deciding (no game needed)

	/** The menu by its title; {@code sells}: one of its buttons says "Click items in your inventory to sell". */
	static Menu menu(String title, boolean sells) {
		String t = title == null ? "" : title.strip();
		if (t.equals("Create Auction") || t.equals("Create BIN Auction")) return Menu.AUCTION;
		if (t.startsWith("You ")) return Menu.TRADE; // "You          Name": a trade with a player
		if (t.equals("Accessory Bag") || t.matches("Accessory Bag \\(\\d+/\\d+\\)")) return Menu.ACCESSORY_BAG;
		if (t.equals("Sack of Sacks")) return Menu.SACK_OF_SACKS;
		if (t.equals("Potion Bag")) return Menu.POTION_BAG;
		if (t.equals("Fishing Bag")) return Menu.FISHING_BAG;
		if (t.equals("Quiver")) return Menu.QUIVER;
		return sells ? Menu.NPC_SELL : Menu.NONE;
	}

	/** The line that names an item's rarity and kind ("LEGENDARY ACCESSORY", "RARE BAIT"): the last line in capitals. */
	static String kind(List<String> lore) {
		for (int i = lore.size() - 1; i >= 0; i--) {
			String l = lore.get(i).strip();
			if (l.length() > 3 && l.equals(l.toUpperCase(java.util.Locale.ROOT)) && l.chars().anyMatch(Character::isLetter)) return l;
		}
		return "";
	}

	static boolean soulbound(List<String> lore) {
		for (String l : lore) if (l.contains("Soulbound")) return true;
		return false;
	}

	/** Bound to you alone ("* Soulbound *"): no trade takes it. A "Co-op Soulbound" item can be traded to your co-op. */
	static boolean boundToYou(List<String> lore) {
		for (String l : lore) if (l.contains("Soulbound") && !l.contains("Co-op")) return true;
		return false;
	}

	/**
	 * What an item of your inventory is in this menu: {@link #FINE}, {@link #DIMMED} (it does not belong here) or {@link #GUARDED}
	 * (a click would give away something valuable). {@code id}: its SkyBlock id ("" for none), {@code item}: the game's own item
	 * ("potion", "arrow"), {@code worth}: what the market pays for the stack, {@code shop}: what an NPC pays for it (0: unknown).
	 */
	static int verdict(Menu menu, String id, String item, List<String> lore, double worth, double shop) {
		return switch (menu) {
			case NPC_SELL -> worth >= WORTH && worth >= shop * 3 ? GUARDED : FINE;
			case TRADE -> boundToYou(lore) ? DIMMED : FINE; // 5.2: Co-op Soulbound goes to your co-op
			case AUCTION -> soulbound(lore) ? DIMMED : FINE;
			case ACCESSORY_BAG -> kind(lore).contains("ACCESSORY") || kind(lore).contains("HATCESSORY") ? FINE : DIMMED; // a hat is one too
			case SACK_OF_SACKS -> id.endsWith("_SACK") || id.endsWith("_SACK_IN_A_SACK") ? FINE : DIMMED;
			case POTION_BAG -> item.endsWith("potion") ? FINE : DIMMED;
			case FISHING_BAG -> kind(lore).contains("BAIT") ? FINE : DIMMED;
			case QUIVER -> item.endsWith("arrow") || id.endsWith("ARROW") ? FINE : DIMMED;
			default -> FINE;
		};
	}

	public static boolean miningTool(ItemStack s) {
		return miningTool(SbKey.idOf(s), path(s));
	}

	/** Whether a mining tool is in hand: a pickaxe, a drill or a gauntlet (pickaxe abilities fire from all of them). */
	static boolean miningTool(String id, String item) {
		return item.endsWith("_pickaxe") || id.contains("DRILL") || id.contains("GAUNTLET") || id.contains("PICKAXE") || id.contains("PICKONIMBUS");
	}

	/** Craft Item's quick crafting slots (recorded 6.12.2026: 16, 25 and 34; an empty one is a grey pane "Quick Crafting Slot"). */
	static final Set<Integer> QUICK_SLOTS = Set.of(16, 25, 34);

	/**
	 * Whether the item named {@code name} in a quick crafting slot is seldom quick crafted: not on the list of items that are
	 * ({@code fine}). Nothing is held back when the list could not be read.
	 */
	static boolean rareQuickCraft(String name, Set<String> fine) {
		return !fine.isEmpty() && !name.isEmpty() && !name.equals("Quick Crafting Slot") && !fine.contains(name);
	}

	// ------------------------------------------------------------------------------------------------ in menus

	private static int lastScreen, lastState = Integer.MIN_VALUE;
	private static Menu menu = Menu.NONE;
	private static final Map<ItemStack, Integer> KNOWN = new WeakHashMap<>();

	private static Menu menuOf(Screen screen) {
		if (!(screen instanceof AbstractContainerScreen<?> cs)) return Menu.NONE;
		int id = System.identityHashCode(screen), state = cs.getMenu().getStateId();
		if (id == lastScreen && state == lastState) return menu;
		if (id != lastScreen) KNOWN.clear();
		lastScreen = id;
		lastState = state;
		boolean sells = false;
		for (Slot sl : cs.getMenu().slots) {
			if (sl.container instanceof Inventory || !sl.hasItem()) continue;
			for (String l : ItemUtil.lore(sl.getItem())) {
				if (l.contains("Click items in your inventory to sell")) {
					sells = true;
					break;
				}
			}
			if (sells) break;
		}
		Menu now = menu(screen.getTitle().getString(), sells);
		if (now != menu) KNOWN.clear();
		menu = now;
		return menu;
	}

	private static String path(ItemStack s) {
		return BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
	}

	private static int verdict(Screen screen, Slot slot) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.clickGuards || slot == null || !slot.hasItem() || !(slot.container instanceof Inventory)) return FINE;
		Menu m = menuOf(screen);
		if (m == Menu.NONE || m == Menu.NPC_SELL && !cfg.guardValuable) return FINE;
		ItemStack s = slot.getItem();
		Integer known = KNOWN.get(s);
		if (known != null) return known;
		String id = SbKey.idOf(s);
		double worth = 0, shop = 0;
		if (m == Menu.NPC_SELL) { // prices only where they decide something
			worth = ItemValue.stack(s);
			Double npc = id.isEmpty() ? null : Prices.npc(id);
			shop = npc == null ? 0 : npc * s.getCount();
		}
		int v = verdict(m, id, path(s), ItemUtil.lore(s), worth, shop);
		KNOWN.put(s, v);
		return v;
	}

	/** Whether this click is withheld: a guarded item (unless Ctrl is held), or one that cannot go into a trade or an auction anyway. */
	/** The experiments and the harp: games played by clicking squares (asked once per screen). */
	private static boolean gameMenu(Screen screen) {
		if (screen != gameScreen) {
			gameScreen = screen;
			String t = screen == null ? "" : screen.getTitle().getString().toLowerCase(java.util.Locale.ROOT);
			gameNow = t.contains("chronomatron") || t.contains("ultrasequencer") || t.contains("superpairs") || t.contains("harp") || t.contains("experiment");
		}
		return gameNow;
	}

	private static Screen gameScreen;
	private static boolean gameNow;

	public static boolean blocks(Screen screen, Slot slot) {
		// 5.2: a menu's empty pane (no name, no text) does nothing when clicked - the click is not sent at all
		// (only glass panes, and never in the experiments or the harp, whose game squares may be nameless panes)
		if (GlassConfig.get().fillerNoClick && slot != null && slot.hasItem() && !(slot.container instanceof Inventory) && SlotMarks.blank(slot.getItem())
				&& BuiltInRegistries.ITEM.getKey(slot.getItem().getItem()).getPath().endsWith("glass_pane") && !gameMenu(screen)) return true;
		Minecraft mc = Minecraft.getInstance();
		if (quickGuarded(screen, slot)) { // 6.12.2026: armour, a weapon, an accessory is not quick crafted by a plain click
			if (mc.hasControlDown()) return false;
			note("Seldom quick crafted - Ctrl + click crafts it");
			return true;
		}
		int v = verdict(screen, slot);
		if (v == FINE) return false;
		if (v == GUARDED) {
			if (mc.hasControlDown()) return false;
			note("Worth " + Prices.fmt(ItemValue.stack(slot.getItem())) + " - Ctrl + click sells it anyway");
			return true;
		}
		// dimmed in a bag: the click does no harm, the game refuses it itself; 5.2: in a trade nothing is ever held back (the owner: you
		// must be able to trade) - the game itself refuses what cannot be traded
		return menu == Menu.AUCTION;
	}

	/** Over a slot of your inventory: dimmed when the item does not belong here, an amber frame when it is guarded (a quick crafting slot too). */
	public static void paint(GuiGraphicsExtractor g, Screen screen, Slot slot) {
		int v = quickGuarded(screen, slot) ? GUARDED : verdict(screen, slot);
		// a light veil only: the item stays plain to see (a dark one read as a hidden inventory)
		if (v == DIMMED) Glass.rect(g, slot.x, slot.y, slot.x + 16, slot.y + 16, 0x55121318);
		else if (v == GUARDED) Glass.outline(g, slot.x - 1, slot.y - 1, 18, 18, 3, 0xE0FFAA00);
	}

	// ------------------------------------------------------------------------------------------------ quick crafting

	private static Set<String> quickFine;
	private static Screen quickScreen;
	private static boolean quickMenu;
	private static final Map<ItemStack, Boolean> QUICK = new WeakHashMap<>();

	/** The items that are often quick crafted (SkyHanni-REPO, MIT: data/quick_craft.json), read once. */
	private static Set<String> quickFine() {
		if (quickFine == null) {
			Set<String> s = new java.util.HashSet<>();
			try (java.io.InputStream in = ClickGuards.class.getResourceAsStream("/assets/skyglass/data/quick_craft.json")) {
				if (in != null) {
					for (var e : com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonArray()) {
						s.add(e.getAsString());
					}
				}
			} catch (Exception e) {
				dev.skyglass.debug.DebugLog.error("inventory.ClickGuards:quick_craft", e);
			}
			quickFine = s;
		}
		return quickFine;
	}

	/** A quick crafting slot of Craft Item that holds an item seldom quick crafted (the menu asked once per screen, the item once). */
	private static boolean quickGuarded(Screen screen, Slot slot) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.clickGuards || !cfg.guardQuickCraft || slot == null || !slot.hasItem() || slot.container instanceof Inventory) return false;
		if (screen != quickScreen) {
			quickScreen = screen;
			quickMenu = screen != null && dev.skyglass.util.Rx.noCodes(screen.getTitle().getString()).strip().equals("Craft Item");
			QUICK.clear();
		}
		if (!quickMenu || !QUICK_SLOTS.contains(slot.getContainerSlot())) return false;
		ItemStack s = slot.getItem();
		Boolean b = QUICK.get(s);
		if (b == null) {
			b = rareQuickCraft(dev.skyglass.util.Rx.noCodes(ItemUtil.name(s)).strip(), quickFine());
			QUICK.put(s, b);
		}
		return b;
	}

	private static long notedAt;

	private static void note(String text) {
		Minecraft mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		if (mc.player == null || now - notedAt < 800) return;
		notedAt = now;
		mc.gui.hud.setOverlayMessage(Component.literal(text), false);
	}

	// ------------------------------------------------------------------------------------------------ in the world

	private static String asked = "";
	private static long askedAt;

	public static void init() {
		UseItemCallback.EVENT.register((player, level, hand) -> level.isClientSide() && withheld(player, player.getItemInHand(hand), true) ? InteractionResult.FAIL : InteractionResult.PASS);
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> level.isClientSide() && withheld(player, player.getItemInHand(hand), false) ? InteractionResult.FAIL : InteractionResult.PASS);
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
			if (!level.isClientSide() || player != Minecraft.getInstance().player) return InteractionResult.PASS;
			GlassConfig cfg = GlassConfig.get();
			if (!cfg.clickGuards || !cfg.guardRodCrops || !player.getMainHandItem().is(Items.FISHING_ROD) || BoardReader.island() != Island.GARDEN) return InteractionResult.PASS;
			String block = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).getPath();
			if (!CROPS.contains(block)) return InteractionResult.PASS;
			note("A fishing rod breaks no crop here");
			return InteractionResult.FAIL;
		});
	}

	/** A right click with this item is not sent. {@code air}: not aimed at a block (a click on a chest or a door still works with a pickaxe). */
	private static boolean withheld(Player player, ItemStack stack, boolean air) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.clickGuards || player != Minecraft.getInstance().player || stack.isEmpty()) return false;
		String id = SbKey.idOf(stack);
		if (cfg.guardRipening && RIPENING.contains(id)) {
			long now = System.currentTimeMillis();
			if (id.equals(asked) && now - askedAt < 3000 && now - askedAt > 150) { // the second click (not the same one, sent twice by the game)
				asked = "";
				return false;
			}
			if (!id.equals(asked) || now - askedAt >= 3000) {
				asked = id;
				askedAt = now;
				note(stack.getHoverName().getString() + ": right-click again to use it");
			}
			return true;
		}
		return air && cfg.guardAbilityAtHome && BoardReader.island() == Island.PRIVATE && miningTool(id, path(stack));
	}
}
