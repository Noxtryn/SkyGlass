package dev.skyglass.board;
import dev.skyglass.combat.Arachne;
import dev.skyglass.combat.Broodmother;
import dev.skyglass.debug.DebugLog;
import dev.skyglass.desert.PeltGuide;
import dev.skyglass.events.CrimsonAlerts;
import dev.skyglass.events.RiftTime;
import dev.skyglass.rift.RiftRun;
import dev.skyglass.rift.RiftLogic;
import dev.skyglass.events.SbEvents;
import dev.skyglass.fishing.SeaCreatures;
import dev.skyglass.garden.CropMilestones;
import dev.skyglass.garden.GardenAlerts;
import dev.skyglass.garden.GardenData;
import dev.skyglass.garden.GardenHud;
import dev.skyglass.garden.MedalDistance;
import dev.skyglass.garden.Visitors;
import dev.skyglass.gui.Glass;
import dev.skyglass.mining.ColdMeter;
import dev.skyglass.mining.Flowstate;
import dev.skyglass.mining.PityBlock;
import dev.skyglass.mining.ShaftRun;
import dev.skyglass.mining.ShaftTimer;
import dev.skyglass.mining.WormTracker;
import dev.skyglass.nav.Relics;
import dev.skyglass.util.Num;
import dev.skyglass.util.Rx;
import java.util.EnumMap;
import java.util.Map.Entry;

import dev.skyglass.board.BoardLayout.Row;
import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The context-aware part of the board: what to show for mining, slayers, the garden, foraging, fishing, the combat islands and the
 * Rift, worked out from the sidebar, the tab list widgets and what {@link BoardTracker} has counted. Every module only adds rows
 * when its data is really there, so a missing or changed widget just means a shorter board, never a broken one.
 */
final class BoardModules {
	private BoardModules() {
	}

	private static final long WINDOW = 10 * 60_000L;
	private static final int DIM = 0x8A94A6;
	private static final int TEXT = 0xE4EAF4;
	private static final int GOOD = 0x6BE68A;
	private static final int WARN = 0xFFD76B;
	private static final int BAD = 0xFF6A5C;

	static Island island(BoardState st, TabInfo tab) {
		String area = tab == null ? null : tab.get("area");
		if (area == null && tab != null) area = tab.get("dungeon");
		return Island.detect(area, st.location, st.title);
	}

	// -------------------------------------------------------------------------------------------- helpers ---

	private static String rate(GlassConfig cfg, String seriesKey) {
		if (!cfg.boardRates) return "";
		Rates.Series s = BoardTracker.seriesIfAny(seriesKey);
		return s == null ? "" : Rates.perHourText(s.perHour(WINDOW));
	}

	static String roman(int n) {
		String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
		return n >= 0 && n < r.length ? r[n] : String.valueOf(n);
	}

	private static String pct(double f) {
		return Math.round(f * 100) + "%";
	}

	private static int heat(double f) {
		return f < 0.5 ? 0x7FD8FF : f < 0.8 ? WARN : BAD;
	}

	private static String stat(TabInfo tab, String key) {
		if (tab == null) return null;
		String v = tab.pairs("stats").get(key);
		return v == null || v.isBlank() ? null : v;
	}

	/** Up to {@code max} of the named stat lines of the Stats widget as "label value" rows. */
	private static void stats(List<Row> rows, GlassConfig cfg, TabInfo tab, int max, String... keys) {
		if (!cfg.boardStatLines || tab == null) return;
		int n = 0;
		for (String k : keys) {
			String v = stat(tab, k);
			if (v == null || n >= max) continue;
			rows.add(BoardLayout.kv("st:" + k, k, v.replaceAll("\\s*\\(.*$", ""), 0xC9D3E3, ""));
			n++;
		}
	}

	private static Matcher line(BoardState st, String regex) {
		return st.find(dev.skyglass.util.Rx.p(regex));
	}

	// ---------------------------------------------------------------------------------------------- alerts ---

	static void alerts(List<Row> rows) {
		for (BoardTracker.Alert a : BoardTracker.alerts()) rows.add(BoardLayout.text("alert:" + a.text(), a.text(), a.color()));
	}

	// ------------------------------------------------------------------------------------------ currencies ---

	/** The last value of each currency that was on a board, for the places whose board does not show it. */
	private static final Map<BoardState.Stat, String> LAST_STAT = new java.util.EnumMap<>(BoardState.Stat.class);

	/** Purse, bits, motes, copper... (and powder when it is not shown by the mining module). */
	static void currencies(List<BoardLayout.Row> rows, Set<String> used, BoardState st, TabInfo tab, GlassConfig cfg, boolean powderHere) {
		if (cfg.boardCurrencies) {
			List<BoardLayout.Row> w = new ArrayList<>();

			for (BoardState.Stat s : BoardState.Stat.values()) {
				if (!s.powder && s != BoardState.Stat.COLD && s != BoardState.Stat.HEAT && (s != BoardState.Stat.WHISPERS || !cfg.boardWhispers)) {
					BoardState.Entry e = st.stats.get(s);
					if (e == null) {
						String last = LAST_STAT.get(s);
						if (last != null && st.skyblock && (s == BoardState.Stat.PURSE || s == BoardState.Stat.BITS)) {
							int dim = Glass.lerp(0xFF000000 | s.color, -7695194, 0.5F) & 16777215;
							w.add(BoardLayout.kv("last:" + s.name(), s.shown, last, dim, "last seen"));
						}
					} else {
						LAST_STAT.put(s, e.value());
						if (s == BoardState.Stat.PURSE || BoardParser.number(e.value()) != 0.0) {
							String seriesKey = BoardTracker.currencySeriesKey(s);
							String hint = rate(cfg, seriesKey);
							if (s == BoardState.Stat.SOWDUST && cfg.boardSowdustSession) {
								Rates.Series balance = BoardTracker.seriesIfAny(seriesKey);
								if (balance != null && balance.gained() > 0.0) {
									String gained = "+" + Rates.compact(balance.gained()) + " session";
									hint = hint.isEmpty() ? gained : gained + " · " + hint;
								}
							}

							w.add(BoardLayout.kv("stat:" + s.name(), s.shown, e.value(), s.color, hint));
						}
					}
				}
			}

			BoardInfo.wallet(w, st, tab, used, cfg);
			String sbxp = cfg.boardSbXp ? SbXp.now() : null;
			if (sbxp != null) {
				w.add(BoardLayout.kv("sbxp", "SkyBlock XP", sbxp, 5636095, ""));
			}

			for (Entry<String, BoardState.Entry> e : st.essence.entrySet()) {
				w.add(BoardLayout.kv("ess:" + e.getKey(), e.getKey(), e.getValue().value(), 14264575, rate(cfg, "ess:" + e.getKey())));
			}

			if (!w.isEmpty()) {
				rows.add(BoardLayout.sep(""));
				rows.addAll(w);
			}
		}

		if (cfg.boardPowder && powderHere) {
			powder(rows, st, null, cfg, true);
		}
	}

