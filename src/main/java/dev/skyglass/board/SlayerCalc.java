package dev.skyglass.board;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Slayer maths: boss tables, level thresholds and a tracker that watches the sidebar's quest block (and the chat) and works out
 * kills left, time to the boss, bosses per hour and bosses until the next slayer level. Pure Java, no Minecraft classes.
 */
public final class SlayerCalc {
	private SlayerCalc() {
	}

	public enum Type {
		REVENANT("Revenant Horror", "Zombie", new int[] {5, 25, 100, 500, 1500}, new long[] {2000, 7500, 20000, 50000, 100000},
				new long[] {5, 15, 200, 1000, 5000, 20000, 100000, 400000, 1000000}),
		TARANTULA("Tarantula Broodfather", "Spider", new int[] {5, 25, 100, 500, 1500}, new long[] {2000, 7500, 20000, 50000, 100000},
				new long[] {10, 25, 200, 1000, 5000, 20000, 100000, 400000, 1000000}),
		SVEN("Sven Packmaster", "Wolf", new int[] {5, 25, 100, 500, 1500}, new long[] {2000, 7500, 20000, 50000, 100000},
				new long[] {10, 30, 250, 1500, 5000, 20000, 100000, 400000, 1000000}),
		VOID("Voidgloom Seraph", "Enderman", new int[] {5, 25, 100, 500}, new long[] {2000, 7500, 20000, 50000},
				new long[] {10, 30, 250, 1500, 5000, 20000, 100000, 400000, 1000000}),
		INFERNO("Inferno Demonlord", "Blaze", new int[] {5, 25, 100, 500}, new long[] {10000, 25000, 60000, 150000},
				new long[] {10, 30, 250, 1500, 5000, 20000, 100000, 400000, 1000000}),
		VAMPIRE("Riftstalker Bloodfiend", "Vampire", new int[] {10, 25, 60, 120, 160}, new long[] {2000, 4000, 5000, 7000, 10000},
				new long[] {20, 75, 240, 840, 2400});

		public final String boss;
		public final String shortName;
		final int[] xp;
		final long[] cost;
		final long[] levels;

		Type(String boss, String shortName, int[] xp, long[] cost, long[] levels) {
			this.boss = boss;
			this.shortName = shortName;
			this.xp = xp;
			this.cost = cost;
			this.levels = levels;
		}

		public int maxLevel() {
			return levels.length;
		}

		/** Slayer XP for killing a boss of this tier (0 if unknown). */
		public int bossXp(int tier) {
			return tier >= 1 && tier <= xp.length ? xp[tier - 1] : 0;
		}

		/** What the quest of this tier costs (0 if unknown): coins, or Motes for the Rift's Bloodfiend (see {@link #motes}). */
		public long spawnCost(int tier) {
			return tier >= 1 && tier <= cost.length ? cost[tier - 1] : 0;
		}

		/** The quest is paid in Motes (the Rift), not in coins (1.57.0: it was taken off the coin profit). */
		public boolean motes() {
			return this == VAMPIRE;
		}

		/** Level for a total XP: 0 .. maxLevel. */
		public int levelFor(double totalXp) {
			int lvl = 0;
			for (long need : levels) if (totalXp >= need) lvl++;
			return lvl;
		}

		/** XP missing for the next level, or -1 at the top. */
		public double xpToNext(double totalXp) {
			int lvl = levelFor(totalXp);
			return lvl >= levels.length ? -1 : levels[lvl] - totalXp;
		}

		/** Total XP at which a level starts (level 0 = 0). */
		public long xpAt(int level) {
			return level <= 0 ? 0 : levels[Math.min(level, levels.length) - 1];
		}
	}

	private static final Pattern ROMAN_TAIL = Pattern.compile("\\b(I{1,3}|IV|V)\\s*$");

	/** The slayer a sidebar boss line or a word like "Zombie" belongs to; null if it is none of them. */
	public static Type typeOf(String name) {
		if (name == null) return null;
		String n = name.toLowerCase(Locale.ROOT);
		if (n.contains("horror") || n.contains("revenant") || n.contains("zombie")) return Type.REVENANT;
		if (n.contains("broodfather") || n.contains("tarantula") || n.contains("spider")) return Type.TARANTULA;
		if (n.contains("packmaster") || n.contains("sven") || n.contains("wolf")) return Type.SVEN;
		if (n.contains("seraph") || n.contains("voidgloom") || n.contains("enderman")) return Type.VOID;
		if (n.contains("demonlord") || n.contains("inferno") || n.contains("blaze")) return Type.INFERNO;
		if (n.contains("bloodfiend") || n.contains("riftstalker") || n.contains("vampire")) return Type.VAMPIRE;
		return null;
	}

