package dev.skyglass.map;

import dev.skyglass.board.Island;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * What the ground looks like from above (24.12.2026, asked for: "ich möchte die map von oben in farben sehen"): woods green, deserts sandy, the Crimson Isle
 * red. Each kind has two colours that run into each other and a pattern in a third. They are drawn here and go by the name of the area - no picture, and
 * nothing read from the world, so a single tree or ore on the map is an ornament, not a place.
 */
enum MapSoil {
	// ---------------------------------------------------------------- green
	GRASS(0x7FA656, 0x67924A, Pattern.TREES, 0x4E8440, 0.06f), MEADOW(0x8CB25C, 0x709E4E, Pattern.DOTS, 0xF2E28A, 0.35f), GARDEN(0x86AE5A, 0x70994D, Pattern.DOTS, 0xE8504A, 0.8f),
	FOREST(0x66904A, 0x567F40, Pattern.TREES, 0x44763A, 0.75f), BIRCH(0x90B062, 0x7EA254, Pattern.TREES, 0x9DBB57, 0.6f), SPRUCE(0x6A8660, 0x597652, Pattern.TREES, 0x3B6350, 0.75f),
	THICKET(0x55703F, 0x476236, Pattern.TREES, 0x345628, 0.95f), SAVANNA(0xBBAE66, 0xA99D58, Pattern.TREES, 0x8E9A46, 0.35f), JUNGLE(0x5A9640, 0x4A8436, Pattern.TREES, 0x35832F, 0.9f),
	RAINWOOD(0x569274, 0x488264, Pattern.TREES, 0x35795E, 0.7f), LOTUS(0xA6C47A, 0x8FB268, Pattern.DOTS, 0xF09CC4, 0.9f), ATOLL(0x9ABF6C, 0xDFCB92, Pattern.MIX, 0, 0),
	OASIS(0x93BC62, 0x7EAA56, Pattern.PUDDLES, 0x4FAECB, 0.28f), FIELDS(0xDDBB5C, 0x7EA64C, Pattern.ROWS, 0x8E6C46, 0),
	GRAVES(0x74805F, 0x636F52, Pattern.DOTS, 0xB9BDB6, 0.5f), HAUNTED(0x6A6480, 0x59546E, Pattern.TREES, 0x4A4462, 0.45f),
	// ---------------------------------------------------------------- wet
	MARSH(0x64896C, 0x527A68, Pattern.PUDDLES, 0x3F848C, 0.42f), SWAMP(0x707F52, 0x5E6F47, Pattern.PUDDLES, 0x4C7265, 0.46f), SHALLOWS(0x57ACAC, 0x469AA0, Pattern.WAVES, 0x9ADAD6, 0),
	LOCH(0x348690, 0x2B7684, Pattern.WAVES, 0x74BCC2, 0), DEPTHS(0x25697E, 0x1E5A70, Pattern.WAVES, 0x5AA4B8, 0), SEA(0x2F78A6, 0x276A96, Pattern.WAVES, 0x7DBBDC, 0),
	BOG(0x4A6A5C, 0x3F5D52, Pattern.WAVES, 0x86A690, 0), LAGOON(0x3A5068, 0x30445A, Pattern.WAVES, 0x7690AC, 0),
	// ---------------------------------------------------------------- dry
	SAND(0xDFCA90, 0xD0B87A, Pattern.SAND, 0, 0), MESA(0xCB8550, 0xB56C42, Pattern.BANDS, 0xDCA470, 0), CANYON(0xC98A58, 0xB57646, Pattern.TREES, 0x7E9A4C, 0.3f),
	DIG(0xD2B880, 0xBFA36C, Pattern.TILES, 0, 0), CAMP(0xB0976F, 0x9C8560, Pattern.PLAIN, 0, 0), TOWN(0xBDAE93, 0xAC9C80, Pattern.PAVED, 0x82A658, 0.5f), RUINS(0xA3A898, 0x8D9484, Pattern.PAVED, 0x74965A, 0.62f),
	MUSHROOM(0xA0868F, 0x8D757F, Pattern.TREES, 0xCC4A42, 0.22f), GLOWCAP(0x54767F, 0x486871, Pattern.TREES, 0x55CFC4, 0.25f),
	// ---------------------------------------------------------------- stone
	STONE(0x979BA1, 0x84888F, Pattern.ROCK, 0, 0), MOUNTAIN(0xA0A99E, 0x869480, Pattern.ROCK, 0, 0), CAVE(0x76726D, 0x65625E, Pattern.ROCK, 0, 0), GRAVEL(0x979089, 0x857E79, Pattern.ROCK, 0, 0),
	COAL(0x7C7E83, 0x6B6D72, Pattern.ROCK, 0x2B2B30, 0.5f), GOLD(0xA09B90, 0x8C877D, Pattern.ROCK, 0xF4C945, 0.45f), IRON(0x9D9994, 0x8A8681, Pattern.ROCK, 0xE0B79B, 0.5f),
	COPPER(0x9A968F, 0x87837D, Pattern.ROCK, 0xE0855A, 0.5f), REDSTONE(0x8D8684, 0x7A7472, Pattern.ROCK, 0xE43D34, 0.5f), LAPIS(0x8A8E96, 0x777B84, Pattern.ROCK, 0x3A69DA, 0.5f),
	SLIME(0x86AA72, 0x729860, Pattern.ROCK, 0x5BD763, 0.45f), DIAMOND(0x8C9398, 0x798086, Pattern.ROCK, 0x68E8E4, 0.45f), OBSIDIAN(0x5A4E70, 0x4A405E, Pattern.ROCK, 0xA878EA, 0.4f),
	PIGLIN(0xA06A52, 0x885745, Pattern.ROCK, 0xF4C945, 0.45f), MITHRIL(0x88A3A5, 0x748F92, Pattern.ROCK, 0x5EDACD, 0.4f), GOBLIN(0xB07E50, 0x9A6B43, Pattern.ROCK, 0x7FC45E, 0.3f),
	PRECURSOR(0x909DA9, 0x7C8996, Pattern.TILES, 0, 0), ROYAL(0xA79C86, 0x958A75, Pattern.TILES, 0, 0), MIST(0x8696AA, 0x728297, Pattern.PLAIN, 0, 0), DUNGEON(0x87908A, 0x757E78, Pattern.TILES, 0, 0),
	SPIDER(0x7A6B5F, 0x685A50, Pattern.VEINS, 0xCFC8BE, 0.05f), ARACHNE(0x695150, 0x574343, Pattern.VEINS, 0xC04848, 0.06f), CRYSTAL(0xBE92DC, 0x9F73CA, Pattern.FACETS, 0, 0),
	// ---------------------------------------------------------------- cold
	SNOW(0xDDE6EE, 0xC5D4E1, Pattern.PLAIN, 0, 0), ICE(0xB4D8E9, 0x9AC8E0, Pattern.VEINS, 0xF4FBFF, 0.07f), GLACITE(0x9FC5DB, 0x84B1CD, Pattern.VEINS, 0xE8F6FF, 0.06f),
	SPRING(0x7FC4C0, 0x6BB2B2, Pattern.WAVES, 0xD0F2EC, 0),
	// ---------------------------------------------------------------- hot
	NETHER(0x964842, 0x803A37, Pattern.ROCK, 0, 0), CRIMSON(0xA63C3C, 0x8C3033, Pattern.TREES, 0xD8553F, 0.25f), WARPED(0x35958C, 0x2B8079, Pattern.TREES, 0x4ACCB8, 0.25f),
	BURNING(0xCB9558, 0xB6804A, Pattern.VEINS, 0xFF9A3B, 0.05f), MAGMA(0x74433A, 0x5F3630, Pattern.VEINS, 0xFF9A30, 0.10f), LAVA(0xD2591C, 0xB04416, Pattern.GLOW, 0xFFA834, 0.46f),
	BLACKSTONE(0x625B66, 0x524C56, Pattern.ROCK, 0xF0B94A, 0.2f), SCARLET(0xB26C74, 0x9E5E66, Pattern.TILES, 0, 0), ASH(0x8E8481, 0x7B726F, Pattern.PLAIN, 0, 0),
	// ---------------------------------------------------------------- from elsewhere
	ENDSTONE(0xD9D8A2, 0xC7C690, Pattern.DOTS, 0x9A6FC0, 0.2f), SLATE(0x6B5B8A, 0x594B75, Pattern.ROCK, 0, 0), RIFT(0x8674A0, 0x73628C, Pattern.PLAIN, 0, 0),
	RIFT_TOWN(0x9C8A82, 0x8A7871, Pattern.TILES, 0, 0), WYLD(0x4A6C76, 0x3E5E68, Pattern.TREES, 0x35545F, 0.8f), DREAD(0xB09C62, 0x8D8250, Pattern.ROWS, 0x6E5E44, 0),
	CHATEAU(0x8A4854, 0x763C48, Pattern.TILES, 0, 0), GALLERY(0xCFCBDD, 0xBCB7CD, Pattern.TILES, 0, 0);

