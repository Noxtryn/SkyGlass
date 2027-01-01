package dev.skyglass.combat;

import dev.skyglass.pace.Beat;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.BoardTracker;
import dev.skyglass.board.SlayerCalc;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.gui.Titles;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.ui.Bands;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Slayer, made easy and made to feel good.
 *
 * <p><b>Your boss</b> is found by its "Spawned by: you" tag (Hypixel writes it with colour codes, which are taken off first). It gets a card
 * at the top: its picture, name and tier, a health bar that eases down with a white trail behind it, the shield hits of a Voidgloom, and chips
 * for what the boss does right now - the Voidgloom's laser (with its seconds), the Inferno Demonlord's attunement (the boss also glows in that
 * colour), its fire pillar, the Bloodfiend's Twinclaws, Mania and the moment for the steak, Tarantula egg sacs, Sven pups, Voidgloom heads.
 * The important ones also come as a title in the middle while they last. An alert when it comes, a way on the ground until you are there
 * ({@link SlayerWay}), a line to it through walls.
 *
 * <p><b>Other players' bosses</b> (and their minibosses' tags) are not drawn when that is chosen - with or without a quest of your own.
 *
 * <p><b>The session card</b> shows the quest (bar, kills left, time to the boss), bosses killed, per hour, average and best kill time, the
 * slayer XP of the session and the way to the next level, the RNG meter, what the drops were worth and the last good one with its picture.
 *
 * <p><b>The moments:</b> the boss, a miniboss and a kill are short bold lines (with a sound, and the kill time); a new best time and a
 * slayer level up get the big moment; rare drops by how rare they are (see LuckShow - with "Effects: Minimal" all of them are one plain line).
 */
public final class SlayerHelper {
	private SlayerHelper() {
	}

	public enum Kind {
		REVENANT(0xFF5555, Items.ZOMBIE_HEAD, Signs.REVENANT), TARANTULA(0xC060FF, Items.SPIDER_EYE, Signs.TARANTULA), SVEN(0xE8ECF4, Items.BONE, Signs.SVEN), VOID(0xD070FF, Items.ENDER_PEARL, Signs.VOIDGLOOM),
		INFERNO(0xFFA03C, Items.BLAZE_POWDER, Signs.INFERNO), VAMPIRE(0xFF4060, Items.REDSTONE, Signs.RIFTSTALKER), OTHER(0xFF5555, Items.IRON_SWORD, Signs.SKULL);

		final int color;
		final net.minecraft.world.item.Item icon;
		final int sign;

		Kind(int color, net.minecraft.world.item.Item icon, int sign) {
			this.color = color;
			this.icon = icon;
			this.sign = sign;
		}
	}

	private static final Pattern HP = Pattern.compile("([\\d.,]+)([kKmMbB]?)❤");
	private static final Pattern HITS = Pattern.compile("(\\d+) Hits?");
	private static final Pattern TIMER = Pattern.compile("^(\\d{1,2}):(\\d{2})$");
	private static final Pattern ATTUNE = Pattern.compile("\\b(ASHEN|SPIRIT|CRYSTAL|AURIC|IMMUNE)\\b");
	private static final Pattern ATT_HITS = Pattern.compile("♨\\s*(\\d+)");
	private static final Pattern PILLAR = Pattern.compile("^(\\d+)s (\\d+) hits?$");
	private static final Pattern EGG = Pattern.compile("^(\\d+)s \\d+/\\d+$");
	private static final Pattern RNG = Pattern.compile("^RNG Meter - ([\\d,]+) Stored XP$");
	private static final Pattern AUTO = Pattern.compile("^Took ([\\d,.]+[kKmMbB]?) coins from your bank for auto-slayer");
	private static final Pattern HELLION = Pattern.compile("^Strike using the (\\w+) attunement on your dagger!$");
	private static final Pattern LEVEL = Pattern.compile("^(Wolf|Zombie|Spider|Enderman|Blaze|Vampire) Slayer LVL (\\d+) - (?:Next LVL in [\\d,]+ XP!|LVL MAXED OUT!)$");

	// your boss
	private static Entity boss;
	private static Kind kind = Kind.OTHER;
	private static String name = "";
	private static double hp = -1, maxHp = -1;
	private static int hits = -1, secsLeft = -1, attHits = -1;
	private static long fightFrom, laserFrom, lastHitAt, goneAt;
	private static String attune;
	private static boolean twinclaws, mania, steak, tnt;
	private static int pups, eggs, heads, pillarSecs = -1;
	private static Vec3 pillar;
	private static final List<Vec3> MARKS = new ArrayList<>();
	private static IntOpenHashSet others = new IntOpenHashSet();
	/** The minibosses near you (for their box). */
	private static List<Entity> MINIS = List.of();
	/** 5.2: the minibosses near you with their health, for their bars at the top (nearest first). */
	private record Mini(Entity body, String name, double hp) {
	}
	private static List<Mini> MINI_BARS = List.of();
	/** The highest health each miniboss showed (its full bar). */
	private static final it.unimi.dsi.fastutil.ints.Int2DoubleOpenHashMap MINI_MAX = new it.unimi.dsi.fastutil.ints.Int2DoubleOpenHashMap();
	private static Int2IntOpenHashMap glow = new Int2IntOpenHashMap();
	private static boolean soonShown, pupsWarned;
	private static int ticks = dev.skyglass.pace.Beat.phase();
	private static final Fx.Smooth BAR = new Fx.Smooth(), TRAIL = new Fx.Smooth();
	private static float trail = 1f;
	// the session
	private static String rngXp = "";
	/** 6.12.2026: the title "no drop chosen" came this session. */
	private static boolean rngWarned;
	private static double autoSpent, dropsValue;
	private static String lastDrop = "";
	private static ItemStack lastDropIcon;
	private static long lastDropAt, lastSlayAt;
	private static final IntOpenHashSet ALERTED = new IntOpenHashSet();
	private static long miniAt;
	private static String miniName = "";
	/** The last quest failed or was cancelled: no session card until a new one starts (2.1). */
	private static boolean failed;
	private static long failedAt;

	public static void init() {
		Beat.end("combat.SlayerHelper", SlayerHelper::tick);
	}

	private static String strip(Entity e) {
		return dev.skyglass.world.NameCache.plain(e).strip();
	}

	/** 5.2: the kind of your boss while it is there (for the quiet fight), else null. */
	public static Kind fightKind() {
		return boss != null ? kind : null;
	}

	/**
	 * 6.4: whether you clearly do slayer - your boss stands, or the rule for all ({@link SlayerCalc.Tracker#doing(dev.skyglass.board.Island)}); an open quest
	 * alone is not enough, and neither are the spiders of a dungeon or the wolves of a mineshaft that fill it.
	 */
	public static boolean slaying() {
		return boss != null || BoardTracker.slayer.doing(BoardReader.island());
	}

