package dev.skyglass.data;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import dev.skyglass.SkyGlass;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.GZIPInputStream;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ResolvableProfile;

/**
 * Pictures of SkyBlock items and pets, wherever a list shows an item by its id or name. Each id gets its look - the vanilla item it is made
 * of (old 1.8 names and damage values translated), the skin of a head, the enchantment glint, the leather colour - from Hypixel's item list
 * when it is loaded, else from a table that comes with SkyGlass (made from the SkyblockRepo, MIT); pets by name and rarity from the same
 * repo. A picture seen in your inventory comes first.
 * <p>
 * Hypixel draws many items with models of its own resource pack (1.56.10: about 1,350 of them - every gemstone, Plasma, the Galatea
 * items; the item list calls them "PAPER" with an {@code item_model}). Such an item gets that model, so it looks as it does in your
 * inventory. Where the pack is not loaded, it keeps the look it had before (a head with its skin, else the plain item).
 */
public final class Icons {
	private Icons() {
	}

	private record Look(String material, int durability, String skin, boolean glow, int color, String tier, String name, String model) {
	}

	private static final Map<String, Look> LOOKS = new ConcurrentHashMap<>();
	private static final Map<String, String> BY_NAME = new ConcurrentHashMap<>();
	private static final Map<String, Map<String, String>> PETS = new ConcurrentHashMap<>();
	private static final Map<String, ItemStack> BUILT = new ConcurrentHashMap<>();
	private static final List<String> CONTACTS = new ArrayList<>();
	private static volatile boolean loaded;