	enum Pattern {
		PLAIN, TREES, DOTS, ROWS, ROCK, SAND, TILES, PAVED, VEINS, GLOW, WAVES, PUDDLES, BANDS, FACETS, MIX
	}

	private final int one, two, third;
	private final Pattern pattern;
	private final float much;

	MapSoil(int one, int two, Pattern pattern, int third, float much) {
		this.one = one;
		this.two = two;
		this.pattern = pattern;
		this.third = third;
		this.much = much;
	}

	// ------------------------------------------------------------------------------------------------ where there is what

	/** The ground of an island between its areas (or where it has none). */
	static MapSoil ground(Island is, boolean tunnels) {
		if (tunnels) return GLACITE;
		return switch (is) {
			case GALATEA -> RAINWOOD;
			case TORRHUS -> CANYON;
			case WINTER -> SNOW;
			case RIFT -> RIFT;
			case END -> ENDSTONE;
			case CRIMSON -> NETHER;
			case GOLD_MINE -> MOUNTAIN;
			case DEEP_CAVERNS, DWARVEN, HOLLOWS -> STONE;
			case DUNGEON_HUB -> DUNGEON;
			case BAYOU -> SWAMP;
			case LOTUS -> ATOLL;
			case SPIDER -> SPIDER;
			default -> GRASS;
		};
	}