	private static void powder(List<Row> rows, BoardState st, TabInfo tab, GlassConfig cfg, boolean header) {
		boolean first = header;
		for (BoardState.Stat s : BoardState.Stat.values()) {
			if (!s.powder) continue;
			String v = null;
			if (st.stats.containsKey(s)) v = st.stats.get(s).value();
			else if (tab != null) v = tab.pairs("powders").get(s.shown);
			if (v == null) continue;
			if (first) rows.add(BoardLayout.sep("Powder"));
			first = false;
			rows.add(BoardLayout.kv("stat:" + s.name(), s.shown, v, s.color, rate(cfg, "stat:" + s.name())));
		}
	}

	// -------------------------------------------------------------------------------------------- mining ---

	static void mining(List<BoardLayout.Row> rows, Set<String> used, BoardState st, TabInfo tab, Island isl, GlassConfig cfg) {
		if (cfg.boardMining && isl.mining()) {
			boolean adv = isl.advancedMining();
			rows.add(BoardLayout.sep("Mining"));
			if (cfg.boardPowder && adv) {
				powder(rows, st, tab, cfg, false);
			}

			if (cfg.boardHotm && adv) {
				hotm(rows, cfg);
			}

			String mall = DailyBuff.of("Sky Mall");
			if (mall != null) {
				rows.add(BoardLayout.text("hotm:skymall", "Sky Mall: " + mall, 11833087));
			}

			if (cfg.boardCommissions && adv && tab != null) {
				if (cfg.mineCommOnBoard || !cfg.mineCommHud) {
					commissions(rows, tab);
				}

				pickaxe(rows, tab);
				forge(rows, tab);
			}

			if (cfg.boardMineExtra) {
				mineExtra(rows, used, st, tab, isl);
			}

			String flowstate = Flowstate.line();
			if (adv && !flowstate.isEmpty()) {
				rows.add(BoardLayout.kv("mining:flowstate", "Flowstate", flowstate, 7071370, ""));
			}

			stats(rows, cfg, tab, 3, "Mining Speed", "Mining Fortune", "Breaking Power");
		}
	}

	private static void hotm(List<Row> rows, GlassConfig cfg) {
		double xp = BoardTracker.hotmXp();
		if (Double.isNaN(xp)) {
			rows.add(BoardLayout.text("hotm:unknown", "HotM: open /hotm once", DIM));
			return;
		}
		int tier = HotmCalc.tierFor(xp);
		if (tier >= HotmCalc.MAX_TIER) {
			rows.add(BoardLayout.kv("hotm:max", "HotM", "Tier " + roman(tier) + " – MAX", WARN, ""));
			return;
		}
		double f = HotmCalc.fraction(xp);
		rows.add(BoardLayout.bar("hotm:bar", "HotM " + roman(tier) + " → " + roman(tier + 1), pct(f), (float) f, 0xB48EFF));
		double next = HotmCalc.xpToNext(xp);
		double max = HotmCalc.xpToMax(xp);
		rows.add(BoardLayout.kv("hotm:next", "To tier " + roman(tier + 1), Rates.compact(next) + " XP", TEXT, "≈ " + dev.skyglass.util.Num.grouped(HotmCalc.commissionsFor(next)) + " comm."));
		if (tier + 1 < HotmCalc.MAX_TIER) rows.add(BoardLayout.kv("hotm:max", "To tier X", Rates.compact(max) + " XP", 0xC9D3E3, "≈ " + dev.skyglass.util.Num.grouped(HotmCalc.commissionsFor(max)) + " comm."));
	}

	/**
	 * The Heart of the Forest like the mountain's (1.59.36, asked for): tier with its bar, what is left to the next tier and to tier VIII. The
	 * total comes from the tree's menu (open it once) and grows with the board's "HOTF:" number.
	 */
	private static void hotf(List<Row> rows) {
		double xp = BoardTracker.hotfXp();
		if (Double.isNaN(xp)) {
			rows.add(BoardLayout.text("hotf:unknown", "HotF: open its menu once", DIM));
			return;
		}
		long[] cum = HotmCalc.FOREST_CUM;
		int top = cum.length - 1, tier = HotmCalc.tierFor(xp, cum);
		if (tier >= top) {
			rows.add(BoardLayout.kv("hotf:max", "HotF", "Tier " + roman(tier) + " – MAX", WARN, ""));
			return;
		}
		double f = HotmCalc.fraction(xp, cum);
		rows.add(BoardLayout.bar("hotf:bar", "HotF " + roman(tier) + " → " + roman(tier + 1), pct(f), (float) f, 0x8EE07C));
		rows.add(BoardLayout.kv("hotf:next", "To tier " + roman(tier + 1), Rates.compact(HotmCalc.xpToNext(xp, cum)) + " XP", TEXT, ""));
		if (tier + 1 < top) rows.add(BoardLayout.kv("hotf:top", "To tier " + roman(top), Rates.compact(HotmCalc.xpToMax(xp, cum)) + " XP", 0xC9D3E3, ""));
	}

	/**
	 * (2.6, asked for: "like powder in the mines") Forest and Desert Whispers - the foraging powder - as rows of their own: live from the tab
	 * list ("Forest Whispers: 17,500") or the board ("Whispers:", Forest), else what the Heart of the Forest menu showed last, dimmed.
	 */
	private static void whispers(List<Row> rows, BoardState st, TabInfo tab, GlassConfig cfg) {
		BoardState.Entry board = st.stats.get(BoardState.Stat.WHISPERS);
		String forest = tab == null ? null : tab.get("Forest Whispers");
		if (forest == null && board != null) forest = board.value();
		String desert = tab == null ? null : tab.get("Desert Whispers");
		long lastF = BoardTracker.whispers('F'), lastD = BoardTracker.whispers('D');
		if (forest == null && desert == null && lastF < 0 && lastD < 0) return;
		rows.add(BoardLayout.sep("Whispers"));
		whisperRow(rows, cfg, "Forest", forest, lastF, 0x6FE3A8, "stat:WHISPERS");
		whisperRow(rows, cfg, "Desert", desert, lastD, 0xF2C27A, "stat:DESERT_WHISPERS");
	}

	private static void whisperRow(List<Row> rows, GlassConfig cfg, String kind, String live, long last, int color, String rateKey) {
		if (live != null) {
			rows.add(BoardLayout.kv("wh:" + kind, kind, live.replaceAll("\\s*\\(.*$", ""), color, rate(cfg, rateKey)));
		} else if (last >= 0) {
			int dim = dev.skyglass.gui.Glass.lerp(0xFF000000 | color, 0xFF8A94A6, 0.5f) & 0xFFFFFF;
			rows.add(BoardLayout.kv("wh:" + kind, kind, String.format(Locale.ROOT, "%,d", last), dim, "last seen"));
		}
	}

