package dev.skyglass.gui;
import dev.skyglass.board.BoardParser;
import dev.skyglass.board.MenuData;
import dev.skyglass.board.Rates;
import dev.skyglass.data.Enchants;
import dev.skyglass.debug.DebugLog;
import dev.skyglass.garden.GardenAlerts;
import dev.skyglass.inventory.Accessories;
import dev.skyglass.inventory.MenuNumbers;
import dev.skyglass.inventory.SmartMenus;
import dev.skyglass.mining.HotmCalc;
import dev.skyglass.packs.SkinNames;
import dev.skyglass.util.Rx;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Items;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.SbKey;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * A small number on items that have a level but no stack count, drawn in the corner where vanilla puts the stack size:
 * <ul>
 * <li>pets ("[Lvl 100] ..."), enchanted books with one enchantment (its level), minions (their tier, from the id "..._GENERATOR_11");</li>
 * <li>from the item's own data (1.56.11): a potion's level, a New Year Cake's year, the blocks walked with a Prehistoric Egg ("12k") -
 * and, with its own switch, an item's stars (master stars in red);</li>
 * <li>in the skill and collection menus the level the item names in roman numerals ("Mining XL" -> 40);</li>
 * <li>in the Heart of the Mountain / Forest a perk's level - red when the perk is switched off, green when your powder pays its next
 * level (1.57.1);</li>
 * <li>in Stats Tuning the points on each stat (1.56.10);</li>
 * <li>5.2, read by {@link dev.skyglass.inventory.MenuNumbers}: in the Bestiary a family's tier, in SkyBlock Leveling the level on each
 * pane, on the Stats Tuning item the points you have not spent.</li>
 * <li>6.12.2026: in the SkyBlock XP guide and on its Tasks pages a task's percent, a green tick when it is done.</li>
 * <li>6.12.2026 (phase 2): in the Composter its meters; in Crop Milestones and Crop Upgrades each crop's tier; in Configure Plots the
 * pests on a plot.</li>
 * <li>6.12.2026 (phase 4): in the Attribute Menu each attribute's level; in the Hunting Box the shards you own.</li>
 * </ul>
 * Worked out once per stack (and per kind of menu), drawn every frame.
 */
public final class SlotText {
	private SlotText() {
	}

	private static final int GOLD = 0xFFFFD76B, RED = 0xFFFF5A4E, GREEN = 0xFF6BE68A;
	private static final Pattern PET = Pattern.compile("\\[Lvl (\\d+)]");
	private static final Pattern GENERATOR = Pattern.compile("_GENERATOR_(\\d+)$");
	/** "Glacite Powder x1,500" in the Fossil Excavator. */
	private static final Pattern GLACITE = Pattern.compile("^Glacite Powder x([\\d,.]+[kM]?)$");
	private static final Pattern ROMAN_END = Pattern.compile(" ([IVXLC]+)$");
	/** A perk's level in the Heart of the Mountain / Forest ("Level 12/50", "Level 3"). */
	private static final Pattern PERK_LEVEL = Pattern.compile("^Level (\\d+)(?:/\\d+)?$");

	/** Per stack: {name, data, mode, label, lore, colour} - the label and its colour for this stack in this kind of menu. */
	private static final java.util.Map<ItemStack, Object[]> CACHE = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
	/** The free tokens on the icon of the Heart of the Mountain / Forest ("Token of the Mountain: 2"). */
	private static final Pattern TOKENS = Pattern.compile("Tokens? of the (?:Mountain|Forest): ([\\d,]+)");
	private static final Pattern SB_LEVEL = Pattern.compile("SkyBlock Level: \\[?(\\d+)");
	private static final int PURPLE = 0xFFB48EFF, DIM = 0xFF8E96A6;
	private static Screen titleScreen;
	private static boolean titleRoman, titlePerks, titleTuning, titleBag, titleSbMenu, titleBestiary, titleLeveling, titleThaumaturgy, titleGuide, titleComposter,
			titleCrops, titleCropUpgrades, titlePlots, titleAttributes, titleHuntingBox;
	/** "(1/12) Attribute Menu" (not "Attribute Menu Milestones"), "Hunting Box" - the titles lower case. */
	private static final Pattern ATTRIBUTE_MENU = Pattern.compile("^(?:\\(\\d+/\\d+\\) )?attribute menu$"),
			HUNTING_BOX = Pattern.compile("^(?:\\(\\d+/\\d+\\) )?hunting box$");
	/** The colour of the label that was worked out last (set by the readers below, kept with the label). */
	private static int color;

