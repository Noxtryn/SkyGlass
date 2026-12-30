package dev.skyglass.events;
import dev.skyglass.board.Mayor;
import java.util.function.BooleanSupplier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * The recurring SkyBlock events and when they happen in real time. Fixed calendar dates (from the SkyBlock wiki's calendar): Traveling Zoo
 * Early Summer and Early Winter 1st-3rd, Spooky Festival Autumn 29th-31st, Jerry's Workshop all of Late Winter, Season of Jerry Late Winter
 * 24th-26th, New Year Celebration Late Winter 29th-31st, Hoppity's Hunt all of spring, the election opens Late Summer 27th and the new mayor
 * takes office Late Spring 27th, bank interest at the start of every season. Every third SkyBlock day: the Dark Auction (midnight, real
 * :55) and Jacob's Farming Contest (the next day, real :15 to :35). While the mayor or the minister has Marina's perk "Fishing Festival":
 * the festival on the first three days of every month (1.57.2).
 */
public final class SbEvents {
	private SbEvents() {
	}

	/** One occurrence: start and end in real milliseconds (end == start for a moment, like a payout). */
	public record Slot(long start, long end) {
		public boolean running(long now) {
			return now >= start && now < end;
		}
	}

	public interface Rule {
		/** The first occurrence that has not ended at {@code now}, and the ones after it. */
		List<Slot> next(long now, int count);
	}

	public record Event(String name, Item icon, int color, Rule rule) {
	}

	/** Once a year: from month/day for {@code days} SkyBlock days. */
	static Rule yearly(int month, int day, int days) {
		return (now, count) -> {
			List<Slot> out = new ArrayList<>();
			long y0 = SbTime.yearStart(now) - SbTime.YEAR_MS;
			for (int k = 0; out.size() < count && k < count + 3; k++) {
				long s = y0 + k * SbTime.YEAR_MS + SbTime.dayOfYear(month, day);
				long e = s + Math.max(0, days) * SbTime.DAY_MS;
				if (e > now || (days == 0 && s > now)) out.add(new Slot(s, e));
			}
			return out;
		};
	}

	/** Every {@code every} SkyBlock days, starting on epoch day {@code offset}, lasting {@code lengthMs}. */
	static Rule cycle(int every, int offset, long lengthMs) {
		return (now, count) -> {
			List<Slot> out = new ArrayList<>();
			long period = every * SbTime.DAY_MS;
			long base = SbTime.EPOCH_MS + offset * SbTime.DAY_MS;
			long k = Math.floorDiv(now - base, period);
			for (; out.size() < count; k++) {
				long s = base + k * period;
				long e = s + lengthMs;
				if (e > now || (lengthMs == 0 && s > now)) out.add(new Slot(s, e));
			}
			return out;
		};
	}

	/** A whole SkyBlock year, every {@code every} of them, first in year {@code year} (27.12.2026). */
	static Rule wholeYear(int every, int year) {
		return cycle(every * 372, (year - 1) * 372, SbTime.YEAR_MS);
	}

	/** Every SkyBlock month: from its {@code day} for {@code days} SkyBlock days (1.57.2). */
	static Rule monthly(int day, int days) {
		return (now, count) -> {
			List<Slot> out = new ArrayList<>();
			long month = SbTime.EPOCH_MS + Math.floorDiv(now - SbTime.EPOCH_MS, SbTime.MONTH_MS) * SbTime.MONTH_MS; // this month's first day
			for (int k = 0; out.size() < count && k < count + 2; k++) {
				long s = month + k * SbTime.MONTH_MS + (day - 1) * SbTime.DAY_MS;
				long e = s + Math.max(0, days) * SbTime.DAY_MS;
				if (e > now) out.add(new Slot(s, e));
			}
			return out;
		};
	}

	/** A rule that only holds while {@code on} says so (a mayor's perk): no occurrences otherwise (1.57.2). */
	static Rule onlyIf(java.util.function.BooleanSupplier on, Rule rule) {
		return (now, count) -> on.getAsBoolean() ? rule.next(now, count) : List.of();
	}

	/** Several yearly rules merged in time order. */
	static Rule any(Rule... rules) {
		return (now, count) -> {
			List<Slot> all = new ArrayList<>();
			for (Rule r : rules) all.addAll(r.next(now, count));
			all.sort(Comparator.comparingLong(Slot::start));
			return all.size() > count ? all.subList(0, count) : all;
		};
	}

	/** Marina's perk (as mayor or minister): the first three days of every month (1.57.2; the board's fishing rows read it too). */
	public static final Event FISHING_FESTIVAL = new Event("Fishing Festival", Items.TROPICAL_FISH, 0x4FC3F7,
			onlyIf(() -> dev.skyglass.board.Mayor.hasPerk("Fishing Festival"), monthly(1, 3)));

	/** 27.12.2026: every twelfth year (402, 534 ...), and all of it: beach balls come out of the water, Lukas sells for their treats (seal/). */
	public static final Event YEAR_OF_THE_SEAL = new Event("Year of the Seal", Items.HEART_OF_THE_SEA, 0x4FC3F7, wholeYear(12, 6));

	public static final SbEvents.Event CULT = new SbEvents.Event("Fallen Star Cult", Items.NETHER_STAR, 16766827, cycleDays(7, 14, 21, 28));
	public static final List<SbEvents.Event> ALL = List.of(
		new SbEvents.Event("Dark Auction", Items.ENDER_EYE, 12160255, cycle(3, 0, 0L)),
		new SbEvents.Event("Jacob's Contest", Items.WHEAT, 16766827, cycle(3, 1, 1200000L)),
		new SbEvents.Event("Bank Interest", Items.GOLD_INGOT, 16763210, any(yearly(1, 1, 0), yearly(4, 1, 0), yearly(7, 1, 0), yearly(10, 1, 0))),
		new SbEvents.Event("Traveling Zoo", Items.LEAD, 7143306, any(yearly(4, 1, 3), yearly(10, 1, 3))),
		new SbEvents.Event("Spooky Festival", Items.JACK_O_LANTERN, 16751164, yearly(8, 29, 3)),
		new SbEvents.Event("Jerry's Workshop", Items.SNOW_BLOCK, 12575743, yearly(12, 1, 31)),
		new SbEvents.Event("Season of Jerry", Items.SNOWBALL, 8379391, yearly(12, 24, 3)),
		new SbEvents.Event("New Year Celebration", Items.CAKE, 16743129, yearly(12, 29, 3)),
		new SbEvents.Event("Hoppity's Hunt", Items.EGG, 16771496, yearly(1, 1, 93)),
		new SbEvents.Event("Election opens", Items.WRITABLE_BOOK, 10474495, yearly(6, 27, 0)),
		new SbEvents.Event("New Mayor", Items.GOLDEN_HELMET, 16766827, yearly(3, 27, 0)),
		FISHING_FESTIVAL,
		CULT,
		YEAR_OF_THE_SEAL
	);



	static SbEvents.Rule cycleDays(int... days) {
		return (now, count) -> {
			List<SbEvents.Slot> out = new ArrayList<>();

			for (long month = 1560275700000L + Math.floorDiv(now - 1560275700000L, 37200000L) * 37200000L; out.size() < count; month += 37200000L) {
				for (int day : days) {
					long s = month + (day - 1) * 1200000L;
					long e = s + 300000L;
					if (e > now && out.size() < count) {
						out.add(new SbEvents.Slot(s, e));
					}
				}
			}

			return out;
		};
	}
}
