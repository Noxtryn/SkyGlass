package dev.skyglass.inventory;
import dev.skyglass.data.Icons;
import dev.skyglass.data.PetXp;
import dev.skyglass.debug.DebugLog;
import dev.skyglass.foraging.HuntrapGuard;
import dev.skyglass.garden.FarmIcons;
import dev.skyglass.garden.Visitors;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.ItemPictures;
import dev.skyglass.util.Rx;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Small marks over item slots (1.53), drawn after the item:
 * <ul>
 * <li><b>Fuel bar</b> - a drill's "Fuel: 2,946/3,000" as a thin bar at the bottom of its slot, like Minecraft's durability (hotbar too).</li>
 * <li><b>Anvil</b> - in SkyBlock's anvil, enchanted books in your inventory that combine (same enchantment, same level) get a green frame.</li>
 * <li><b>Menu search</b> - see {@link MenuSearch}.</li>
 * <li><b>Sacks</b> (5.2) - an item that is full in the open sack gets a red frame: nothing more of it goes in.</li>
 * <li><b>SkyBlock XP guide</b> (6.12.2026) - an open task that shows no percent gets a gold frame.</li>
 * <li><b>Configure Plots</b> (6.12.2026, phase 2) - a plot with pests gets a red frame.</li>
 * <li><b>Attributes</b> (6.12.2026, phase 4) - an attribute switched off red, a shard ready to syphon green (Hunting Box).</li>
 * <li><b>Tab widgets</b> (6.12.2026) - see {@link WidgetMenu}.</li>
 * </ul>
 * Everything is worked out once per item (or once per menu state), not every frame.
 */
public final class SlotMarks {
	private SlotMarks() {
	}

	private static final Pattern FUEL = Pattern.compile("^Fuel: ([\\d,]+)/([\\d,.]+)([kK]?)");
	/** A stack's fuel share, or -1 when it has no fuel line. */
	private static final Map<ItemStack, Float> FUEL_CACHE = new WeakHashMap<>();

	/** Over a menu slot: the menu search, the anvil frame, the fuel bar. */
	public static void paint(GuiGraphicsExtractor g, Screen s, Slot slot) {
		MenuSearch.dim(g, s, slot);
		if (slot.hasItem()) {
			anvil(g, s, slot);
			commissionDone(g, s, slot);
			sackFull(g, s, slot);
			HuntrapGuard.paint(g, s, slot);
			Visitors.paint(g, s, slot);
			openTask(g, slot);
			plotPests(g, s, slot);
			attributeMarks(g, s, slot);
			WidgetMenu.paint(g, s, slot);
			activePet(g, s, slot);
			SmartMenus.paint(g, s, slot);
			NewYearCakes.paint(g, s, slot);
			fuel(g, slot.getItem(), slot.x, slot.y);
			charges(g, slot.getItem(), slot.x, slot.y);
			FarmIcons.onTool(g, slot.getItem(), slot.x, slot.y);
		}
	}

	// ------------------------------------------------------------------------------------------------ commissions

	/** In the Commissions menu (1.56.0): a finished commission gets a green frame - claim it. Worked out once per item. */
	private static final Map<ItemStack, Boolean> DONE_CACHE = new WeakHashMap<>();
	private static Screen commScreen;
	private static boolean commMenu;