	private static synchronized void load() {
		if (loaded) return;
		loaded = true;
		try (InputStream raw = Icons.class.getResourceAsStream("/assets/skyglass/data/sbrepo_items.tsv.gz")) {
			if (raw != null) {
				BufferedReader r = new BufferedReader(new InputStreamReader(new GZIPInputStream(raw), StandardCharsets.UTF_8));
				String line;
				while ((line = r.readLine()) != null) {
					String[] p = line.split("\t", -1);
					if (p.length < 8) continue;
					int dur = 0, col = -1;
					try {
						dur = Integer.parseInt(p[2]);
					} catch (NumberFormatException ignored) {
					}
					if (!p[5].isEmpty()) col = rgb(p[5]);
					LOOKS.putIfAbsent(p[0], new Look(p[1], dur, p[3].isEmpty() ? null : "#" + p[3], p[4].equals("1"), col, p[6], p[7], null));
					if (!p[7].isEmpty()) BY_NAME.putIfAbsent(clean(p[7]).toLowerCase(Locale.ROOT), p[0]);
				}
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Item pictures could not be read: {}", e.toString());
		}
		try (InputStream raw = Icons.class.getResourceAsStream("/assets/skyglass/data/sbrepo_pets.tsv")) {
			if (raw != null) {
				BufferedReader r = new BufferedReader(new InputStreamReader(raw, StandardCharsets.UTF_8));
				String line;
				while ((line = r.readLine()) != null) {
					String[] p = line.split("\t");
					if (p.length == 3) PETS.computeIfAbsent(p[0], k -> new HashMap<>()).put(p[1], p[2]);
				}
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Pet pictures could not be read: {}", e.toString());
		}
		try (InputStream raw = Icons.class.getResourceAsStream("/assets/skyglass/data/sbrepo_contacts.txt")) {
			if (raw != null) {
				BufferedReader r = new BufferedReader(new InputStreamReader(raw, StandardCharsets.UTF_8));
				String line;
				while ((line = r.readLine()) != null) if (!line.isBlank()) CONTACTS.add(line.strip());
			}
		} catch (Exception ignored) {
		}
	}

	private static int rgb(String s) {
		try {
			String[] c = s.split(",");
			return (Integer.parseInt(c[0].strip()) << 16) | (Integer.parseInt(c[1].strip()) << 8) | Integer.parseInt(c[2].strip());
		} catch (Exception e) {
			return -1;
		}
	}

	/**
	 * Hypixel's item list (newer than the bundled table) tells what an item looks like. {@code model} is its {@code item_model}, or null:
	 * a model of Hypixel's resource pack ("hypixel_skyblock:item/...") or a vanilla one ("minecraft:honeycomb").
	 */
	public static void learn(String id, String material, int durability, String skinValue, boolean glow, String color, String tier, String name, String model) {
		load();
		Look old = LOOKS.get(id);
		String m = model == null || model.isEmpty() ? null : model;
		// an item with a model of the pack is "PAPER" in the list: where the pack is not loaded, the look it had before is the better picture
		if (m != null && !m.startsWith("minecraft:") && material.equals("PAPER") && old != null && !old.material().isEmpty()) {
			material = old.material();
			durability = old.durability();
		}
		LOOKS.put(id, new Look(material, durability, skinValue == null || skinValue.isEmpty() ? (old == null ? null : old.skin()) : skinValue, glow, color == null ? -1 : rgb(color),
				tier == null ? "" : tier, name == null ? "" : name, m));
		if (name != null && !name.isEmpty()) BY_NAME.put(clean(name).toLowerCase(Locale.ROOT), id);
		BUILT.remove(id);
	}

	/**
	 * A name without colour codes and without the symbol some names begin with: the glyph of Hypixel's font before a gemstone in a
	 * "[Sacks]" line, a symbol before older ones. With it, a name found neither its item nor its price (1.56.10).
	 */
	public static String clean(String name) {
		if (name == null) return "";
		String s = name.indexOf('§') >= 0 ? dev.skyglass.util.Rx.noCodes(name) : name;
		int i = 0;
		while (i < s.length() && (s.charAt(i) <= ' ' || (s.charAt(i) > 0x7F && !Character.isLetterOrDigit(s.charAt(i))))) i++;
		return s.substring(i).strip();
	}

	/** The Abiphone contacts (for /call). */
	public static List<String> contacts() {
		load();
		return CONTACTS;
	}

	/** The id of an item by its name ("Enchanted Diamond" -> ENCHANTED_DIAMOND), or null. */
	public static String idOf(String name) {
		if (name == null) return null;
		load();
		return BY_NAME.get(clean(name).toLowerCase(Locale.ROOT));
	}

	/** The rarity of an item ("LEGENDARY"), or "". */
	public static String tier(String id) {
		load();
		Look l = id == null ? null : LOOKS.get(id);
		return l == null || l.tier() == null ? "" : l.tier();
	}

	/** The picture of an item by its id, or null. */
	public static ItemStack of(String id) {
		if (id == null || id.isEmpty()) return null;
		ItemStack seen = dev.skyglass.track.Tracker.ICONS.get(id);
		if (seen != null) return seen;
		load();
		packCheck();
		ItemStack got = BUILT.get(id);
		if (got != null) return got.isEmpty() ? null : got;
		Look look = LOOKS.get(id);
		ItemStack st = look == null ? keyed(id) : build(id, look);
		BUILT.put(id, st);
		return st.isEmpty() ? null : st;
	}

	/**
	 * The picture for a price key that is no item id (see SbKey): an enchanted book ("ENCHANTMENT_SHARPNESS_5"), a pet
	 * ("LVL_100_LEGENDARY_ENDER_DRAGON"), a potion ("SPEED_POTION_8"). The tracker's saved lines carry such keys.
	 */
	private static ItemStack keyed(String key) {
		try {
			if (key.startsWith("ENCHANTMENT_")) {
				ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
				// "ENCHANTMENT_ULTIMATE_WISE_5" → your pack's "enchantments/ultimate_wise", when it has one (1.57.3)
				Identifier m = packModel("enchantments/" + key.substring(12).replaceFirst("_\\d+$", ""));
				if (m != null) book.set(DataComponents.ITEM_MODEL, m);
				return book;
			}
			if (key.contains("_POTION_")) return new ItemStack(Items.POTION);
			if (key.startsWith("LVL_")) {
				String[] p = key.split("_", 4); // LVL, 100, LEGENDARY, ENDER_DRAGON
				ItemStack pet = p.length == 4 ? pet(p[3], p[2]) : null;
				if (pet != null) return pet;
			}
		} catch (RuntimeException ignored) {
			// an odd key: no picture
		}
		return ItemStack.EMPTY;
	}

	/** The picture of an item by its name, or null. */
	public static ItemStack byName(String name) {
		return of(idOf(name));
	}

	/** A pet's head by its name ("Golden Dragon") and rarity ("LEGENDARY"; null: any). */
	public static ItemStack pet(String name, String rarity) {
		if (name == null) return null;
		load();
		String key = dev.skyglass.util.Rx.noCodes(name).strip().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_");
		Map<String, String> r = PETS.get(key);
		if (r == null || r.isEmpty()) return null;
		String hash = rarity != null && r.containsKey(rarity) ? r.get(rarity) : r.values().iterator().next();
		String cacheKey = "pet:" + key + ":" + hash;
		ItemStack got = BUILT.get(cacheKey);
		if (got != null) return got;
		ItemStack st = head(cacheKey, "#" + hash);
		BUILT.put(cacheKey, st);
		return st;
	}

	public static ItemStack head(String seed, String skin) {
		ItemStack st = new ItemStack(Items.PLAYER_HEAD);
		String value = skin.startsWith("#")
				? Base64.getEncoder().encodeToString(("{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + skin.substring(1) + "\"}}}").getBytes(StandardCharsets.UTF_8))
				: skin;
		com.google.common.collect.Multimap<String, Property> props = com.google.common.collect.HashMultimap.create();
		props.put("textures", new Property("textures", value));
		GameProfile profile = new GameProfile(UUID.nameUUIDFromBytes(seed.getBytes(StandardCharsets.UTF_8)), "skyglass", new PropertyMap(props));
		st.set(DataComponents.PROFILE, ResolvableProfile.createResolved(profile));
		return st;
	}

	private static final Identifier NO_MODEL = Identifier.fromNamespaceAndPath("skyglass", "none"), PAPER_MODEL = Identifier.withDefaultNamespace("paper");
	private static Object modelStamp;
	private static long stampAt;

	/** Whether the game has this item model right now (a model of Hypixel's pack only while the pack is loaded). */
	private static boolean hasModel(Identifier model) {
		try {
			net.minecraft.client.resources.model.ModelManager mm = net.minecraft.client.Minecraft.getInstance().getModelManager();
			return mm.getItemModel(model) != mm.getItemModel(NO_MODEL); // an unknown model answers with the one "missing" model
		} catch (RuntimeException e) {
			return false;
		}
	}

	/**
	 * The models change with the resource packs (Hypixel's arrives when you join): what was built before is built again then. Looked at
	 * once a second - the models are baked anew on every reload, so the paper's model is another object after one.
	 */
	private static void packCheck() {
		long now = System.currentTimeMillis();
		if (now - stampAt < 1000) return;
		stampAt = now;
		try {
			Object stamp = net.minecraft.client.Minecraft.getInstance().getModelManager().getItemModel(PAPER_MODEL);
			if (stamp != modelStamp) {
				modelStamp = stamp;
				BUILT.clear();
			}
		} catch (RuntimeException ignored) {
			// the game is not that far yet: nothing is built that early
		}
	}

	/**
	 * The model your active resource packs give a SkyBlock item (1.57.3): packs for the Catharsis mod put it at
	 * {@code assets/skyblock/items/<id>.json} (lower case, ":" written as "."), which the game loads as the item model {@code skyblock:<id>}.
	 * Null when no loaded pack has one. Whatever pack you use is taken - nothing is tied to one pack.
	 */
	private static Identifier packModel(String path) {
		Identifier m = Identifier.tryParse("skyblock:" + path.toLowerCase(Locale.ROOT).replace(':', '.'));
		return m != null && hasModel(m) ? m : null;
	}

	private static void tagId(ItemStack st, String id) {
		net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
		tag.putString("id", id);
		st.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
	}

	private static ItemStack build(String id, Look look) {
		try {
			ItemStack st;
			Identifier model = look.model() == null ? null : Identifier.tryParse(look.model());
			if (model != null && !hasModel(model)) model = null; // the pack is not loaded: the look of before
			Identifier own = packModel(id); // your own resource pack retextures this item: its model wins (1.57.3)
			if (own != null) model = own;
			if (model == null && look.skin() != null && (look.material().equals("SKULL_ITEM") || look.material().isEmpty())) {
				st = head(id, look.skin());
			} else {
				String name = modern(look.material(), look.durability());
				Identifier key = name == null ? null : Identifier.withDefaultNamespace(name);
				if (key != null && BuiltInRegistries.ITEM.containsKey(key)) st = new ItemStack(BuiltInRegistries.ITEM.getValue(key));
				else if (model != null) st = new ItemStack(Items.PAPER);
				else return ItemStack.EMPTY;
			}
			if (model != null) st.set(DataComponents.ITEM_MODEL, model);
			if (own != null) tagId(st, id); // the pack's conditions read the SkyBlock id, as on a real item
			if (look.glow()) st.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
			if (look.color() >= 0 && look.material().startsWith("LEATHER_")) st.set(DataComponents.DYED_COLOR, new DyedItemColor(look.color()));
			return st;
		} catch (Throwable t) {
			return ItemStack.EMPTY;
		}
	}

	private static final String[] COLORS = {"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown",
			"green", "red", "black"};
	private static final String[] DYES = {"ink_sac", "red_dye", "green_dye", "cocoa_beans", "lapis_lazuli", "purple_dye", "cyan_dye", "light_gray_dye", "gray_dye", "pink_dye",
			"lime_dye", "yellow_dye", "light_blue_dye", "magenta_dye", "orange_dye", "bone_meal"};
	private static final Map<String, String> RENAME = new HashMap<>();

	static {
		String[][] r = {{"WOOD_SWORD", "wooden_sword"}, {"WOOD_AXE", "wooden_axe"}, {"WOOD_PICKAXE", "wooden_pickaxe"}, {"WOOD_SPADE", "wooden_shovel"}, {"WOOD_HOE", "wooden_hoe"},
				{"GOLD_SWORD", "golden_sword"}, {"GOLD_AXE", "golden_axe"}, {"GOLD_PICKAXE", "golden_pickaxe"}, {"GOLD_SPADE", "golden_shovel"}, {"GOLD_HOE", "golden_hoe"},
				{"GOLD_HELMET", "golden_helmet"}, {"GOLD_CHESTPLATE", "golden_chestplate"}, {"GOLD_LEGGINGS", "golden_leggings"}, {"GOLD_BOOTS", "golden_boots"},
				{"IRON_SPADE", "iron_shovel"}, {"STONE_SPADE", "stone_shovel"}, {"DIAMOND_SPADE", "diamond_shovel"}, {"GOLD_BARDING", "golden_horse_armor"},
				{"IRON_BARDING", "iron_horse_armor"}, {"DIAMOND_BARDING", "diamond_horse_armor"}, {"NETHER_STALK", "nether_wart"}, {"SULPHUR", "gunpowder"},
				{"BOOK_AND_QUILL", "writable_book"}, {"EMPTY_MAP", "map"}, {"MAP", "filled_map"}, {"WATCH", "clock"}, {"SNOW_BALL", "snowball"}, {"EXP_BOTTLE", "experience_bottle"},
				{"EYE_OF_ENDER", "ender_eye"}, {"FIREWORK", "firework_rocket"}, {"FIREWORK_CHARGE", "firework_star"}, {"LEASH", "lead"}, {"CARROT_ITEM", "carrot"},
				{"POTATO_ITEM", "potato"}, {"CARROT_STICK", "carrot_on_a_stick"}, {"SEEDS", "wheat_seeds"}, {"MELON", "melon_slice"}, {"MELON_BLOCK", "melon"},
				{"SPECKLED_MELON", "glistering_melon_slice"}, {"RAW_BEEF", "beef"}, {"RAW_CHICKEN", "chicken"}, {"PORK", "porkchop"}, {"GRILLED_PORK", "cooked_porkchop"},
				{"MUSHROOM_SOUP", "mushroom_stew"}, {"HUGE_MUSHROOM_1", "brown_mushroom_block"}, {"HUGE_MUSHROOM_2", "red_mushroom_block"}, {"NETHER_BRICK_ITEM", "nether_brick"},
				{"NETHER_BRICK", "nether_bricks"}, {"QUARTZ_ORE", "nether_quartz_ore"}, {"ENDER_STONE", "end_stone"}, {"WEB", "cobweb"}, {"WORKBENCH", "crafting_table"},
				{"IRON_FENCE", "iron_bars"}, {"THIN_GLASS", "glass_pane"}, {"FENCE", "oak_fence"}, {"FENCE_GATE", "oak_fence_gate"}, {"TRAP_DOOR", "oak_trapdoor"},
				{"WOOD_DOOR", "oak_door"}, {"WOODEN_DOOR", "oak_door"}, {"SIGN", "oak_sign"}, {"BED", "red_bed"}, {"REDSTONE_COMPARATOR", "comparator"}, {"DIODE", "repeater"},
				{"REDSTONE_TORCH_ON", "redstone_torch"}, {"REDSTONE_LAMP_OFF", "redstone_lamp"}, {"PISTON_BASE", "piston"}, {"PISTON_STICKY_BASE", "sticky_piston"},
				{"MYCEL", "mycelium"}, {"WATER_LILY", "lily_pad"}, {"ENCHANTMENT_TABLE", "enchanting_table"}, {"ENDER_PORTAL_FRAME", "end_portal_frame"},
				{"COMMAND", "command_block"}, {"GRASS", "grass_block"}, {"LONG_GRASS", "short_grass"}, {"SMOOTH_BRICK", "stone_bricks"}, {"SMOOTH_STAIRS", "stone_brick_stairs"},
				{"STEP", "stone_slab"}, {"WOOD_STEP", "oak_slab"}, {"COBBLE_WALL", "cobblestone_wall"}, {"BRICK", "bricks"}, {"CLAY_BRICK", "brick"}, {"HARD_CLAY", "terracotta"},
				{"STORAGE_MINECART", "chest_minecart"}, {"POWERED_MINECART", "furnace_minecart"}, {"EXPLOSIVE_MINECART", "tnt_minecart"}, {"BOAT", "oak_boat"},
				{"IRON_PLATE", "heavy_weighted_pressure_plate"}, {"GOLD_PLATE", "light_weighted_pressure_plate"}, {"STONE_PLATE", "stone_pressure_plate"},
				{"WOOD_PLATE", "oak_pressure_plate"}, {"WOOD_BUTTON", "oak_button"}, {"YELLOW_FLOWER", "dandelion"}, {"GOLD_RECORD", "music_disc_13"},
				{"GREEN_RECORD", "music_disc_cat"}, {"RECORD_3", "music_disc_blocks"}, {"RECORD_4", "music_disc_chirp"}, {"RECORD_5", "music_disc_far"},
				{"RECORD_6", "music_disc_mall"}, {"RECORD_7", "music_disc_mellohi"}, {"RECORD_8", "music_disc_stal"}, {"RECORD_9", "music_disc_strad"},
				{"RECORD_10", "music_disc_ward"}, {"RECORD_11", "music_disc_11"}, {"RECORD_12", "music_disc_wait"}, {"SKULL", "skeleton_skull"}, {"MOB_SPAWNER", "spawner"},
				{"CLAY", "clay"}, {"IRON_DOOR_BLOCK", "iron_door"}, {"RABBIT_FOOT", "rabbit_foot"}, {"CAULDRON_ITEM", "cauldron"}, {"BREWING_STAND_ITEM", "brewing_stand"},
				{"FLOWER_POT_ITEM", "flower_pot"}, {"SUGAR_CANE_BLOCK", "sugar_cane"}, {"NETHER_WARTS", "nether_wart"}, {"MONSTER_EGG", "pig_spawn_egg"},
				{"STAINED_CLAY", "terracotta"}, {"ACACIA_DOOR_ITEM", "acacia_door"}, {"BIRCH_DOOR_ITEM", "birch_door"}, {"DARK_OAK_DOOR_ITEM", "dark_oak_door"},
				{"JUNGLE_DOOR_ITEM", "jungle_door"}, {"SPRUCE_DOOR_ITEM", "spruce_door"}, {"WOOD_STAIRS", "oak_stairs"}, {"BIRCH_WOOD_STAIRS", "birch_stairs"},
				{"JUNGLE_WOOD_STAIRS", "jungle_stairs"}, {"SPRUCE_WOOD_STAIRS", "spruce_stairs"}, {"NETHER_FENCE", "nether_brick_fence"}, {"RAILS", "rail"},
				{"FIREBALL", "fire_charge"}};
		for (String[] p : r) RENAME.put(p[0], p[1]);
	}

	/** The item of today for an item of Minecraft 1.8 (name and damage value), or null. */
	static String modern(String material, int d) {
		if (material == null || material.isEmpty()) return null;
		String m = material.toUpperCase(Locale.ROOT);
		int c = Math.max(0, Math.min(15, d));
		switch (m) {
			case "SKULL_ITEM" -> {
				return switch (d) {
					case 1 -> "wither_skeleton_skull";
					case 2 -> "zombie_head";
					case 3 -> "player_head";
					case 4 -> "creeper_head";
					case 5 -> "dragon_head";
					default -> "skeleton_skull";
				};
			}
			case "INK_SACK" -> {
				return DYES[c];
			}
			case "WOOL" -> {
				return COLORS[c] + "_wool";
			}
			case "STAINED_GLASS" -> {
				return COLORS[c] + "_stained_glass";
			}
			case "STAINED_GLASS_PANE" -> {
				return COLORS[c] + "_stained_glass_pane";
			}
			case "STAINED_CLAY" -> {
				return COLORS[c] + "_terracotta";
			}
			case "CARPET" -> {
				return COLORS[c] + "_carpet";
			}
			case "BANNER" -> {
				return COLORS[15 - c] + "_banner"; // a banner's damage value counts the other way round: 15 is white
			}
			case "LOG" -> {
				return new String[] {"oak_log", "spruce_log", "birch_log", "jungle_log"}[d & 3];
			}
			case "LOG_2" -> {
				return (d & 1) == 0 ? "acacia_log" : "dark_oak_log";
			}
			case "WOOD" -> {
				return new String[] {"oak_planks", "spruce_planks", "birch_planks", "jungle_planks", "acacia_planks", "dark_oak_planks"}[Math.min(5, c)];
			}
			case "SAPLING" -> {
				return new String[] {"oak_sapling", "spruce_sapling", "birch_sapling", "jungle_sapling", "acacia_sapling", "dark_oak_sapling"}[Math.min(5, c)];
			}
			case "LEAVES" -> {
				return new String[] {"oak_leaves", "spruce_leaves", "birch_leaves", "jungle_leaves"}[d & 3];
			}
			case "LEAVES_2" -> {
				return (d & 1) == 0 ? "acacia_leaves" : "dark_oak_leaves";
			}
			case "RAW_FISH" -> {
				return new String[] {"cod", "salmon", "tropical_fish", "pufferfish"}[d & 3];
			}
			case "COOKED_FISH" -> {
				return d == 1 ? "cooked_salmon" : "cooked_cod";
			}
			case "COAL" -> {
				return d == 1 ? "charcoal" : "coal";
			}
			case "RED_ROSE" -> {
				return new String[] {"poppy", "blue_orchid", "allium", "azure_bluet", "red_tulip", "orange_tulip", "white_tulip", "pink_tulip", "oxeye_daisy"}[Math.min(8, c)];
			}
			case "DOUBLE_PLANT" -> {
				return new String[] {"sunflower", "lilac", "tall_grass", "large_fern", "rose_bush", "peony"}[Math.min(5, c)];
			}
			case "SAND" -> {
				return d == 1 ? "red_sand" : "sand";
			}
			case "STONE" -> {
				return new String[] {"stone", "granite", "polished_granite", "diorite", "polished_diorite", "andesite", "polished_andesite"}[Math.min(6, c)];
			}
			case "DIRT" -> {
				return new String[] {"dirt", "coarse_dirt", "podzol"}[Math.min(2, c)];
			}
			case "SPONGE" -> {
				return d == 1 ? "wet_sponge" : "sponge";
			}
			case "PRISMARINE" -> {
				return new String[] {"prismarine", "prismarine_bricks", "dark_prismarine"}[Math.min(2, c)];
			}
			case "SANDSTONE" -> {
				return new String[] {"sandstone", "chiseled_sandstone", "cut_sandstone"}[Math.min(2, c)];
			}
			case "RED_SANDSTONE" -> {
				return new String[] {"red_sandstone", "chiseled_red_sandstone", "cut_red_sandstone"}[Math.min(2, c)];
			}
			case "QUARTZ_BLOCK" -> {
				return new String[] {"quartz_block", "chiseled_quartz_block", "quartz_pillar"}[Math.min(2, c)];
			}
			case "GOLDEN_APPLE" -> {
				return d == 1 ? "enchanted_golden_apple" : "golden_apple";
			}
			case "ANVIL" -> {
				return "anvil";
			}
			default -> {
				String n = RENAME.get(m);
				return n != null ? n : m.toLowerCase(Locale.ROOT);
			}
		}
	}
}