	/** So many blocks from the ways the land ends, more or less {@link #coast}: rock stands right beside them, lava comes nearer than water. */
	static double land(MapSoil around) {
		return around == null ? 13 : around.solid() ? MapGround.HALF : around == LAVA ? 9 : 12;
	}

	static double coast(MapSoil around) {
		return around == null ? 5 : around.solid() ? 0 : around == LAVA ? 3 : 4;
	}

	/** Rock one cannot see into; else it is a sea, of water or of lava. */
	boolean solid() {
		return pattern != Pattern.WAVES && this != LAVA;
	}

	/** What lies around the ways: the sea, lava, solid rock - null where it is the sky. */
	static MapSoil around(Island is, boolean tunnels) {
		return switch (is) {
			case GALATEA, LOTUS -> SEA;
			case BAYOU -> BOG;
			case CRIMSON -> LAVA;
			case DWARVEN -> tunnels ? GLACITE : STONE;
			case DEEP_CAVERNS, HOLLOWS -> CAVE;
			default -> null;
		};
	}

	/** The ground of the areas by their names. Those that are not here have none of their own: a large one is like its island, a small one like what lies around it. */
	static final Map<String, MapSoil> AREAS = new HashMap<>();

	private static void put(MapSoil soil, String... areas) {
		for (String a : areas) AREAS.put(a, soil);
	}

