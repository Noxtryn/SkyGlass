package dev.skyglass.events;

import dev.skyglass.board.BoardParser;
import dev.skyglass.inventory.MenuNumbers;
import dev.skyglass.util.Rx;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the Chocolate Factory's menu says (15.12.2026), read from the names and the lore of its items - no game needed, tested. The texts are the
 * SkyHanni-REPO's (constants/regexesModern.json, MIT) and the wiki's; what an upgrade gives follows the wiki's rules:
 * <ul>
 * <li>an employee makes 1 to 7 chocolate per second more per level (Bro 1 ... Dog 7), times the multiplier;</li>
 * <li>Coach Jackrabbit adds 0.01x per level, for good;</li>
 * <li>the Time Tower adds 0.1x per level, for one hour of every eight (a charge takes eight hours) - so an eighth of it counts.</li>
 * </ul>
 * The best upgrade is the one that has paid for itself first.
 */
final class FactoryState {
	/** One item of the menu. */
	record Item(int slot, String name, List<String> lore) {
	}

	enum Kind { EMPLOYEE, COACH, TOWER, SHRINE, BARN, HAND }

	/** Something you can upgrade: its level now, what the next one costs, and the chocolate per second it brings (0: none). */
	record Upgrade(int slot, Kind kind, String name, int level, long cost, double gain) {
		/** Seconds until it has paid for itself; endless for what makes no chocolate. */
		double payback() {
			return gain > 0 ? cost / gain : Double.POSITIVE_INFINITY;
		}
	}

	/** A stray you caught: the slot it stands in and its chocolate (0: something else). */
	record Caught(int slot, String name, long chocolate) {
	}

	private static final String[] EMPLOYEES = {"Bro", "Cousin", "Sis", "Daddy", "Granny", "Uncle", "Dog"};
	private static final Pattern EMPLOYEE = Pattern.compile("^Rabbit (Bro|Cousin|Sis|Daddy|Granny|Uncle|Dog)(?: - (?:\\[(\\d+)].*|Unemployed))?$");
	private static final Pattern TIER = Pattern.compile("^(Rabbit Barn|Hand-Baked Chocolate|Time Tower|Rabbit Shrine|Coach Jackrabbit)(?: ([IVXLC]+))?$");
	private static final Pattern PRICE = Pattern.compile("^([\\d,]+) Chocolate$");
	private static final Pattern PER_SECOND = Pattern.compile("^([\\d.,]+) per second$");
	private static final Pattern MULTIPLIER = Pattern.compile("^Total Multiplier: ([\\d.,]+)x$");
	private static final Pattern ALL_TIME = Pattern.compile("^All-time Chocolate: ([\\d,]+)$");
	private static final Pattern PRESTIGE = Pattern.compile("^Chocolate this Prestige: ([\\d,]+)$");
	private static final Pattern PRESTIGE_NEEDS = Pattern.compile("^Requires ([\\d.,]+[kMB]?) Chocolate this\\b.*");
	private static final Pattern MAX = Pattern.compile("^Max Chocolate: ([\\d.,]+[kMB]?)$");
	private static final Pattern YOUR_BARN = Pattern.compile("^Your Barn: ([\\d,]+)/([\\d,]+) Rabbits$");
	private static final Pattern CHARGES = Pattern.compile("^Charges: (\\d+)/(\\d+)$");
	private static final Pattern STATUS = Pattern.compile("^Status: (ACTIVE|INACTIVE)\\s*(.*)$");
	private static final Pattern NEXT_CHARGE = Pattern.compile("^Next Charge: (.+)$");
	private static final Pattern EGGS = Pattern.compile("^Available eggs: (\\d+)$");
	private static final Pattern EGG_SLOTS = Pattern.compile("^Purchased slots: (\\d+)/\\d+$");
	private static final Pattern EGGS_FULL = Pattern.compile("^All slots in: (.+)$");
	private static final Pattern PLACE = Pattern.compile("^You are #([\\d,]+)\\b.*");
	private static final Pattern UNCLAIMED = Pattern.compile("^You have \\d+ unclaimed rewards?!$");
	private static final Pattern CAUGHT = Pattern.compile("^(.*) CAUGHT!$");
	private static final Pattern PLUS = Pattern.compile("\\+([\\d,]+) Chocolate\\b(?! until)");
	private static final Pattern TIME = Pattern.compile("(\\d+)\\s*([dhms])");

