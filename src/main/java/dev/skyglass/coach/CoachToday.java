package dev.skyglass.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The list of today: what the planner knows by itself (commissions, forge, what can be made) and the dailies of {@code daily.json} that are
 * open to you - those you tick yourself. They start anew with Hypixel's day. Plain code.
 */
final class CoachToday {
	private CoachToday() {
	}

	/** One line; {@code own}: you tick it, else the game says it. {@code item}: what it is about, for its picture ("" - the area's sign). */
	record Item(String id, String title, String why, Area area, boolean done, boolean own, String item, String go, String guide) {
	}

	/** Today's list, the open ones first; {@code auto}: what the planner knows ({text, done, item id}). */
	static List<Item> list(CoachFacts f, CoachData d, CoachStore.Profile p, String day, List<Object[]> auto) {
		List<Item> open = new ArrayList<>(), done = new ArrayList<>();
		int n = 0;
		for (Object[] a : auto) {
			String text = ((String) a[0]).replaceAll("\\s{2,}", " · ");
			boolean mining = text.startsWith("Commissions");
			if (mining && f.atLeast("hotm") < 1) continue; // not in the Dwarven Mines yet
			Item i = new Item("auto:" + n++, text, "", mining ? Area.MINING : Area.ECONOMY, (Boolean) a[1], false, a[2] == null ? "" : (String) a[2], mining ? "warp:mines" : "", mining ? "dwarven-mines" : "forge");
			(i.done() ? done : open).add(i);
		}
		for (CoachData.Daily x : d.daily) {
			if (!Need.all(x.when(), f).yes()) continue; // not open to you, or nothing says it is
			boolean ticked = day.equals(p.day) && p.daily.contains(x.id());
			Item i = new Item("day:" + x.id(), x.title(), x.why(), x.area(), ticked, true, "", x.go(), x.guide());
			(ticked ? done : open).add(i);
		}
		open.addAll(done);
		return open;
	}

	/** How many are done and how many there are. */
	static int[] count(List<Item> items) {
		int n = 0;
		for (Item i : items) if (i.done()) n++;
		return new int[] {n, items.size()};
	}

	/** Whether something of the profile was ever read (else the window says what to open first). */
	static boolean empty(CoachFacts f) {
		for (Map.Entry<String, Double> e : f.nums.entrySet()) if (!f.typed.contains(e.getKey())) return false;
		return true;
	}
}