	/** Roman numeral at the end ("Revenant Horror IV" -> 4); 0 if there is none. */
	public static int tierOf(String boss) {
		if (boss == null) return 0;
		Matcher m = ROMAN_TAIL.matcher(boss.trim());
		if (!m.find()) return 0;
		return switch (m.group(1)) {
			case "I" -> 1;
			case "II" -> 2;
			case "III" -> 3;
			case "IV" -> 4;
			case "V" -> 5;
			default -> 0;
		};
	}

	public enum Phase { NONE, GRIND, BOSS, SLAIN }

	/** Everything the panel needs, already computed. Unknown numbers are NaN / -1. */
	public record Info(Type type, int tier, Phase phase, double cur, double max, boolean unitKills, double remaining, double perKill, int killsLeft,
					   double killsPerMin, long etaMs, long fightMs, long lastKillMs, int bosses, double bossesPerHour, long avgQuestMs,
					   int bossXp, long coinsPerBoss, long coinsSpent, double sessionXp, double xpPerHour,
					   double totalXp, int level, double xpToNext, int bossesToNext, long coinsToNext, boolean maxed) {
	}

	/** 6.4: how old the last kill may be, how many there have to be and within what time, how long a boss can stand and how long the way from Maddox may take. */
	static final long LAST_MS = 2 * 60_000L, KILLS_MS = 3 * 60_000L, BOSS_MS = 6 * 60_000L, WAY_MS = 2 * 60_000L, SLAIN_MS = 60_000L;
	static final int KILLS = 3;
	private static final Pattern QUEST_COMPLETE = Pattern.compile("^\\s*SLAYER QUEST COMPLETE!?\\s*$");
	private static final Pattern QUEST_STARTED = Pattern.compile("^\\s*SLAYER QUEST STARTED!?\\s*$");
	private static final Pattern QUEST_FAILED = Pattern.compile("^\\s*SLAYER QUEST FAILED!?\\s*$");
	private static final Pattern NEXT_LVL = Pattern.compile("([A-Za-z' ]+?)\\s*(?:Slayer\\s*)?LVL\\s*(\\d+)\\s*[-–]\\s*(?:Next LVL in\\s*([\\d,]+)\\s*XP|LVL MAXED OUT)", Pattern.CASE_INSENSITIVE);

	/** Watches one slayer quest after the other and keeps session totals. Feed it every board update and every chat line. */
	public static final class Tracker {
		private Type type;
		private int tier;
		private Phase phase = Phase.NONE;
		private double cur = -1;
		private double max = -1;
		private boolean unitKills;
		private long questStart;
		private long bossStart;
		private boolean counted;
		private final ArrayList<double[]> events = new ArrayList<>(); // {time, xp gained}
		private int bosses;
		private long coinsSpent;
		private double sessionXp;
		private long totalQuestMs;
		private int timedQuests;
		private long lastKillMs = -1;
		private long slainAt;
		private long firstQuestAt;
		/** 6.4: when the chat said that you took a quest; 0: that quest is over. */
		private long startedAt;
		private final Map<Type, Double> known = new EnumMap<>(Type.class);
		private Runnable onKnownChanged = () -> {
		};

		public void setOnKnownChanged(Runnable r) {
			onKnownChanged = r == null ? () -> {
			} : r;
		}

		public Map<Type, Double> known() {
			return known;
		}

		public void setKnownXp(Type t, double xp) {
			if (t == null || xp < 0) return;
			known.put(t, xp);
			onKnownChanged.run();
		}

		public boolean active() {
			return phase != Phase.NONE;
		}

		/**
		 * 6.4 (the owner: only when hard signs show that you do slayer): the one answer for everything that shows itself "while slaying". A quest that is merely
		 * open says nothing - it may be days old, and it comes back with every warp. It counts while its boss is up, a minute after that was slain, on the
		 * way from Maddox (the chat said you took it), and once its bar moved three times in three minutes, until two minutes after the last kill.
		 */
		public boolean doing() {
			return doing(LAST_MS);
		}