	static {
		// Hub
		put(FOREST, "Forest", "Foraging Camp", "Forest Biome");
		put(TOWN, "Village", "Combat Settlement");
		put(MOUNTAIN, "Mountain", "Mountaintop");
		put(FIELDS, "Farm", "The Barn");
		put(RUINS, "Ruins", "Ancient Ruins", "Wyrmgrove Tomb", "Tomb Floodway");
		put(COAL, "Coal Mine");
		put(STONE, "Mining District");
		put(GRAVES, "Graveyard");
		put(CAMP, "Fishing Outpost");
		put(MEADOW, "Wilderness", "Shepherd's Keep");
		put(GRASS, "Unincorporated");
		put(SAND, "Colosseum", "Around Colosseum");
		put(CAVE, "Revenant Cave", "Howling Cave", "Spirit Cave", "Soul Cave", "Cavern Biome", "Tewtil Tunnel", "Ant's Cave", "Driptoad Delve", "Squid Cave", "Living Cave", "Half-Eaten Cave");
		// The Park
		put(BIRCH, "Birch Park");
		put(SPRUCE, "Spruce Woods");
		put(THICKET, "Dark Thicket");
		put(SAVANNA, "Savanna Woodland");
		put(JUNGLE, "Jungle Island", "Jungle");
		// Galatea
		put(LOCH, "Murkwater Loch", "Reefguard Pass", "Drowned Reliquary");
		put(SHALLOWS, "Murkwater Shallows");
		put(DEPTHS, "Murkwater Depths", "Kelpwoven Tunnels");
		put(CAMP, "Tangleburg");
		put(MARSH, "Moonglade Marsh", "Moonglade's Edge", "South Wetlands", "Westbound Wetlands", "North Wetlands", "Driptoad Pass");
		put(MEADOW, "Evergreen Plateau", "Verdant Summit");
		put(MAGMA, "Dive-Ember Pass", "Stride-Ember Fissure", "Side-Ember Way");
		// Torrhus Canyon
		put(CANYON, "Torrhus Heights");
		put(MESA, "Spring Path");
		put(SPRING, "Torrhus Springs", "Spring Shallows", "Hot Springs", "Hotspot Haven");
		put(LOCH, "Spring Depths");
		// Jerry's Workshop, the Safari
		put(ICE, "Jerry Pond", "Reflective Pond", "Sunken Jerry Pond", "Great Ice Wall", "Great Glacite Lake");
		put(GLACITE, "Glacial Cave", "Glacite Tunnels");
		put(SNOW, "Mount Jerry", "Icy Biome", "Dwarven Base Camp");
		put(HAUNTED, "Haunted Biome");
		// The Rift
		put(RIFT_TOWN, "West Village", "Village Plaza");
		put(DREAD, "Dreadfarm");
		put(WYLD, "Wyld Woods");
		put(LAGOON, "Black Lagoon");
		put(CHATEAU, "Stillgore Château");
		put(GALLERY, "Rift Gallery", "Mirrorverse", "Photon Pathway", "Walk of Fame", "Living Stillness");
		// The End
		put(SLATE, "Void Slate", "Void Sepulture");
		put(ENDSTONE, "Dragon's Nest", "Zealot Bruiser Hideout");
		// Crimson Isle
		put(CRIMSON, "Crimson Fields");
		put(WARPED, "Mystic Marsh");
		put(BURNING, "Burning Desert");
		put(BLACKSTONE, "Dragontail", "Barbarian Outpost", "The Bastion", "Cathedral");
		put(SCARLET, "Scarleton", "Scarleton Plaza");
		put(ASH, "The Wasteland", "Smoldering Tomb");
		put(NETHER, "Stronghold", "Dojo");
		put(MAGMA, "Blazing Volcano", "Magma Chamber", "Lava Springs", "Magma Fields", "Plhlegblast Pool");
		// Gold Mine, Deep Caverns
		put(GOLD, "Golemforge", "Gold Mine");
		put(COPPER, "Copper Mine");
		put(IRON, "Iron Mine");
		put(STONE, "Golemheart Mine", "Cliffside Veins", "Upper Mines", "Far Reserve", "Abandoned Quarry");
		put(GARDEN, "Poppy Garden");
		put(REDSTONE, "Redstone Caverns");
		put(LAPIS, "Lapis Quarry");
		put(SLIME, "Slimehill");
		put(PIGLIN, "Piglin's Den");
		put(DIAMOND, "Diamond Reserve");
		put(OBSIDIAN, "Enchanted Cultgrounds");
		// Dwarven Mines, Crystal Hollows
		put(MITHRIL, "Rampart's Quarry", "Mithril Deposits");
		put(ROYAL, "Royal Mines", "Dwarven Village", "Forge Basin", "Palace Bridge", "Hanging Court", "Royal Palace", "Aristocrat Passage", "Royal Quarters");
		put(GOBLIN, "Goblin Burrows", "Goblin Holdout");
		put(MIST, "The Mist");
		put(PRECURSOR, "Precursor Remnants");
		put(CRYSTAL, "Crystal Nucleus");
		// The Farming Islands
		put(MESA, "Desert Mountain");
		put(DIG, "Desert Settlement", "Archaeological Site", "Desert Temple");
		put(OASIS, "Oasis");
		put(MUSHROOM, "Mushroom Gorge", "Overgrown Mushroom Cave");
		put(GLOWCAP, "Glowing Mushroom Cave");
		// Spider's Den, Lotus Atoll
		put(SPIDER, "Spider Mound");
		put(ARACHNE, "Arachne's Burrow", "Arachne's Sanctuary");
		put(GRAVEL, "Gravel Mines");
		put(LOTUS, "Lotus Eater's Cave", "lotus Highlands");
	}

