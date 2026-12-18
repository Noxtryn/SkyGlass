package dev.skyglass.garden;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * What SkyGlass knows about the Garden of one SkyBlock profile (6.12.2026) - kept with the scoreboard's numbers in board-state.json
 * ({@link dev.skyglass.board.BoardTracker#garden}). Plain data, read and written by {@link CropCounts}, {@link Loadouts},
 * {@link FarmLog} and {@link GardenHud}.
 */
public final class GardenState {
	/** The crops collected for the milestones, by the crop's enum name: the Crop Milestones menu's "Total", counted on while you farm. */
	public Map<String, Long> crops = new TreeMap<>();
	/** The last crops per hour seen while you farmed a crop. */
	public Map<String, Long> rates = new TreeMap<>();
	/** The loadouts' names by the page of their menu (from 1), and the one you wear ("" - not known). */
	public Map<Integer, List<String>> loadouts = new TreeMap<>();
	public String wearing = "";
	/** Per day ("2026-12-06"): the blocks broken on the Garden and the milliseconds spent farming. The last {@link FarmLog#KEEP} days. */
	public Map<String, long[]> days = new TreeMap<>();
	/** The plots with a spray on them, by name ("Plot - 5") - when it is over (real ms), as the tab list said while you stood there. */
	public Map<String, Long> sprays = new TreeMap<>();
	/** Jacob's contests as his menu or the calendar named them: the real time one starts, as text - its crops' enum names, the one with the clover first. */
	public Map<String, List<String>> contests = new TreeMap<>();

	public Map<String, MedalDistance.Cutoffs> medals = new TreeMap<>();
}