	private static void commissions(List<Row> rows, TabInfo tab) {
		Map<String, String> c = tab.pairs("commissions");
		if (c.isEmpty()) return;
		int done = 0;
		for (String v : c.values()) if (v.toUpperCase(Locale.ROOT).contains("DONE") || v.trim().equals("100%")) done++;
		rows.add(BoardLayout.sep("Commissions " + done + "/" + c.size()));
		int n = 0;
		for (Map.Entry<String, String> e : c.entrySet()) {
			if (n++ >= 5) break;
			String v = e.getValue();
			boolean ok = v.toUpperCase(Locale.ROOT).contains("DONE") || v.trim().equals("100%");
			double p = BoardParser.number(v);
			int col = ok ? GOOD : v.contains("%") && !Double.isNaN(p) ? (p >= 60 ? WARN : TEXT) : TEXT;
			rows.add(BoardLayout.kv("com:" + e.getKey(), e.getKey(), v, col, ""));
		}
	}

	private static void pickaxe(List<Row> rows, TabInfo tab) {
		Map<String, String> p = tab.pairs("pickaxe ability");
		if (!p.isEmpty()) {
			Map.Entry<String, String> e = p.entrySet().iterator().next();
			String v = e.getValue();
			boolean ready = v.toUpperCase(Locale.ROOT).contains("READY") || v.toUpperCase(Locale.ROOT).contains("AVAILABLE");
			rows.add(BoardLayout.kv("pick:" + e.getKey(), e.getKey(), v, ready ? GOOD : WARN, ""));
			return;
		}
		String v = tab.w("pickaxe ability") != null ? tab.w("pickaxe ability").value() : null;
		if (v != null && !v.isEmpty()) rows.add(BoardLayout.kv("pick", "Pickaxe", v, v.toUpperCase(Locale.ROOT).contains("READY") ? GOOD : WARN, ""));
		else if (!tab.lines("pickaxe ability").isEmpty()) rows.add(BoardLayout.text("pick:line", tab.lines("pickaxe ability").get(0), WARN));
	}

	private static void forge(List<Row> rows, TabInfo tab) {
		List<String> lines = tab.lines("forges");
		if (lines.isEmpty()) return;
		int shown = 0;
		int empty = 0;
		int ready = 0;
		List<Row> out = new java.util.ArrayList<>();
		for (String l : lines) {
			String t = l.replaceFirst("^\\d+\\)\\s*", "");
			String up = t.toUpperCase(Locale.ROOT);
			if (up.contains("EMPTY") || up.contains("NOTHING")) {
				empty++;
				continue;
			}
			boolean r = up.contains("READY") || up.contains("DONE");
			if (r) ready++;
			if (shown >= 4) continue;
			int c = t.lastIndexOf(':');
			String name = c > 0 ? t.substring(0, c).trim() : t;
			String val = c > 0 ? t.substring(c + 1).trim() : "";
			out.add(BoardLayout.kv("forge:" + shown, name, val.isEmpty() ? (r ? "Ready" : "") : val, r ? GOOD : TEXT, ""));
			shown++;
		}
		if (shown == 0 && empty > 0) rows.add(BoardLayout.kv("forge:idle", "Forge", "idle", DIM, ""));
		else if (shown > 0) {
			rows.add(BoardLayout.sep("Forge" + (ready > 0 ? " · " + ready + " ready" : "")));
			rows.addAll(out);
		}
	}

	private static void mineExtra(List<BoardLayout.Row> rows, Set<String> used, BoardState st, TabInfo tab, Island isl) {
		if (isl == Island.DWARVEN && GlassConfig.get().starCultRow) {
			starCult(rows);
		}

		String shaft = ShaftTimer.left();
		if (shaft != null) {
			rows.add(BoardLayout.kv("shaft", "Entrance closes", "in " + shaft, 16766827, ""));
		}

		String leave = ShaftRun.boardBonus();
		if (leave != null) {
			rows.add(BoardLayout.kv("leave", "Leave now", leave, 7071370, ""));
		}

		BoardState.Entry cold = st.stats.get(BoardState.Stat.COLD);
		if (cold != null) {
			double c = Math.abs(BoardParser.number(cold.value()));
			String left = GlassConfig.get().coldMeter ? ColdMeter.etaText() : "";
			if (!Double.isNaN(c)) {
				rows.add(BoardLayout.bar("cold", "Cold", Math.round(-c) + (left.isEmpty() ? "" : " · " + left), (float)Math.min(1.0, c / 100.0), heat(c / 100.0)));
			}
		}

		BoardState.Entry hot = st.stats.get(BoardState.Stat.HEAT);
		if (hot != null) {
			double h = BoardParser.number(hot.value());
			if (Double.isNaN(h)) {
				rows.add(BoardLayout.kv("heat", "Heat", hot.value(), 7071370, ""));
			} else {
				rows.add(
					BoardLayout.bar("heat", "Heat", String.valueOf(Math.round(h)), (float)Math.min(1.0, h / 100.0), h >= 70.0 ? 16738908 : (h >= 40.0 ? 16766827 : 8378623))
				);
			}
		}

		if (isl == Island.HOLLOWS) {
			String worms = WormTracker.boardLine();
			if (worms != null && DebugLog.on) {
				DebugLog.hit("board.row.worms");
			}

			if (worms != null) {
				rows.add(BoardLayout.kv("worms", "Worms", worms, 16751592, ""));
			}
		}

		if (tab != null) {
			String ev = tab.get("mining event");
			boolean sidebarEvent = false;

			for (String l : st.lines) {
				if (l.startsWith("Event:")) {
					sidebarEvent = true;
				}
			}

			if (ev != null && !sidebarEvent && !ev.toLowerCase(Locale.ROOT).contains("not announced")) {
				String ends = tab.get("ends in");
				rows.add(BoardLayout.kv("mevent", "Event", ev, 16751592, ends == null ? "" : ends));
			}

			double[] pity = BoardTracker.pity(tab, true);
			if (pity != null) {
				String eta = pityEta(pity);
				rows.add(
					BoardLayout.bar(
						"pity", eta.isEmpty() ? "Mineshaft pity" : "Pity", Num.grouped(pity[0]) + "/" + Num.grouped(pity[1]) + eta, (float)(pity[0] / pity[1]), 7788799
					)
				);
				String[] here = PityBlock.row(pity);
				if (here != null) {
					rows.add(BoardLayout.kv("pityblock", here[0], here[1], 15002356, ""));
				}
			}

			List<String> corpses = tab.lines("frozen corpses");
			if (!corpses.isEmpty()) {
				int looted = 0;

				for (String lx : corpses) {
					if (lx.toUpperCase(Locale.ROOT).contains("LOOTED") && !lx.toUpperCase(Locale.ROOT).contains("NOT")) {
						looted++;
					}
				}

				rows.add(BoardLayout.kv("corpses", "Corpses", looted + "/" + corpses.size(), looted == corpses.size() ? 7071370 : 15002356, ""));
			}

			String scrap = tab.get("scrap");
			if (scrap != null) {
				rows.add(BoardLayout.kv("scrap", "Scrap", scrap, 15002356, ""));
			}
		}
	}

