package dev.skyglass.garden;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The menus the Garden's cards learn from (6.12.2026), read while they are open - by the scoreboard's menu reader, about twice a second:
 * Crop Milestones (each crop's total), Jacob's Farming Contests and the SkyBlock calendar's months (the contests' crops) and the Loadouts
 * (their names, the worn one).
 */
public final class GardenMenus {
	private GardenMenus() {
	}

	/** "(2/3) Loadouts" - the titles come in lower case. */
	private static final Pattern LOADOUTS = Pattern.compile("^(?:\\((\\d+)/\\d+\\) )?loadouts$");

	/** "late spring, year 442": a month of the calendar. */
	private static final Pattern MONTH = Pattern.compile("^((?:early |late )?(?:spring|summer|autumn|winter)), year (\\d{1,5})$");

	public static boolean wanted(String title) {
		return CONTEST_HISTORY.matcher(title).matches()
			|| title.equals("crop milestones")
			|| title.equals("jacob's farming contests")
			|| LOADOUTS.matcher(title).matches()
			|| MONTH.matcher(title).matches();
	}

	/** {@code names} and {@code lore} by slot, null for an empty one. */
	public static void read(String title, String[] names, List<List<String>> lore) {
		Matcher m = LOADOUTS.matcher(title);
		if (m.matches()) {
			Loadouts.onMenu(m.group(1) == null ? 1 : Integer.parseInt(m.group(1)), names, lore);
		} else {
			Matcher month = MONTH.matcher(title);
			boolean calendar = month.matches();
			boolean history = CONTEST_HISTORY.matcher(title).matches();

			for (int i = 0; i < names.length; i++) {
				if (names[i] != null && lore.get(i) != null) {
					if (history) {
						MedalDistance.remember(names[i], lore.get(i));
					} else if (calendar) {
						Contests.onCalendar(month.group(1), Integer.parseInt(month.group(2)), names[i], lore.get(i));
					} else if (title.equals("crop milestones")) {
						CropCounts.onMenu(names[i], lore.get(i));
					} else {
						Contests.onMenu(names[i], lore.get(i));
					}
				}
			}
		}
	}

	private static final Pattern CONTEST_HISTORY = Pattern.compile("^(?:\\(\\d+/\\d+\\) )?your contests$");
}
