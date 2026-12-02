package dev.skyglass.board;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import java.time.Instant;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class CrimsonReputation {
	enum Faction {
		MAGE("Mage", "Scarleton", Ui.PURPLE, "Pablo · flower every 2 days (+25)"),
		BARBARIAN("Barbarian", "Dragontail", Ui.ORANGE, "Pomtair · Enchanted Bone Meal (+50 daily)");

		final String title, town, tip;
		final int color;
		Faction(String title, String town, int color, String tip) {
			this.title = title; this.town = town; this.color = color; this.tip = tip;
		}
	}

	record Rank(String name, int required) { }
	record Task(String name, int reward) { }
	static final List<Rank> RANKS = List.of(new Rank("Neutral", 0), new Rank("Friendly", 1000), new Rank("Trusted", 3000),
			new Rank("Honored", 7000), new Rank("Hero", 12000));
	static final List<Task> BOSSES = List.of(new Task("Bladesoul", 20), new Task("Barbarian Duke X", 20), new Task("Mage Outlaw", 20),
			new Task("Ashfang", 20), new Task("Magma Boss", 20));
	static final List<Task> KUUDRA = List.of(new Task("Basic", 10), new Task("Hot", 20), new Task("Burning", 30),
			new Task("Fiery", 40), new Task("Infernal", 50));
	static final int QUEST_LIMIT = 5;
	private static final ZoneId RESET_ZONE = ZoneId.of("America/New_York");
	private static final Pattern TOTAL = Pattern.compile("(?i)^(?:(?:neutral|friendly|trusted|honored|hero|reputation)\\s*[:：]?\\s*)?([+-]?[0-9][0-9,]*)(?:\\s*rep(?:utation)?)?$");
	private static final Pattern FORMATTING = Pattern.compile("§.");

	static final class State {
		Map<Faction, Integer> totals = new EnumMap<>(Faction.class);
		Map<Faction, Integer> quests = new EnumMap<>(Faction.class);
		Set<String> checked = new HashSet<>();
		String day = "";
		Faction selected;

		boolean reset(String today) {
			if (today.equals(day)) return false;
			day = today;
			quests.clear();
			checked.clear();
			return true;
		}

		Faction shown() {
			if (selected != null) return selected;
			return totals.containsKey(Faction.BARBARIAN) && !totals.containsKey(Faction.MAGE) ? Faction.BARBARIAN : Faction.MAGE;
		}
	}

	private CrimsonReputation() { }
	static String day(Instant time) { return time.atZone(RESET_ZONE).toLocalDate().toString(); }
	static State current() {
		State state = BoardTracker.crimsonReputation();
		if (!BoardReader.isDemo() && state.reset(day(Instant.now()))) BoardTracker.crimsonChanged();
		return state;
	}

	static boolean observe(State state, TabInfo tab) {
		boolean changed = false;
		for (Faction faction : Faction.values()) {
			String key = faction.title.toLowerCase(java.util.Locale.ROOT) + " reputation";
			var widget = tab.widgets.get(key);
			Integer amount = parseTotal(widget == null ? tab.kv.get(key) : widget.value());
			if (amount == null && widget != null) {
				for (String row : widget.lines()) {
					amount = parseTotal(row);
					if (amount != null) break;
				}
			}
			if (amount != null && !amount.equals(state.totals.get(faction))) {
				state.totals.put(faction, amount);
				changed = true;
			}
		}
		return changed;
	}

	static Integer parseTotal(String line) {
		if (line == null) return null;
		String clean = FORMATTING.matcher(line).replaceAll("").replace('−', '-').replace('\u00a0', ' ').strip();
		var m = TOTAL.matcher(clean);
		if (!m.matches()) return null;
		try { return Integer.valueOf(m.group(1).replace(",", "")); }
		catch (NumberFormatException ignored) { return null; }
	}

	static Rank rank(int total) {
		for (int i = RANKS.size() - 1; i >= 0; i--) if (total >= RANKS.get(i).required()) return RANKS.get(i);
		return new Rank("Below Neutral", 0);
	}
	static Rank next(int total) {
		for (Rank rank : RANKS) if (total < rank.required()) return rank;
		return null;
	}
	static float progress(int total) {
		Rank next = next(total);
		if (next == null) return 1f;
		int from = rank(total).required();
		return next.required() == from ? 0f : Math.clamp((float) (total - from) / (next.required() - from), 0f, 1f);
	}
	static String number(long value) { return String.format(java.util.Locale.ROOT, "%,d", value); }

	public static void render(GuiGraphicsExtractor graphics) {
		if (!GlassConfig.get().crimsonReputationHud || BoardReader.island() != Island.CRIMSON) return;
		State state = current();
		Faction faction = state.shown();
		Integer total = state.totals.get(faction);
		Widget widget = Widget.of("crimson-reputation", Symbols.STAR, faction.color, "Crimson Reputation", 158);
		if (total == null) widget.row(faction.title, "Awaiting tab data").foot("Enable the faction widget in /widget.");
		else {
			Rank goal = next(total);
			widget.bar(faction.title + " · " + rank(total).name(), number(total), progress(total));
			if (goal != null) widget.row("To " + goal.name(), number((long) goal.required() - total));
		}
		widget.row("Town Board · checked", state.quests.getOrDefault(faction, 0) + "/" + QUEST_LIMIT)
				.show(graphics, Minecraft.getInstance().font, graphics.guiWidth() - 165, 190);
	}
}