	/** 5.2: after a boss (slain or failed), the key that calls Maddox - when one is chosen under Keys - as a short line. */
	private static void maddoxKey() {
		if (!GlassConfig.get().maddoxPrompt) return;
		Integer k = GlassConfig.get().keybinds.get("call maddox");
		if (k == null || k < 0) return;
		LuckShow.say(dev.skyglass.util.Mc.keyName(k) + ": call Maddox", 0xFFA030);
	}

	public static Kind kindOf(String s) {
		String l = s == null ? "" : s.toLowerCase(Locale.ROOT);
		if (l.contains("revenant") || l.contains("atoned") || l.contains("zombie")) return Kind.REVENANT;
		if (l.contains("tarantula") || l.contains("brood") || l.contains("spider")) return Kind.TARANTULA;
		if (l.contains("sven") || l.contains("wolf")) return Kind.SVEN;
		if (l.contains("voidgloom") || l.contains("enderman") || l.contains("seraph")) return Kind.VOID;
		if (l.contains("inferno") || l.contains("demonlord") || l.contains("blaze")) return Kind.INFERNO;
		if (l.contains("bloodfiend") || l.contains("riftstalker") || l.contains("vampire")) return Kind.VAMPIRE;
		return Kind.OTHER;
	}

	private static int attuneColor(String a) {
		return switch (a == null ? "" : a) {
			case "ASHEN" -> 0x8A8A8A;
			case "SPIRIT" -> 0xFFFFFF;
			case "CRYSTAL" -> 0x55FFFF;
			case "AURIC" -> 0xFFFF55;
			case "IMMUNE" -> 0xFF5555;
			default -> 0xFFA03C;
		};
	}