	/** The label for this stack in this screen, or null. */
	public static String label(ItemStack s, Screen screen) {
		Object[] e = entry(s, screen);
		return e == null ? null : (String) e[3];
	}

	private static Object[] entry(ItemStack s, Screen screen) {
		if (!s.isEmpty() && s.getCount() <= 1) {
			if (screen != titleScreen) {
				titleScreen = screen;
				String title = screen == null ? "" : screen.getTitle().getString().toLowerCase(Locale.ROOT);
				titleRoman = title.contains("skill") || title.contains("collection");
				titlePerks = title.contains("heart of the mountain") || title.contains("heart of the forest");
				titleTuning = title.contains("stats tuning");
				titleBag = title.contains("accessory bag") && !title.contains("thaumaturgy") && !title.contains("upgrade");
				titleSbMenu = title.strip().equals("skyblock menu");
				titleBestiary = title.strip().startsWith("bestiary");
				titleLeveling = title.contains("leveling");
				titleThaumaturgy = title.contains("thaumaturgy");
				titleGuide = title.contains("guide ➜");
				titleComposter = title.strip().equals("composter") || title.strip().equals("composter upgrades");
				titleCrops = title.strip().equals("crop milestones");
				titleCropUpgrades = title.strip().equals("crop upgrades");
				titlePlots = title.strip().equals("configure plots");
				titleAttributes = ATTRIBUTE_MENU.matcher(title.strip()).matches();
				titleHuntingBox = HUNTING_BOX.matcher(title.strip()).matches();
			}

			Object nameRef = s.get(DataComponents.CUSTOM_NAME);
			Object dataRef = s.get(DataComponents.CUSTOM_DATA);
			Object loreRef = s.get(DataComponents.LORE);
			Object[] c = CACHE.get(s);
			boolean smart = SmartMenus.numbers(screen);
			Integer mode = titleTuning
				? 3
				: (
					titlePerks
						? 2 + HotmCalc.powderVersion() * 8
						: (
							titleRoman
								? 1
								: (
									titleBag
										? 5 + Accessories.version() * 8
										: (
											titleSbMenu
												? 6
												: (
													titleBestiary
														? 7
														: (
															titleLeveling
																? 8
																: (
																	titleThaumaturgy
																		? 9
																		: (
																			titleGuide
																				? 10
																				: (
																					titleComposter
																						? 11
																						: (
																							titleCrops
																								? 12
																								: (
																									titleCropUpgrades
																										? 13
																										: (titlePlots ? 14 : (titleAttributes ? 15 : (titleHuntingBox ? 16 : (smart ? 17 : (GlassConfig.get().slotStars ? 4 : 0)))))
																								)
																						)
																				)
																		)
																)
														)
												)
										)
								)
						)
				);
			if (c != null && c[0] == nameRef && c[1] == dataRef && mode.equals(c[2]) && c[4] == loreRef) {
				return c;
			} else {
				color = -10389;
				String l = titleTuning
					? tuning(s)
					: (
						titlePerks
							? perkLevel(s, screen)
							: (
								titleBag
									? bagPower(s)
									: (
										titleSbMenu
											? sbLevel(s)
											: (
												titleBestiary
													? menuNumber(s, 0)
													: (
														titleLeveling
															? menuNumber(s, 1)
															: (
																titleThaumaturgy
																	? menuNumber(s, 2)
																	: (
																		titleGuide
																			? guide(s, true)
																			: (
																				titleComposter
																					? composter(s)
																					: (
																						titleCrops
																							? garden(s, 0)
																							: (
																								titleCropUpgrades
																									? garden(s, 1)
																									: (
																										titlePlots
																											? garden(s, 2)
																											: (titleAttributes ? shards(s, true) : (titleHuntingBox ? shards(s, false) : (smart ? smart(s) : labelNow(s, titleRoman))))
																									)
																							)
																					)
																			)
																	)
															)
													)
											)
									)
							)
					);
				c = new Object[]{nameRef, dataRef, mode, l, loreRef, color};
				CACHE.put(s, c);
				return c;
			}
		} else {
			return null;
		}
	}

