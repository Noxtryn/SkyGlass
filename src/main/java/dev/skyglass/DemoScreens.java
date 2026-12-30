package dev.skyglass;

import dev.skyglass.data.PageData;
import dev.skyglass.data.PageStore;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Fake client-side SkyBlock menus so the overlays can be previewed without joining Hypixel
 * ({@code /skyglass demo storage|wardrobe|loadouts|equipment}). Nothing is sent to the server and nothing is cached.
 */
public final class DemoScreens {
	public static final int DEMO_ID = 120;
	private static final int[] equippedSlot = {1};
	private static final int[] selectedLoadout = {3};
	private static final int[] equippedEqSet = {2};
	private static boolean active;

	private DemoScreens() {
	}

	public static boolean isDemo(ChestMenu menu) {
		return menu.containerId == DEMO_ID;
	}

	public static void tick(Minecraft mc) {
		if (!active) return;
		Screen s = mc.gui.screen();
		if (!(s instanceof ContainerScreen cs) || !isDemo(cs.getMenu())) {
			active = false;
			PageStore.get().exitDemo();
		}
	}

	// ---------------------------------------------------------------------------------------------- entry points --

	public static boolean open(String kind) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return false;
		PageStore store = PageStore.get();
		if (!active) {
			store.enterDemo();
			active = true;
			seedStorage(store);
			seedSets(store);
		}
		switch (kind) {
			case "storage", "ender" -> show("Ender Chest (1/9)", storagePage(1));
			case "wardrobe" -> show("Wardrobe (1/3)", wardrobePage(1));
			case "loadouts" -> show("(1/3) Loadouts", loadoutPage(1));
			case "eqsets" -> show("(1/3) Equipment Sets", equipmentSetsPage(1));
			case "equipment" -> show("Your Equipment and Stats", equipmentPage());
			case "sack" -> show("Mining Sack", sackPage());
			case "minion" -> show("Cobblestone Minion V", minionPage());
			case "bag" -> show("Accessory Bag (1/2)", bagPage(1));
			case "pets" -> show("Pets", petsPage());
			case "settings" -> mc.gui.setScreen(new dev.skyglass.settings.SettingsScreen(null));
			case "chat" -> {
				chatBacklog();
				mc.gui.setScreen(new net.minecraft.client.gui.screens.ChatScreen("", false));
			}
			default -> {
				active = false;
				store.exitDemo();
				return false;
			}
		}
		return true;
	}

	// ---------------------------------------------------------------------------------------------- chat demo ----

	private static MutableComponent rank(String level, String rank, ChatFormatting rankColor, String name) {
		MutableComponent c = Component.empty();
		if (level != null) c.append(Component.literal("[" + level + "] ").withStyle(ChatFormatting.RED));
		if (rank != null) c.append(Component.literal("[" + rank + "] ").withStyle(rankColor));
		return c.append(Component.literal(name).withStyle(rank == null ? ChatFormatting.GRAY : rankColor));
	}

	/** Adds one fake line the way Hypixel writes it: kind = public, party, guild or system. */
	public static void chatMessage(String kind) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		MutableComponent line = switch (kind) {
			case "party" -> Component.literal("Party > ").withStyle(ChatFormatting.BLUE).append(rank(null, "MVP+", ChatFormatting.AQUA, "Steve"))
					.append(Component.literal(": ready when you are").withStyle(ChatFormatting.WHITE));
			case "guild" -> Component.literal("Guild > ").withStyle(ChatFormatting.DARK_GREEN).append(rank(null, "VIP", ChatFormatting.GREEN, "Alex"))
					.append(Component.literal(" [Mod]: gg on the raid").withStyle(ChatFormatting.WHITE));
			case "public" -> rank("301", "MVP+", ChatFormatting.AQUA, "Notch").append(Component.literal(": anyone selling a hyperion?").withStyle(ChatFormatting.WHITE));
			default -> Component.literal("+12 Mining XP (3,402/5,000)").withStyle(ChatFormatting.DARK_AQUA);
		};
		mc.gui.hud.getChat().addServerSystemMessage(line);
	}

	/** A believable chat history for previewing the glass chat. */
	private static void chatBacklog() {
		String[] kinds = {"system", "public", "party", "guild", "system", "public", "public", "party", "system", "guild", "party", "public", "system",
				"party", "guild", "public"};
		for (String k : kinds) chatMessage(k);
		Minecraft.getInstance().gui.hud.getChat().addServerSystemMessage(
				Component.literal("[NPC] Jerry: A very long line of dialogue that has to wrap onto a second line so the glass chat shows how wrapped messages look next to short ones.")
						.withStyle(ChatFormatting.YELLOW));
	}

	public static void onCommand(String command) {
		String[] p = command.trim().split("\\s+");
		if (p.length == 2 && p[0].equals("enderchest")) show("Ender Chest (" + p[1] + "/9)", storagePage(Integer.parseInt(p[1])));
		else if (p.length == 2 && p[0].equals("backpack")) show("Large Backpack (Slot #" + p[1] + ")", storagePage(10 + Integer.parseInt(p[1])));
	}

	/** A click on a demo menu: page arrows flip pages, the status items equip a set, right click just says "edit". */
	public static void onClick(ChestMenu menu, int slot, int button, String title) {
		ItemStack s = slot < menu.slots.size() ? menu.getSlot(slot).getItem() : ItemStack.EMPTY;
		String name = s.getHoverName().getString().toLowerCase();
		Minecraft mc = Minecraft.getInstance();
		boolean wardrobe = title.startsWith("Wardrobe");
		boolean eqsets = title.endsWith("Equipment Sets");
		boolean loadouts = title.endsWith("Loadouts");
		int page = 1;
		java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\((\\d+)/(\\d+)\\)").matcher(title);
		if (m.find()) page = Integer.parseInt(m.group(1));
		if (title.startsWith("Accessory Bag") && (name.contains("next page") || name.contains("previous page"))) {
			int to = page + (name.contains("next page") ? 1 : -1);
			show("Accessory Bag (" + to + "/2)", bagPage(to));
			return;
		}
		if ((wardrobe || eqsets || loadouts) && (name.contains("next page") || name.contains("previous page"))) {
			int to = page + (name.contains("next page") ? 1 : -1);
			if (wardrobe) show("Wardrobe (" + to + "/3)", wardrobePage(to));
			else if (eqsets) show("(" + to + "/3) Equipment Sets", equipmentSetsPage(to));
			else show("(" + to + "/3) Loadouts", loadoutPage(to));
			return;
		}
		if (button == 1) {
			if (mc.player != null && !name.isBlank()) mc.player.sendSystemMessage(Component.literal("[SkyGlass demo] edit: " + s.getHoverName().getString()));
			return;
		}
		if (wardrobe && name.startsWith("slot ") && name.contains("ready")) {
			equippedSlot[0] = (page - 1) * 9 + (slot - 36) + 1;
			show(title, wardrobePage(page));
		} else if (eqsets && name.startsWith("slot ") && name.contains("ready")) {
			equippedEqSet[0] = (page - 1) * 9 + (slot - 36) + 1;
			show(title, equipmentSetsPage(page));
		} else if (loadouts && loadoutNumber(page, slot) > 0 && name.endsWith("loadout") && !name.startsWith("empty") && loadoutNumber(page, slot) != selectedLoadout[0]) {
			selectedLoadout[0] = loadoutNumber(page, slot);
			show(title, loadoutPage(page));
		}
	}

	// ---------------------------------------------------------------------------------------------- screens -------

	private static void show(String title, ItemStack[] content) {
		Minecraft mc = Minecraft.getInstance();
		SimpleContainer c = new SimpleContainer(54);
		for (int i = 0; i < 54; i++) c.setItem(i, content[i]);
		ChestMenu menu = ChestMenu.sixRows(DEMO_ID, mc.player.getInventory(), c);
		mc.gui.setScreen(new ContainerScreen(menu, mc.player.getInventory(), Component.literal(title)));
	}

	// ---------------------------------------------------------------------------------------------- items ---------

	private static ItemStack item(Item item, String name, ChatFormatting color, int count, String... lore) {
		ItemStack s = new ItemStack(item, count);
		MutableComponent n = Component.literal(name).withStyle(color).withStyle(st -> st.withItalic(false));
		s.set(DataComponents.CUSTOM_NAME, n);
		if (lore.length > 0) {
			List<Component> l = new ArrayList<>();
			for (String t : lore) l.add(Component.literal(t).withStyle(ChatFormatting.GRAY).withStyle(st -> st.withItalic(false)));
			s.set(DataComponents.LORE, new ItemLore(l));
		}
		return s;
	}

	private static final String[] RARITY_NAME = {"COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC"};

	/** Like {@link #item} but ends the lore with the SkyBlock rarity line that matches the name colour. */
	private static ItemStack rarityItem(Item item, String name, ChatFormatting color, int count, String... lore) {
		int idx = 0;
		for (int i = 0; i < RARITY.length; i++) if (RARITY[i] == color) idx = i;
		String[] all = new String[lore.length + 2];
		System.arraycopy(lore, 0, all, 0, lore.length);
		all[lore.length] = "";
		all[lore.length + 1] = RARITY_NAME[idx];
		return item(item, name, color, count, all);
	}

	/** A sack as Hypixel shows it: each item with its "Stored: n/max" line. */
	private static ItemStack[] sackPage() {
		ItemStack[] a = blank();
		Object[][] items = {{Items.PRISMARINE_CRYSTALS, "Mithril", "48,213"}, {Items.IRON_INGOT, "Iron Ingot", "12,410"}, {Items.GOLD_INGOT, "Gold Ingot", "9,870"},
				{Items.DIAMOND, "Diamond", "3,215"}, {Items.EMERALD, "Emerald", "1,204"}, {Items.REDSTONE, "Redstone", "38,900"},
				{Items.LAPIS_LAZULI, "Lapis Lazuli", "22,015"}, {Items.COAL, "Coal", "17,330"}, {Items.COBBLESTONE, "Cobblestone", "40,320"},
				{Items.QUARTZ, "Nether Quartz", "6,700"}, {Items.GLOWSTONE_DUST, "Glowstone Dust", "2,150"}, {Items.FLINT, "Flint", "880"},
				{Items.SNOW_BLOCK, "Glacite", "15,600"}, {Items.SAND, "Sand", "4,400"}, {Items.END_STONE, "End Stone", "21,000"},
				{Items.OBSIDIAN, "Obsidian", "1,950"}};
		for (int i = 0; i < items.length; i++)
			a[10 + (i / 7) * 9 + i % 7] = item((Item) items[i][0], (String) items[i][1], ChatFormatting.GREEN, 1, "Stored: " + items[i][2] + "/40,320", "", "Click to pick up!");
		navRow(a, false, false);
		return a;
	}

	/** A minion's menu as Hypixel shows it (the minion in the middle, glass around it). */
	private static ItemStack[] minionPage() {
		ItemStack[] a = blank();
		for (int i = 0; i < 54; i++) a[i] = filler();
		a[4] = item(Items.COBBLESTONE, "Cobblestone Minion V", ChatFormatting.BLUE, 1, "Time Between Actions: 12s", "Max Storage: 192");
		for (int r = 2; r <= 4; r++) for (int c = 3; c <= 7; c++) a[r * 9 + c] = ItemStack.EMPTY;
		a[21] = item(Items.COBBLESTONE, "Cobblestone", ChatFormatting.WHITE, 64);
		a[48] = item(Items.CHEST, "Collect All", ChatFormatting.GREEN, 1);
		a[53] = item(Items.BEDROCK, "Pickup Minion", ChatFormatting.RED, 1);
		return a;
	}

	/** Name and lore onto a stack (like {@link #item}, for stacks that already have their look). */
	private static ItemStack dress(ItemStack s, String name, ChatFormatting color, String... lore) {
		s.set(DataComponents.CUSTOM_NAME, Component.literal(name).withStyle(color).withStyle(st -> st.withItalic(false)));
		List<Component> l = new ArrayList<>();
		for (String t : lore) l.add(Component.literal(t).withStyle(ChatFormatting.GRAY).withStyle(st -> st.withItalic(false)));
		s.set(DataComponents.LORE, new ItemLore(l));
		return s;
	}

	/** The SkyBlock id (and more) in the item's custom data, as Hypixel sends it. */
	private static ItemStack sb(ItemStack s, String id, java.util.function.Consumer<net.minecraft.nbt.CompoundTag> more) {
		net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
		t.putString("id", id);
		if (more != null) more.accept(t);
		s.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(t));
		return s;
	}

	/** An accessory as it lies in the bag: its picture, name, the rarity line ("a MYTHIC ACCESSORY a" when recombobulated). */
	private static ItemStack accessory(String id, String name, int rarity, boolean recomb) {
		ItemStack look = dev.skyglass.data.Icons.of(id);
		ItemStack s = look != null ? look.copyWithCount(1) : new ItemStack(Items.PLAYER_HEAD);
		int shown = Math.min(RARITY.length - 1, rarity + (recomb ? 1 : 0));
		String line = recomb ? "a " + RARITY_NAME[shown] + " ACCESSORY a" : RARITY_NAME[shown] + " ACCESSORY";
		return sb(dress(s, name, RARITY[shown], "Demo accessory", "", line), id, t -> {
			if (recomb) t.putInt("rarity_upgrades", 1);
		});
	}

	/** The Accessory Bag: page 1 with a duplicate family (Speed), the Hegemony Artifact and a recombobulated relic; page 2 a few more. */
	private static ItemStack[] bagPage(int page) {
		ItemStack[] a = blank();
		Object[][] p1 = {{"WOLF_TALISMAN", "Wolf Talisman", 1, false}, {"SPEED_RING", "Speed Ring", 1, false}, {"SPEED_TALISMAN", "Speed Talisman", 0, false},
				{"HEGEMONY_ARTIFACT", "Hegemony Artifact", 4, false}, {"CANDY_RELIC", "Candy Relic", 4, true}, {"POTATO_TALISMAN", "Potato Talisman", 0, false},
				{"BAT_RING", "Bat Ring", 3, false}, {"TITANIUM_TALISMAN", "Titanium Talisman", 1, false}, {"CAMPFIRE_TALISMAN_13", "Campfire Cultist Badge XIII", 3, false},
				{"PESTHUNTER_RING", "Pesthunter Ring", 2, false}, {"ODGERS_GOLD_TOOTH", "Odger's Gold Tooth", 2, false},
				{"PERSONAL_COMPACTOR_5000", "Personal Compactor 5000", 2, false}};
		Object[][] p2 = {{"BINGO_TALISMAN", "Bingo Talisman", 0, false}, {"JERRY_TALISMAN_BLUE", "Blue Jerry Talisman", 2, false},
				{"KUUDRA_FOLLOWER_ARTIFACT", "Kuudra Follower Artifact", 3, false}};
		Object[][] items = page == 1 ? p1 : p2;
		for (int i = 0; i < items.length; i++) a[i] = accessory((String) items[i][0], (String) items[i][1], (Integer) items[i][2], (Boolean) items[i][3]);
		navRow(a, page > 1, page < 2);
		return a;
	}

	/** A pet as Hypixel sends it: "[Lvl 85] Ender Dragon", its petInfo (unless {@code exp} < 0) and the progress lines. */
	private static ItemStack pet(String type, String name, int level, int rarity, double exp, String... progress) {
		ItemStack look = dev.skyglass.data.Icons.pet(name, RARITY_NAME[rarity]);
		ItemStack s = look != null ? look.copyWithCount(1) : new ItemStack(Items.PLAYER_HEAD);
		String[] lore = new String[progress.length + 3];
		lore[0] = "Demo pet";
		System.arraycopy(progress, 0, lore, 1, progress.length);
		lore[progress.length + 1] = "";
		lore[progress.length + 2] = RARITY_NAME[rarity];
		dress(s, "[Lvl " + level + "] " + name, RARITY[rarity], lore);
		if (exp < 0) return s; // like a pet in a menu that comes without its data
		String info = String.format(java.util.Locale.ROOT, "{\"type\":\"%s\",\"active\":false,\"exp\":%.1f,\"tier\":\"%s\",\"hideInfo\":false}", type, exp, RARITY_NAME[rarity]);
		return sb(s, "PET", t -> t.putString("petInfo", info));
	}

	/** The Pets menu: a pet on its way, a Golden Dragon past 100, one at its last level, one without data. */
	private static ItemStack[] petsPage() {
		ItemStack[] a = blank();
		for (int i = 0; i < 54; i++) a[i] = filler();
		a[10] = pet("ENDER_DRAGON", "Ender Dragon", 85, 4, 8_177_730, "Progress to Level 86: 24.5%", "--------- 150,000/611.7k");
		a[11] = pet("GOLDEN_DRAGON", "Golden Dragon", 100, 4, 26_353_230, "Progress to Level 101: 53.0%", "--------- 1,000,000/1.9M");
		a[12] = pet("BLUE_WHALE", "Blue Whale", 100, 4, 25_853_230, "MAX LEVEL");
		a[13] = pet("RABBIT", "Rabbit", 42, 3, -1, "Progress to Level 43: 50.0%", "--------- 9,750/19.5k");
		a[14] = pet("BEE", "Bee", 1, 0, 40, "Progress to Level 2: 40.0%", "--------- 40/100");
		navRow(a, false, false);
		return a;
	}

	private static ItemStack filler() {
		return item(Items.STAINED_GLASS_PANE.black(), " ", ChatFormatting.BLACK, 1);
	}

	private static ItemStack[] blank() {
		ItemStack[] a = new ItemStack[54];
		for (int i = 0; i < 54; i++) a[i] = ItemStack.EMPTY;
		return a;
	}

	private static void navRow(ItemStack[] a, boolean prev, boolean next) {
		for (int i = 45; i < 54; i++) a[i] = filler();
		if (prev) a[45] = item(Items.ARROW, "Previous Page", ChatFormatting.GREEN, 1);
		if (next) a[53] = item(Items.ARROW, "Next Page", ChatFormatting.GREEN, 1);
		a[49] = item(Items.BARRIER, "Close", ChatFormatting.RED, 1);
	}

	/** Hypixel style storage menu: the button row sits on top, everything below it is storage. */
	private static void topNavRow(ItemStack[] a, boolean prev, boolean next) {
		for (int i = 0; i < 9; i++) a[i] = filler();
		a[0] = item(Items.BARRIER, "Close", ChatFormatting.RED, 1);
		a[1] = item(Items.ARROW, "Go Back", ChatFormatting.GREEN, 1);
		if (prev) a[7] = item(Items.ARROW, "Previous Page", ChatFormatting.GREEN, 1);
		if (next) a[8] = item(Items.ARROW, "Next Page", ChatFormatting.GREEN, 1);
		a[5] = item(Items.STAINED_GLASS_PANE.lime(), "Ender Chest Page 6", ChatFormatting.GREEN, 1);
		a[6] = item(Items.STAINED_GLASS_PANE.yellow(), "Ender Chest Page 7", ChatFormatting.YELLOW, 1);
	}

	private static final Item[] LOOT = {Items.DIAMOND, Items.EMERALD, Items.GOLD_INGOT, Items.IRON_INGOT, Items.COAL, Items.REDSTONE, Items.LAPIS_LAZULI,
			Items.OBSIDIAN, Items.ENDER_PEARL, Items.BLAZE_ROD, Items.NETHER_STAR, Items.COBBLESTONE, Items.OAK_LOG, Items.WHEAT, Items.CARROT,
			Items.POTATO, Items.SUGAR_CANE, Items.PUMPKIN, Items.MELON_SLICE, Items.BONE, Items.STRING, Items.GUNPOWDER, Items.DIAMOND_PICKAXE,
			Items.DIAMOND_SWORD, Items.BOW, Items.FISHING_ROD, Items.ENCHANTED_BOOK, Items.EXPERIENCE_BOTTLE, Items.GOLDEN_APPLE};
	private static final ChatFormatting[] RARITY = {ChatFormatting.WHITE, ChatFormatting.GREEN, ChatFormatting.BLUE, ChatFormatting.DARK_PURPLE, ChatFormatting.GOLD, ChatFormatting.LIGHT_PURPLE};
	private static final String[] NAMES = {"Enchanted Diamond", "Hyper Catalyst", "Jungle Pickaxe", "Rod of Legends", "Superior Fragment", "Wither Blade", "Farming Tools", "Mithril Ore", "Titanium", "Bonzo's Mask"};

	private static ItemStack[] storagePage(int seed) {
		Random r = new Random(seed * 7919L);
		ItemStack[] a = blank();
		int fill = 14 + r.nextInt(26);
		for (int i = 0; i < fill; i++) {
			int slot = 9 + r.nextInt(45);
			Item it = LOOT[r.nextInt(LOOT.length)];
			ChatFormatting col = RARITY[r.nextInt(RARITY.length)];
			String n = r.nextInt(3) != 0 ? NAMES[r.nextInt(NAMES.length)] : null;
			a[slot] = n != null
					? rarityItem(it, n, col, 1 + r.nextInt(64), "Demo item #" + (i + 1), "Search me with: " + n.toLowerCase())
					: new ItemStack(it, 1 + r.nextInt(64));
		}
		topNavRow(a, seed > 1, seed < 9);
		return a;
	}

	private static final Item[][] SETS = {
			{Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS},
			{Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS},
			{Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS},
			{Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS},
			{Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS},
			{Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS},
			{Items.TURTLE_HELMET, Items.DIAMOND_CHESTPLATE, Items.IRON_LEGGINGS, Items.GOLDEN_BOOTS},
	};
	private static final String[] SET_NAMES = {"Necron's", "Superior Dragon", "Golden", "Farm Suit", "Mithril", "Tarantula", "Sea Creature"};
	private static final String[] PIECE = {"Helmet", "Chestplate", "Leggings", "Boots"};

	private static ItemStack[] wardrobePage(int page) {
		ItemStack[] a = blank();
		for (int col = 0; col < 9; col++) {
			int number = (page - 1) * 9 + col + 1;
			boolean locked = number > 22;
			boolean empty = number == 8 || number == 13 || number == 20;
			for (int row = 0; row < 4 && !locked && !empty; row++) {
				int set = (number - 1) % SETS.length;
				a[row * 9 + col] = rarityItem(SETS[set][row], SET_NAMES[set] + " " + PIECE[row], RARITY[(set % 4) + 2], 1, "Demo armor piece");
			}
			String state = locked ? "Locked" : empty ? "Empty" : number == equippedSlot[0] ? "Equipped" : "Ready";
			Item dye = locked ? Items.STAINED_GLASS_PANE.red() : number == equippedSlot[0] ? Items.DYE.lime() : Items.DYE.pink();
			a[36 + col] = item(dye, "Slot " + number + ": " + state, locked ? ChatFormatting.RED : ChatFormatting.GREEN, 1, "Armor pieces you have equipped are saved here", "Click to equip!");
		}
		navRow(a, page > 1, page < 3);
		return a;
	}

	/** The real Hypixel layout: 3 columns x 4 rows on the right, 12 loadouts per page. */
	private static final int[] LOADOUT_SLOTS = {14, 15, 16, 23, 24, 25, 32, 33, 34, 41, 42, 43};

	private static int loadoutNumber(int page, int slot) {
		for (int i = 0; i < LOADOUT_SLOTS.length; i++) if (LOADOUT_SLOTS[i] == slot) return (page - 1) * 12 + i + 1;
		return -1;
	}

	private static ItemStack[] loadoutPage(int page) {
		ItemStack[] a = blank();
		String[] n = {"Mining", "Farming", "Combat", "Fishing", "Foraging", "Dungeons", "Slayer", "Rift", "Garden", "Bingo", "Kuudra", "Spooky",
				"Crimson", "Dwarven", "Glacite", "Mythic", "Sea Creature", "Jerry", "Winter", "Hub", "Park", "End", "Dragons", "Ironman", "Ghosts", "Diana"};
		Item[] ic = {Items.DIAMOND_PICKAXE, Items.GOLDEN_HOE, Items.DIAMOND_SWORD, Items.FISHING_ROD, Items.IRON_AXE, Items.WITHER_SKELETON_SKULL,
				Items.ROTTEN_FLESH, Items.ENDER_EYE, Items.WHEAT_SEEDS, Items.PAPER, Items.BLAZE_ROD, Items.PUMPKIN,
				Items.NETHERRACK, Items.IRON_PICKAXE, Items.PACKED_ICE, Items.AMETHYST_SHARD, Items.PRISMARINE_SHARD, Items.SNOWBALL,
				Items.SNOW_BLOCK, Items.OAK_SAPLING, Items.JUNGLE_SAPLING, Items.END_STONE, Items.DRAGON_EGG, Items.IRON_INGOT, Items.GHAST_TEAR, Items.GOLDEN_SHOVEL};
		for (int i = 0; i < 12; i++) {
			int number = (page - 1) * 12 + i + 1;
			boolean sel = number == selectedLoadout[0];
			if (page == 1 && i >= 9 || number > n.length) {
				// not set up yet: greyed out, but still editable
				a[LOADOUT_SLOTS[i]] = item(Items.DYE.gray(), "Empty Loadout", ChatFormatting.GRAY, 1, "This loadout slot is empty.", "", "Right-click to edit");
				continue;
			}
			// the lore names the wardrobe slot / equipment set each loadout uses, plus which extras are saved
			List<String> lore = new ArrayList<>();
			if (number >= 13 && number % 2 == 1) {
				// no slot number in the text: the set is only named by its pieces
				String sn = SET_NAMES[(number - 13) % SETS.length];
				lore.add("Armor: " + sn + " Helmet, " + sn + " Chestplate, " + sn + " Leggings, " + sn + " Boots");
			} else {
				lore.add("Armor: Wardrobe Slot " + number);
			}
			lore.add("Equipment: Set " + ((number - 1) % 6 + 1));
			for (String piece : new String[] {"Necklace", "Cloak", "Belt", "Gloves/Bracelet"}) lore.add(piece + ": " + SET_NAMES[number % SETS.length] + " " + piece);
			lore.add("Pet: Golden Dragon");
			if (number % 2 == 1 || number == 4) lore.add("Heart of the Mountain: Setup " + (number % 3 + 1));
			if (number % 3 != 0) lore.add("Heart of the Forest: Setup " + (number % 2 + 1));
			if (number != 5 && number != 9) lore.add("Power Stone: " + (number % 2 == 0 ? "Bloody" : "Scorching"));
			if (number % 4 != 0) lore.add("Tuning: Template " + (number % 3 + 1));
			lore.add("");
			if (!sel) lore.add("Left-click to equip!");
			lore.add("Right-click to edit");
			a[LOADOUT_SLOTS[i]] = item(ic[number - 1], n[number - 1] + " Loadout", sel ? ChatFormatting.GREEN : ChatFormatting.YELLOW, 1, lore.toArray(new String[0]));
		}
		// the left side of the menu: what you wear and what else a loadout changes (Hypixel's places, 12.2026) - it must never turn into cards
		a[9] = item(Items.OAK_SAPLING, "Heart of the Forest Slot", ChatFormatting.GREEN, 1, "Current: Setup 1", "", "Click to view!");
		a[18] = item(Items.IRON_PICKAXE, "Heart of the Mountain Slot", ChatFormatting.GREEN, 1, "Current: Setup 2", "", "Click to view!");
		a[27] = item(Items.AMETHYST_SHARD, "Power Stone", ChatFormatting.GREEN, 1, "Current: Bloody", "", "Click to view!");
		a[36] = item(Items.COMPARATOR, "Stats Tuning", ChatFormatting.GREEN, 1, "Current: Template 1", "", "Click to view!");
		Item[] worn = {Items.AMETHYST_SHARD, Items.LEATHER, Items.LEAD, Items.SHEARS}, armor = {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS};
		String[] what = {"Necklace", "Cloak", "Belt", "Gloves"}, piece = {"Helmet", "Chestplate", "Leggings", "Boots"};
		for (int r = 0; r < 4; r++) {
			a[10 + 9 * r] = rarityItem(worn[r], "Demo " + what[r], ChatFormatting.DARK_PURPLE, 1, "Defense: +25");
			a[11 + 9 * r] = rarityItem(armor[r], "Demo " + piece[r], r == 0 ? ChatFormatting.GOLD : ChatFormatting.LIGHT_PURPLE, 1, "Defense: +120");
		}
		a[21] = rarityItem(Items.BONE, "[Lvl 100] Golden Dragon", ChatFormatting.GOLD, 1, "Combat Pet");
		if (page > 1) a[17] = item(Items.ARROW, "Previous Page", ChatFormatting.GREEN, 1);
		if (page < 3) a[44] = item(Items.ARROW, "Next Page", ChatFormatting.GREEN, 1);
		a[49] = item(Items.BARRIER, "Close", ChatFormatting.RED, 1);
		return a;
	}

	private static final Item[] NECKLACES = {Items.AMETHYST_SHARD, Items.EMERALD, Items.DIAMOND, Items.GOLD_NUGGET, Items.PRISMARINE_SHARD, Items.QUARTZ};
	private static final Item[] CLOAKS = {Items.LEATHER, Items.PHANTOM_MEMBRANE, Items.FEATHER, Items.RABBIT_HIDE, Items.STRING, Items.PAPER};
	private static final Item[] BELTS = {Items.LEAD, Items.STRING, Items.IRON_NUGGET, Items.COPPER_INGOT, Items.NETHERITE_SCRAP, Items.BRICK};
	private static final Item[] GLOVES = {Items.SHEARS, Items.BONE, Items.SLIME_BALL, Items.FLINT, Items.CLAY_BALL, Items.GLOW_INK_SAC};

	private static ItemStack[] equipmentSetsPage(int page) {
		ItemStack[] a = blank();
		Item[][] kinds = {NECKLACES, CLOAKS, BELTS, GLOVES};
		String[] names = {"Necklace", "Cloak", "Belt", "Gloves"};
		for (int col = 0; col < 9; col++) {
			int number = (page - 1) * 9 + col + 1;
			boolean locked = number > 20;
			for (int row = 0; row < 4 && !locked; row++) {
				a[row * 9 + col] = rarityItem(kinds[row][(number - 1) % 6], names[row] + " " + number, RARITY[(number % 4) + 2], 1, "Demo equipment piece");
			}
			String state = locked ? "Locked" : number == equippedEqSet[0] ? "Equipped" : "Ready";
			Item dye = locked ? Items.STAINED_GLASS_PANE.red() : number == equippedEqSet[0] ? Items.DYE.lime() : Items.DYE.pink();
			a[36 + col] = item(dye, "Slot " + number + ": " + state, locked ? ChatFormatting.RED : ChatFormatting.GREEN, 1, "Armor pieces you have equipped are saved here", "Click to equip!");
		}
		navRow(a, page > 1, page < 3);
		return a;
	}

	private static ItemStack[] equipmentPage() {
		ItemStack[] a = blank();
		a[10] = rarityItem(Items.AMETHYST_SHARD, "Zombie Talisman Necklace", ChatFormatting.DARK_PURPLE, 1, "+12 Strength");
		a[19] = rarityItem(Items.LEATHER, "Wither Cloak", ChatFormatting.GOLD, 1, "Creates a shield");
		a[28] = rarityItem(Items.LEAD, "Implosion Belt", ChatFormatting.BLUE, 1, "+25 Defense");
		a[37] = ItemStack.EMPTY;
		a[24] = item(Items.BOOK, "Equipment Stats", ChatFormatting.GREEN, 1, "Strength: +37", "Defense: +25");
		navRow(a, false, false);
		return a;
	}

	// ---------------------------------------------------------------------------------------------- store seeding --

	private static void seedStorage(PageStore store) {
		for (int n = 2; n <= 9; n++) {
			if (n == 8 || n == 9) continue;
			put(store, "ec:" + n, "Ender Chest (" + n + "/9)", n, 9, storagePage(n));
		}
		for (int n = 1; n <= 5; n++) {
			put(store, "bp:" + n, "Large Backpack (Slot #" + n + ")", n, 18, storagePage(10 + n));
		}
	}

	private static void seedSets(PageStore store) {
		// wardrobe page 3 stays unseeded, so the "not loaded yet" ghost row can be seen
		put(store, "wardrobe:1", "Wardrobe (1/3)", 1, 3, wardrobePage(1));
		put(store, "wardrobe:2", "Wardrobe (2/3)", 2, 3, wardrobePage(2));
		for (int p = 1; p <= 3; p++) put(store, "eqsets:" + p, "(" + p + "/3) Equipment Sets", p, 3, equipmentSetsPage(p));
		put(store, "loadout:2", "(2/3) Loadouts", 2, 3, loadoutPage(2)); // page 3 was never open
	}

	private static void put(PageStore store, String key, String title, int page, int pages, ItemStack[] content) {
		PageData d = store.getOrCreate(key, 6);
		d.update(content, title, page, pages, 6);
		d.time = System.currentTimeMillis() - 1000L * 60 * (page * 7);
	}
}
