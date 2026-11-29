package dev.skyglass.events;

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

	public static final List<Event> ALL = List.of(
			new Event("Dark Auction", Items.ENDER_EYE, 0xB98CFF, cycle(3, 0, 0)),
			new Event("Jacob's Contest", Items.WHEAT, 0xFFD76B, cycle(3, 1, SbTime.DAY_MS)),
			new Event("Bank Interest", Items.GOLD_INGOT, 0xFFC94A, any(yearly(1, 1, 0), yearly(4, 1, 0), yearly(7, 1, 0), yearly(10, 1, 0))),
			new Event("Traveling Zoo", Items.LEAD, 0x6CFF8A, any(yearly(4, 1, 3), yearly(10, 1, 3))),
			new Event("Spooky Festival", Items.JACK_O_LANTERN, 0xFF9A3C, yearly(8, 29, 3)),
			new Event("Jerry's Workshop", Items.SNOW_BLOCK, 0xBFE3FF, yearly(12, 1, 31)),
			new Event("Season of Jerry", Items.SNOWBALL, 0x7FDBFF, yearly(12, 24, 3)),
			new Event("New Year Celebration", Items.CAKE, 0xFF7AD9, yearly(12, 29, 3)),
			new Event("Hoppity's Hunt", Items.EGG, 0xFFE9A8, yearly(1, 1, 93)),
			new Event("Election opens", Items.WRITABLE_BOOK, 0x9FD3FF, yearly(6, 27, 0)),
			new Event("New Mayor", Items.GOLDEN_HELMET, 0xFFD76B, yearly(3, 27, 0)),
			FISHING_FESTIVAL);
}