	private static String labelNow(ItemStack s, boolean roman) {
		SbKey key = SbKey.of(s);
		String name = ItemUtil.name(s);
		Matcher m = PET.matcher(name);
		if (m.find()) return m.group(1);
		Matcher p = GLACITE.matcher(name.strip()); // 15.12.2026: what a tile of the Fossil Excavator held
		if (p.matches()) return dev.skyglass.board.Rates.compact(dev.skyglass.board.BoardParser.number(p.group(1)));
		String task = guide(s, false); // 6.12.2026: a task of the SkyBlock XP guide, in whichever of its menus
		if (task != null) return task;
		if (key != null) {
			CompoundTag t = SbKey.data(s);
			if (key.id().equals("ENCHANTED_BOOK")) {
				CompoundTag ench = t.getCompoundOrEmpty("enchantments");
				if (ench.keySet().size() == 1) return String.valueOf(ench.getIntOr(ench.keySet().iterator().next(), 0));
			}
			Matcher g = GENERATOR.matcher(key.id());
			if (g.find()) return g.group(1);
			if (key.id().contains("VACUUM")) { // 5.2: the pests in the vacuum's bag ("Vacuum Bag: 15,886 Pests")
				long bag = dev.skyglass.garden.GardenAlerts.bag(ItemUtil.lore(s));
				if (bag >= 0) return dev.skyglass.board.Rates.compact(bag);
			}
			String data = fromData(key.id(), t);
			if (data != null) return data;
		}
		if (roman) {
			Matcher r = ROMAN_END.matcher(name.strip());
			if (r.find()) {
				int v = roman(r.group(1));
				if (v > 0) return String.valueOf(v);
			}
			// a skill still at level 0 ("Alchemy", on the way to Level I) gets its 0 like the others get their level
			if (dev.skyglass.packs.SkinNames.atZero(name, ItemUtil.lore(s)) != null) return "0";
		}
		return null;
	}

	/** A number the item's own data holds (1.56.11): potion level, cake year, egg blocks, stars (Kuudra keys and Rancher's Boots dropped in 1.56.21). */
	private static String fromData(String id, CompoundTag t) {
		if (t == null) return null;
		switch (id) {
			case "POTION" -> {
				int lvl = t.getIntOr("potion_level", 0);
				return lvl > 0 ? String.valueOf(lvl) : null;
			}
			case "NEW_YEAR_CAKE" -> {
				int year = t.getIntOr("new_years_cake", 0);
				return year > 0 ? String.valueOf(year) : null;
			}
			case "PREHISTORIC_EGG" -> {
				int blocks = t.getIntOr("blocks_walked", -1);
				return blocks < 0 ? null : blocks >= 1000 ? blocks / 1000 + "k" : String.valueOf(blocks);
			}
			default -> {
				if (!GlassConfig.get().slotStars) return null;
				int stars = Math.max(t.getIntOr("upgrade_level", 0), t.getIntOr("dungeon_item_level", 0));
				if (stars <= 0) return null;
				if (stars > 5) color = RED; // master stars
				return String.valueOf(stars);
			}
		}
	}

	/**
	 * In Stats Tuning: the points on the stat (none shown on a stat without points, or on other items) - and, 5.2, on the Stats Tuning
	 * item the points you have not spent yet, purple.
	 */
	private static String tuning(ItemStack s) {
		int n = dev.skyglass.board.MenuData.tuningPointsOf(dev.skyglass.util.Rx.noCodes(ItemUtil.name(s)), ItemUtil.lore(s));
		return n > 0 ? String.valueOf(n) : menuNumber(s, 2);
	}

	/**
	 * 5.2: a number {@link dev.skyglass.inventory.MenuNumbers} reads from the item's text - in a Bestiary menu (0), in SkyBlock
	 * Leveling (1), on a Stats Tuning item (2). Items the menu says nothing about get their usual number.
	 */
	private static String menuNumber(ItemStack s, int menu) {
		String name = dev.skyglass.util.Rx.noCodes(ItemUtil.name(s));
		java.util.List<String> lore = ItemUtil.lore(s);
		dev.skyglass.inventory.MenuNumbers.Label l = menu == 0 ? dev.skyglass.inventory.MenuNumbers.bestiary(name, lore)
				: menu == 1 ? dev.skyglass.inventory.MenuNumbers.level(name, lore) : dev.skyglass.inventory.MenuNumbers.unassigned(lore);
		if (l == null) return labelNow(s, false); // your own items keep their numbers
		color = l.color();
		return l.text();
	}

	/**
	 * 6.12.2026 (docs/PHASES-53.md phase 1): a task of the SkyBlock XP guide or of a Tasks page - its percent (grey at 0, gold on the
	 * way) or a green tick when it is done, read by {@link dev.skyglass.inventory.MenuNumbers#task}. {@code stages}: a guide page, whose
	 * stages count too; there an item that is no task gets its usual number, elsewhere null (the caller goes on).
	 */
	private static String guide(ItemStack s, boolean stages) {
		if (GlassConfig.get().guideMarks) {
			dev.skyglass.inventory.MenuNumbers.Label l = dev.skyglass.inventory.MenuNumbers.taskLabel(
					dev.skyglass.inventory.MenuNumbers.task(dev.skyglass.util.Rx.noCodes(ItemUtil.name(s)), ItemUtil.lore(s), stages));
			if (l != null) {
				color = l.color();
				return l.text();
			}
		}
		return stages ? labelNow(s, false) : null;
	}