	/** Null for one without ground of its own. */
	static MapSoil of(String area) {
		return AREAS.get(area);
	}

	// ------------------------------------------------------------------------------------------------ how it is drawn

	/**
	 * Its colour at a spot of the island (0xRRGGBB). {@code px}: how many blocks a pixel is, 0 where everything ends at whole blocks; {@code ground} knows where
	 * the ways are - nothing grows on them (null: there are none).
	 */
	int at(double x, double z, float px, MapGround ground) {
		float n = noise(x / 11, z / 11, 1) * 0.7f + noise(x / 4, z / 4, 2) * 0.3f, grain = hash((int) Math.floor(x), (int) Math.floor(z), 3) - 0.5f;
		int c = mix(one, two, smooth((n - 0.25f) * 2));
		switch (pattern) {
			case PLAIN -> {
			}
			case TREES -> c = round(c, x, z, 5.2, 0.40f, px, ground, true);
			case DOTS -> c = round(c, x, z, 3.6, 0.17f, px, ground, false);
			case ROCK -> {
				c = light(c, (noise(x / 2.2, z / 2.2, 4) - 0.5f) * 0.22f);
				if (much > 0) c = round(c, x, z, 5.6, 0.20f, px, ground, false);
			}
			case SAND -> c = light(c, (float) Math.sin((x + 5 * n) * 0.9 + z * 0.45) * 0.035f);
			case TILES -> c = tiles(c, x, z);
			case PAVED -> { // grass where nobody walks
				float green = smooth((noise(x / 7, z / 7, 12) - (1 - much)) * 5) * (ground == null ? 1 : smooth((ground.way(x, z) - 2.2f) / 1.6f));
				c = mix(tiles(c, x, z), light(third, (n - 0.5f) * 0.16f), green);
			}
			case VEINS -> {
				float v = Math.abs(noise(x / 9, z / 9, 6) - 0.5f) + Math.abs(noise(x / 3, z / 3, 7) - 0.5f) * 0.12f, wide = much * smooth((noise(x / 15, z / 15, 13) - 0.36f) * 4);
				if (v < wide) c = mix(c, third, smooth(1 - v / wide) * 0.85f); // cracks that begin and end somewhere
			}
			case GLOW -> c = mix(c, third, smooth((noise(x / 10, z / 7, 14) * 0.7f + noise(x / 3.5, z / 2.5, 15) * 0.3f - much) * 4) * 0.8f);
			case WAVES -> {
				double w = Math.sin(z * 0.75 + 5 * noise(x / 8, z / 14, 8));
				if (w > 0.8) c = mix(c, third, (float) (w - 0.8) * 1.5f);
			}
			case PUDDLES -> c = mix(c, third, smooth((noise(x / 8, z / 8, 9) - (1 - much) + 0.06f) * 9) * 0.9f);
			case BANDS -> {
				double b = noise(x / 26, z / 26, 10) * 7;
				b -= Math.floor(b);
				c = b < 0.3 ? mix(c, third, 0.7f) : b < 0.55 ? light(c, -0.08f) : c;
			}
			case FACETS -> c = facets(c, x, z);
			case MIX -> c = mix(one, two, smooth((noise(x / 17, z / 17, 11) - 0.42f) * 7));
			case ROWS -> c = rows(x, z, n, px);
		}
		return light(c, grain * 0.05f);
	}