	/**
	 * (1.57.1) " · ≈ 6 min" until the mineshaft pity is full, from how fast it grew in the last ten minutes of this session; "" while
	 * there is no rate yet (the first 20 seconds, or it does not grow), when it is full, or when it would take more than a day.
	 */
	private static String pityEta(double[] pity) {
		Rates.Series s = BoardTracker.seriesIfAny("pity");
		double perHour = s == null ? Double.NaN : s.perHour(WINDOW);
		double left = pity[1] - pity[0];
		if (Double.isNaN(perHour) || perHour <= 0 || left <= 0) return "";
		long min = (long) Math.ceil(left / perHour * 60);
		if (min > 24 * 60) return "";
		return " · ≈ " + (min < 60 ? min + " min" : min / 60 + "h " + min % 60 + "m");
	}

	// -------------------------------------------------------------------------------------------- slayer ---

	static void slayer(List<Row> rows, BoardState st, GlassConfig cfg) {
		if (!cfg.boardSlayer || !st.hasSlayer()) return;
		// 6.2 (asked for, stricter): only while you are really on the quest now - boss up, just slain, or still getting kills - not merely holding one open
		if (!BoardTracker.slayer.busy(SlayerCalc.IDLE_MS)) return;
		rows.add(BoardLayout.sep("Slayer"));
		SlayerCalc.Info in = cfg.boardSlayerMath ? BoardTracker.slayer.info() : null;
		if (in == null || in.phase() == SlayerCalc.Phase.NONE) {
			basicSlayer(rows, st);
			return;
		}
		// kept plain: one value per line, on the right; no second column in the middle
		String title = in.type() == null ? st.slayerBoss : in.type().boss + (in.tier() > 0 ? " " + roman(in.tier()) : "");
		String lvl = in.level() >= 0 ? (in.maxed() ? "MAX" : "LVL " + in.level()) : "";
		rows.add(BoardLayout.kv("sl:boss", title, lvl, 0xFF7B7B, ""));
		switch (in.phase()) {
			case GRIND -> {
				if (in.max() > 0 && in.cur() >= in.max()) {
					rows.add(BoardLayout.text("sl:spawn", "Boss spawning...", WARN));
				} else if (in.max() > 0) {
					String unit = in.unitKills() ? "Kills" : "Combat XP";
					rows.add(BoardLayout.bar("sl:bar", unit, dev.skyglass.util.Num.grouped(in.cur()) + "/" + dev.skyglass.util.Num.grouped(in.max()), (float) (in.cur() / in.max()), 0xFF6B6B));
					if (in.killsLeft() >= 0) {
						String eta = in.etaMs() >= 0 ? "  ~" + Rates.duration(in.etaMs()) : "";
						rows.add(BoardLayout.kv("sl:left", "Left", dev.skyglass.util.Num.grouped(in.killsLeft()) + " kills" + eta, TEXT, ""));
					}
				}
			}
			case BOSS -> {
				rows.add(BoardLayout.text("sl:fight", "Slay the boss!", WARN));
				if (in.fightMs() >= 0) rows.add(BoardLayout.kv("sl:time", "Fight", Rates.clockText(in.fightMs()), TEXT, ""));
			}
			case SLAIN -> {
				rows.add(BoardLayout.text("sl:slain", "Boss slain!", GOOD));
				if (in.lastKillMs() >= 0) rows.add(BoardLayout.kv("sl:kt", "Killed in", Rates.clockText(in.lastKillMs()), TEXT, ""));
			}
			default -> {
			}
		}
		if (in.level() >= 0 && !in.maxed() && in.type() != null) {
			long a = in.type().xpAt(in.level());
			long b = in.type().xpAt(in.level() + 1);
			double f = b > a ? (in.totalXp() - a) / (double) (b - a) : 0;
			rows.add(BoardLayout.bar("sl:lvl", in.type().shortName + " " + in.level() + " → " + (in.level() + 1), pct(f), (float) f, 0xFFB347));
			if (in.bossesToNext() >= 0) {
				rows.add(BoardLayout.kv("sl:next", "To LVL " + (in.level() + 1), dev.skyglass.util.Num.grouped(in.bossesToNext()) + " bosses", TEXT, ""));
				if (in.coinsToNext() > 0) rows.add(BoardLayout.kv("sl:cost", "Cost", Rates.compact(in.coinsToNext()) + (in.type().motes() ? " motes" : ""), 0xFFB347, ""));
			}
		} else if (in.level() < 0 && in.type() != null) {
			rows.add(BoardLayout.text("sl:unknown", "LVL unknown: finish one quest", DIM));
		}
		if (in.bosses() > 0) {
			String bph = Double.isNaN(in.bossesPerHour()) || !cfg.boardRates ? "" : "  " + Math.round(in.bossesPerHour()) + "/h";
			rows.add(BoardLayout.kv("sl:bosses", "Bosses", in.bosses() + bph, TEXT, ""));
			if (in.avgQuestMs() > 0) rows.add(BoardLayout.kv("sl:avg", "Per boss", Rates.duration(in.avgQuestMs()), 0xC9D3E3, ""));
		}
	}

	private static void basicSlayer(List<Row> rows, BoardState st) {
		if (!st.slayerBoss.isEmpty()) rows.add(BoardLayout.text("slayer:boss", st.slayerBoss, 0xFF7B7B));
		if (st.slayerNeeded > 0) {
			rows.add(BoardLayout.bar("slayer:bar", st.slayerStatus, dev.skyglass.util.Num.grouped(st.slayerCurrent) + "/" + dev.skyglass.util.Num.grouped(st.slayerNeeded), (float) (st.slayerCurrent / st.slayerNeeded), 0xFF6B6B));
		} else if (!st.slayerStatus.isEmpty()) {
			rows.add(BoardLayout.text("slayer:status", st.slayerStatus, st.slayerStatus.toLowerCase(Locale.ROOT).contains("slay the boss") ? WARN : GOOD));
		}
	}

	// -------------------------------------------------------------------------------------------- garden ---