	long chocolate = -1, allTime = -1, prestige = -1, prestigeNeeds = -1, max = -1;
	double perSecond = -1, multiplier = -1;
	int barn = -1, barnMax = -1, barnSlot = -1;
	int charges = -1, chargesMax = -1, towerSlot = -1, towerLevel;
	boolean towerActive;
	/** How long the Time Tower still runs, and until its next charge, in ms; -1 when the menu does not say. */
	long towerLeft = -1, nextCharge = -1;
	int eggs = -1, eggSlots = -1, hitmanSlot = -1;
	String eggsFull = "", place = "";
	final List<Upgrade> upgrades = new ArrayList<>();
	final List<Integer> strays = new ArrayList<>(), golden = new ArrayList<>(), claims = new ArrayList<>();
	final List<Caught> caught = new ArrayList<>();
	/** The upgrade that pays for itself first, and the first of those you can pay now (the same one, or null). */
	Upgrade best, bestNow;

	/** Everything the menu says. */
	static FactoryState read(List<Item> items) {
		FactoryState s = new FactoryState();
		List<Item> sold = new ArrayList<>();
		for (Item i : items) {
			String name = Rx.noCodes(i.name()).strip();
			List<String> lore = new ArrayList<>(i.lore().size());
			for (String l : i.lore()) lore.add(Rx.noCodes(l).strip());
			Matcher m = CAUGHT.matcher(name);
			if (m.matches()) {
				Matcher p = PLUS.matcher(String.join(" ", lore));
				s.caught.add(new Caught(i.slot(), m.group(1), p.find() ? num(p.group(1)) : 0));
				continue;
			}
			if (name.equals("CLICK ME!")) {
				s.strays.add(i.slot());
				continue;
			}
			if (name.startsWith("Golden Rabbit -")) {
				s.strays.add(i.slot());
				s.golden.add(i.slot());
				continue;
			}
			if (EMPLOYEE.matcher(name).matches() || TIER.matcher(name).matches()) sold.add(new Item(i.slot(), name, lore));
			m = PRICE.matcher(name);
			if (m.matches()) s.chocolate = num(m.group(1)); // the big chocolate in the middle: its name is the amount
			for (String l : lore) if (!l.isEmpty()) s.line(i.slot(), l);
		}
		for (Item i : sold) { // the tower first: what an employee brings depends on it
			Matcher m = TIER.matcher(i.name());
			if (m.matches() && m.group(1).equals("Time Tower") && m.group(2) != null) s.towerLevel = MenuNumbers.roman(m.group(2));
		}
		for (Item i : sold) s.sell(i);
		for (Upgrade u : s.upgrades) {
			if (u.gain() <= 0) continue;
			if (s.best == null || u.payback() < s.best.payback()) s.best = u;
			if (u.cost() <= s.chocolate && (s.bestNow == null || u.payback() < s.bestNow.payback())) s.bestNow = u;
		}
		return s;
	}

	private void line(int slot, String l) {
		Matcher m;
		if ((m = PER_SECOND.matcher(l)).matches()) perSecond = BoardParser.number(m.group(1));
		else if ((m = MULTIPLIER.matcher(l)).matches()) multiplier = BoardParser.number(m.group(1));
		else if ((m = ALL_TIME.matcher(l)).matches()) allTime = num(m.group(1));
		else if ((m = PRESTIGE.matcher(l)).matches()) prestige = num(m.group(1));
		else if ((m = PRESTIGE_NEEDS.matcher(l)).matches()) prestigeNeeds = (long) BoardParser.number(m.group(1));
		else if ((m = MAX.matcher(l)).matches()) max = (long) BoardParser.number(m.group(1));
		else if ((m = YOUR_BARN.matcher(l)).matches()) {
			barn = (int) num(m.group(1));
			barnMax = (int) num(m.group(2));
			barnSlot = slot;
		} else if ((m = CHARGES.matcher(l)).matches()) {
			charges = (int) num(m.group(1));
			chargesMax = (int) num(m.group(2));
			towerSlot = slot;
		} else if ((m = STATUS.matcher(l)).matches()) {
			towerActive = m.group(1).equals("ACTIVE");
			towerLeft = towerActive ? millis(m.group(2)) : -1;
		} else if ((m = NEXT_CHARGE.matcher(l)).matches()) nextCharge = millis(m.group(1));
		else if ((m = EGGS.matcher(l)).matches()) {
			eggs = (int) num(m.group(1));
			hitmanSlot = slot;
		} else if ((m = EGG_SLOTS.matcher(l)).matches()) eggSlots = (int) num(m.group(1));
		else if ((m = EGGS_FULL.matcher(l)).matches()) eggsFull = m.group(1).equals("NOW") ? "" : m.group(1);
		else if ((m = PLACE.matcher(l)).matches()) place = "#" + m.group(1);
		else if (UNCLAIMED.matcher(l).matches()) claims.add(slot);
	}