	/** Round things on it, {@code size} blocks apart: crowns of trees with light from the north-west, or small flat dots - ore, flowers, stones. */
	private int round(int c, double x, double z, double size, float wide, float px, MapGround ground, boolean crown) {
		int ix = (int) Math.floor(x / size - 0.5), iz = (int) Math.floor(z / size - 0.5);
		float in = -9, shadow = 0, tone = 0, side = 0;
		for (int a = ix; a <= ix + 1; a++) for (int b = iz; b <= iz + 1; b++) {
			float r = (float) (wide * size) * (0.75f + 0.5f * hash(a, b, 22)), pick = hash(a, b, 21);
			if (pick > much + 0.3f) continue;
			double mx = (a + 0.25 + 0.5 * hash(a, b, 23)) * size, mz = (b + 0.25 + 0.5 * hash(a, b, 24)) * size;
			float dx = (float) (x - mx), dz = (float) (z - mz), d = (float) Math.sqrt(dx * dx + dz * dz);
			if (d > r * 1.35f) continue;
			float way = ground == null ? 99 : ground.way(mx, mz);
			// trees keep off the ways and stand closer where nobody walks
			if (crown ? way < r + 0.6f || pick > much + (way > MapGround.HALF ? 0.3f : 0) : pick > much) continue;
			if (r - d > in) {
				in = r - d;
				tone = hash(a, b, 25) - 0.5f;
				side = (dx + dz) / r;
			}
			if (crown && dx + dz > 0) shadow = Math.max(shadow, 1 - d / (r * 1.35f));
		}
		float over = px == 0 ? in > 0 ? 1 : 0 : Math.clamp(in / px + 0.5f, 0f, 1f);
		if (over < 1 && shadow > 0) c = light(c, -0.5f * shadow); // a crown's shadow
		if (over <= 0) return c;
		return mix(c, crown ? light(third, 0.04f + tone * 0.18f - side * 0.15f - (in < 0.45f ? 0.08f : 0)) : light(third, tone * 0.12f), crown ? over : over * 0.9f);
	}

	/** Crystals: each its own shade, a fine light line between them. */
	private int facets(int c, double x, double z) {
		double gx = x / 5, gz = z / 5;
		int ix = (int) Math.floor(gx), iz = (int) Math.floor(gz), tone = 0;
		double one = 9, two = 9;
		for (int a = ix - 1; a <= ix + 1; a++) for (int b = iz - 1; b <= iz + 1; b++) {
			double d = Math.hypot(gx - a - hash(a, b, 31), gz - b - hash(a, b, 32));
			if (d < one) {
				two = one;
				one = d;
				tone = a * 31 + b;
			} else if (d < two) two = d;
		}
		return light(c, (hash(tone, 7, 33) - 0.5f) * 0.3f + (two - one < 0.08 ? 0.12f : 0));
	}

	/** Slabs of three blocks, each a little different. */
	private static int tiles(int c, double x, double z) {
		double tx = x / 3, tz = z / 3;
		int ix = (int) Math.floor(tx), iz = (int) Math.floor(tz);
		return light(c, (hash(ix, iz, 5) - 0.5f) * 0.12f - (tx - ix < 0.1 || tz - iz < 0.1 ? 0.06f : 0));
	}

	/** Fields: patches of grain, of something green and of bare earth, all in rows, with green strips between them. */
	private int rows(double x, double z, float n, float px) {
		double wx = x + 9 * noise(x / 23, z / 23, 43), wz = z + 9 * noise(x / 23, z / 23, 44);
		int col = (int) Math.floor(wx / 19), row = (int) Math.floor(wz / 14);
		double inX = wx - col * 19, inZ = wz - row * 14;
		if (inX < 1.8 || inZ < 1.8) return light(two, -0.1f + (n - 0.5f) * 0.16f);
		float kind = hash(col, row, 41), fine = Math.clamp(1.4f - px, 0f, 1f); // from afar one does not see the rows
		int c = kind < 0.45f ? one : kind < 0.8f ? mix(two, one, 0.12f) : third;
		return light(c, (float) Math.sin(wx * Math.PI / 1.5) * 0.07f * fine + (n - 0.5f) * 0.1f);
	}