	static void garden(List<BoardLayout.Row> rows, Set<String> used, BoardState st, TabInfo tab, Island isl, GlassConfig cfg) {
		if (cfg.boardGarden && (isl == Island.GARDEN || isl == Island.FARMING || isl == Island.TORRHUS)) {
			rows.add(BoardLayout.sep(isl == Island.GARDEN ? "Garden" : (isl == Island.TORRHUS ? "Pests" : "Farming")));
			if (isl == Island.FARMING) {
				String trevor = PeltGuide.sessionRow();
				String kinds = PeltGuide.raritiesRow();
				if (trevor != null) {
					rows.add(BoardLayout.kv("trevor", "Trevor", trevor, 9363580, ""));
				}

				if (kinds != null) {
					rows.add(BoardLayout.text("trevor:kinds", kinds, 12109014));
				}
			}

			if (isl == Island.GARDEN && tab != null && tab.get("garden level") != null) {
				rows.add(BoardLayout.kv("g:lvl", "Garden level", tab.get("garden level"), 7071370, ""));
			}

			if (tab != null) {
				boolean cards = isl == Island.GARDEN;
				Map<String, String> pests = tab.pairs("pests");
				boolean pestCard = cards && cfg.pestHud && !pests.isEmpty();
				String alive = pestCard ? null : pests.get("Alive");
				if (alive == null && !pestCard) {
					Matcher m = line(st, "Garden.*?x(\\d+)");
					if (m != null) {
						alive = m.group(1);
					}
				}

				for (String l : st.lines) {
					if (l.startsWith("The Garden") && l.contains("x")) {
						used.add(l);
					}
				}

				if (alive != null) {
					double a = BoardParser.number(alive);
					String cd = pests.get("Cooldown");
					rows.add(BoardLayout.kv("g:pests", "Pests", alive + " alive", !Double.isNaN(a) && a > 0.0 ? 16738908 : 7071370, cd == null ? "" : "cd " + cd));
					String plots = pests.get("Plots");
					if (plots != null) {
						rows.add(BoardLayout.kv("g:pplots", "Infested plots", plots, 16738908, ""));
					}

					long last = GardenAlerts.lastSpawnAt();
					if (last > 0L) {
						rows.add(BoardLayout.kv("g:plast", "Last pests", GardenAlerts.ago(System.currentTimeMillis() - last), 15002356, ""));
					}
				}

				String spray = pests.get("Spray");
				if (spray == null) {
					spray = tab.pairs("plot").get("Spray");
				}

				if (spray != null && !pestCard) {
					rows.add(BoardLayout.kv("g:spray", "Spray", spray, 7071370, ""));
				}

				String jacob = tab.get("jacob's contest");
				if (!cards || !GardenHud.contestShown()) {
					if (jacob != null) {
						rows.add(BoardLayout.kv("g:jacob", "Jacob's contest", jacob, 16766827, ""));
					}

					MedalDistance.Goal goal = cards ? MedalDistance.current() : null;
					if (goal != null) {
						rows.add(BoardLayout.kv("g:jacob-medal", goal.label(), goal.value(), 16766827, goal.historical() ? "previous contest" : ""));
					}
				}

				String next = tab.get("next visitor");
				boolean visitorCard = cards && cfg.visitorHud;
				if (next != null && !visitorCard) {
					boolean full = Visitors.full(next);
					rows.add(BoardLayout.kv("g:next", "Next visitor", full ? "Queue full" : next, full ? 16766827 : 15002356, ""));
				}

				Matcher vis = Rx.p("\\((\\d+)\\)").matcher(tab.w("visitors") == null ? "" : tab.w("visitors").value());
				if (tab.has("visitors") && !visitorCard) {
					List<String> names = tab.lines("visitors");
					String count = vis.find() ? vis.group(1) : String.valueOf(names.size());
					rows.add(BoardLayout.kv("g:vis", "Visitors", count, 15002356, ""));
					int n = 0;

					for (String v : names) {
						if (n++ >= 4) {
							break;
						}

						int rc = GardenData.rarityColor(v);
						rows.add(BoardLayout.text("g:v:" + v, "• " + v, rc >= 0 ? rc : 12109014));
					}

					if (cfg.boardVisitorList) {
						shopping(rows);
					}
				}

				Map<String, String> comp = tab.pairs("composter");
				int n = 0;

				for (Entry<String, String> e : comp.entrySet()) {
					if (n++ >= 4 || cards && cfg.composterHud) {
						break;
					}

					rows.add(BoardLayout.kv("g:comp:" + e.getKey(), e.getKey(), e.getValue(), 14268282, ""));
				}

				List<String> ms = tab.lines("crop milestones");
				if (!ms.isEmpty() && (!cards || !cfg.milestoneHud)) {
					Matcher m = Rx.p("^(.+?):\\s*([\\d.,]+)%").matcher(ms.get(0));
					if (m.find()) {
						double p = BoardParser.number(m.group(2));
						rows.add(BoardLayout.bar("g:ms", m.group(1), m.group(2) + "%" + CropMilestones.etaText(), (float)(p / 100.0), 7071370));
					} else {
						rows.add(BoardLayout.kv("g:ms", "Milestone", ms.get(0), 15002356, ""));
					}
				}
			}

			stats(rows, cfg, tab, 2, "Farming Fortune", "Bonus Pest Chance");
		}
	}

	/**
	 * 5.2 (phase 7): what your waiting visitors ask for, added up - read when you opened their menus - with what you have (sacks,
	 * storage, inventory): green when it is there. The five first, then how many more.
	 */
	private static void shopping(List<Row> rows) {
		List<Object[]> shop = dev.skyglass.garden.Visitors.shopping();
		int k = 0;
		for (Object[] it : shop) {
			if (k++ >= 5) {
				rows.add(BoardLayout.text("g:need:more", "+" + (shop.size() - 5) + " more items", 0x8A94A6));
				break;
			}
			String name = (String) it[0];
			long need = (Long) it[1], have = dev.skyglass.garden.Visitors.have(name);
			String needs = dev.skyglass.util.Num.grouped(need);
			if (have < 0) rows.add(BoardLayout.kv("g:need:" + name, name, needs, TEXT, ""));
			else if (have >= need) rows.add(BoardLayout.kv("g:need:" + name, name, "✔ " + needs, GOOD, ""));
			else rows.add(BoardLayout.kv("g:need:" + name, name, dev.skyglass.util.Num.grouped(have) + " / " + needs, BAD, ""));
		}
	}

	// ------------------------------------------------------------------------------------------ foraging ---

