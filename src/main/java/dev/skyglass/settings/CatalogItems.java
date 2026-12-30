package dev.skyglass.settings;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Theme;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.DoubleFunction;
import java.util.function.Function;
import java.util.function.ObjDoubleConsumer;
import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;
import net.minecraft.client.gui.screens.Screen;

import static dev.skyglass.settings.Catalog.*;

/** The settings pages of items, storage, navigation, trackers and the planner (4.28: the catalog split by area; {@link Catalog} puts them together). */
final class CatalogItems {
	private CatalogItems() {
	}

	record Pages(Page inventory, Page storage, Page nav, Page map, Page trackers, Page tooltips, Page items) {
	}

	static Pages build() {
		// ---------------------------------------------------------------- Inventory & Items (+ item info)
		ironman = sw("Ironman: NPC prices only", c -> !c.priceBazaar && !c.priceBin && !c.priceAvg, (c, v) -> {
			c.priceBazaar = !v;
			c.priceBin = !v;
			c.priceAvg = !v;
			if (v) c.sackBazaar = false;
		}).when(c -> c.prices).keywords("ironman npc");
		Page itemInfo = page("Tooltips", "What item tooltips tell you: prices, details and enchantments.", Symbols.BAG, Ui.ORANGE)
				.group("Layout", "",
						feature("SkyGlass tooltips", c -> c.tipCard, (c, v) -> c.tipCard = v).essential().note("Stats, gemstones, enchantments and abilities in order. Off: Hypixel's lines")
								.keywords("tooltip card layout design item stats gemstone enchant ultimate stacking modern"),
						sw("Stats: where they come from", c -> c.tipStatParts, (c, v) -> c.tipStatParts = v).when(c -> c.tipCard)
								.note("Potato books, reforge, gemstones and dungeon, each in its colour").keywords("stat reforge potato gemstone dungeon bonus"))
				.group("Prices", "Prices come from Skyblocker's public price service. Ironman profiles can't use the Bazaar or auctions, so only NPC prices are left.",
						feature("Load prices", c -> c.prices, (c, v) -> c.prices = v).essential(),
						ironman,
						sw("NPC sell price", c -> c.priceNpc, (c, v) -> c.priceNpc = v).when(c -> c.prices),
						sw("Bazaar buy / sell", c -> c.priceBazaar, (c, v) -> c.priceBazaar = v).when(c -> c.prices),
						sw("Lowest BIN", c -> c.priceBin, (c, v) -> c.priceBin = v).when(c -> c.prices),
						sw("Average BIN (1 / 3 days)", c -> c.priceAvg, (c, v) -> c.priceAvg = v).when(c -> c.prices),
						sw("Motes price (Rift)", c -> c.priceMotes, (c, v) -> c.priceMotes = v).when(c -> c.prices),
						feature("Estimated value (upgrades)", c -> c.itemEstValue, (c, v) -> c.itemEstValue = v),
						sw("Estimated value: also what it is made of", c -> c.itemEstParts, (c, v) -> c.itemEstParts = v).when(c -> c.itemEstValue),
						feature("Stars: next one and all, salvage", c -> c.itemStars, (c, v) -> c.itemStars = v).essential()
								.note("From Hypixel's item list").keywords("star essence upgrade salvage dungeon"),
						feature("Locked gemstone slots: the cost", c -> c.itemGemSlots, (c, v) -> c.itemGemSlots = v).essential()
								.note("From Hypixel's item list, with what you hold").keywords("gemstone slot unlock cost"),
						feature("Craft line: what it is made of", c -> c.itemCraft, (c, v) -> c.itemCraft = v).essential()
								.note("Green what you have, red what is missing - not on items you carry").keywords("craft recipe ingredients forge can make ironman"),
						feature("Collection: next tier and what it unlocks", c -> c.itemCollection, (c, v) -> c.itemCollection = v).essential()
								.note("Open a collection once - SkyGlass keeps what its menu says").keywords("collection tier unlock recipe goal ironman"),
						feature("NPC: worth more crafted up", c -> c.itemNpcCraft, (c, v) -> c.itemNpcCraft = v).essential()
								.note("Under the NPC price: sell it as its enchanted form").keywords("npc sell coins enchanted compact ironman money"),
						feature("Minion: next tier's cost", c -> c.itemMinionNext, (c, v) -> c.itemMinionNext = v).essential()
								.note("With what you have of it").keywords("minion upgrade tier next cost ironman planner"),
						feature("Chest value", c -> c.chestValue, (c, v) -> c.chestValue = v))
				.group("Details", "",
						sw("Museum: donated (green) or not (red)", c -> c.itemMuseum, (c, v) -> c.itemMuseum = v).keywords("museum donated category"),
						sw("Obtained date", c -> c.itemObtained, (c, v) -> c.itemObtained = v),
						sw("Personal Compactor / Deletor: what is set in it", c -> c.itemCompactor, (c, v) -> c.itemCompactor = v)
								.keywords("personal compactor deletor items set list"),
						sw("Dyed armour: the colour as a hex code", c -> c.itemHex, (c, v) -> c.itemHex = v).keywords("hex colour color dye armor leather exotic"),
						sw("Items that grow while held: time held", c -> c.itemHeld, (c, v) -> c.itemHeld = v)
								.note("And about how long until it evolves, where the item says it").keywords("moby duck held evolve time grow"),
						sw("Trophy fish: Magmafish from its fillet", c -> c.itemFillet, (c, v) -> c.itemFillet = v).keywords("trophy fish fillet magmafish odger"),
						sw("Stacking enchant progress", c -> c.itemStacking, (c, v) -> c.itemStacking = v),
						sw("Menu progress and remaining amounts", c -> c.progressDetails, (c, v) -> c.progressDetails = v),
						sw("Left Alt: recorded stock and stack space", c -> c.stockDetails, (c, v) -> c.stockDetails = v),
						sw("Left Alt: stack prices and market comparisons", c -> c.marketDetails, (c, v) -> c.marketDetails = v),
						sw("SkyBlock item ID", c -> c.priceShowId, (c, v) -> c.priceShowId = v))
				.group("Enchantments", "",
						sw("Colour by level", c -> c.enchantColors, (c, v) -> c.enchantColors = v),
						sw("Max level in rainbow colours", c -> c.enchantChroma, (c, v) -> c.enchantChroma = v).when(c -> c.enchantColors),
						sw("Levels as numbers (Sharpness 7)", c -> c.enchantNumbers, (c, v) -> c.enchantNumbers = v).when(c -> c.enchantColors).keywords("roman numerals numbers level"),
						sw("Hide enchantment descriptions", c -> c.enchantHideDesc, (c, v) -> c.enchantHideDesc = v));
		Page inventory = page("Menus", "Your inventory and every menu: clearer, safer and quicker.", Symbols.BAG, Ui.ORANGE)
				.group("Look", "",
						feature("Glass inventory and menus", c -> c.glassInventory, (c, v) -> c.glassInventory = v).essential(),
						feature("Item tooltips in the theme", c -> c.glassTooltips, (c, v) -> c.glassTooltips = v).essential().note("Off: Minecraft's own"),
						feature("Level numbers on items", c -> c.slotText, (c, v) -> c.slotText = v).essential()
								.note("Pets, books, minions, potions, cakes, perks, Bestiary tiers …").keywords("slot number level potion cake year bestiary tier tuning points skyblock leveling"),
						feature("Essence balances and Community Shop upgrades", c -> c.menuProgress, (c, v) -> c.menuProgress = v)
								.note("Shows what you own, what is upgrading and what you can claim")
								.keywords("essence community shop upgrades balance guide level icons"),
						sw("Stars as a number on items", c -> c.slotStars, (c, v) -> c.slotStars = v).when(c -> c.slotText).keywords("stars number dungeon master crimson"),
						sw("Books: short name in the corner", c -> c.bookShort, (c, v) -> c.bookShort = v).when(c -> c.slotText)
								.note("Sha for Sharpness; ultimate enchantments pink with a star").keywords("enchanted book abbreviation ultimate name"),
						feature("Long tooltips scroll with the mouse wheel", c -> c.tooltipScroll, (c, v) -> c.tooltipScroll = v).essential()
								.note("Only a tooltip taller than the screen").keywords("tooltip scroll long wheel"))
				.group("Safety", "A guard only ever holds a click back - Ctrl + click goes through.",
						feature("Item lock", c -> c.itemLock, (c, v) -> c.itemLock = v).essential()
								.note("L over an item: it cannot be dropped, sold or put into a trade or auction. Ctrl + L over a hotbar slot locks the slot")
								.keywords("lock item slot hotbar protect drop sell auction trade"),
						feature("Shops: what you can pay for", c -> c.shopCosts, (c, v) -> c.shopCosts = v).essential()
								.note("A green frame on an offer you can pay for now, and what you have of each cost in its tooltip")
								.keywords("shop npc cost afford ironman essence bits coins coupon have copper skymart garden"),
						feature("Ignore clicks on blank menu panes", c -> c.guardMenuFillers, (c, v) -> c.guardMenuFillers = v)
								.recommended()
								.note("Ctrl + click bypasses the guard"),
						feature("Guards against the wrong click", c -> c.clickGuards, (c, v) -> c.clickGuards = v).essential()
								.note("Items that do not belong in a menu are dimmed; a guard only ever holds a click back")
								.keywords("protect guard wrong click dim grey not clickable sell npc soulbound accessory bag"),
						sw("Valuable items: not sold to an NPC by a plain click", c -> c.guardValuable, (c, v) -> c.guardValuable = v).when(c -> c.clickGuards)
								.note("Worth 100k and three times the shop's price: amber frame, Ctrl + click sells it anyway").keywords("npc sell valuable protect"),
						sw("Items that ripen: a second right click to use them", c -> c.guardRipening, (c, v) -> c.guardRipening = v).when(c -> c.clickGuards)
								.note("Bottle of Jyrre, Dark Cacao Truffle, Discrite, Moby Duck, a filled Rosewater Flask").keywords("jyrre truffle discrite moby duck rosewater drink eat protect"),
						sw("No pickaxe ability on your own island", c -> c.guardAbilityAtHome, (c, v) -> c.guardAbilityAtHome = v).when(c -> c.clickGuards)
								.keywords("pickaxe ability private island mining speed boost pickobulus"),
						sw("Garden: a fishing rod breaks no crop", c -> c.guardRodCrops, (c, v) -> c.guardRodCrops = v).when(c -> c.clickGuards).keywords("garden fishing rod crop break"),
						sw("Quick crafting: armour, weapons, accessories need Ctrl + click", c -> c.guardQuickCraft, (c, v) -> c.guardQuickCraft = v).when(c -> c.clickGuards)
								.note("In Craft Item: what is seldom quick crafted gets an amber frame").keywords("quick craft crafting table craft item protect"))
				.group("In every menu", "",
						feature("Search a menu with Ctrl+F", c -> c.menuSearch, (c, v) -> c.menuSearch = v).essential().note("The other items dim"),
						feature("Progress menus as a pipe", c -> c.progressPipes, (c, v) -> c.progressPipes = v).essential()
								.note("Milestones and levels: green reached, red not yet").keywords("progress pipe milestone bestiary leveling level skill collection"),
						feature("SkyBlock Guide: how far each task is", c -> c.guideMarks, (c, v) -> c.guideMarks = v).essential()
								.note("Percent on the icon, a green tick when done, a gold frame on what is still open")
								.keywords("skyblock guide xp tasks level up progress percent open missing skyblockxp"),
						feature("Tab widgets: on green, off red", c -> c.widgetMenu, (c, v) -> c.widgetMenu = v).essential()
								.note("In /widget - a dot on the widgets SkyGlass reads").keywords("widget tab list tablist enable disable /widget"),
						feature("Crafting grid framed in Craft Item", c -> c.craftGrid, (c, v) -> c.craftGrid = v).recommended()
								.note("The nine slots on a plate of their own, the result in the accent colour").keywords("craft item crafting table grid 3x3 slots result"),
						feature("Empty panes do nothing when clicked", c -> c.fillerNoClick, (c, v) -> c.fillerNoClick = v).essential()
								.note("The click is not sent").keywords("filler glass pane click empty menu"),
						feature("Mouse wheel turns the pages", c -> c.pageFlip, (c, v) -> c.pageFlip = v).essential().note("Presses Next Page / Previous Page"),
						feature("Drill fuel as a bar on the item", c -> c.fuelBar, (c, v) -> c.fuelBar = v).essential().note("In the hotbar too"),
						feature("Charges as a bar on the item", c -> c.chargeBar, (c, v) -> c.chargeBar = v).essential()
								.note("Charges: 3/5 - cyan, in the hotbar too").keywords("charges weapon bar hotbar chisel"),
						feature("Anvil: books that combine get a frame", c -> c.anvilHelper, (c, v) -> c.anvilHelper = v).essential()
								.note("Green: it combines. Red: same enchantment, another level").keywords("anvil books combine level mismatch"),
						feature("Your XP levels under a cost in levels", c -> c.xpCostLine, (c, v) -> c.xpCostLine = v).essential()
								.note("Anvil, enchanting table, Hex: green when you have enough").keywords("xp experience levels cost anvil enchant hex"),
						feature("The mouse stays between menus", c -> c.keepCursor, (c, v) -> c.keepCursor = v).essential()
								.note("When a menu closes and the next one opens at once").keywords("mouse cursor position reset center menu"),
						feature("Minion: next tier and what you have", c -> c.minionCard, (c, v) -> c.minionCard = v).essential(),
						feature("Shops: coins per Bit, Copper, Mote …", c -> c.shopValue, (c, v) -> c.shopValue = v).essential()
								.note("In the item's tooltip; NPC prices on Ironman").keywords("bits shop calculator copper motes north stars pelts essence coins per"),
						sw("Shops: card with the best offers", c -> c.shopValueCard, (c, v) -> c.shopValueCard = v).when(c -> c.shopValue).keywords("shop value card best"))
				.group("Keys in menus", "The wiki key is F4 unless you change it under Keys.",
						feature("Shortcuts above the inventory", c -> c.quickNav, (c, v) -> c.quickNav = v).essential().note("Storage, wardrobe, pets, crafting … one click"),
						feature("Wiki key over an item", c -> c.wikiLookup, (c, v) -> c.wikiLookup = v).essential().note("Opens the item on the community wiki").keywords("wiki f4"),
						feature("Recipes: R over an item, U for its uses", c -> c.recipeView, (c, v) -> c.recipeView = v).essential().note("Beside the menu; click an ingredient to go on").keywords("recipe craft forge usage"))
				.group("Menus with extras", "Each only shows in its menu.",
						feature("Calendar times in your clock time", c -> c.eventPanel, (c, v) -> c.eventPanel = v).essential(),
						feature("Search overlay (AH, Bazaar, Museum)", c -> c.signHelper, (c, v) -> c.signHelper = v).essential()
								.note("Suggestions while you type; empty, it lists your last 8 searches of that market (right click removes one)"),
						sw("Keep the previous search", c -> c.searchKeep, (c, v) -> c.searchKeep = v).when(c -> c.signHelper)
								.note("The field opens with what you searched last; typing replaces it").keywords("search overlay history previous keep last auction bazaar"),
						feature("Auction House & Bazaar menus", c -> c.marketOverlay, (c, v) -> c.marketOverlay = v)
								.note("Both markets as glass - every click is still the real slot's click").keywords("ah bz auction house bazaar market menu glass"),
						sw("Markets: prices on the offers", c -> c.marketPrices, (c, v) -> c.marketPrices = v).when(c -> c.marketOverlay)
								.note("The listed price under each offer, and a card that compares the one under your mouse").keywords("ah bz market price lowest bin compare deal"),
						sw("Keep copies of market and Crimson menus", c -> c.menuSamples, (c, v) -> c.menuSamples = v).when(c -> dev.skyglass.Addons.owner())
								.note("Text files in config/skyglass/menus, only on this computer - for fixing what SkyGlass reads there")
								.keywords("menu dump sample record debug auction bazaar town board"),
						sw("Markets: your inventory below", c -> c.marketInventory, (c, v) -> c.marketInventory = v).when(c -> c.marketOverlay)
								.note("Also with the Inventory button in the market's head").keywords("ah bz market inventory sell"),
						feature("Trading helpers", c -> c.tradingHelpers, (c, v) -> c.tradingHelpers = v).essential()
								.note("Lowest BIN - 1 copied in Create BIN Auction, Bazaar: what your purse buys and an order or offer instead, trade values. Off on Ironman")
								.keywords("trading helpers lowest bin underbid clipboard bazaar purse buy order sell offer trade value"),
						stepper("Bazaar quantity 1", 1.0, 100000.0, 1.0, c -> c.bazaarQuantity1, (c, v) -> c.bazaarQuantity1 = (int)v, NUM)
								.when(c -> c.tradingHelpers),
						stepper("Bazaar quantity 2", 1.0, 100000.0, 1.0, c -> c.bazaarQuantity2, (c, v) -> c.bazaarQuantity2 = (int)v, NUM)
								.when(c -> c.tradingHelpers),
						stepper("Bazaar quantity 3", 1.0, 100000.0, 1.0, c -> c.bazaarQuantity3, (c, v) -> c.bazaarQuantity3 = (int)v, NUM)
								.when(c -> c.tradingHelpers),
						feature("Hub Selector: players on each hub", c -> c.hubPlayers, (c, v) -> c.hubPlayers = v)
								.essential()
								.note("Green: room. Red: nearly full")
								.keywords("hub selector lobby players full busy"),
						feature("Essence Shops: your levels", c -> c.essenceLevels, (c, v) -> c.essenceLevels = v)
								.essential()
								.note("Green: the last level is yours")
								.keywords("essence shop upgrade perk level wither undead dragon"),
						feature("RNG Meter: your chosen drop framed", c -> c.rngMeterMarks, (c, v) -> c.rngMeterMarks = v)
								.essential()
								.note("Red: a meter without a chosen drop")
								.keywords("rng meter selected drop slayer highlight"),
						feature("Power Stones Guide: learned or not", c -> c.powerStoneMarks, (c, v) -> c.powerStoneMarks = v)
								.essential()
								.keywords("power stone guide learned missing accessory maxwell"),
						feature("Chosen power and template, rewards to claim", c -> c.chosenMarks, (c, v) -> c.chosenMarks = v)
								.essential()
								.note("Green: in use. Gold: a farming contest's reward waits")
								.keywords("power thaumaturgy tuning template selected contest claim reward frame"),
						feature("New Year Cakes: the years you miss", c -> c.cakeHelper, (c, v) -> c.cakeHelper = v)
								.essential()
								.note("In the cake bag's tooltip; gold frame in the Auction House. Open the bag once")
								.keywords("new year cake bag missing years auction"),
						feature("Melody's Harp: keys 1 to 7", c -> c.harpKeys, (c, v) -> c.harpKeys = v)
								.essential()
								.note("One press, one click. No tooltips while you play")
								.keywords("melody harp song keys number notes"),
						feature("Experiments: a hint without the Guardian pet", c -> c.guardianHint, (c, v) -> c.guardianHint = v)
								.essential()
								.keywords("experimentation table guardian pet xp enchanting wrong pet"),
						feature("Museum: missing items", c -> c.museumHelper, (c, v) -> c.museumHelper = v).essential(),
						feature("Experimentation Table solver", c -> c.experimentSolver, (c, v) -> c.experimentSolver = v),
						sw("The wrong click is not sent", c -> c.experimentGuard, (c, v) -> c.experimentGuard = v).when(c -> c.experimentSolver)
								.note("Ultrasequencer and Chronomatron; Ctrl + click sends it anyway").keywords("experiment wrong click block ultrasequencer chronomatron"),
						sw("Superpairs: only the RNG items stay uncovered", c -> c.pairsRngOnly, (c, v) -> c.pairsRngOnly = v).when(c -> c.experimentSolver)
								.note("Books, Titanic bottle, Experiment the Fish, Serum, Guardian, upgrades").keywords("superpairs books rng experiment"),
						feature("Reforge list beside the Blacksmith", c -> c.reforgeHelper, (c, v) -> c.reforgeHelper = v).essential().note("A target reforge stops the button"),
						sw("Protect reforges from reforge stones", c -> c.reforgeProtect, (c, v) -> c.reforgeProtect = v));
		// 5.2: what items are and do (the page "Inventory & Items" held all of it until then)
		Page items = page("Items", "Rarity colours, abilities, accessories, pets and sacks.", Symbols.BAG, Ui.ORANGE)
				.group("Rarity", "",
						feature("Rarity backgrounds", c -> c.rarityBackground, (c, v) -> c.rarityBackground = v).essential(),
						slider("Strength", 0.2, 1.0, 0.1, c -> c.rarityOpacity, (c, v) -> c.rarityOpacity = (float) v, PCT),
						sw("Tint common items", c -> c.rarityShowCommon, (c, v) -> c.rarityShowCommon = v),
						sw("Hotbar and off-hand", c -> c.rarityHotbar, (c, v) -> c.rarityHotbar = v),
						sw("Inventory, menus, cursor", c -> c.rarityMenus, (c, v) -> c.rarityMenus = v),
						sw("Tooltip border", c -> c.rarityTooltips, (c, v) -> c.rarityTooltips = v),
						sw("Dropped items", c -> c.rarityDropped, (c, v) -> c.rarityDropped = v).soft())
				.group("Abilities", "",
						feature("Ability cooldowns on items", c -> c.abilityCooldowns, (c, v) -> c.abilityCooldowns = v).essential(),
						feature("Wand reach as a ring", c -> c.wandRadius, (c, v) -> c.wandRadius = v).essential()
								.note("Gyrokinetic Wand: 10 blocks where you look - Fire Veil: 5 around you").keywords("gyro gyrokinetic wand fire veil radius range ring"))
				.group("Accessories and pets", "Open each page of your Accessory Bag once - SkyGlass remembers them. Accessory Power was called Magical Power.",
						feature("Accessory Power beside the bag", c -> c.accessoryHelper, (c, v) -> c.accessoryHelper = v).essential()
								.note("Missing, upgrades, recombobulator - and a line in every accessory's tooltip").keywords("magical power mp accessory bag talisman ring artifact"),
						feature("Pet XP in tooltips", c -> c.petXpTooltip, (c, v) -> c.petXpTooltip = v).essential().note("Total XP, how far to the last level, candy used")
								.keywords("pet xp experience level candy"),
						feature("Pets menu: your active pet framed", c -> c.petActiveFrame, (c, v) -> c.petActiveFrame = v).essential().keywords("pets menu active pet frame despawn"))
				.group("Sacks", "",
						feature("Sack value beside a sack", c -> c.sackValue, (c, v) -> c.sackValue = v).essential(),
						feature("Full items framed in a sack", c -> c.sackFullMark, (c, v) -> c.sackFullMark = v).essential().note("Red: nothing more of it goes in")
								.keywords("sack full limit capacity frame"),
						feature("Sack value card on the HUD", c -> c.sackHud, (c, v) -> c.sackHud = v).note("At home, and while your sacks fill"),
						feature("Value on [Sacks] messages", c -> c.sackPrices, (c, v) -> c.sackPrices = v),
						seg("Sack prices", new String[] {"Bazaar", "NPC"}, c -> c.sackBazaar ? 0 : 1, (c, i) -> c.sackBazaar = i == 0),
						stepper("Items shown", 3, 20, 1, c -> c.sackRows, (c, v) -> c.sackRows = (int) v, NUM))
				.group("Item list", "What you own - storage, pets, sacks, your island's chests, the museum - and a click takes you there. O or /sg items.",
						screen("Item list", p -> new dev.skyglass.finder.ItemFinderScreen(p, ""), () -> "Open")
								.keywords("item list finder search find where storage chest island pets museum sacks own dashboard"),
						screen("Every item and its recipe", p -> new dev.skyglass.inventory.ItemBrowserScreen(p, ""), () -> "Open")
								.note("/sg recipes").keywords("recipes search all items can make ironman"));

		// ---------------------------------------------------------------- Storage & Sets
		Page storage = page("Storage & Sets", "Ender chest, backpacks, wardrobe and equipment in one view.", Symbols.CHEST, Ui.BROWN)
				// 6.12.2026 (the owner): what you own in one list, and a click takes you there
				.group("Item list", "What you own, and where. O or /sg items.",
						screen("Item list", s -> new dev.skyglass.finder.ItemFinderScreen(s, ""), () -> "Open")
								.keywords("item list finder search find where storage chest island pets museum dashboard storagelens"),
						feature("Remember the chests on your island", c -> c.finderChests, (c, v) -> c.finderChests = v).essential()
								.note("What lies in each chest you open on your own island").keywords("island chests remember scan finder"),
						feature("Remember the Pets menu", c -> c.finderPets, (c, v) -> c.finderPets = v).essential()
								.keywords("pets menu remember finder"),
						feature("Remember the museum", c -> c.finderMuseum, (c, v) -> c.finderMuseum = v).essential()
								.note("What lies in each museum section you open").keywords("museum remember finder donated"))
				.group("Storage", "",
						feature("Storage overlay", c -> c.storageOverlay, (c, v) -> c.storageOverlay = v).essential(),
						feature("/bp - and /ec -: the page you had open last", c -> c.lastPageCommand, (c, v) -> c.lastPageCommand = v).essential()
								.keywords("backpack ender chest last page command bp ec"),
						sw("Hide the menu's button row", c -> c.storageHideButtons, (c, v) -> c.storageHideButtons = v).when(c -> c.storageOverlay),
						sw("Toolkit buttons", c -> c.storageToolkits, (c, v) -> c.storageToolkits = v).when(c -> c.storageOverlay),
						stepper("Cards per row", 1, 6, 1, c -> c.storageColumns <= 0 ? 3 : c.storageColumns, (c, v) -> c.storageColumns = (int) v, NUM).when(c -> c.storageOverlay),
						stepper("Visible rows", 1, 6, 1, c -> c.storageRows, (c, v) -> c.storageRows = (int) v, NUM).when(c -> c.storageOverlay),
						slider("Item size", 0.6, 1.0, 0.05, c -> c.itemScale, (c, v) -> c.itemScale = (float) v, PCT).when(c -> c.storageOverlay))
				.group("Wardrobe and equipment", "",
						feature("Wardrobe overlay", c -> c.wardrobeOverlay, (c, v) -> c.wardrobeOverlay = v).essential(),
						feature("Equipment overlay", c -> c.equipmentOverlay, (c, v) -> c.equipmentOverlay = v).essential(),
						menu("Loadouts menu", new String[] {"Hypixel's", "2 pages", "All pages", "Cards"}, c -> c.loadoutOverlay ? 3 : !c.loadoutPages ? 0 : c.loadoutAllPages ? 2 : 1, (c, v) -> {
							c.loadoutOverlay = v == 3;
							c.loadoutPages = v == 1 || v == 2;
							c.loadoutAllPages = v == 2;
						}).note("Pages side by side: your first click on another page's loadout presses the arrow, the next one picks it").keywords("loadout overlay pages cards double click arrow two all"),
						sw("Number keys pick a set", c -> c.wardrobeHotkeys, (c, v) -> c.wardrobeHotkeys = v),
						sw("Player models on the set cards", c -> c.playerModels, (c, v) -> c.playerModels = v),
						sw("Labels on the cards", c -> c.cardLabels, (c, v) -> c.cardLabels = v))
				.group("Layout", "",
						stepper("Loadout columns", 2, 9, 1, c -> c.loadoutColumns, (c, v) -> c.loadoutColumns = (int) v, NUM).when(c -> c.loadoutOverlay),
						stepper("Loadout rows", 1, 8, 1, c -> c.loadoutRows, (c, v) -> c.loadoutRows = (int) v, NUM).when(c -> c.loadoutOverlay),
						slider("Overlay width", 1.0, 2.5, 0.1, c -> c.widthScale, (c, v) -> c.widthScale = (float) v, PCT));

		// ---------------------------------------------------------------- Navigation
		Page nav = page("Navigation", "Paths, waypoints and teleports.", Symbols.ARROW, Ui.BLUE)
				.group("Path", "The path shows while you go somewhere: a [Go] in chat or a guide.",
						feature("Path line", c -> c.navPath, (c, v) -> c.navPath = v).essential(),
						sw("Path line in the air, from your view", c -> c.navAir, (c, v) -> c.navAir = v),
						sw("Shortest way through the air (teleport)", c -> c.navFly, (c, v) -> c.navFly = v))
				.group("Waypoints", "",
						feature("[Go] on coordinates in chat", c -> c.chatCoords, (c, v) -> c.chatCoords = v).essential(),
						feature("Fairy souls", c -> c.fairySouls, (c, v) -> c.fairySouls = v).note("/sg souls - in the Rift: /sg enigma for the Enigma Souls")
								.keywords("fairy soul enigma rift souls guide"))
				.group("Teleport", "",
						feature("Etherwarp: outline of the block you would land on", c -> c.tpPreview, (c, v) -> c.tpPreview = v).essential()
								.note("Green when it works, red when there is no room").keywords("etherwarp ether transmission teleport preview block outline"),
						feature("Smooth teleport camera", c -> c.tpSmooth, (c, v) -> c.tpSmooth = v)
								.note("In third person you glide along. Aspect of the End and Void, Etherwarp, Wither Impact")
								.keywords("smooth teleport glide camera third person f5 aote aotv etherwarp hyperion wither impact"),
						feature("Teleport pulse", c -> c.tpBurst, (c, v) -> c.tpBurst = v)
								.note("A short glow where you leave and arrive - fewer with Effects: Minimal, none with Off").keywords("teleport pulse burst warp etherwarp aote aotv hyperion wither impact effect flash glow"),
						slider("Glide length", 80, 500, 20, c -> c.tpSmoothMs, (c, v) -> c.tpSmoothMs = (int) v, unit(" ms")).when(c -> c.tpSmooth));

		// ---------------------------------------------------------------- Minimap (24.12.2026)
		Page map = page("Minimap", "The island around you, with its NPCs and warps.", Symbols.ARROW, Ui.BLUE)
				.group("", "The real blocks from straight above, in a cave those of the cave. Not in dungeons. Where it is and how big: in the HUD editor.",
						feature("Minimap", c -> c.miniMap, (c, v) -> c.miniMap = v).note("What you have seen stays on it; dark is where you have not been yet")
								.keywords("map minimap radar island north compass around overview npc warp floor cave colour color above terrain block pixel"),
						sw("Turns with you", c -> c.miniMapTurns, (c, v) -> c.miniMapTurns = v).when(c -> c.miniMap).note("Off: north is always up"),
						seg("Zoom", new String[] {"Close", "Middle", "Far"}, c -> c.miniMapZoom, (c, v) -> c.miniMapZoom = v).when(c -> c.miniMap).note("Far: every block is one pixel")
								.keywords("map zoom size closer farther blocks across pixel"))
				.group("On it", "",
						sw("NPCs", c -> c.miniMapNpcs, (c, v) -> c.miniMapNpcs = v).when(c -> c.miniMap).keywords("map npc dots"),
						sw("Warps", c -> c.miniMapWarps, (c, v) -> c.miniMapWarps = v).when(c -> c.miniMap).keywords("map warp points"),
						sw("Mobs in a mineshaft", c -> c.miniMapMobs, (c, v) -> c.miniMapMobs = v).when(c -> c.miniMap).soft().note("With the corpses and the way out, as the mineshaft's ESP finds them")
								.keywords("map mobs dots radar glacite mineshaft corpse entrance exit"),
						sw("Your way and your waypoints", c -> c.miniMapWay, (c, v) -> c.miniMapWay = v).when(c -> c.miniMap).keywords("map route path goto waypoint line"),
						sw("Names", c -> c.miniMapNames, (c, v) -> c.miniMapNames = v).when(c -> c.miniMap).note("The four nearest at most; from afar those of the areas").keywords("map names text labels"))
				.group("Big map", "All of the island, with a search. A click on something starts the way there. /sg map opens it too.",
						screen("Big map", p -> new dev.skyglass.map.MapScreen(p), () -> "Open").keywords("map world whole island search find npc warp place waypoint"),
						key("Open the big map", dev.skyglass.map.MapScreen.KEY).keywords("map world whole island key"))
				.group("Keys", "Click a key, then press the new one. Esc removes it.",
						key("Minimap: closer", "@mapCloser").keywords("map zoom in"),
						key("Minimap: farther", "@mapFarther").keywords("map zoom out"));

		// ---------------------------------------------------------------- Trackers & Planner
		Page trackers = page("Trackers & Planner", "What you gain, and what to do next.", Symbols.CHART, Ui.PINK)
				.group("Coach", "What to do next for your profile, with goals, gear and guides. /sg coach opens it too.",
						screen("Coach", p -> new dev.skyglass.coach.CoachScreen(p), () -> "Open")
								.keywords("coach what now next step goal goals gear guide guides help ironman level progress meta"))
				.group("Dashboard", "Forge planner, Ironman goals and todos. /sg dashboard opens it too.",
						screen("Dashboard", p -> {
							GlassConfig.save();
							return new dev.skyglass.planner.DashboardScreen(p);
						}, () -> "Open").keywords("forge planner ironman todo"),
						feature("\"Today\" card: the next three todos", c -> c.todayHud, (c, v) -> c.todayHud = v).note("At home and in the mines"),
						sw("Count what SkyGlass sees", c -> dev.skyglass.planner.PlannerStore.get().autoStock, (c, v) -> {
							dev.skyglass.planner.PlannerStore.get().autoStock = v;
							dev.skyglass.planner.PlannerStore.changed();
						}).note("Sacks, storage and inventory count as \"have\""))
				.group("Item pickup log", "",
						feature("Item pickup log", c -> c.pickupLog, (c, v) -> c.pickupLog = v).essential(),
						sw("Sack items in the log", c -> c.pickupLogSacks, (c, v) -> c.pickupLogSacks = v).when(c -> c.pickupLog),
						stepper("A line stays", 2, 20, 1, c -> c.pickupLogSeconds, (c, v) -> c.pickupLogSeconds = (int) v, unit(" s")).when(c -> c.pickupLog));
		return new Pages(inventory, storage, nav, map, trackers, itemInfo, items);
	}
}