	/** An employee or an upgrade; one at its highest level (or still locked) costs nothing and is left out of the upgrades. */
	private void sell(Item i) {
		Matcher e = EMPLOYEE.matcher(i.name()), t = TIER.matcher(i.name());
		boolean employee = e.matches();
		if (!employee && !t.matches()) return;
		int level = employee ? e.group(2) == null ? 0 : Integer.parseInt(e.group(2)) : t.group(2) == null ? 0 : MenuNumbers.roman(t.group(2));
		Kind kind = employee ? Kind.EMPLOYEE : switch (t.group(1)) {
			case "Rabbit Barn" -> Kind.BARN;
			case "Time Tower" -> Kind.TOWER;
			case "Rabbit Shrine" -> Kind.SHRINE;
			case "Coach Jackrabbit" -> Kind.COACH;
			default -> Kind.HAND;
		};
		levels.add(new int[] {i.slot(), level});
		long cost = cost(i.lore());
		if (cost <= 0) return;
		double raw = perSecond > 0 ? perSecond / (multiplier > 0 ? multiplier : 1) : 0; // before every multiplier
		double gain = switch (kind) {
			case EMPLOYEE -> (1 + java.util.Arrays.asList(EMPLOYEES).indexOf(e.group(1))) * Math.max(1, usual());
			case COACH -> raw * 0.01;
			case TOWER -> raw * 0.1 / 8;
			default -> 0;
		};
		upgrades.add(new Upgrade(i.slot(), kind, employee ? "Rabbit " + e.group(1) : t.group(1), level, cost, gain));
	}

	/** {slot, level} of everything that has one, also at its highest. */
	final List<int[]> levels = new ArrayList<>();

	/** The multiplier without the Time Tower that runs right now: an employee stays, the tower does not. */
	private double usual() {
		double m = multiplier > 0 ? multiplier : 1;
		return towerActive ? Math.max(1, m - 0.1 * towerLevel) : m;
	}

	/** The chocolate on the line after "Cost"; -1 without one. */
	private static long cost(List<String> lore) {
		for (int i = 0; i + 1 < lore.size(); i++) {
			if (!lore.get(i).equals("Cost")) continue;
			Matcher m = PRICE.matcher(lore.get(i + 1));
			if (m.matches()) return num(m.group(1));
		}
		return -1;
	}

	/** Milliseconds until you have {@code amount}; 0 when you do, -1 when it cannot be said. */
	long until(long amount) {
		if (chocolate < 0) return -1;
		if (chocolate >= amount) return 0;
		return perSecond > 0 ? (long) ((amount - chocolate) / perSecond * 1000) : -1;
	}

	/** "7h 59m", "59m58s", "5h" in ms. "5h" alone may be all but six hours: the part not told is added. -1 when it is no time. */
	static long millis(String s) {
		Matcher m = TIME.matcher(s.toLowerCase(Locale.ROOT));
		long sum = 0, last = 0;
		while (m.find()) {
			last = switch (m.group(2)) {
				case "d" -> 86_400_000L;
				case "h" -> 3_600_000L;
				case "m" -> 60_000L;
				default -> 1000L;
			};
			sum += Long.parseLong(m.group(1)) * last;
		}
		return last == 0 ? -1 : last > 1000 ? sum + last : sum;
	}

	private static long num(String s) {
		try {
			return Long.parseLong(s.replace(",", ""));
		} catch (NumberFormatException e) {
			return 0;
		}
	}
}
