package dev.skyglass.board;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.events.CrimsonAlerts;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import java.time.Instant;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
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
	public record Boss(String name, String area, String tip, int x, int y, int z) {
		public net.minecraft.world.phys.Vec3 position() { return new net.minecraft.world.phys.Vec3(x, y, z); }
	}
	enum QuestStatus {
		ACTIVE("In progress"), READY("Claim reward"), CLAIMED("Claimed");

		final String label;
		QuestStatus(String label) { this.label = label; }
	}
	record Quest(String name, String objective, int reward, QuestStatus status) { }
	private static final Pattern QUEST_NAME = Pattern.compile(
			"(?i)^(?:(?:\\[([DCBAS])\\]|([DCBAS])[- ]Tier)\\s*[:–-]?\\s*)?(Fishing|Fetch|Mini[ -]?boss|Rescue|Dojo|Kuudra)(?:\\s+Quest)?(?:\\s+\\(([DCBAS])\\))?$");
	private static final Pattern QUEST_REWARD = Pattern.compile("(?i)\\+?([0-9][0-9,]*)\\s+(?:[\\p{So}\\p{Co}\\p{Cn}]\\s+)*(?:(?:Mage|Barbarian)\\s+)?Reputation\\b");
	static final List<Rank> RANKS = List.of(new Rank("Neutral", 0), new Rank("Friendly", 1000), new Rank("Trusted", 3000),
			new Rank("Honored", 7000), new Rank("Hero", 12000));
	public static final List<Boss> BOSSES = List.of(
			new Boss("Bladesoul", "Stronghold", "Back away from the expanding skull ring.", -295, 83, -518),
			new Boss("Barbarian Duke X", "The Bastion", "Stay in the arena and dodge the purple leap marker.", -535, 117, -904),
			new Boss("Mage Outlaw", "Courtyard", "Stop attacking during the blue shield. Kill summoned skulls.", -185, 105, -865),
			new Boss("Ashfang", "Ruins of Ashfang", "Fire Blazing Souls at Ashfang. Lure Followers into gravity orbs.", -485, 137, -1016),
			new Boss("Magma Boss", "Magma Chamber", "Kill the small Magmas during splits, then chase the boss.", -368, 63, -779));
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
		Set<Faction> rescueBriefed = new HashSet<>();
		Map<String, Long> npcCompletedAt = new TreeMap<>();
		Map<Integer, Quest> townBoard = new TreeMap<>();
		Map<DojoProgress.Trial, DojoProgress.Result> dojo = new EnumMap<>(DojoProgress.Trial.class);
		Faction boardFaction;
		String day = "";
		Faction selected;

		boolean reset(String today) {
			if (today.equals(day)) return false;
			day = today;
			quests.clear();
			checked.clear();
			rescueBriefed.clear();
			townBoard.clear();
			boardFaction = null;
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

	static String questCategory(String menuTitle) {
		return switch (menuTitle) {
			case "fishing" -> "Fishing";
			case "fetch" -> "Fetch";
			case "wanted", "miniboss" -> "Miniboss";
			case "rescue" -> "Rescue";
			case "dojo" -> "Dojo";
			case "kuudra" -> "Kuudra";
			default -> null;
		};
	}

	static Quest parseQuest(MenuData.Item item) { return parseQuest(item, null); }

	static Quest parseQuest(MenuData.Item item, String category) {
		String title = clean(item.name()).replace("Ⓓ", "[D]").replace("Ⓒ", "[C]")
				.replace("Ⓑ", "[B]").replace("Ⓐ", "[A]").replace("Ⓢ", "[S]");
		var name = QUEST_NAME.matcher(title);
		boolean named = name.matches();
		boolean poster = !named && category != null && title.matches("^\\[[DCBAS]]\\s+.+");
		if (!named && !poster) return null;
		String tier = poster ? title.substring(1, 2)
				: name.group(1) != null ? name.group(1) : name.group(2) != null ? name.group(2) : name.group(4);
		int reward = tier == null ? 0 : switch (tier.toUpperCase(Locale.ROOT)) {
			case "D" -> 30;
			case "C" -> 50;
			case "B" -> 75;
			case "A" -> 100;
			case "S" -> 125;
			default -> 0;
		};
		String objective = "";
		QuestStatus status = QuestStatus.ACTIVE;
		boolean reputationLore = false;
		for (String lore : item.lore()) {
			String row = clean(lore);
			String lower = row.toLowerCase(Locale.ROOT);
			var points = QUEST_REWARD.matcher(row);
			if (points.find()) {
				Integer parsed = parseTotal(points.group(1));
				if (parsed != null) {
					reputationLore = true;
					reward = parsed;
				}
			} else if (lower.contains("already claimed") || lower.matches("rewards? claimed[!.]?")) {
				status = QuestStatus.CLAIMED;
			} else if (status != QuestStatus.CLAIMED && (lower.matches("(?:(?:left|right)[ -])?click to claim(?: (?:your )?rewards?)?[!.]?") || lower.matches("quest complete(?:d)?[!.]?"))) {
				status = QuestStatus.READY;
			} else if (lower.startsWith("objective:") || lower.startsWith("progress:")) {
				objective = objective.isEmpty() ? row : objective + " · " + row;
			} else if (objective.isEmpty() && lower.matches("^(catch|fish up|bring|give|defeat|kill|rescue|complete|score|deliver) .+")) {
				objective = row;
			}
		}
		if (poster && !reputationLore) return null;
		if (poster && objective.isEmpty()) objective = title.substring(4);
		return new Quest(poster ? category : name.group(3), objective, reward, status);
	}

	private static final Pattern FETCH_NEED = Pattern.compile(
			"(?i)^(?:(?:objective:|bring|give|deliver)\\s+)?(?:(?<amount>[0-9][0-9,]*)\\s*[x×]?\\s+|(?<compact>[0-9][0-9,]*)[x×]\\s*)(?<item>[a-z][a-z0-9 '’-]+?)(?: to (?:the )?town board)?[.]?$");
	private static final Pattern FETCH_NAME = Pattern.compile("(?i)^(?<item>[a-z][a-z0-9 '’-]+?)\\s+[x×](?<amount>[0-9][0-9,]*)[.]?$");

	record Supply(String name, int count) {
		dev.skyglass.planner.ForgeData.Ing ingredient() {
			String id = dev.skyglass.data.Icons.idOf(name);
			return id == null || !id.matches("[A-Z0-9_]+") ? null : new dev.skyglass.planner.ForgeData.Ing(id, count);
		}
	}

	static Supply fetchSupply(Quest quest) {
		if (quest == null || !quest.name().equalsIgnoreCase("Fetch") || quest.status() != QuestStatus.ACTIVE) return null;
		for (String line : quest.objective().split(" · ")) {
			var need = FETCH_NEED.matcher(line);
			if (need.matches()) {
				String amount = need.group("amount") == null ? need.group("compact") : need.group("amount");
				Integer count = parseTotal(amount);
				if (count != null && count > 0) return new Supply(need.group("item"), count);
			}
			var name = FETCH_NAME.matcher(line);
			if (name.matches()) {
				Integer count = parseTotal(name.group("amount"));
				if (count != null && count > 0) return new Supply(name.group("item"), count);
			}
		}
		return null;
	}

	static void observeTownBoard(Map<Integer, MenuData.Item> items, String title) {
		Map<Integer, Quest> quests = new TreeMap<>();
		String category = questCategory(title);
		items.forEach((slot, item) -> {
			Quest quest = parseQuest(item, category);
			if (quest != null) {
				int key = category == null ? slot : 100 + List.of("Fishing", "Fetch", "Miniboss", "Rescue", "Dojo", "Kuudra").indexOf(category) * 54 + slot;
				quests.put(key, quest);
			}
		});
		if (quests.isEmpty() || quests.size() > QUEST_LIMIT) return;
		State state = current();
		Faction faction = title.contains("barbarian") ? Faction.BARBARIAN : title.contains("mage") ? Faction.MAGE
				: items.values().stream().flatMap(item -> item.lore().stream()).map(CrimsonReputation::clean)
						.map(line -> line.toLowerCase(Locale.ROOT))
						.filter(line -> line.contains("barbarian reputation") || line.contains("mage reputation"))
						.findFirst().map(line -> line.contains("barbarian reputation") ? Faction.BARBARIAN : Faction.MAGE)
						.orElseGet(state::shown);
		if (category != null && faction == state.boardFaction) {
			state.townBoard.forEach((key, quest) -> {
				if (!quest.name().equalsIgnoreCase(category)) quests.putIfAbsent(key, quest);
			});
		}
		if (quests.size() > QUEST_LIMIT || (quests.equals(state.townBoard) && faction == state.boardFaction)) return;
		if (faction == state.boardFaction) {
			for (var entry : quests.entrySet()) {
				Quest before = state.townBoard.get(entry.getKey());
				Quest after = entry.getValue();
				if (before != null && before.name().equals(after.name()) && before.status() != after.status()
						&& after.status() != QuestStatus.ACTIVE) {
					success(after.status() == QuestStatus.CLAIMED ? "Reward claimed" : "Quest complete", after.name());
					break;
				}
			}
		}
		state.townBoard = quests;
		state.boardFaction = faction;
		BoardTracker.crimsonChanged();
	}

	static void observeDialogue(String line) {
		if (BoardReader.island() != Island.CRIMSON) return;
		String npc = switch (line) {
			case "[NPC] Pablo: Thank you for supporting my passion.", "[NPC] Pablo: Great, back to painting!" -> "Pablo";
			case "[NPC] Avorius: Thanks for the gift. I really appreciate it. Of course I won't be drinking that." -> "Avorius";
			default -> null;
		};
		if (npc != null) {
			var state = current();
			long now = System.currentTimeMillis();
			if (now - state.npcCompletedAt.getOrDefault(npc, 0L) > 10_000) {
				state.npcCompletedAt.put(npc, now);
				BoardTracker.crimsonChanged();
				success("Reputation quest complete", npc);
			}
			return;
		}
		if (!line.startsWith("[NPC] Rescue Recruiter: Perfect!")) return;
		Faction faction = line.contains("at the Cathedral area") ? Faction.BARBARIAN
				: line.contains("at the The Bastion area") ? Faction.MAGE : null;
		if (faction != null && current().rescueBriefed.add(faction)) BoardTracker.crimsonChanged();
	}

	private record Success(State profile, String label, String detail, long at) { }
	private static Success latest;

	public static void success(String label, String detail) {
		if (!BoardReader.isDemo()) latest = new Success(current(), label, detail, System.currentTimeMillis());
	}

	static boolean hasBoard(State state, Faction faction) {
		return !state.townBoard.isEmpty() && state.boardFaction == faction;
	}


	private static String clean(String line) {
		return FORMATTING.matcher(line).replaceAll("").replace('−', '-').replace(' ', ' ').strip();
	}

	static Integer parseTotal(String line) {
		if (line == null) return null;
		String clean = clean(line);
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
		var config = GlassConfig.get();
		if (BoardReader.island() != Island.CRIMSON || (!config.crimsonReputationHud && !config.crimsonSuccess)) return;
		Success result = latest;
		if (config.crimsonSuccess && result != null && result.profile() == BoardTracker.crimsonReputation()) renderSuccess(graphics, result);
		if (!config.crimsonReputationHud) return;
		State state = current();
		Faction faction = state.shown();
		Integer total = state.totals.get(faction);
		Widget widget = Widget.of("crimson-reputation", Symbols.STAR, faction.color, "Crimson Reputation", 176);
		if (total == null) widget.row(faction.title, "Awaiting tab data").foot("Enable the faction widget in /widget.");
		else {
			Rank goal = next(total);
			widget.bar(faction.title + " · " + rank(total).name(), number(total), progress(total));
			if (goal != null) widget.row("To " + goal.name(), number((long) goal.required() - total));
		}
		if (hasBoard(state, faction)) {
			long done = state.townBoard.values().stream().filter(q -> q.status() != QuestStatus.ACTIVE).count();
			long ready = state.townBoard.values().stream().filter(q -> q.status() == QuestStatus.READY).count();
			widget.row("Town Board", done + "/" + state.townBoard.size());
			if (ready > 0) widget.row("Rewards to claim", Long.toString(ready));
		} else {
			widget.row("Town Board · checked", state.quests.getOrDefault(faction, 0) + "/" + QUEST_LIMIT);
		}
		String nearby = CrimsonAlerts.nearby();
		if (nearby != null) {
			var health = CrimsonAlerts.nearbyHealth();
			if (health == null) widget.row("Nearby boss", nearby);
			else if (health.fraction() >= 0) widget.bar(nearby, health.text(), health.fraction());
			else widget.row(nearby, health.text() + " HP");
		}
		widget.show(graphics, Minecraft.getInstance().font, graphics.guiWidth() - 183, 190);
	}

	private static void renderSuccess(GuiGraphicsExtractor graphics, Success result) {
		long age = System.currentTimeMillis() - result.at();
		if (age < 0 || age >= 2600 || !Fx.light()) return;
		float fade = Math.min(1f, Math.min(age / 180f, (2600 - age) / 350f));
		var font = Minecraft.getInstance().font;
		String label = "✓ " + result.label() + " · " + result.detail();
		int w = font.width(label) + 22;
		int x = (graphics.guiWidth() - w) / 2;
		int y = 16 - Math.round(7 * (1 - fade));
		Theme.colorCard(graphics, x, y, w, 22, 8, Ui.GREEN, fade, 200);
		Glass.outline(graphics, x, y, w, 22, 8, Ui.argb(Math.round(100 * fade), Ui.GREEN));
		graphics.text(font, label, x + 11, y + 7, Ui.argb(Math.round(255 * fade), Ui.LABEL), false);
	}
}