	// ------------------------------------------------------------------------------------------------ tick --

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null) {
			boss = null;
			others = new IntOpenHashSet();
			glow = new Int2IntOpenHashMap();
			SlayerWay.off();
			return;
		}
		SlayerWay.tick(mc, boss);
		GlassConfig cfg = GlassConfig.get();
		BoardState st = BoardReader.state();
		boolean quest = st != null && st.slayerBoss != null && !st.slayerBoss.isEmpty() && slaying();
		if (quest) {
			lastSlayAt = System.currentTimeMillis();
			if (cfg.slayerSoon && st.slayerNeeded > 0 && st.slayerCurrent >= 0 && !st.slayerStatus.startsWith("≈")) { // 5.2: never from an estimate // almost there: one stamp when the quest is nine tenths full
				double f = st.slayerCurrent / st.slayerNeeded;
				if (f >= 0.9 && f < 1 && !soonShown) {
					dev.skyglass.gui.Titles.news(SOON, String.format(Locale.ROOT, "%.0f / %.0f", st.slayerCurrent, st.slayerNeeded), 0xFFB454); // only to know: at the top
					soonShown = true;
				}
				if (f < 0.5) soonShown = false;
			}
		} else {
			soonShown = false;
		}
		if (++ticks % 4 != 0) return;
		// a Sven Packmaster calls its pups at half health: one title a little before (1.57.12)
		if (boss == null) pupsWarned = false;
		else if (cfg.svenPups && kind == Kind.SVEN && maxHp > 0 && hp > 0 && !pupsWarned) {
			double f = hp / maxHp;
			if (f <= 0.58 && f > 0.5) {
				pupsWarned = true;
				LuckShow.alert("PUPS SOON", "at half health", 0xFFFFFF);
			}
		}
		if (quest || boss != null || cfg.slayerHideOthers) {
			scan(mc, cfg, quest);
		} else if (!others.isEmpty() || !MINIS.isEmpty() || !MINI_BARS.isEmpty()) {
			others = new IntOpenHashSet();
			MINIS = List.of();
			MINI_BARS = List.of();
		}
		mechanics(mc, cfg);
		SlayerWay.lead(mc, boss, name, kind.color, fightFrom, lastHitAt);
	}

	/** Finds your boss, the other players' bosses (to hide), minibosses that just came. */
	private static void scan(Minecraft mc, GlassConfig cfg, boolean quest) {
		String me = mc.player.getGameProfile().name();
		Entity found = null;
		myTag = null;
		List<Entity[]> foreign = new ArrayList<>();
		List<Entity> minis = new ArrayList<>();
		List<Mini> bars = new ArrayList<>();
		long now = System.currentTimeMillis();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof ArmorStand) || !e.hasCustomName() || e.distanceToSqr(mc.player) > 72 * 72) continue;
			String tag = strip(e);
			int at = tag.indexOf("Spawned by: ");
			if (at >= 0) {
				// 5.2: "Spawned by" is not only over slayer bosses - Diana's mythological mobs (a Harpy) and others carry it too, and were
				// taken for your boss (a "BOSS" title without one, and the real boss's title was then held back). Only a stack whose own
				// name is a slayer boss counts.
				if (!slayerBoss(columnName(mc, e))) continue;
				String owner = tag.substring(at + 12).strip();
				int sp = owner.indexOf(' ');
				if (sp > 0) owner = owner.substring(0, sp);
				Entity body = MobEsp.under(mc, e);
				if (owner.equalsIgnoreCase(me)) {
					myTag = e;
					// 5.2: the boss stays the one found before while it lives under its tag - in a crowd the nearest mob under the tag
					// changes, and a neighbour was taken for the boss (the card and the glow on another mob)
					Entity keep = boss;
					if (keep != null && !keep.isRemoved() && !dev.skyglass.world.EspLive.gone(keep) && flat(keep, e) < 2.25) body = keep;
					if (body != null && !dev.skyglass.world.EspLive.gone(body)) found = body; // a dying boss is not the boss any more
				} else {
					foreign.add(new Entity[] {e, body});
				}
				continue;
			}
			if (quest && e.distanceToSqr(mc.player) < 40 * 40) { // the minibosses around you, for their box
				for (String m : Alerts.MINIBOSSES) {
					if (tag.contains(m)) {
						Entity mb = MobEsp.under(mc, e);
						if (mb != null && !dev.skyglass.world.EspLive.gone(mb)) {
							minis.add(mb);
							Matcher hm = HP.matcher(tag);
							if (hm.find() && e.distanceToSqr(mc.player) < 24 * 24) { // 5.2: its bar at the top
								double v = value(hm.group(1), hm.group(2));
								if (v > MINI_MAX.get(mb.getId())) MINI_MAX.put(mb.getId(), v);
								bars.add(new Mini(mb, m, v));
							}
						}
						break;
					}
				}
			}
			// a miniboss that just came near you (if its chat line did not already say so)
			// 5.2: only where the chat line is left to the tags (the Park) - elsewhere a tag near you is as often another player's miniboss
			if (quest && cfg.miniTag && BoardReader.island() == dev.skyglass.board.Island.PARK && e.tickCount < 60 && !ALERTED.contains(e.getId())
					&& e.distanceToSqr(mc.player) < 14 * 14) {
				for (String m : Alerts.MINIBOSSES) {
					if (tag.contains(m)) {
						ALERTED.add(e.getId());
						if (ALERTED.size() > 400) ALERTED.clear();
						miniboss(m);
						break;
					}
				}
			}
		}
		MINIS = minis;
		bars.sort(java.util.Comparator.comparingDouble(b -> b.body().distanceToSqr(mc.player)));
		MINI_BARS = bars;
		if (MINI_MAX.size() > 200) MINI_MAX.clear();
		// other players' bosses: the body, whatever rides with it, and the tags over it - never yours
		IntOpenHashSet hide = new IntOpenHashSet();
		if (cfg.slayerHideOthers && !foreign.isEmpty()) {
			IntOpenHashSet mine = new IntOpenHashSet();
			if (found != null) {
				mine.add(found.getId());
				for (Entity t : mc.level.getEntities(found, found.getBoundingBox().inflate(1.2, 4, 1.2), x -> x instanceof ArmorStand)) mine.add(t.getId());
			}
			for (Entity[] f : foreign) {
				if (!mine.contains(f[0].getId())) hide.add(f[0].getId());
				Entity body = f[1];
				if (body == null || mine.contains(body.getId())) continue;
				hide.add(body.getId());
				if (body.getVehicle() != null) hide.add(body.getVehicle().getId());
				for (Entity p : body.getPassengers()) hide.add(p.getId());
				for (Entity t : mc.level.getEntities(body, body.getBoundingBox().inflate(1.5, 3.5, 1.5), x -> x instanceof ArmorStand)) {
					if (!mine.contains(t.getId())) hide.add(t.getId());
				}
			}
		}
		others = hide;
		if (found != boss) {
			if (found != null) {
				// a new fight (5.2: no title from here - the chat's "SLAYER BOSS!" and the board say it, once); another body for the same
				// boss (it was out of sight) keeps the fight
				if (boss == null) {
					maxHp = -1;
					hp = -1;
					trail = 1f;
					if (fightFrom == 0 || now - fightFrom > 10 * 60_000) fightFrom = now;
					goneAt = 0;
				}
			} else {
				goneAt = now; // it died (or went out of sight): the kill time ends here
			}
			boss = found;
			laserFrom = 0;
		}
		if (boss == null) return;
		// the tags over the boss: name with health (or hits), the clock of the quest, the attunement
		hits = -1;
		secsLeft = -1;
		attune = null;
		attHits = -1;
		twinclaws = false;
		mania = false;
		steak = false;
		AABB column = myTag != null ? myTag.getBoundingBox().inflate(0.6, 3, 0.6) : boss.getBoundingBox().inflate(0.6, 4, 0.6);
		for (Entity t : mc.level.getEntities(boss, column, x -> x instanceof ArmorStand && x.hasCustomName())) {
			String tag = strip(t);
			if (tag.startsWith("Spawned by")) continue;
			Matcher tm = TIMER.matcher(tag);
			if (tm.matches()) {
				secsLeft = Integer.parseInt(tm.group(1)) * 60 + Integer.parseInt(tm.group(2));
				continue;
			}
			Matcher am = ATTUNE.matcher(tag);
			if (am.find()) {
				attune = am.group(1);
				Matcher ah = ATT_HITS.matcher(tag);
				if (ah.find()) attHits = Integer.parseInt(ah.group(1));
			}
			if (tag.contains("TWINCLAWS")) twinclaws = true;
			if (tag.contains("MANIA")) mania = true;
			Matcher hm = HITS.matcher(tag);
			boolean hasHits = hm.find();
			if (hasHits) hits = Integer.parseInt(hm.group(1));
			Matcher m = HP.matcher(tag);
			if (m.find()) {
				double v = value(m.group(1), m.group(2));
				if (hp >= 0 && v < hp) lastHitAt = now;
				hp = v;
				if (hp > maxHp) maxHp = hp;
				if (tag.contains("҉")) steak = true;
				String n = tag.substring(0, m.start()).replace("☠", "").replace("҉", "").strip();
				if (!n.isEmpty()) name = n;
				kind = kindOf(name);
			} else if (hasHits && hm.start() > 0) {
				String n = tag.substring(0, hm.start()).replace("☠", "").strip();
				if (!n.isEmpty()) name = n;
				kind = kindOf(name);
			}
		}
		// the Voidgloom rides a stand while it fires its laser (about eight seconds)
		if (kind == Kind.VOID && boss.getVehicle() != null) {
			if (laserFrom == 0) laserFrom = now;
		} else {
			laserFrom = 0;
		}
	}

	/** What the boss does around you: pillars, egg sacs, pups, heads, TNT - and the titles for the moments that need you now. */
	private static void mechanics(Minecraft mc, GlassConfig cfg) {
		pups = 0;
		eggs = 0;
		heads = 0;
		pillarSecs = -1;
		pillar = null;
		tnt = false;
		MARKS.clear();
		Int2IntOpenHashMap g = new Int2IntOpenHashMap();
		if (boss == null || !cfg.slayerMechanics) {
			glow = g;
			return;
		}
		if (kind == Kind.INFERNO && attune != null) g.put(boss.getId(), attuneColor(attune)); // the boss glows in the colour to hit it with
		AABB around = mc.player.getBoundingBox().inflate(24);
		for (Entity e : mc.level.getEntities(mc.player, around, x -> x instanceof ArmorStand)) {
			ArmorStand a = (ArmorStand) e;
			String tag = a.hasCustomName() ? strip(a) : "";
			switch (kind) {
				case INFERNO -> {
					Matcher pm = PILLAR.matcher(tag);
					if (pm.matches()) {
						int s = Integer.parseInt(pm.group(1));
						if (pillarSecs < 0 || s < pillarSecs) {
							pillarSecs = s;
							pillar = a.position();
						}
					}
				}
				case TARANTULA -> {
					if (tag.contains("SHOOT ME") || EGG.matcher(tag).matches()) {
						eggs++;
						MARKS.add(a.position());
					}
				}
				case SVEN -> {
					if (tag.contains("Sven Pup")) {
						pups++;
						Entity body = MobEsp.under(mc, a);
						if (body != null) g.put(body.getId(), 0x9FE7FF);
					}
				}
				case VOID -> {
					if (tag.isEmpty() && a.getItemBySlot(EquipmentSlot.HEAD).is(Items.PLAYER_HEAD) && a.distanceToSqr(boss) < 15 * 15) {
						heads++;
						MARKS.add(a.position().add(0, 1.6, 0));
					}
				}
				default -> {
				}
			}
		}
		if (kind == Kind.REVENANT) { // the Atoned Horror's TNT rain: a warning when one is about to go off next to you
			tnt = !mc.level.getEntitiesOfClass(net.minecraft.world.entity.item.PrimedTnt.class, mc.player.getBoundingBox().inflate(4.5)).isEmpty();
		}
		glow = g;
		// one title in the middle for what needs you right now
		if (steak) Titles.hold("STEAK!", "the Steak Stake, now", 0xFF4060);
		else if (twinclaws) Titles.hold("HOLY ICE", "Twinclaws is coming", 0x9FE7FF);
		else if (mania) Titles.hold("MANIA", "stand on the green blocks", 0x6BE68A);
		else if (pillarSecs >= 0 && pillarSecs <= 7) Titles.hold("PILLAR " + pillarSecs + "s", "break the fire pillar", 0xFF8A3C);
		else if (tnt) Titles.hold("TNT!", "step away", 0xFF5555);
	}

	public static double value(String num, String unit) {
		double v;
		try {
			v = Double.parseDouble(num.replace(",", ""));
		} catch (NumberFormatException e) {
			return -1;
		}
		return switch (unit.toLowerCase(Locale.ROOT)) {
			case "k" -> v * 1e3;
			case "m" -> v * 1e6;
			case "b" -> v * 1e9;
			default -> v;
		};
	}

	// ------------------------------------------------------------------------------------------------ chat --

	/** A chat line (plain, colour codes gone). */
	public static void onChat(String t) {
		BoardReader.slayerChat(t.strip());
		if (t.strip().equals("SLAYER QUEST COMPLETE!")) SlayerGoal.onBoss();
		// 2.1: a failed quest hides the session card until the next one starts (the board lags behind the chat)
		if (t.strip().equals("SLAYER QUEST FAILED!") || t.strip().equals("Your Slayer Quest has been cancelled!")) {
			failed = true;
			failedAt = System.currentTimeMillis();
			boss = null;
		} else if (t.strip().equals("SLAYER QUEST STARTED!")) failed = false;
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.slayerAlerts) return;
		t = t.strip();
		// "SLAYER BOSS! The Sven Packmaster IV spawned!" (seen in a recording of 28.11.): the surest sign, a fast kill ends before the
		// board or the tab list shows "Slay the boss!" (1.57.15)
		String mini = SlayerNames.miniboss(t);
		if (t.startsWith("SLAYER BOSS!") && t.endsWith("spawned!")) {
			bossUp(spawnedName(t, 12));
		} else if (mini != null) {
			if (!(cfg.miniTag && BoardReader.island() == dev.skyglass.board.Island.PARK)) miniboss(mini); // the Park's tags say it already
		} else if (t.equals("SLAYER QUEST COMPLETE!")) {
			slain();
		} else if (t.equals("SLAYER QUEST FAILED!")) {
			LuckShow.flash("FAILED", "slayer quest", 0xFF5555);
			boss = null;
			maddoxKey();
		} else if (t.startsWith("YOU COCOONED YOUR SLAYER BOSS")) {
			LuckShow.alert("COCOONED", "your boss is wrapped up", 0xC060FF);
		} else if (t.equals("Your hit was reduced by Hellion Shield!")) {
			Titles.act("WRONG DAGGER", "switch the attunement", 0xFF5555);
		} else {
			Matcher h = HELLION.matcher(t);
			if (h.matches()) {
				String a = h.group(1).toUpperCase(Locale.ROOT);
				Titles.act(a, "attune your dagger", attuneColor(a));
				return;
			}
			Matcher r = RNG.matcher(t);
			if (r.matches()) {
				rngXp = r.group(1);
				// 6.12.2026 (docs/PHASES-53.md phase 3): "Stored XP" - no drop is chosen, the meter only stores; a title once a session
				if (GlassConfig.get().rngNoDrop && !rngWarned) {
					rngWarned = true;
					LuckShow.alert("RNG Meter: no drop chosen", "your slayer XP is only stored", 0xFF55FF);
				}
				return;
			}
			Matcher au = AUTO.matcher(t);
			if (au.find()) {
				String v = au.group(1).replace(",", "");
				char u = Character.toLowerCase(v.charAt(v.length() - 1));
				autoSpent += Character.isLetter(u) ? value(v.substring(0, v.length() - 1), String.valueOf(u)) : value(v, "");
				return;
			}
			Matcher lv = LEVEL.matcher(t);
			if (lv.matches()) levelLine(lv.group(1), Integer.parseInt(lv.group(2)));
		}
	}

	/** A drop (from the drop alerts): remembered for the session card. */
	public static void drop(String item, ItemStack icon, double value) {
		if (System.currentTimeMillis() - lastSlayAt > 180_000 || !BoardTracker.slayer.fits(BoardReader.island())) return; // only while slaying, and never a dungeon's loot
		lastDrop = item;
		lastDropIcon = icon;
		lastDropAt = System.currentTimeMillis();
		if (value > 0) dropsValue += value;
	}

	private static ItemStack icon(Kind k) {
		return new ItemStack(k.icon);
	}

	private static long bossStampAt;
	/** 5.2: the "Spawned by: you" stand of your boss as last found (its column holds the boss's own name, health and clock). */
	private static Entity myTag;

	/** The distance between two entities on the ground plane, squared. */
	private static double flat(Entity a, Entity b) {
		double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
		return dx * dx + dz * dz;
	}

	/** The name on the stand of a "Spawned by" stack that carries the health ("☠ Revenant Horror 2.5M❤", "Voidgloom Seraph 15 Hits"); null. */
	static String columnName(Minecraft mc, Entity spawnedBy) {
		String first = null;
		for (Entity t : mc.level.getEntities(spawnedBy, spawnedBy.getBoundingBox().inflate(0.6, 3, 0.6), x -> x instanceof ArmorStand && x.hasCustomName())) {
			String tag = strip(t);
			Matcher m = HP.matcher(tag);
			int end = m.find() ? m.start() : -1;
			if (end < 0) {
				Matcher h = HITS.matcher(tag);
				end = h.find() ? h.start() : -1;
			}
			if (end <= 0) continue;
			String n = tag.substring(0, end).replace("☠", "").replace("҉", "").strip();
			if (n.isEmpty()) continue;
			if (slayerBoss(n)) return n; // in a crowd another mob's tag may stand close by: the boss's own name first
			if (first == null) first = n;
		}
		return first;
	}

	/** 5.2: whether a name is a slayer boss's - not a miniboss, not Diana's mobs, not anything else with a "Spawned by" tag. */
	static boolean slayerBoss(String name) {
		return SlayerNames.boss(name, Alerts.MINIBOSSES);
	}

	/** Your boss is there (its tag was found, or the board says "Slay the boss!"): one stamp. */
	public static void bossUp(String bossName) {
		long now = System.currentTimeMillis();
		if (!GlassConfig.get().slayerAlerts || now - bossStampAt < 15_000 || now - slainAt < 6000) return;
		if (bossStampAt > 0 && boss != null && boss.isAlive() && fightFrom > 0 && now - fightFrom > 2000) return; // the board was gone for a moment: still the same boss
		bossStampAt = now;
		dev.skyglass.gui.Titles.TURN.drop(c -> c.title.equals(SOON)); // it is here
		if (fightFrom == 0 || boss == null) fightFrom = now;
		Kind k = kindOf(bossName);
		String who = bossName != null && !bossName.isEmpty() ? bossName : "your boss";
		if (GlassConfig.get().slayerBossAlert) {
			SlayerWay.alert(who, k.color);
			return;
		}
		LuckShow.alert("BOSS", who, k.color);
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && GlassConfig.get().luckSounds) dev.skyglass.sound.Tones.play(SoundEvents.NOTE_BLOCK_PLING.value(), 0.8f, 0.8f);
	}

	/** The name in "SLAYER BOSS! The Sven Packmaster IV spawned!". */
	private static String spawnedName(String t, int from) {
		String n = t.substring(from, t.length() - 8).strip();
		return n.startsWith("The ") ? n.substring(4).strip() : n;
	}

	private static void miniboss(String n) {
		long now = System.currentTimeMillis();
		if (now - miniAt < 2500 && n.equals(miniName)) return; // the chat line and the tag both said it
		miniAt = now;
		miniName = n;
		LuckShow.alert("MINI-BOSS", n, 0xFFA030);
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && GlassConfig.get().luckSounds) dev.skyglass.sound.Tones.play(SoundEvents.NOTE_BLOCK_PLING.value(), 0.8f, 1.4f);
	}

	private static void slain() {
		long now = System.currentTimeMillis();
		Kind k = kind;
		BoardState st = BoardReader.state();
		if (st != null && st.slayerBoss != null && !st.slayerBoss.isEmpty()) k = kindOf(st.slayerBoss);
		long took = fightFrom > 0 ? (boss == null && goneAt > fightFrom ? goneAt : now) - fightFrom : -1;
		String time = took > 0 && took < 30 * 60_000 ? String.format(Locale.ROOT, "%.1fs", took / 1000.0) : "";
		SlayerCalc.Info in = BoardTracker.slayer.info();
		String key = k.name() + (in != null && in.tier() > 0 ? "_" + in.tier() : "");
		GlassConfig cfg = GlassConfig.get();
		Long best = cfg.slayerBest.get(key);
		String what = (name.isEmpty() ? k.name().charAt(0) + k.name().substring(1).toLowerCase(Locale.ROOT) : name);
		if (took > 1500 && took < 30 * 60_000 && (best == null || took < best)) {
			cfg.slayerBest.put(key, took);
			GlassConfig.save();
			if (best != null) LuckShow.big("NEW BEST", what + " in " + time + "  (was " + String.format(Locale.ROOT, "%.1fs", best / 1000.0) + ")", 0xFFC93A, icon(k), 0, true);
			else slainFlash(what + "  " + time);
		} else {
			slainFlash(time.isEmpty() ? what : what + "  " + time);
		}
		boss = null;
		fightFrom = 0;
		bossStampAt = 0;
		slainAt = now;
		maddoxKey();
	}

	private static long slainAt;
	private static final String SOON = "BOSS SOON";

	/** Whether the boss has its card on the screen: what that says, the way at the top does not say again. */
	public static boolean bossCardShown() {
		return boss != null && GlassConfig.get().slayerBossCard && HudLayout.shown("slayerboss", 300);
	}

	private static void slainFlash(String sub) {
		LuckShow.flash("SLAIN", sub, 0x5BEA6A);
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && GlassConfig.get().luckSounds) dev.skyglass.sound.Tones.play(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6f, 1.2f);
	}

	/** The "Zombie Slayer LVL 7 - Next LVL in ..." line: a level above the one known is a level up. */
	private static void levelLine(String type, int level) {
		GlassConfig cfg = GlassConfig.get();
		Integer old = cfg.slayerLevels.get(type);
		cfg.slayerLevels.put(type, level);
		if (old != null && level > old) {
			GlassConfig.save();
			Kind k = kindOf(type);
			LuckShow.big("LVL " + level, type + " Slayer", k.color, icon(k), 0, true);
		} else if (old == null || old != level) {
			GlassConfig.save();
		}
	}

	// ----------------------------------------------------------------------------------------------- world --

	/** Whether an entity belongs to another player's boss (not drawn when that is chosen). */
	public static boolean hidden(Entity e) {
		return !others.isEmpty() && others.contains(e.getId());
	}

	/** The glow of pups and of an attuned Demonlord (-1: none from here). */
	public static int glowColor(Entity e) {
		int c = glow.isEmpty() ? -1 : glow.getOrDefault(e.getId(), -1);
		if (c >= 0) return c;
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.slayerBossEsp || cfg.espBoxes) return -1; // 1.56.22: your boss and its minis glow; a box only when asked for
		Entity b = boss;
		if (b != null && b == e) return kind == Kind.INFERNO && attune != null ? attuneColor(attune) : kind.color;
		for (Entity m : MINIS) if (m == e) return 0xFFA030;
		return -1;
	}

	/** The line to your boss, through walls; the fire pillar, egg sacs and heads marked. */
	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		Entity b = boss;
		GlassConfig cfg = GlassConfig.get();
		if (mc.player == null) return;
		if (b == null || !b.isAlive()) {
			if (cfg.slayerBossEsp) for (Entity m : MINIS) {
				if (cfg.espBoxes && !dev.skyglass.world.EspLive.gone(m)) Gizmos.cuboid(m.getBoundingBox().inflate(0.06), GizmoStyle.strokeAndFill(0xFFFFA030, 2.5f, 0x22FFA030)).setAlwaysOnTop();
			}
			return;
		}
		if (cfg.slayerTracer && !SlayerWay.leads()) { // the way on the ground or the straight line, never both
			Vec3 cam = mc.gameRenderer.mainCamera().position();
			Vec3 look = mc.player.getViewVector(1f);
			Vec3 from = cam.add(look.scale(0.6)).add(0, -0.08, 0);
			Vec3 to = b.position().add(0, b.getBbHeight() * 0.5, 0);
			int c = kind == Kind.INFERNO && attune != null ? attuneColor(attune) : kind.color;
			Gizmos.line(from, to, 0xFF000000 | c, 3f).setAlwaysOnTop();
		}
		if (cfg.slayerBossEsp) {
			int c = kind == Kind.INFERNO && attune != null ? attuneColor(attune) : kind.color;
			if (!dev.skyglass.world.EspLive.gone(b)) {
				if (cfg.espBoxes) Gizmos.cuboid(b.getBoundingBox().inflate(0.08), GizmoStyle.strokeAndFill(0xFF000000 | c, 3f, 0x26000000 | c)).setAlwaysOnTop();
				String label = (hits >= 0 ? hits + " hits" : hp >= 0 ? short_(hp) + " ❤" : "") + (secsLeft >= 0 ? "   " + secsLeft / 60 + ":" + String.format(Locale.ROOT, "%02d", secsLeft % 60) : "");
				if (!label.isBlank()) Gizmos.billboardText(label.strip(), b.position().add(0, b.getBbHeight() + 0.9, 0),
						net.minecraft.gizmos.TextGizmo.Style.forColorAndCentered(0xFF000000 | Glass.lighten(c, 0.3f)).withScale(0.32f)).setAlwaysOnTop();
			}
			for (Entity m : MINIS) {
				if (!cfg.espBoxes || dev.skyglass.world.EspLive.gone(m)) continue; // dead: gone this frame
				Gizmos.cuboid(m.getBoundingBox().inflate(0.06), GizmoStyle.strokeAndFill(0xFFFFA030, 2.5f, 0x22FFA030)).setAlwaysOnTop();
			}
		}
		if (!cfg.slayerMechanics) return;
		if (pillar != null) { // the fire pillar: a beam and a ring, brighter the less time is left
			int c = pillarSecs <= 3 ? 0xFFFF4040 : 0xFFFF8A3C;
			Gizmos.line(pillar, pillar.add(0, 6, 0), c, 4f).setAlwaysOnTop();
			Gizmos.circle(pillar.add(0, 0.1, 0), 1.2f, GizmoStyle.stroke(c, 3f)).setAlwaysOnTop();
		}
		int mc2 = kind == Kind.TARANTULA ? 0xFFC060FF : 0xFFD070FF;
		for (Vec3 p : MARKS) Gizmos.cuboid(new AABB(p.x - 0.4, p.y, p.z - 0.4, p.x + 0.4, p.y + 0.8, p.z + 0.4), GizmoStyle.stroke(mc2, 2.5f)).setAlwaysOnTop();
	}

	// ----------------------------------------------------------------------------------------------- cards --

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.screen() != null) return;
		GlassConfig cfg = GlassConfig.get();
		boolean card = cfg.slayerBossCard && boss != null;
		if (card) bossCard(g, mc, cfg);
		if (cfg.slayerMiniBars && !MINI_BARS.isEmpty()) {
			HudLayout.Box over = card ? HudLayout.last("slayerboss") : null; // under the boss's card, wherever the player put that
			if (over == null) miniBars(g, mc, cfg, (g.guiWidth() - MINI_W) / 2, 26);
			else miniBars(g, mc, cfg, Math.round(over.x() + (over.w() - MINI_W) / 2), Math.round(over.y() + over.h()) + 4);
		}
		if (cfg.slayerSessionCard) sessionCard(g, mc, cfg);
	}

	private static final int BOSS_H = 50, MINI_W = 200;

	private static void bossCard(GuiGraphicsExtractor g, Minecraft mc, GlassConfig cfg) {
		Font font = mc.font;
		long now = System.currentTimeMillis();
		int w = 200, h = BOSS_H;
		int x = (g.guiWidth() - w) / 2, y = 26;
		boolean classic = dev.skyglass.gui.Theme.classic();
		HudLayout.begin(g, "slayerboss", x, y, w, h);
		try {
			int c = kind == Kind.INFERNO && attune != null ? attuneColor(attune) : kind.color, r = cfg.cornerRadius <= 0 ? 0 : Math.min(14, cfg.cornerRadius + 2);
			float hit = Math.max(0f, 1f - (now - lastHitAt) / 220f);
			Fx.sprite(g, Fx.GLOW, x + w / 2f, y + h / 2f, w * 1.1f, c, 0.12f + 0.12f * hit);
			Glass.begin();
			try {
				GlassKit.pane(g, x, y, w, h, r, 1f, c);
				if (!classic) Bands.head(g, x, y, w, r, c, 1f); // 7.12.2026: the head in the boss's colour, as on the scoreboard
			} finally {
				Glass.end(g);
			}
			if (classic) g.item(icon(kind), x + 5, y + 5);
			else {
				g.pose().pushMatrix();
				g.pose().translate(x + 6, y + 4);
				g.pose().scale(0.75f, 0.75f);
				g.item(icon(kind), 0, 0);
				g.pose().popMatrix();
			}
			String title = name.isEmpty() ? "Your boss" : name;
			long fight = (now - fightFrom) / 1000;
			Vec3 here = mc.player.position(), there = boss == null ? here : boss.position();
			double away = boss != null && SlayerWay.leads() ? here.distanceTo(there) : 0; // the way to it, which the capsule at the top leaves to this card
			String right = (away >= 4 ? Math.round(away) + "m " + dev.skyglass.nav.Navigator.arrow(here, mc.player.getYRot(), there) + "  " : "") + (secsLeft >= 0 ? secsLeft / 60 + ":" + String.format(Locale.ROOT, "%02d", secsLeft % 60) + "  " : "") + fight + "s";
			g.text(font, Glass.ellipsize(font, title, w - 40 - font.width(right)), classic ? x + 26 : x + 22, classic ? y + 5 : y + 6, Bands.col(Bands.bandName(c), 1f), classic);
			g.text(font, right, x + w - 7 - font.width(right), classic ? y + 5 : y + 6, secsLeft >= 0 && secsLeft < 30 ? 0xFFFF6A5C : 0xFFC9D3E3, classic);
			// the bar: health easing down with a white trail behind it - or the shield hits while a Voidgloom has them
			int bx = classic ? x + 26 : x + 7, by = classic ? y + 16 : y + 22, bw = classic ? w - 33 : w - 14, bh = classic ? 9 : 10, chipY = classic ? y + 29 : y + 35;
			float f = maxHp > 0 && hp >= 0 ? (float) Math.max(0, Math.min(1, hp / maxHp)) : 0f;
			float shown = BAR.to(f, 14f);
			trail = TRAIL.to(now - lastHitAt < 350 ? Math.max(trail, shown) : shown, 3f);
			int tw = Math.round((bw - 2) * Math.max(trail, shown)), fw = Math.round((bw - 2) * shown);
			int low = f < 0.1f && !Fx.none() ? (int) (90 * (0.5 + 0.5 * Math.sin(now / 90.0))) : 0; // under a tenth: it throbs
			GlassKit.bar(g, bx, by, bw, bh, shown, low > 0 ? Glass.lighten(c, low / 300f) : c);
			if (tw > fw) g.fill(bx + 1 + fw, by + 2, bx + 1 + tw, by + bh - 2, 0xB0FFFFFF);
			String label = hits >= 0 ? hits + " hits" : hp >= 0 ? short_(hp) + " ❤" : "";
			g.text(font, label, bx + (bw - font.width(label)) / 2, classic ? by + 1 : by + 1, hits >= 0 ? 0xFFE08CFF : 0xFFFFFFFF, true);
			// the chips: what the boss does right now
			List<String[]> chips = new ArrayList<>();
			if (laserFrom > 0) chips.add(new String[] {"LASER " + Math.max(0, 8 - (now - laserFrom) / 1000) + "s", "D070FF"});
			if (attune != null) chips.add(new String[] {attune + (attHits > 0 ? " ×" + attHits : ""), String.format("%06X", attuneColor(attune))});
			if (pillarSecs >= 0) chips.add(new String[] {"PILLAR " + pillarSecs + "s", "FF8A3C"});
			if (steak) chips.add(new String[] {"STEAK!", "FF4060"});
			if (twinclaws) chips.add(new String[] {"TWINCLAWS", "9FE7FF"});
			if (mania) chips.add(new String[] {"MANIA", "6BE68A"});
			if (eggs > 0) chips.add(new String[] {eggs + " EGG SAC" + (eggs > 1 ? "S" : ""), "C060FF"});
			if (pups > 0) chips.add(new String[] {pups + " PUP" + (pups > 1 ? "S" : ""), "9FE7FF"});
			if (heads > 0) chips.add(new String[] {heads + " HEAD" + (heads > 1 ? "S" : ""), "D070FF"});
			if (tnt) chips.add(new String[] {"TNT", "FF5555"});
			int cx = bx;
			for (String[] ch : chips) {
				int cc = Integer.parseInt(ch[1], 16);
				if (classic) { // the words in their colour
					if (cx + font.width(ch[0]) > x + w) break;
					g.text(font, ch[0], cx, chipY, 0xFF000000 | cc, true);
					cx += font.width(ch[0]) + 8;
					continue;
				}
				int cw = Math.round(font.width(ch[0]) * 0.7f) + 8;
				if (cx + cw > x + w - 6) break;
				Glass.round(g, cx, chipY, cw, 11, 4, Glass.argb(0xC0, Glass.lerp(cc, 0x000000, 0.7f)), Glass.argb(0xC0, Glass.lerp(cc, 0x000000, 0.8f)));
				Glass.outline(g, cx, chipY, cw, 11, 4, 0xB0000000 | cc);
				Fx.textCentered(g, font, ch[0], cx + cw / 2f, chipY + 5.5f, 0.7f, 0xFF000000 | cc);
				cx += cw + 3;
			}
			if (chips.isEmpty()) {
				String hint = switch (kind) {
					case VOID -> "break the beacon · hits drop the shield";
					case INFERNO -> "match the attunement · break pillars";
					case VAMPIRE -> "Holy Ice on Twinclaws · steak at 20%";
					case TARANTULA -> "kill the egg sacs";
					case SVEN -> "kill the pups when they come";
					case REVENANT -> "keep moving";
					default -> "";
				};
				if (classic) g.text(font, hint, x + (w - font.width(hint)) / 2, chipY, dev.skyglass.gui.Theme.C_DIM, true);
				else Fx.textCentered(g, font, hint, x + w / 2f, chipY + 5.5f, 0.8f, 0xC0C9D3E3);
			}
		} finally {
			HudLayout.end(g);
		}
	}

	/**
	 * 5.2 (asked for): a bar for each miniboss near you, under the boss card (or where it stands): its name, its health and a bar - green,
	 * yellow below half, red below a quarter. At most the three nearest; a dead one is gone at once.
	 */
	private static void miniBars(GuiGraphicsExtractor g, Minecraft mc, GlassConfig cfg, int x, int top) {
		Font font = mc.font;
		List<Mini> list = new ArrayList<>(3);
		for (Mini m : MINI_BARS) {
			if (m.body().isRemoved() || dev.skyglass.world.EspLive.gone(m.body())) continue;
			list.add(m);
			if (list.size() == 3) break;
		}
		if (list.isEmpty()) return;
		int w = MINI_W, h = 21, gap = 3;
		HudLayout.begin(g, "slayerminis", x, top, w, list.size() * (h + gap) - gap);
		try {
			int y = top;
			for (Mini m : list) {
				int r = Math.max(4, Math.min(8, cfg.cornerRadius));
				Glass.begin();
				try {
					GlassKit.pane(g, x, y, w, h, r, 1f, 0xFFA030);
					Bands.field(g, x, y, w, h, r, 0xFFA030, 1f);
				} finally {
					Glass.end(g);
				}
				double max = Math.max(m.hp(), MINI_MAX.get(m.body().getId()));
				float f = max > 0 ? (float) Math.max(0, Math.min(1, m.hp() / max)) : 0f;
				boolean classic = dev.skyglass.gui.Theme.classic();
				g.text(font, m.name(), x + 7, y + 3, 0xFFFFBA6B, classic);
				String hp = short_(m.hp()) + " ❤";
				g.text(font, hp, x + w - 6 - font.width(hp), y + 3, 0xFFC9D3E3, classic);
				Glass.meter(g, x + 6, y + 14, w - 12, 3, f, MobBars.color(f) & 0xFFFFFF, 1f);
				y += h + gap;
			}
		} finally {
			HudLayout.end(g);
		}
	}

	/**
	 * The session card while slaying (and two minutes after the last kill), kept plain: the boss and your level on top, the quest as a bar with what is
	 * left, then one fact per line - the name on the left, the value on the right - and the last good drop at the bottom.
	 */
	private static dev.skyglass.ui.Widget session;
	private static long sessionAt;

	private static void sessionCard(GuiGraphicsExtractor g, Minecraft mc, GlassConfig cfg) {
		// 8.12.2026 (asked for): also while the Slayer profit card is up - before, this one stepped back for it, and that was the whole time you were slaying
		long now = System.currentTimeMillis();
		// 2.1 (asked for): only while a quest really runs - not after it failed, not once it is done and none follows
		BoardState st = BoardReader.state();
		if (st == null || st.slayerBoss == null || st.slayerBoss.isEmpty()) return;
		// a new quest whose start line was missed: the board shows real progress a while after the failure
		if (failed && now - failedAt > 5000 && st.slayerNeeded > 0 && !st.slayerStatus.startsWith("≈")) failed = false;
		if (failed) return;
		SlayerCalc.Info in = BoardTracker.slayer.info();
		if (in == null || in.type() == null || in.phase() == SlayerCalc.Phase.NONE || in.phase() == SlayerCalc.Phase.SLAIN) return;
		if (!slaying()) return; // 6.4 (asked for, stricter): only while you clearly do slayer
		if (session == null || now - sessionAt > 500) {
			sessionAt = now;
			session = buildSession(mc.font, cfg, in, now);
		}
		session.show(g, mc.font, 6, Math.max(4, dev.skyglass.mmm.Grind.top(g.guiHeight()) - 6 - session.height())); // right above the profit card
	}

	/** The boss and your level on top, the quest as a bar (what is left, how long), then one fact per line and the last good drop. */
	private static dev.skyglass.ui.Widget buildSession(Font font, GlassConfig cfg, SlayerCalc.Info in, long now) {
		Kind k = kindOf(in.type().boss);
		String head = in.type().boss + (in.tier() > 0 ? " " + roman(in.tier()) : "");
		dev.skyglass.ui.Widget w = dev.skyglass.ui.Widget.of("slayersession", k.sign, k.color, head, 176)
				.trailing(in.level() < 0 ? "" : in.maxed() ? "MAX" : "LVL " + in.level(), in.maxed() ? 0xFFFFC93A : dev.skyglass.ui.Ui.SECONDARY);
		float qf = in.max() > 0 && in.cur() >= 0 ? (float) Math.min(1, in.cur() / in.max()) : 0f;
		boolean grind = in.phase() == SlayerCalc.Phase.GRIND;
		String left = switch (in.phase()) {
			case BOSS -> "Boss is up";
			case SLAIN -> "Slain - next quest";
			default -> in.killsLeft() >= 0 ? in.killsLeft() + " kills left" : "Grinding";
		};
		String right = in.phase() == SlayerCalc.Phase.BOSS && in.fightMs() >= 0 ? in.fightMs() / 1000 + "s" : grind && in.etaMs() > 0 ? "~" + clock(in.etaMs()) : "";
		boolean up = in.phase() == SlayerCalc.Phase.BOSS;
		w.bar(null, left, dev.skyglass.ui.Ui.LABEL, right, "", grind ? qf : 1f, up ? 0xFF5555 : 0).sign(up ? Signs.SLAYER_BOSS : in.phase() == SlayerCalc.Phase.SLAIN ? Signs.SLAYER_SLAIN : Signs.SLAYER_QUEST, up ? 0xFF5555 : k.color);
		// 1.57.16: compact - three facts, then the goal with its steps
		w.row("Bosses", String.valueOf(in.bosses()), Double.isNaN(in.bossesPerHour()) ? "" : Math.round(in.bossesPerHour()) + "/h").sign(Signs.SLAYER_SLAIN);
		if (!in.maxed() && in.level() >= 0 && !Double.isNaN(in.xpToNext()))
			w.row("To LVL " + (in.level() + 1), Prices.fmt(in.xpToNext()) + " XP", in.bossesToNext() > 0 ? in.bossesToNext() + " bosses" : "").sign(Signs.SLAYER_XP, Hues.MONEY);
		if (!rngXp.isEmpty()) w.row("RNG meter", rngXp + " XP").sign(Signs.RNG_METER, Hues.EVENTS);
		SlayerGoal.View goal = cfg.slayerGoalRows ? SlayerGoal.view(k) : null;
		if (goal != null) {
			boolean all = goal.frac() >= 1f;
			w.band(Signs.FLAG, "Goal", all ? Hues.GOOD : Hues.MONEY);
			w.bar(dev.skyglass.data.Icons.of(goal.id()), goal.name(), all ? 0xFF5BEA6A : 0xFFFFC93A, all ? "READY" : Math.round(goal.frac() * 100) + "%", "", goal.frac(), all ? 0x5BEA6A : 0xFFC93A);
			for (SlayerGoal.Step s : goal.steps()) {
				int c = s.done() ? 0xFF5BEA6A : dev.skyglass.ui.Ui.LABEL;
				w.bar(dev.skyglass.data.Icons.of(s.id()), s.name(), c, s.done() ? "✔" : Prices.fmt(s.have()) + "/" + Prices.fmt(s.need()), "", s.frac(), s.done() ? 0x5BEA6A : 0);
			}
			// 1.57.17: how many bosses the missing material takes, what their quests cost and how long that is at your pace
			double[] per = goal.missing() > 0 && in.tier() > 0 ? SlayerGoal.perBoss(k, in.tier()) : new double[] {0, 0};
			if (per[0] > 0) {
				long bosses = (long) Math.ceil(goal.missing() / per[0]);
				String pace = Double.isNaN(in.bossesPerHour()) || in.bossesPerHour() <= 0 ? "" : "~" + hours(bosses / in.bossesPerHour());
				w.row("Bosses to go", (per[1] > 0 ? "" : "~") + Prices.fmt(bosses), pace).sign(k.sign, k.color);
			}
		}
		if (!lastDrop.isEmpty() && now - lastDropAt < 10 * 60_000) {
			float pop = Math.max(0f, 1f - (now - lastDropAt) / 600f);
			w.band(Signs.RARE_DROP, "Last drop", 0xFF7AD9).row(lastDropIcon, lastDrop, 0xFF000000 | Glass.lerp(0xFF7AD9, 0xFFFFFF, pop), "", "").sign(Signs.STAR);
		}
		return w.layout(font);
	}

	private static String hours(double h) {
		return h >= 10 ? Math.round(h) + "h" : h >= 1 ? String.format(Locale.ROOT, "%.1fh", h) : Math.max(1, Math.round(h * 60)) + "m";
	}

	private static String clock(long ms) {
		long s = ms / 1000;
		return s >= 60 ? s / 60 + ":" + String.format(Locale.ROOT, "%02d", s % 60) : s + "s";
	}

	private static String roman(int n) {
		return switch (n) {
			case 1 -> "I";
			case 2 -> "II";
			case 3 -> "III";
			case 4 -> "IV";
			case 5 -> "V";
			default -> String.valueOf(n);
		};
	}

	private static String short_(double v) {
		if (v >= 1e9) return String.format(Locale.ROOT, "%.1fB", v / 1e9);
		if (v >= 1e6) return String.format(Locale.ROOT, "%.1fM", v / 1e6);
		if (v >= 1e3) return String.format(Locale.ROOT, "%.1fk", v / 1e3);
		return String.valueOf(Math.round(v));
	}
}
