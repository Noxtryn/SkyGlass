package dev.skyglass.coach;

import dev.skyglass.pace.Beat;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.BoardTracker;
import dev.skyglass.board.Island;
import dev.skyglass.board.Mayor;
import dev.skyglass.board.ProfileNumbers;
import dev.skyglass.board.TabInfo;
import dev.skyglass.data.Museum;
import dev.skyglass.data.PageData;
import dev.skyglass.data.PageStore;
import dev.skyglass.data.Rarity;
import dev.skyglass.data.SbKey;
import dev.skyglass.events.SbEvents;
import dev.skyglass.fishing.Trophies;
import dev.skyglass.inventory.Accessories;
import dev.skyglass.planner.Stock;
import dev.skyglass.rift.RiftGallery;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/**
 * Gathers what SkyGlass knows about the profile you are on into {@link CoachFacts}: the board's numbers, what the coach read in menus, your
 * storage, pets and accessories, the calendar and the mayor. Every five seconds it notes the island you are on (and the level lines only
 * shown there) - nothing else runs while the coach's window is closed.
 */
public final class CoachReader {
	private CoachReader() {
	}

	private static final ZoneId HYPIXEL = ZoneId.of("America/New_York");
	private static final Pattern CHARMS = Pattern.compile("^(\\d)/8");
	private static final Pattern PET_KEY = Pattern.compile("^LVL_(\\d+)_(COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE)_(.+)$");
	/** Pets that go on to level 200. */
	private static final Set<String> LONG_PETS = Set.of("GOLDEN_DRAGON", "JADE_DRAGON", "ROSE_DRAGON");
	private static int ticks = dev.skyglass.pace.Beat.phase();