	static void foraging(List<Row> rows, Set<String> used, BoardState st, TabInfo tab, Island isl, GlassConfig cfg) {
		// 1.59.36: the Heart of the Forest's tier on Galatea and in the Torrhus Canyon, with its own switch (also with the rest off)
		boolean hotf = cfg.boardHotf && (isl == Island.GALATEA || isl == Island.TORRHUS);
		if (!isl.foraging()) return;
		if (cfg.boardWhispers) whispers(rows, st, tab, cfg); // 2.6: a section of its own, like the mines' powder
		if (!(cfg.boardForaging || hotf)) return;
		rows.add(BoardLayout.sep("Foraging"));
		if (hotf) hotf(rows);
		if (!cfg.boardForaging) return;
		String[] tree = BoardTracker.tree();
		if (tree != null) rows.add(BoardLayout.bar("f:tree", cap(tree[0].toLowerCase(Locale.ROOT)) + " Tree", tree[1] + "%", Integer.parseInt(tree[1]) / 100f, 0x4FAF6B));
		if (tab != null) {
			for (Map.Entry<String, TabInfo.Widget> e : tab.widgets.entrySet()) {
				if (e.getKey().endsWith(" beacon")) rows.add(BoardLayout.kv("f:" + e.getKey(), cap(e.getKey()), e.getValue().value(), 0xFFD76B, ""));
			}
			for (String w : new String[] {"salts", "shard traps"}) {
				List<String> l = tab.lines(w);
				int n = 0;
				for (String s : l) {
					if (n++ >= 3) break;
					int c = s.indexOf(':');
					if (c > 0) rows.add(BoardLayout.kv("f:" + w + n, s.substring(0, c).trim(), s.substring(c + 1).trim(), 0xC9D3E3, ""));
					else rows.add(BoardLayout.text("f:" + w + n, s, 0xC9D3E3));
				}
			}
		}
		if (isl == Island.TORRHUS) {
			// Torrhus has pests of its own; their widgets look like the garden's
			if (tab != null && !tab.pairs("pests").isEmpty()) {
				String alive = tab.pairs("pests").get("Alive");
				if (alive != null) rows.add(BoardLayout.kv("f:pests", "Pests", alive + " alive", BAD, ""));
			}
		}
		stats(rows, cfg, tab, 3, "Foraging Fortune", "Sweep", "Hunting Fortune");
	}

	private static String cap(String s) {
		return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}

	// ------------------------------------------------------------------------------------------- fishing ---

	static void fishing(List<Row> rows, TabInfo tab, Island isl, GlassConfig cfg) {
		if (!cfg.boardFishing) return;
		SkillTracker.Info si = BoardTracker.skill.info();
		// 1.57.2: or a sea creature caught in the last five minutes - their kills give Combat XP, so the part stays while you fight them
		boolean fishingNow = si != null && si.active() && si.skill().equals("Fishing") || dev.skyglass.fishing.SeaCreatures.fishingActive();
		boolean dedicated = isl == Island.BAYOU || isl == Island.LOTUS || isl == Island.WINTER;
		if (!(dedicated || (isl.fishing() && fishingNow))) return;
		rows.add(BoardLayout.sep("Fishing"));
		String closes = tab == null ? null : tab.get("island closes in");
		if (closes != null) rows.add(BoardLayout.kv("fi:close", "Island closes", closes, WARN, ""));
		// what SkyGlass reads while you fish, without the card (1.57.2): made in SeaCreatures' tick, the ones to act on first - "Nearby 7/10 ·
		// 4:12", "Lord Jawbus 45%", "Totem 2:41", "Golden Fish 6:12", "Festival 52:10 · Sharks 14", "Spirit Mask 0:24", "Last kill 23.4 s"
		if (cfg.fishingBoardRows) {
			for (dev.skyglass.fishing.SeaCreatures.BoardRow r : dev.skyglass.fishing.SeaCreatures.boardRows()) {
				rows.add(BoardLayout.kv(r.key(), r.label(), r.value(), r.color(), r.hint()));
			}
		}
		stats(rows, cfg, tab, 3, "Sea Creature Chance", "Fishing Speed", "Double Hook Chance", "Treasure Chance", "Trophy Chance");
		if (tab != null) {
			List<String> trophy = tab.lines("trophy fish");
			if (!trophy.isEmpty()) rows.add(BoardLayout.kv("fi:trophy", "Trophy fish", trophy.size() + " listed", 0xC9D3E3, ""));
		}
		int dh = BoardTracker.counter("doublehook");
		if (dh > 0) rows.add(BoardLayout.kv("fi:dh", "Double hooks", String.valueOf(dh), TEXT, ""));
	}

	// -------------------------------------------------------------------------------------------- combat ---


	static void combat(List<BoardLayout.Row> rows, Set<String> used, BoardState st, TabInfo tab, Island isl, GlassConfig cfg) {
		if (cfg.boardCombat && isl.combat()) {
			switch (isl) {
				case END:
					rows.add(BoardLayout.sep("The End"));
					if (tab != null) {
						String d = tab.get("dragon");
						if (d != null) {
							rows.add(BoardLayout.kv("e:dragon", "Dragon", d.replaceAll("[()]", ""), 14264575, ""));
						}

						String eyes = tab.get("eyes placed");
						if (eyes != null) {
							rows.add(BoardLayout.kv("e:eyes", "Eyes placed", eyes, 15002356, ""));
						}

						String prot = tab.get("protector");
						if (prot != null) {
							rows.add(BoardLayout.kv("e:prot", "Protector", prot, 16766827, ""));
						}
					}

					int dr = BoardTracker.counter("dragons");
					if (dr > 0) {
						rows.add(BoardLayout.kv("e:down", "Dragons down", String.valueOf(dr), 15002356, ""));
					}
					break;
				case SPIDER:
					rows.add(BoardLayout.sep("Spider's Den"));
					if (tab != null && tab.get("broodmother") != null) {
						String b = tab.get("broodmother");
						rows.add(BoardLayout.kv("sp:brood", "Broodmother", b, Broodmother.color(b), ""));
					}

					String arachne = Arachne.board();
					if (arachne != null) {
						rows.add(BoardLayout.kv("sp:arachne", "Arachne", arachne, Arachne.boardColor(), ""));
					}

					String relics = Relics.board();
					if (relics != null) {
						rows.add(BoardLayout.kv("sp:relics", "Relics", relics, 15002356, ""));
					}
					break;
				case CRIMSON:
					rows.add(BoardLayout.sep("Crimson Isle"));
					String[] boss = CrimsonAlerts.respawning();
					if (boss != null) {
						rows.add(BoardLayout.kv("c:boss", boss[0], boss[1], boss[1].equals("soon") ? 16766827 : 15002356, ""));
					}

					if (tab != null) {
						String vol = tab.get("volcano");
						if (vol != null) {
							rows.add(BoardLayout.kv("c:volcano", "Volcano", vol, vol.toLowerCase(Locale.ROOT).contains("erupt") ? 16738908 : 15002356, ""));
						}

						for (String f : new String[]{"barbarian reputation", "mage reputation"}) {
							List<String> l = tab.lines(f);
							if (!l.isEmpty()) {
								rows.add(BoardLayout.kv("c:" + f, cap(f.replace(" reputation", "")) + " rep", l.get(0), 16751467, ""));
							}
						}
					}
					break;
				case KUUDRA:
					rows.add(BoardLayout.sep("Kuudra"));
					Matcher tier = Rx.p("\\(T(\\d)\\)").matcher(st.location);
					if (tier.find()) {
						rows.add(BoardLayout.kv("k:tier", "Tier", "T" + tier.group(1), 15002356, ""));
					}

					int k = BoardTracker.counter("kuudra");
					if (k > 0) {
						rows.add(BoardLayout.kv("k:runs", "Kuudras down", String.valueOf(k), 15002356, ""));
					}
					break;
				case CATACOMBS:
					dungeon(rows, used, st, tab);
					break;
				case DUNGEON_HUB:
					rows.add(BoardLayout.sep("Dungeon Hub"));
					if (tab != null) {
						int n = 0;

						for (String l : tab.lines("dungeons")) {
							if (n++ >= 4) {
								break;
							}

							rows.add(BoardLayout.text("dh:" + n, l, 13226979));
						}
					}
			}
		}
	}