	/** The roofs of houses: tiles, wood, slate. */
	private static final int[] ROOFS = {0xAE5B40, 0x8A6240, 0x6F7480, 0x9C4B3C, 0xA97D4B};

	/** A roof's colour ({@code face}: 0 its northern side, 1 the western, 2 the southern, 3 the eastern one; {@code in}: how many blocks inside its edge). */
	static int roof(int house, int face, float in) {
		return light(ROOFS[Math.floorMod(house * 7, ROOFS.length)], new float[] {0.12f, 0.05f, -0.2f, -0.13f}[face] - (in < 0.7f ? 0.14f : 0));
	}

	/** The areas that are houses: they get a roof. */
	static final Set<String> HOUSES = Set.of("Builder's House", "Weather Station", "Community Center", "Community Stew", "Blacksmith", "Abiphones & Co.", "Pet Care", "Taylor's Shop",
			"Shen's Auction", "Flower House", "Thaumaturgist", "Museum", "Auction House", "Election Room", "Security Hall", "Artist's Abode", "Canvas Room", "Library", "Trade Center", "Tavern",
			"Fashion Shop", "Bank", "Regalia Room", "Farmhouse", "Hexatorum", "Wizard Tower", "Viking Longhouse", "Fusion House", "SwampCut Inc.", "Tangleburg Library", "Tangleburg Bank",
			"Forest Temple", "Miria's Hut", "Terry's Shack", "Gary's Shack", "Einary's Emporium", "Infested House", "Enigma's Crib", "Murder House", "Barry Center", "Taylor's", "Empty Bank",
			"Lagoon Hut", "Wizardman Bureau", "Scarleton Bank", "Community Center (Barbarian)", "Community Center (Mage)", "Scarleton Blacksmith", "Scarleton Auction House",
			"Dragontail Auction House", "Scarleton Minion Shop", "Throne Room (Mage)", "Odger's Hut", "Igrupan's House", "Aura's Lab", "Cole's Home", "Pickaxes 'N More", "The Mint",
			"Rusty's Closet", "Cult Library", "Enchanting Shop", "Miner's Guild", "Barracks of Heroes", "Dwarven Tavern", "Grand Library", "Windmill", "Underground Lab", "Trapper's Den",
			"The Observatory", "Jake's House", "Grandma's House", "Michael's Crib", "Fossil Research Center");

	// ------------------------------------------------------------------------------------------------ the tools for it

	/** A number from 0 to 1 that belongs to a place of a grid, the same every time. */
	static float hash(int x, int z, int seed) {
		int h = x * 374761393 + z * 668265263 + seed * 1442695041;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xFFFF) / 65535f;
	}

	/** The same without steps: from one place of the grid to the next it runs softly. */
	static float noise(double x, double z, int seed) {
		int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
		float fx = (float) (x - ix), fz = (float) (z - iz);
		fx = fx * fx * (3 - 2 * fx);
		fz = fz * fz * (3 - 2 * fz);
		float a = hash(ix, iz, seed), b = hash(ix + 1, iz, seed), c = hash(ix, iz + 1, seed), d = hash(ix + 1, iz + 1, seed);
		return a + (b - a) * fx + (c - a) * fz + (a - b - c + d) * fx * fz;
	}

	static float smooth(float t) {
		t = Math.clamp(t, 0f, 1f);
		return t * t * (3 - 2 * t);
	}

	static int mix(int a, int b, float t) {
		int k = Math.round(Math.clamp(t, 0f, 1f) * 256);
		return ((a >> 16 & 255) * (256 - k) + (b >> 16 & 255) * k) >> 8 << 16 | ((a >> 8 & 255) * (256 - k) + (b >> 8 & 255) * k) >> 8 << 8 | ((a & 255) * (256 - k) + (b & 255) * k) >> 8;
	}

	/** Lighter (up to 1: white) or darker (down to -1: black). */
	static int light(int c, float by) {
		return by >= 0 ? mix(c, 0xFFFFFF, by) : mix(c, 0x000000, -by);
	}
}