	/** 6.12.2026 (docs/PHASES-53.md phase 2): in the Composter its Organic Matter and Fuel, and the compost you can collect. */
	private static String composter(ItemStack s) {
		if (GlassConfig.get().composterNumbers) {
			String name = dev.skyglass.util.Rx.noCodes(ItemUtil.name(s));
			dev.skyglass.inventory.MenuNumbers.Label l = dev.skyglass.inventory.MenuNumbers.composter(name, ItemUtil.lore(s));
			if (l == null) l = dev.skyglass.inventory.MenuNumbers.composterUpgrade(name);
			if (l != null) {
				color = l.color();
				return l.text();
			}
		}
		return labelNow(s, false);
	}

	/**
	 * 6.12.2026 (docs/PHASES-53.md phase 2), read by {@link dev.skyglass.inventory.MenuNumbers}: in Crop Milestones (0) a crop's tier, in
	 * Crop Upgrades (1) its upgrade tier, in Configure Plots (2) the pests on a plot. Other items get their usual number.
	 */
	private static String garden(ItemStack s, int menu) {
		GlassConfig cfg = GlassConfig.get();
		if (menu == 2 ? cfg.plotPests : cfg.cropTiers) {
			java.util.List<String> lore = ItemUtil.lore(s);
			dev.skyglass.inventory.MenuNumbers.Label l = menu == 0 ? dev.skyglass.inventory.MenuNumbers.cropMilestone(dev.skyglass.util.Rx.noCodes(ItemUtil.name(s)), lore)
					: menu == 1 ? dev.skyglass.inventory.MenuNumbers.cropUpgrade(lore) : dev.skyglass.inventory.MenuNumbers.plot(lore);
			if (l != null) {
				color = l.color();
				return l.text();
			}
		}
		return labelNow(s, false);
	}

	/**
	 * 6.12.2026 (docs/PHASES-53.md phase 4): in the Attribute Menu an attribute's level ({@code menu}), in the Hunting Box how many of
	 * a shard you own - read by {@link dev.skyglass.inventory.MenuNumbers}. Other items get their usual number.
	 */
	private static String shards(ItemStack s, boolean menu) {
		if (GlassConfig.get().attributeMarks) {
			java.util.List<String> lore = ItemUtil.lore(s);
			dev.skyglass.inventory.MenuNumbers.Label l = menu ? dev.skyglass.inventory.MenuNumbers.attribute(lore) : dev.skyglass.inventory.MenuNumbers.shardOwned(lore);
			if (l != null) {
				color = l.color();
				return l.text();
			}
		}
		return labelNow(s, false);
	}

	/**
	 * In the Accessory Bag (1.56.13): the Accessory Power each accessory counts with - grey "0" for one that does not count, because
	 * you own a better one of its family. Other items get their usual number.
	 */
	private static String bagPower(ItemStack s) {
		int p = dev.skyglass.inventory.Accessories.powerOf(s);
		if (p < 0) return labelNow(s, false);
		if (p == 0) color = DIM;
		return String.valueOf(p);
	}

	/** In the SkyBlock Menu (1.56.13): your SkyBlock level on the item that says it ("Your SkyBlock Level: [312]"). */
	private static String sbLevel(ItemStack s) {
		for (String l : ItemUtil.lore(s)) {
			Matcher m = SB_LEVEL.matcher(l);
			if (m.find()) return m.group(1);
		}
		return labelNow(s, false);
	}

	/**
	 * In the Heart of the Mountain / Forest: the perk's level from its lore (red when its lore says it is switched off; 1.57.1: green when
	 * the powder you have pays its next level - off before green) - and on the tree's own icon the tokens you have left to spend
	 * (1.56.13, asked for: on the icon, not on a card), purple, grey at 0.
	 */
	private static String perkLevel(ItemStack s, Screen screen) {
		String level = null;
		for (String l : ItemUtil.lore(s)) {
			String t = l.strip();
			Matcher k = TOKENS.matcher(t);
			if (k.find()) {
				color = k.group(1).equals("0") ? DIM : PURPLE;
				return k.group(1);
			}
			if (level == null) {
				Matcher m = PERK_LEVEL.matcher(t);
				if (m.find()) level = m.group(1);
			}
			if (t.equals("DISABLED")) color = RED;
		}
		if (level != null && color != RED && dev.skyglass.mining.HotmCalc.affordable(screen, s, Integer.parseInt(level))) color = GREEN;
		return level;
	}