	private static void dungeon(List<Row> rows, Set<String> used, BoardState st, TabInfo tab) {
		Matcher floor = dev.skyglass.util.Rx.p("\\((?:[A-Z]\\d|E)\\)|\\(([FM]\\d)\\)").matcher(st.location.isEmpty() ? String.join(" ", st.lines) : st.location);
		rows.add(BoardLayout.sep("Dungeon" + (floor.find() ? " " + floor.group().replaceAll("[()]", "") : "")));
		if (tab != null) {
			Map<String, String> p = tab.pairs("dungeon stats");
			int n = 0;
			for (Map.Entry<String, String> e : p.entrySet()) {
				if (n++ >= 5) break;
				rows.add(BoardLayout.kv("d:" + e.getKey(), e.getKey(), e.getValue(), 0xC9D3E3, ""));
			}
			String rooms = tab.get("opened rooms");
			if (rooms != null && p.isEmpty()) rows.add(BoardLayout.kv("d:rooms", "Opened rooms", rooms, 0xC9D3E3, ""));
			String puz = tab.get("puzzles");
			if (puz != null) rows.add(BoardLayout.kv("d:puz", "Puzzles", puz.replaceAll("[()]", ""), 0xC9D3E3, ""));
		}
		// the sidebar's own dungeon lines: the run's time, how much is cleared (with the score) and the team with class and health
		Pattern cleared = dev.skyglass.util.Rx.p("^Cleared: (\\d+)%(?: \\((\\d+)\\))?");
		Pattern mate = dev.skyglass.util.Rx.p("^\\[([A-Z])\\] (\\S+) (.+)$");
		List<Row> team = new ArrayList<>();
		for (String x : st.extras) {
			String t = x.trim();
			Matcher c = cleared.matcher(t);
			Matcher m = mate.matcher(t);
			if (t.matches("^\\d\\d/\\d\\d/\\d\\d .*")) used.add(x); // date and server id: the head of the board has them
			else if (t.startsWith("Time Elapsed:")) {
				rows.add(BoardLayout.kv("d:time", "Time", t.substring(13).trim(), 0x7FD8FF, ""));
				used.add(x);
			} else if (c.find()) {
				int pct = Integer.parseInt(c.group(1));
				rows.add(BoardLayout.bar("d:cleared", "Cleared", pct + "%", pct / 100f, 0x6BE68A));
				if (c.group(2) != null) rows.add(BoardLayout.kv("d:score", "Score", c.group(2), 0xFFC94A, ""));
				used.add(x);
			} else if (m.matches()) {
				String cls = switch (m.group(1)) {
					case "B" -> "Bers";
					case "M" -> "Mage";
					case "A" -> "Arch";
					case "H" -> "Heal";
					case "T" -> "Tank";
					default -> m.group(1);
				};
				boolean dead = m.group(3).toUpperCase(java.util.Locale.ROOT).contains("DEAD");
				team.add(BoardLayout.kv("d:mate:" + m.group(2), cls + " " + m.group(2), dead ? "DEAD" : m.group(3).replaceAll("[^\\d,.kKmM/]", "") + " \u2764", dead ? 0xFF6A5C : 0x6BE68A, ""));
				used.add(x);
			}
		}
		rows.addAll(team);
	}

	// ---------------------------------------------------------------------------------------------- rift ---