		/**
		 * The same where you are (26.12.2026, for every island since 27.12.): only where this quest is done, see {@link Island#supportsSlayer(Type)}. The Glacite Mutts
		 * of the mineshafts are wolves and fill an old Sven quest all by themselves, the spiders of the Catacombs one for the Broodfather.
		 */
		public boolean doing(Island here) {
			return doing(here, LAST_MS);
		}

		/** Both: where you are, and another age for the last kill. */
		public boolean doing(Island here, long last) {
			return fits(here) && doing(last);
		}

		/** Whether the quest of now (or the last one) is done here. */
		public boolean fits(Island here) {
			return here.supportsSlayer(type);
		}

		/** The same with another age for the last kill. */
		public boolean doing(long last) {
			long now = Rates.now();
			switch (phase) {
				case NONE -> {
					return false;
				}
				case BOSS -> {
					return now - bossStart < BOSS_MS;
				}
				case SLAIN -> {
					return now - slainAt < SLAIN_MS;
				}
				default -> {
					if (startedAt > 0 && now - startedAt < WAY_MS) return true;
					int n = events.size();
					return n >= KILLS && now - events.get(n - 1)[0] < last && events.get(n - 1)[0] - events.get(n - KILLS)[0] < KILLS_MS;
				}
			}
		}

		/** Session numbers start over (known total XP stays). */
		public void resetSession() {
			bosses = 0;
			coinsSpent = 0;
			sessionXp = 0;
			totalQuestMs = 0;
			timedQuests = 0;
			lastKillMs = -1;
			firstQuestAt = 0;
		}

		private void newQuest() {
			questStart = Rates.now();
			if (firstQuestAt == 0) firstQuestAt = questStart;
			bossStart = 0;
			counted = false;
			events.clear();
			cur = -1;
		}

		/** Reads the quest block of the sidebar (call whenever the board is read; cheap). */
		public void update(BoardState st) {
			update(st, Island.UNKNOWN);
		}

		/** The same where you are: what the mobs of a dungeon or of the mines give an old quest is no sign of slayer afterwards either, and says nothing about your pace. */
		public void update(BoardState st, Island here) {
			if (st == null || !st.hasSlayer()) {
				phase = Phase.NONE; // no quest block on the sidebar: nothing is active (session totals stay)
				return;
			}
			Type t = typeOf(st.slayerBoss);
			int ti = tierOf(st.slayerBoss);
			boolean fresh = phase == Phase.NONE || t != type || ti != tier;
			if (fresh && t != null) {
				type = t;
				tier = ti;
				newQuest();
			} else if (phase == Phase.NONE) {
				newQuest();
			}
			String status = st.slayerStatus == null ? "" : st.slayerStatus.toLowerCase(Locale.ROOT);
			if (st.slayerNeeded > 0) {
				unitKills = status.contains("kill");
				if (phase == Phase.SLAIN) newQuest();
				if (cur >= 0 && st.slayerCurrent < cur - 0.5) newQuest(); // the bar restarted: a new quest
				if (cur >= 0 && st.slayerCurrent > cur && fits(here)) {
					events.add(new double[] {Rates.now(), st.slayerCurrent - cur});
					if (events.size() > 16) events.remove(0);
				}
				cur = st.slayerCurrent;
				max = st.slayerNeeded;
				phase = Phase.GRIND;
			} else if (status.contains("slay the boss")) {
				if (phase != Phase.BOSS) bossStart = Rates.now();
				phase = Phase.BOSS;
				if (max > 0) cur = max;
			} else if (status.contains("boss slain")) {
				if (phase != Phase.SLAIN) bossSlain();
				phase = Phase.SLAIN;
			}
		}

		private void bossSlain() {
			if (counted) return;
			counted = true;
			bosses++;
			startedAt = 0;
			long now = Rates.now();
			slainAt = now;
			lastKillMs = bossStart > 0 ? now - bossStart : -1;
			if (questStart > 0) {
				totalQuestMs += now - questStart;
				timedQuests++;
			}
			if (type != null) {
				int xp = type.bossXp(tier);
				sessionXp += xp;
				if (!type.motes()) coinsSpent += type.spawnCost(tier); // Motes are no coins: not off the coin profit
				Double k = known.get(type);
				if (k != null && xp > 0) {
					known.put(type, k + xp);
					onKnownChanged.run();
				}
			}
		}