	private static void commissionDone(GuiGraphicsExtractor g, Screen s, Slot slot) {
		if (!GlassConfig.get().commMenuDone || slot.container instanceof net.minecraft.world.entity.player.Inventory) return;
		if (s != commScreen) { // asked once per screen (this runs for every slot in every frame)
			commScreen = s;
			commMenu = s.getTitle().getString().toLowerCase(java.util.Locale.ROOT).contains("commissions");
		}
		if (!commMenu) return;
		ItemStack st = slot.getItem();
		Boolean done = DONE_CACHE.get(st);
		if (done == null) {
			done = false;
			for (String l : ItemUtil.lore(st)) {
				String t = l.strip();
				if (t.equals("COMPLETED") || t.startsWith("Click to claim")) {
					done = true;
					break;
				}
			}
			DONE_CACHE.put(st, done);
		}
		if (!done) return;
		int c = 0xFF6BE68A;
		g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0x506BE68A);
		g.fill(slot.x - 1, slot.y - 1, slot.x + 17, slot.y, c);
		g.fill(slot.x - 1, slot.y + 16, slot.x + 17, slot.y + 17, c);
		g.fill(slot.x - 1, slot.y, slot.x, slot.y + 16, c);
		g.fill(slot.x + 16, slot.y, slot.x + 17, slot.y + 16, c);
	}

	// ------------------------------------------------------------------------------------------------ sacks

	/** In a sack's menu (5.2): an item that is full ("Stored: 20,160/20.2k") gets a red frame. Worked out once per item. */
	private static final Map<ItemStack, Boolean> FULL_CACHE = new WeakHashMap<>();
	private static Screen sackScreen;
	private static boolean sackMenu;

	private static void sackFull(GuiGraphicsExtractor g, Screen s, Slot slot) {
		if (!GlassConfig.get().sackFullMark || slot.container instanceof net.minecraft.world.entity.player.Inventory) return;
		if (s != sackScreen) { // asked once per screen
			sackScreen = s;
			sackMenu = Rx.noCodes(s.getTitle().getString()).strip().endsWith("Sack");
		}
		if (!sackMenu) return;
		ItemStack st = slot.getItem();
		Boolean full = FULL_CACHE.get(st);
		if (full == null) {
			full = MenuNumbers.full(ItemUtil.lore(st));
			FULL_CACHE.put(st, full);
		}
		if (!full) return;
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("slot.SlotMarks.sackFull");
		frame(g, slot.x - 1, slot.y - 1, 0xFFFF5A4E);
	}

	// ------------------------------------------------------------------------------------------------ the SkyBlock XP guide

	/** 6.12.2026: in the SkyBlock XP guide an open task that shows no percent gets a gold frame (the others carry a percent or a tick). */
	private static final Map<ItemStack, Boolean> OPEN_CACHE = new WeakHashMap<>();

	private static void openTask(GuiGraphicsExtractor g, Slot slot) {
		if (!GlassConfig.get().guideMarks || slot.container instanceof net.minecraft.world.entity.player.Inventory) return;
		ItemStack st = slot.getItem();
		Boolean open = OPEN_CACHE.get(st);
		if (open == null) {
			MenuNumbers.Task t = MenuNumbers.task(Rx.noCodes(ItemUtil.name(st)), ItemUtil.lore(st), false);
			open = t != null && t.open();
			OPEN_CACHE.put(st, open);
		}
		if (open) frame(g, slot.x - 1, slot.y - 1, 0xFFFFD76B);
	}

	// ------------------------------------------------------------------------------------------------ the Garden's plots

	/** 6.12.2026 (docs/PHASES-53.md phase 2): in Configure Plots a plot with pests gets a red frame (its count is drawn by gui/SlotText). */
	private static final Map<ItemStack, Boolean> PEST_CACHE = new WeakHashMap<>();
	private static Screen plotScreen;
	private static boolean plotMenu;

	private static void plotPests(GuiGraphicsExtractor g, Screen s, Slot slot) {
		if (!GlassConfig.get().plotPests || slot.container instanceof net.minecraft.world.entity.player.Inventory) return;
		if (s != plotScreen) { // asked once per screen
			plotScreen = s;
			plotMenu = Rx.noCodes(s.getTitle().getString()).strip().equals("Configure Plots");
		}
		if (!plotMenu) return;
		ItemStack st = slot.getItem();
		Boolean pests = PEST_CACHE.get(st);
		if (pests == null) {
			pests = MenuNumbers.plotPests(ItemUtil.lore(st)) > 0;
			PEST_CACHE.put(st, pests);
		}
		if (pests) frame(g, slot.x - 1, slot.y - 1, 0xFFFF5A4E);
	}

	// ------------------------------------------------------------------------------------------------ attributes and shards

	/**
	 * 6.12.2026 (docs/PHASES-53.md phase 4): in the Attribute Menu an attribute that is switched off gets a red frame; in the Hunting
	 * Box a shard you own enough of for its attribute's next level gets a green one. Worked out once per item: 0 none, 1 red, 2 green.
	 */
	private static final Map<ItemStack, Integer> ATTR_CACHE = new WeakHashMap<>();
	private static final Pattern ATTRIBUTE_MENU = Pattern.compile("^(?:\\(\\d+/\\d+\\) )?Attribute Menu$"),
			HUNTING_BOX = Pattern.compile("^(?:\\(\\d+/\\d+\\) )?Hunting Box$");
	private static Screen attrScreen;
	/** 0: another menu, 1: the Attribute Menu, 2: the Hunting Box. */
	private static int attrMenu;

	private static void attributeMarks(GuiGraphicsExtractor g, Screen s, Slot slot) {
		if (!GlassConfig.get().attributeMarks || slot.container instanceof net.minecraft.world.entity.player.Inventory) return;
		if (s != attrScreen) { // asked once per screen
			attrScreen = s;
			String t = Rx.noCodes(s.getTitle().getString()).strip();
			attrMenu = ATTRIBUTE_MENU.matcher(t).matches() ? 1 : HUNTING_BOX.matcher(t).matches() ? 2 : 0;
		}
		if (attrMenu == 0) return;
		ItemStack st = slot.getItem();
		Integer mark = ATTR_CACHE.get(st);
		if (mark == null) {
			java.util.List<String> lore = ItemUtil.lore(st);
			mark = attrMenu == 1 ? (MenuNumbers.attributeOff(lore) ? 1 : 0) : (MenuNumbers.syphonReady(lore) ? 2 : 0);
			ATTR_CACHE.put(st, mark);
		}
		if (mark == 1) frame(g, slot.x - 1, slot.y - 1, 0xFFFF5A4E);
		else if (mark == 2) frame(g, slot.x - 1, slot.y - 1, 0xFF6BE68A);
	}

	// ------------------------------------------------------------------------------------------------ fillers

	private static final Map<ItemStack, Boolean> BLANK_CACHE = new WeakHashMap<>();

	/** A menu's filler: an item without a name and without text (a glass pane named " "). Its empty tooltip box is left out (1.56.13). */
	public static boolean blank(ItemStack st) {
		Boolean b = BLANK_CACHE.get(st);
		if (b == null) {
			b = st.getHoverName().getString().isBlank() && ItemUtil.lore(st).isEmpty();
			BLANK_CACHE.put(st, b);
		}
		return b;
	}

	// ------------------------------------------------------------------------------------------------ pets

	/**
	 * In the Pets menu: the pet that is out ("Click to despawn!") gets a green frame (1.56.11), and a pet that holds an item shows
	 * that item small in its corner (1.56.13: XP Share, Tier Boost ... seen without hovering). Worked out once per item: {out, held}.
	 */
	private static final Map<ItemStack, Object[]> PET_CACHE = new WeakHashMap<>();
	private static Screen petScreen;
	private static boolean petMenu;

	private static void activePet(GuiGraphicsExtractor g, Screen s, Slot slot) {
		if (!GlassConfig.get().petActiveFrame || slot.container instanceof net.minecraft.world.entity.player.Inventory) return;
		if (s != petScreen) { // asked once per screen
			petScreen = s;
			String title = s.getTitle().getString().strip();
			petMenu = title.equals("Pets") || title.endsWith(") Pets");
		}
		if (!petMenu) return;
		ItemStack st = slot.getItem();
		Object[] pet = PET_CACHE.get(st);
		if (pet == null) {
			boolean out = false;
			for (String l : ItemUtil.lore(st)) {
				if (l.strip().equals("Click to despawn!")) {
					out = true;
					break;
				}
			}
			String held = dev.skyglass.data.PetXp.heldItem(st);
			pet = new Object[] {out, held == null ? null : dev.skyglass.data.Icons.of(held)};
			PET_CACHE.put(st, pet);
		}
		if (pet[1] != null) { // the held item, half size, in the top left corner
			g.pose().pushMatrix();
			g.pose().translate(slot.x - 1, slot.y - 1);
			g.pose().scale(0.5f, 0.5f);
			ItemPictures.item(g, (ItemStack) pet[1], 0, 0);
			g.pose().popMatrix();
		}
		if (!(Boolean) pet[0]) return;
		int c = 0xFF6BE68A, x = slot.x - 1, y = slot.y - 1;
		g.fill(x, y, x + 18, y + 1, c);
		g.fill(x, y + 17, x + 18, y + 18, c);
		g.fill(x, y + 1, x + 1, y + 17, c);
		g.fill(x + 17, y + 1, x + 18, y + 17, c);
	}

	// ------------------------------------------------------------------------------------------------ fuel

	public static void fuel(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
		if (stack.isEmpty() || !GlassConfig.get().fuelBar) return;
		Float f = FUEL_CACHE.get(stack);
		if (f == null) {
			f = -1f;
			for (String l : ItemUtil.lore(stack)) {
				Matcher m = FUEL.matcher(l.strip());
				if (!m.find()) continue;
				double have = Double.parseDouble(m.group(1).replace(",", "")), max = Double.parseDouble(m.group(2).replace(",", "")) * (m.group(3).isEmpty() ? 1 : 1000);
				if (max > 0) f = (float) Math.max(0, Math.min(1, have / max));
				break;
			}
			FUEL_CACHE.put(stack, f);
		}
		if (f < 0) return;
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("slot.SlotMarks.fuel");
		int w = Math.round(13 * f), rgb = f > 0.5f ? 0x6BE68A : f > 0.2f ? 0xFFC94A : 0xFF5A4E;
		g.fill(x + 2, y + 13, x + 15, y + 15, 0xFF000000);
		if (w > 0) g.fill(x + 2, y + 13, x + 2 + w, y + 14, 0xFF000000 | rgb);
	}

	// ------------------------------------------------------------------------------------------------ charges

	/** "Charges: 3/5", "Chisel Charges: 12/20", "Charge: 12,345/50,000" in an item's lore. */
	private static final Pattern CHARGES = Pattern.compile("^(?:[A-Za-z' ]{1,24} )?Charges?: ([\\d,]+)\\s*/\\s*([\\d,]+)");
	/** A stack's share of charges, or -1 when it has no such line. */
	private static final Map<ItemStack, Float> CHARGE_CACHE = new WeakHashMap<>();

	/**
	 * An item's charges as a thin bar at the bottom of its slot, like the fuel bar but in cyan (1.56.10) - in menus and the hotbar, so a
	 * weapon's charges are seen without opening its tooltip. Worked out once per item.
	 */
	public static void charges(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
		if (stack.isEmpty() || !GlassConfig.get().chargeBar) return;
		Float f = CHARGE_CACHE.get(stack);
		if (f == null) {
			f = -1f;
			for (String l : ItemUtil.lore(stack)) {
				Matcher m = CHARGES.matcher(l.strip());
				if (!m.find()) continue;
				double have = Double.parseDouble(m.group(1).replace(",", "")), max = Double.parseDouble(m.group(2).replace(",", ""));
				if (max > 0) f = (float) Math.max(0, Math.min(1, have / max));
				break;
			}
			CHARGE_CACHE.put(stack, f);
		}
		if (f < 0) return;
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("slot.SlotMarks.charges");
		int w = Math.round(13 * f), rgb = f > 0.34f ? 0x55E6FF : f > 0f ? 0xFFC94A : 0xFF5A4E;
		g.fill(x + 2, y + 13, x + 15, y + 15, 0xFF000000);
		if (w > 0) g.fill(x + 2, y + 13, x + 2 + w, y + 14, 0xFF000000 | rgb);
	}

	// ------------------------------------------------------------------------------------------------ anvil

	private static Screen anvilScreen;
	private static boolean anvilMenu;
	private static int anvilState = -1;
	/** Slots with a green frame (books that combine) and with a red one (the same enchantment at another level: the lower one is lost). */
	private static final Set<Integer> PAIRS = new HashSet<>(), WRONG = new HashSet<>();
	/** The anvil's preview of the result: not a book you put in. */
	private static final int ANVIL_RESULT = 13;

	/** A book with exactly one enchantment as {"ENCHANTMENT_SHARPNESS", "5"} (from its cached key), else null. */
	private static String[] book(ItemStack st) {
		SbKey k = SbKey.of(st);
		if (k == null || !"ENCHANTED_BOOK".equals(k.id()) || k.bazaar() == null) return null; // "ENCHANTMENT_SHARPNESS_5"
		int cut = k.bazaar().lastIndexOf('_');
		return cut <= 0 ? null : new String[] {k.bazaar().substring(0, cut), k.bazaar().substring(cut + 1)};
	}

	/**
	 * SkyBlock's anvil. Nothing in it yet: the books in your inventory that combine (same enchantment, same level) are green. A book in
	 * it (1.58): the books that go with it are green, the same enchantment at another level is red - and two such books in the anvil
	 * itself are red too. Worked out once per change of the menu.
	 */
	private static void anvil(GuiGraphicsExtractor g, Screen s, Slot slot) {
		if (!GlassConfig.get().anvilHelper || !(s instanceof ContainerScreen cs)) return;
		if (s != anvilScreen) { // asked once per screen (1.56.29: the title was cleaned with a regular expression for every slot in every frame)
			anvilScreen = s;
			anvilMenu = Rx.noCodes(s.getTitle().getString()).strip().equals("Anvil");
			anvilState = Integer.MIN_VALUE;
			PAIRS.clear();
			WRONG.clear();
		}
		if (!anvilMenu) return;
		int state = cs.getMenu().getStateId();
		if (state != anvilState) {
			anvilState = state;
			PAIRS.clear();
			WRONG.clear();
			Map<String, java.util.List<Integer>> byKey = new HashMap<>();
			java.util.List<Object[]> mine = new java.util.ArrayList<>(), placed = new java.util.ArrayList<>(); // {slot, enchantment, level}
			Minecraft mc = Minecraft.getInstance();
			for (Slot sl : cs.getMenu().slots) {
				if (!sl.hasItem()) continue;
				String[] b = book(sl.getItem());
				if (b == null) continue;
				if (sl.container == mc.player.getInventory()) {
					mine.add(new Object[] {sl.index, b[0], b[1]});
					byKey.computeIfAbsent(b[0] + "_" + b[1], x -> new java.util.ArrayList<>()).add(sl.index);
				} else if (sl.index != ANVIL_RESULT) placed.add(new Object[] {sl.index, b[0], b[1]});
			}
			if (placed.isEmpty()) {
				for (java.util.List<Integer> l : byKey.values()) if (l.size() >= 2) PAIRS.addAll(l);
			} else {
				for (Object[] m : mine) {
					boolean same = false, other = false;
					for (Object[] p : placed) {
						if (!p[1].equals(m[1])) continue;
						if (p[2].equals(m[2])) same = true;
						else other = true;
					}
					if (same) PAIRS.add((Integer) m[0]);
					else if (other) WRONG.add((Integer) m[0]);
				}
				for (Object[] a : placed) for (Object[] b : placed) if (a != b && a[1].equals(b[1]) && !a[2].equals(b[2])) WRONG.add((Integer) a[0]);
			}
		}
		if (PAIRS.contains(slot.index)) frame(g, slot.x - 1, slot.y - 1, 0xFF6BE68A);
		else if (WRONG.contains(slot.index)) frame(g, slot.x - 1, slot.y - 1, 0xFFFF5A4E);
	}

	/** A one pixel frame around an 18 x 18 box, as one element. */
	public static void frame(GuiGraphicsExtractor g, int x, int y, int c) {
		Glass.begin();
		try {
			Glass.rect(g, x, y, x + 18, y + 1, c);
			Glass.rect(g, x, y + 17, x + 18, y + 18, c);
			Glass.rect(g, x, y + 1, x + 1, y + 17, c);
			Glass.rect(g, x + 17, y + 1, x + 18, y + 17, c);
		} finally {
			Glass.end(g);
		}
	}
}