	static void rift(List<Row> rows, Set<String> used, BoardState st, TabInfo tab, Island isl, GlassConfig cfg) {
		if (!cfg.boardRift || isl != Island.RIFT) return;
		rows.add(BoardLayout.sep("Rift"));
		if (!BoardReader.isDemo()) {
			var v = RiftTime.visit();
			if (cfg.riftGallery) {
				String gallery = dev.skyglass.rift.RiftGallery.summary();
				if (!gallery.isEmpty()) rows.add(BoardLayout.kv("r:gallery", "Timecharms", gallery, 0xDFA2FF, ""));
			}
			// #full
			String routeStatus = dev.skyglass.rift.RiftPath.status();
			if (!routeStatus.isEmpty()) rows.add(BoardLayout.kv("r:path", "Path", routeStatus, 0x65F4D5, ""));
			if (cfg.riftRoutes && dev.skyglass.world.Soft.on()) {
				var step = dev.skyglass.rift.RiftMarks.route();
				if (step != null) rows.add(BoardLayout.text("r:route", step.label(), 0x6BFFD3));
			}
			// #end
			if (cfg.riftVisit && v.peak > 0) {
				String changes = v.bonus == 0 && v.lost == 0 ? "" : "+" + v.bonus + "s / -" + v.lost + "s";
				rows.add(BoardLayout.bar("r:clock", "Time left", RiftLogic.clock(v.left) + " / " + RiftLogic.clock(v.peak),
						(float)v.left / v.peak, v.left <= 60 ? 0xFF657D : 0xB99AFF));
				if (!changes.isEmpty()) rows.add(BoardLayout.kv("r:changes", "Time shifts", changes, 0xFFBF79, ""));
			}
			if (cfg.riftSuit && !RiftRun.suit().isEmpty())
				rows.add(BoardLayout.kv("r:suit", "Living Metal", RiftRun.suit(), 0x64E5CB, ""));
			if (cfg.riftWorth && RiftRun.worth() > 0)
				rows.add(BoardLayout.kv("r:worth", "Inventory", "~" + Rates.compact(RiftRun.worth()) + " motes", 0xEE98F7, ""));
			if (cfg.riftBalance && v.earned + v.spent > 0)
				rows.add(BoardLayout.kv("r:balance", "Net motes", Rates.compact(v.earned - v.spent), 0xFF94D8, "-" + Rates.compact(v.spent) + " spent"));
			if (cfg.riftCatches && RiftRun.captures() > 0)
				rows.add(BoardLayout.kv("r:vermin", "Vermin", String.valueOf(RiftRun.captures()), 0x7CE3B0, RiftRun.vermin()));
			if (cfg.riftHack && RiftRun.hacks() > 0)
				rows.add(BoardLayout.kv("r:hacks", "Terminals", RiftRun.hacks() + "/8", 0x70D7FF, ""));
			if (cfg.riftSoulProgress && !RiftRun.soul().isEmpty())
				rows.add(BoardLayout.text("r:souls", "Enigma " + RiftRun.soul(), 0xCEA3FF));
			if (cfg.riftCrux && !RiftRun.progress().isEmpty())
				rows.add(BoardLayout.text("r:crux", RiftRun.progress(), 0x6CE1FF));
			if (cfg.riftDance && !RiftRun.cue().isEmpty())
				rows.add(BoardLayout.kv("r:dance", "Dance", RiftRun.cue(), 0xFFCC6C, RiftRun.nextMove()));
			if (cfg.riftPuff && !RiftRun.puff().isEmpty())
				rows.add(BoardLayout.kv("r:puff", "Mountain", RiftRun.puff(), 0x93E5FF, ""));
			if (cfg.riftBactePhase && !RiftRun.bacte().isEmpty())
				rows.add(BoardLayout.kv("r:bacte", "Bacte", RiftRun.bacte(), 0x72EDB3, ""));
			if (!dev.skyglass.rift.RiftQuests.race().isEmpty())
				rows.add(BoardLayout.kv("r:race", "Race", dev.skyglass.rift.RiftQuests.race(), 0xFFD45C, ""));
			if (!dev.skyglass.rift.RiftQuests.buttons().isEmpty())
				rows.add(BoardLayout.kv("r:buttons", "Buttons", dev.skyglass.rift.RiftQuests.buttons(), 0xFFC45C, ""));
			if (!dev.skyglass.rift.RiftQuests.punchcard().isEmpty())
				rows.add(BoardLayout.kv("r:punch", "Punchcard", dev.skyglass.rift.RiftQuests.punchcard(), 0xFF8FD8, ""));
			if (!dev.skyglass.rift.RiftQuests.ubik().isEmpty())
				rows.add(BoardLayout.kv("r:ubik", "Ubik's Cube", dev.skyglass.rift.RiftQuests.ubik(), 0x7CEBCD, ""));
			if (cfg.riftFightClock && !RiftRun.phase().isEmpty())
				rows.add(BoardLayout.kv("r:phase", "Bloodfiend", RiftRun.phase(), 0xFF809F, ""));
			var alarm = RiftRun.warning();
			if (alarm != null) rows.add(BoardLayout.kv("r:danger", alarm.title, alarm.hint, alarm.color, ""));
		}
		if (tab != null) {
			int n = 0;
			for (String l : tab.lines("good to know")) {
				if (n++ >= 3) break;
				rows.add(BoardLayout.text("r:gk" + n, l, 0xB8C4D6));
			}
			String shen = tab.get("shen");
			if (shen != null) rows.add(BoardLayout.kv("r:shen", "Shen", shen, WARN, ""));
		}
		double mph = dev.skyglass.events.RiftTime.perHour();
		if (!Double.isNaN(mph) && cfg.boardRates) rows.add(BoardLayout.kv("r:motes", "Motes", "+" + Rates.compact(dev.skyglass.events.RiftTime.gained()) + "  " + Rates.compact((long) mph) + "/h", 0xFF7FE0, ""));
		stats(rows, cfg, tab, 2, "Rift Time", "Rift Damage");
	}

	// ------------------------------------------------------------------------------------------ skill / session ---

	private static int skillColor(String s) {
		return switch (s) {
			case "Farming" -> 0x6BE68A;
			case "Mining" -> 0x9FB3CE;
			case "Foraging" -> 0x4FAF6B;
			case "Fishing" -> 0x4FC3F7;
			case "Combat" -> 0xFF6B6B;
			case "Enchanting" -> 0xC792EA;
			case "Alchemy" -> 0xE86FD6;
			case "Carpentry" -> 0xD9A15B;
			case "Runecrafting" -> 0xB38CFF;
			case "Social" -> 0xFFD76B;
			case "Taming" -> 0xFF9BC8;
			case "Hunting" -> 0xF08B5B;
			default -> 0x9FB3CE;
		};
	}

	static void skill(List<Row> rows, GlassConfig cfg) {
		SkillTracker.Info si = BoardTracker.skill.info();
		if (cfg.boardSkill && si != null && si.active()) {
			rows.add(BoardLayout.sep(si.skill() + " XP"));
			String right = !Double.isNaN(si.xpPerHour()) && si.xpPerHour() > 0 && cfg.boardRates ? Rates.compact(si.xpPerHour()) + " xp/h" : String.format(Locale.ROOT, "%.1f%%", si.pct());
			rows.add(BoardLayout.bar("sk:bar", String.format(Locale.ROOT, "%.1f%%", si.pct()), right, (float) (si.pct() / 100.0), skillColor(si.skill())));
			if (si.etaMs() >= 0 && cfg.boardRates) rows.add(BoardLayout.kv("sk:eta", "Next level", Rates.duration(si.etaMs()), TEXT, ""));
		}
		// 6.12.2026 (phase 5): your own goal (/sg goal farming 30) - the XP to go and, while you train it, the time at your rate
		SkillGoal.Line g = SkillGoal.line(si);
		if (g != null) rows.add(BoardLayout.kv("sk:goal", g.label(), g.value(), g.reached() ? 0x6BE68A : g.known() ? skillColor(g.skill()) : 0x8E96A6, g.hint()));
	}

	static void session(List<Row> rows, GlassConfig cfg) {
		if (!cfg.boardSession) return;
		rows.add(BoardLayout.sep("Session"));
		rows.add(BoardLayout.kv("se:time", "Playtime", Rates.duration(BoardTracker.sessionMs()), TEXT, ""));
		Rates.Series purse = BoardTracker.seriesIfAny("stat:PURSE");
		if (purse != null && purse.gained() > 0) {
			rows.add(BoardLayout.kv("se:coins", "Coins gained", "+" + Rates.compact(purse.gained()), 0xFFB347, cfg.boardRates ? Rates.perHourText(purse.perHour(WINDOW)) : ""));
		}
		String[][] c = {{"commissions", "Commissions"}, {"pests", "Pests killed"}, {"doublehook", "Double hooks"}, {"mineshaft", "Mineshafts"}, {"dragons", "Dragons"}, {"kuudra", "Kuudras"}};
		for (String[] k : c) {
			int n = BoardTracker.counter(k[0]);
			if (n > 0) rows.add(BoardLayout.kv("se:" + k[0], k[1], String.valueOf(n), TEXT, ""));
		}
	}

	private static void starCult(List<BoardLayout.Row> rows) {
		long now = System.currentTimeMillis();
		SbEvents.Slot s = SbEvents.CULT.rule().next(now, 1).get(0);
		boolean runs = s.running(now);
		long left = (runs ? s.end() : s.start()) - now;
		if (runs || left <= 900000L) {
			rows.add(BoardLayout.kv("mx:cult", "Star Cult", (runs ? "now, " : "in ") + Rates.duration(left), runs ? 7071370 : 15002356, ""));
		}
	}
}