	public static void init() {
		Beat.end("coach.CoachReader", mc -> {
			if (mc.player == null || ++ticks % 100 != 0) return;
			try {
				watch();
			} catch (RuntimeException e) {
				dev.skyglass.debug.DebugLog.error("coach.CoachReader:watch", e);
			}
			if (ticks % 1200 == 0) CoachStore.flush();
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> CoachStore.flush());
	}

	/** The island, by the name the coach's files use; null for one they do not name. */
	static String island(Island i) {
		return switch (i) {
			case GARDEN -> "garden";
			case DEEP_CAVERNS -> "deep";
			case DWARVEN -> "dwarven";
			case HOLLOWS -> "hollows";
			case MINESHAFT -> "mineshaft";
			case END -> "end";
			case CRIMSON -> "crimson";
			case CATACOMBS -> "catacombs";
			case PARK -> "park";
			case GALATEA -> "galatea";
			case TORRHUS -> "torrhus";
			case BAYOU -> "bayou";
			case LOTUS -> "lotus";
			case RIFT -> "rift";
			case SAFARI -> "safari";
			case SPIDER -> "spider";
			case WINTER -> "winter";
			case FARMING -> "farming";
			case DUNGEON_HUB -> "dungeon_hub";
			case KUUDRA -> "kuudra";
			case GOLD_MINE -> "gold";
			default -> null;
		};
	}

	private static void watch() {
		if (BoardReader.isDemo()) return;
		BoardState st = BoardReader.state();
		if (st == null || !st.skyblock) return;
		String profile = BoardTracker.profileName();
		if ("default".equals(profile)) return; // the tab list has not named the profile yet
		for (String l : st.lines) if (l.contains("✌")) return; // a guest on somebody's island: what stands there is theirs
		Island is = BoardReader.island();
		String name = island(is);
		if (name != null) CoachStore.visit(profile, name);
		TabInfo tab = BoardReader.tab();
		CoachStore.put(profile, "level", ProfileNumbers.level(tab));
		if (is == Island.GARDEN) CoachStore.put(profile, "garden", ProfileNumbers.garden(tab));
		if (is == Island.CATACOMBS) {
			int needs = ProfileNumbers.floorNeeds(st.location);
			if (needs > 0) CoachStore.least(profile, "cata", needs);
		}
	}

	/** A menu {@link CoachMenus#wanted} is open: {@code names} and {@code lore} of its items, without colours. */
	public static void menu(String title, List<String> names, List<List<String>> lore) {
		String profile = BoardTracker.profileName();
		for (Map.Entry<String, Double> e : CoachMenus.read(title, names, lore).entrySet()) {
			if (e.getKey().endsWith(".least")) CoachStore.least(profile, e.getKey().substring(0, e.getKey().length() - 6), e.getValue());
			else CoachStore.put(profile, e.getKey(), e.getValue());
		}
	}

	/** Everything known right now. {@code own}: what you have ({@link #own}), kept by the window - it is the slow part. */
	static CoachFacts facts(Own own) {
		CoachFacts f = new CoachFacts();
		f.profile = BoardTracker.profileName();
		ProfileNumbers.read().forEach(f::put);
		f.put("level", ProfileNumbers.level(BoardReader.tab()));
		for (String t : new String[] {"BRONZE", "SILVER", "GOLD", "DIAMOND"}) {
			int n = Trophies.tally(t);
			if (n >= 0) f.put(t.equals("BRONZE") ? "trophies" : "trophies." + t.toLowerCase(java.util.Locale.ROOT), n);
		}
		Matcher charms = CHARMS.matcher(RiftGallery.summary());
		if (charms.find()) f.put("timecharms", Integer.parseInt(charms.group(1)));
		CoachStore.into(f, CoachStore.profile(f.profile));
		if (own != null) {
			f.items.putAll(own.items);
			f.pets.putAll(own.pets);
			f.itemsSeen = own.itemsSeen;
			f.petsSeen = own.petsSeen;
			if (own.petsSeen) f.put("petscore", own.petScore);
			f.makeable.addAll(own.makeable);
			f.accessories.addAll(own.accessories);
			f.museumItems = own.museum[0];
			f.museumXp = own.museum[1];
		}
		steps(f);
		long now = System.currentTimeMillis();
		for (SbEvents.Event e : SbEvents.ALL) {
			List<SbEvents.Slot> next = e.rule().next(now, 1);
			if (!next.isEmpty() && next.get(0).running(now)) f.events.add(e.name());
		}
		if (LocalDate.now(HYPIXEL).getDayOfMonth() <= 7) f.events.add("Bingo"); // the first seven days of every month
		Mayor.Info mayor = Mayor.get(BoardReader.onHypixel());
		if (mayor != null && mayor.name() != null) f.mayor = mayor.name();
		return f.settle();
	}

	/** What is missing for the next level of every skill and slayer and the next tier of both trees. */
	static void steps(CoachFacts f) {
		for (String s : CoachFacts.SKILLS) next(f, "skill." + s, ProfileNumbers.nextSkill(s, f.num("skill." + s), CoachPlan.CAPS.get(s)));
		for (String s : CoachFacts.SLAYERS) next(f, "slayer." + s, ProfileNumbers.nextSlayer(s, f.num("slayer." + s)));
		next(f, "hotm", ProfileNumbers.nextTree(false, f.num("hotm")));
		next(f, "hotf", ProfileNumbers.nextTree(true, f.num("hotf")));
	}

	private static void next(CoachFacts f, String key, double[] n) {
		if (n != null && n[1] > 0) f.next.put(key, new CoachFacts.Next((int) n[0], n[1]));
	}

	/** What you own, by id, as SkyGlass has seen it. */
	static final class Own {
		final Map<String, Long> items = new HashMap<>();
		final Map<String, Integer> pets = new HashMap<>();
		boolean itemsSeen, petsSeen;
		int petScore;
		Set<String> makeable = Set.of();
		final List<CoachFacts.Accessory> accessories = new ArrayList<>();
		/** What the Museum does not have yet of it, and the Museum's XP: {items, xp} and {yours, all}. */
		int[] museum = {0, 0}, museumXp = {0, 0};
	}

	/** Reads your inventory, sacks, storage, wardrobe, equipment, island chests, museum, accessory bag and pets. Once when the window opens. */
	static Own own() {
		Own o = new Own();
		o.items.putAll(Stock.seen()); // the inventory, the sacks, the Ender Chest and the backpacks
		Map<String, Integer> best = new HashMap<>();
		for (PageData d : new ArrayList<>(PageStore.get().all().values())) {
			if (d == null || d.stacks == null) continue;
			boolean storage = d.key.startsWith("ec:") || d.key.startsWith("bp:");
			if (storage) o.itemsSeen = true;
			if (d.key.startsWith("pets:")) o.petsSeen = true;
			for (ItemStack s : d.stacks) {
				if (s == null || s.isEmpty()) continue;
				String id = SbKey.idOf(s);
				if (id.isEmpty()) continue;
				if (id.equals("PET")) pet(s, o, best);
				else if (!storage) o.items.merge(id, (long) s.getCount(), Long::sum);
			}
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			var inv = mc.player.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) if ("PET".equals(SbKey.idOf(inv.getItem(i)))) pet(inv.getItem(i), o, best);
		}
		for (String id : Accessories.bagIds()) o.items.merge(id, 1L, Math::max);
		for (int p : best.values()) o.petScore += p;
		o.makeable = Stock.makeable();
		for (Object[] a : Accessories.next(6)) o.accessories.add(new CoachFacts.Accessory((String) a[0], (String) a[1], (String) a[2], (Integer) a[3]));
		o.museum = Museum.open(id -> o.items.getOrDefault(id, 0L) > 0);
		o.museumXp = Museum.worth();
		return o;
	}

	/** A pet: the rarest of its type counts, and for the pet score its rarity with one more at the last level. */
	private static void pet(ItemStack s, Own o, Map<String, Integer> best) {
		SbKey k = SbKey.of(s);
		Matcher m = k == null || k.auction() == null ? null : PET_KEY.matcher(k.auction());
		if (m == null || !m.matches()) return;
		int rarity = Rarity.valueOf(m.group(2)).ordinal();
		boolean top = Integer.parseInt(m.group(1)) >= (LONG_PETS.contains(m.group(3)) ? 200 : 100);
		o.pets.merge(m.group(3), rarity, Math::max);
		best.merge(m.group(3), rarity + 1 + (top ? 1 : 0), Math::max);
	}

	/** The day of the daily ticks: Hypixel's midnight (New York), like Fetchur and the commissions. */
	static String day() {
		return LocalDate.now(HYPIXEL).toString();
	}
}