		/** Chat lines: quest started / complete / failed and the "LVL n - Next LVL in x XP" line. */
		public void onChat(String msg) {
			if (msg == null) return;
			String m = BoardParser.clean(msg);
			if (QUEST_STARTED.matcher(m).matches()) {
				if (phase == Phase.NONE || phase == Phase.SLAIN) newQuest();
				startedAt = Rates.now();
				return;
			}
			if (QUEST_COMPLETE.matcher(m).matches()) {
				if (type != null && phase != Phase.NONE) {
					bossSlain();
					phase = Phase.SLAIN;
				}
				return;
			}
			if (QUEST_FAILED.matcher(m).matches()) {
				phase = Phase.NONE;
				counted = true;
				startedAt = 0;
				return;
			}
			Matcher n = NEXT_LVL.matcher(m);
			if (n.find()) {
				Type t = typeOf(n.group(1));
				if (t == null) t = type;
				if (t == null) return;
				int lvl;
				try {
					lvl = Integer.parseInt(n.group(2));
				} catch (NumberFormatException e) {
					return;
				}
				if (n.group(3) != null) {
					double next = BoardParser.number(n.group(3));
					if (!Double.isNaN(next) && lvl >= 0 && lvl < t.maxLevel()) setKnownXp(t, t.levels[lvl] - next);
				} else if (lvl >= t.maxLevel()) {
					setKnownXp(t, Math.max(known.getOrDefault(t, 0.0), t.levels[t.maxLevel() - 1]));
				}
			}
		}

		/** Median of recent per-kill XP jumps; the big minibosses do not drag it. */
		private double perKill() {
			if (events.isEmpty()) return Double.NaN;
			List<Double> d = new ArrayList<>();
			int from = Math.max(0, events.size() - 9);
			for (int i = from; i < events.size(); i++) d.add(events.get(i)[1]);
			Collections.sort(d);
			return d.get(d.size() / 2);
		}

		/** Kills per minute from the spacing of the last jumps (needs two). */
		private double killsPerMin() {
			int n = Math.min(events.size(), 8);
			if (n < 2) return Double.NaN;
			double t0 = events.get(events.size() - n)[0];
			double t1 = events.get(events.size() - 1)[0];
			if (t1 - t0 < 1500) return Double.NaN;
			return (n - 1) / ((t1 - t0) / 60000.0);
		}

		public Info info() {
			if (phase == Phase.NONE && type == null) return null;
			long now = Rates.now();
			double remaining = max > 0 && cur >= 0 ? Math.max(0, max - cur) : Double.NaN;
			double pk = unitKills ? 1 : perKill();
			int killsLeft = -1;
			if (!Double.isNaN(remaining) && !Double.isNaN(pk) && pk > 0) killsLeft = (int) Math.ceil(remaining / pk);
			double kpm = killsPerMin();
			long eta = killsLeft >= 0 && !Double.isNaN(kpm) && kpm > 0 ? (long) (killsLeft / kpm * 60000) : -1;
			long fight = phase == Phase.BOSS && bossStart > 0 ? now - bossStart : -1;
			double hours = firstQuestAt > 0 ? (now - firstQuestAt) / 3_600_000.0 : 0;
			double bph = bosses > 0 && hours > 0.0028 ? bosses / hours : Double.NaN;
			double xph = sessionXp > 0 && hours > 0.0028 ? sessionXp / hours : Double.NaN;
			long avgQuest = timedQuests > 0 ? totalQuestMs / timedQuests : -1;
			int bossXp = type == null ? 0 : type.bossXp(tier);
			long coins = type == null ? 0 : type.spawnCost(tier);
			double total = type != null && known.containsKey(type) ? known.get(type) : Double.NaN;
			int level = -1;
			double toNext = Double.NaN;
			int bossesToNext = -1;
			long coinsToNext = -1;
			boolean maxed = false;
			if (!Double.isNaN(total) && type != null) {
				level = type.levelFor(total);
				maxed = level >= type.maxLevel();
				if (!maxed) {
					toNext = type.xpToNext(total);
					if (bossXp > 0) {
						bossesToNext = (int) Math.ceil(toNext / bossXp);
						coinsToNext = bossesToNext * coins;
					}
				}
			}
			return new Info(type, tier, phase, cur, max, unitKills, remaining, pk, killsLeft, kpm, eta, fight, lastKillMs, bosses, bph,
					avgQuest, bossXp, coins, coinsSpent, sessionXp, xph, total, level, toNext, bossesToNext, coinsToNext, maxed);
		}
	}
}