	static int roman(String s) {
		return dev.skyglass.inventory.MenuNumbers.roman(s);
	}

	// ------------------------------------------------------------------------------------------------ books: the second corner

	private static final int PINK = 0xFFFF7AE8, PLAIN = 0xFFE8ECF4;
	/** Per book: {data, short name or null, colour}. */
	private static final java.util.Map<ItemStack, Object[]> BOOKS = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

	/**
	 * An enchanted book with one enchantment (1.58): its short name small in the top left corner ("Sha" for Sharpness, "FSt" for First
	 * Strike), an ultimate enchantment in pink with a star - next to the level in the other corner. Worked out once per book.
	 */
	private static void bookShort(GuiGraphicsExtractor g, ItemStack s, int x, int y) {
		Object dataRef = s.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
		if (dataRef == null) return;
		Object[] c = BOOKS.get(s);
		if (c == null || c[0] != dataRef) {
			String text = null;
			int col = PLAIN;
			CompoundTag t = SbKey.data(s);
			CompoundTag ench = t == null ? null : t.getCompoundOrEmpty("enchantments");
			if (ench != null && ench.keySet().size() == 1) {
				String key = ench.keySet().iterator().next();
				dev.skyglass.data.Enchants.Ench e = dev.skyglass.data.Enchants.byNbt(key);
				boolean ultimate = e != null ? e.kind() == dev.skyglass.data.Enchants.Kind.ULTIMATE : key.startsWith("ultimate_");
				text = shortName(e != null ? e.name() : key.replace('_', ' '));
				if (text != null && ultimate) {
					text = "★" + text;
					col = PINK;
				}
			}
			c = new Object[] {dataRef, text, col};
			BOOKS.put(s, c);
		}
		if (c[1] == null) return;
		g.pose().pushMatrix();
		g.pose().translate(x + 1, y + 1);
		g.pose().scale(0.6f, 0.6f);
		g.text(Minecraft.getInstance().font, (String) c[1], 0, 0, (Integer) c[2], true);
		g.pose().popMatrix();
	}

	/** "Sharpness" -> "Sha", "First Strike" -> "FSt", "Ultimate Wise" -> "Wis"; null for a name without letters. */
	static String shortName(String name) {
		String n = name.strip();
		if (n.regionMatches(true, 0, "ultimate ", 0, 9)) n = n.substring(9).strip();
		String[] words = n.split("\\s+");
		String first = words[0], last = words[words.length - 1];
		if (first.isEmpty()) return null;
		String out = words.length == 1 ? first.substring(0, Math.min(3, first.length())) : first.substring(0, 1) + last.substring(0, Math.min(2, last.length()));
		return Character.toUpperCase(out.charAt(0)) + (words.length == 1 ? out.substring(1).toLowerCase(java.util.Locale.ROOT)
				: Character.toUpperCase(out.charAt(1)) + out.substring(2).toLowerCase(java.util.Locale.ROOT));
	}

	/** Draws the label of a slot at (x, y) - the slot's top-left corner, in the current pose. */
	public static void draw(GuiGraphicsExtractor g, ItemStack s, Screen screen, int x, int y) {
		if (GlassConfig.get().slotText) {
			if (GlassConfig.get().bookShort && s.is(Items.ENCHANTED_BOOK)) {
				bookShort(g, s, x, y);
			}

			Object[] e = entry(s, screen);
			if (e != null && e[3] != null) {
				drawLabel(g, (String)e[3], (Integer)e[5], x, y);
			}
		}
	}

	private static String smart(ItemStack s) {
		MenuNumbers.Label l = SmartMenus.number(s);
		if (l == null) {
			return labelNow(s, false);
		} else {
			color = l.color();
			return l.text();
		}
	}

	public static void drawLabel(GuiGraphicsExtractor g, String l, int color, int x, int y) {
		if (DebugLog.on) {
			DebugLog.hit("slot.SlotText.draw");
		}

		Font font = Minecraft.getInstance().font;
		float sc = l.length() > 2 ? 0.75F : 1.0F;
		g.pose().pushMatrix();
		g.pose().translate(x + 17 - font.width(l) * sc, y + 17 - 8.0F * sc);
		g.pose().scale(sc, sc);
		g.text(font, l, 0, 0, color, true);
		g.pose().popMatrix();
	}
}
