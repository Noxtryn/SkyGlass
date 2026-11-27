package dev.skyglass.fishing;

import com.google.gson.Gson;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.hud.HudLayout;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;

/**
 * Sea creatures: a card that counts what you catch - per creature with its share, in total and per hour, with the double hooks - for the
 * session or for all time, and under it the rare creatures that are near you right now with their health. Those glow as well.
 */
public final class SeaCreatures {
	private SeaCreatures() {
	}

	private static final class Stats {
		Map<String, Integer> counts = new HashMap<>();
		int total, doubleHooks;
		long activeMs;
	}

	private static Stats session = new Stats(), all = new Stats();
	private static final Map<String, Integer> COLORS = new HashMap<>();
	private static final List<String> RARE = new ArrayList<>();
	private static final List<String> KNOWN = new ArrayList<>();
	/** Sea creatures standing near you, and since when there are any (they have to be killed before they pile up or run out of time). */
	private static String totem;
	private static boolean totemLow;
	private static long totemAt;
	private static int nearbyCount;
	private static long nearbySince;
	private static boolean warned;
	private static final List<String[]> NEARBY = new ArrayList<>();
	private static Int2IntOpenHashMap glow = new Int2IntOpenHashMap();
	private static long lastCatch, lastTick;
	/** When each catch of this session came (for the per-minute bars), and the last one (for the row that lights up). */
	private static final java.util.ArrayDeque<Long> HISTORY = new java.util.ArrayDeque<>();
	private static String lastName = "";
	private static boolean lastDouble;
	private static long lastNameAt;
	/** Rare creatures being fought: their name tag's id -> {name, first seen, x, y, z}; and their bodies for the lootshare ring. */
	private static final Map<Integer, Object[]> FIGHTS = new HashMap<>();
	private static final List<net.minecraft.world.phys.Vec3> RARE_AT = new ArrayList<>();
	private static net.minecraft.world.phys.Vec3 totemAtPos;
	private static final Map<String, dev.skyglass.gui.Fx.Smooth> SMOOTH = new HashMap<>();
	private static int sinceRare, prevSinceRare;
	/** Catches in a row (no more than 45 seconds apart), the best of this session, and the rare ones of this session. */
	static int streak, bestStreak, rares;
	static long streakAt;
	static boolean recapShown;
	private static Path file;
	private static int ticks;

	public static void init() {
		file = FabricLoader.getInstance().getConfigDir().resolve("skyglass").resolve("fishing.json");
		try {
			if (Files.exists(file)) {
				Stats s = new Gson().fromJson(Files.readString(file, StandardCharsets.UTF_8), Stats.class);
				if (s != null && s.counts != null) all = s;
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Fishing stats could not be read: {}", e.toString());
		}
	}

	/** A rare creature by name (the alerts class knows the list): its tags are looked for near you. */
	public static void rare(String name) {
		RARE.add(name);
	}

	/** Any sea creature by name: its tags are counted near you. */
	public static void known(String name) {
		KNOWN.add(name);
	}

	/** One catch (two creatures with a double hook). */
	public static void caught(String name, int rgb, boolean rareOne, boolean doubleHook) {
		int n = doubleHook ? 2 : 1;
		for (Stats s : new Stats[] {session, all}) {
			s.counts.merge(name, n, Integer::sum);
			s.total += n;
			if (doubleHook) s.doubleHooks++;
		}
		COLORS.put(name, rgb);
		long nowC = System.currentTimeMillis();
		streak = nowC - lastCatch < 45_000 ? streak + n : n;
		streakAt = nowC;
		bestStreak = Math.max(bestStreak, streak);
		if (rareOne) rares++;
		recapShown = false;
		prevSinceRare = sinceRare;
		sinceRare = rareOne ? 0 : sinceRare + n;
		lastCatch = System.currentTimeMillis();
		for (int i = 0; i < n; i++) HISTORY.addLast(lastCatch);
		while (!HISTORY.isEmpty() && lastCatch - HISTORY.peekFirst() > 30 * 60_000L) HISTORY.pollFirst();
		lastName = name;
		lastDouble = doubleHook;
		lastNameAt = lastCatch;
		dev.skyglass.track.Tracker.fishEvent();
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, new Gson().toJson(all), StandardCharsets.UTF_8);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Fishing stats could not be saved: {}", e.toString());
		}
	}

	/** How many of this creature (this session / all time), the share of all catches, and the catches since the last rare one. */
	public static int count(String name, boolean allTime) {
		return (allTime ? all : session).counts.getOrDefault(name, 0);
	}

	public static int total(boolean allTime) {
		return (allTime ? all : session).total;
	}

	/** The catches since the rare one before the last catch (what a rare catch came "after"). */
	public static int prevSinceRare() {
		return prevSinceRare;
	}

	/** This session in numbers, for the recap: {catches, per hour, double hooks, rare ones, best streak, minutes}; and the top creature. */
	public static double[] sessionNumbers() {
		double hours = session.activeMs / 3_600_000.0;
		return new double[] {session.total, hours > 0.008 ? session.total / hours : 0, session.doubleHooks, rares, bestStreak, session.activeMs / 60_000.0};
	}

	public static String topCreature() {
		String best = null;
		int n = 0;
		for (Map.Entry<String, Integer> e : session.counts.entrySet()) {
			if (e.getValue() > n) {
				n = e.getValue();
				best = e.getKey();
			}
		}
		return best == null ? "-" : best + " (" + n + ")";
	}

	static long lastCatchAt() {
		return lastCatch;
	}

	public static int sinceRare() {
		return sinceRare;
	}

	/** Whether the last catch (within two seconds) was this creature on a double hook. */
	public static boolean wasDouble(String name) {
		return lastDouble && name.equals(lastName) && System.currentTimeMillis() - lastNameAt < 2000;
	}

	public static void reset() {
		session = new Stats();
		sinceRare = 0;
	}

	public static int glowColor(Entity e) {
		return glow.isEmpty() ? -1 : glow.getOrDefault(e.getId(), -1);
	}

	/** Twice a second while you fish: the rare creatures around you. */
	public static void tick(Minecraft mc) {
		FishingRecap.tick(mc);
		long now = System.currentTimeMillis();
		boolean fishing = mc.player.fishing != null || now - lastCatch < 300_000;
		if (fishing && now - lastCatch < 120_000) {
			session.activeMs += Math.min(1000, now - lastTick);
			all.activeMs += Math.min(1000, now - lastTick);
		}
		lastTick = now;
		if (goldenFrom == 0 && mc.player.fishing != null && mc.player.fishing.isInLava() && dev.skyglass.board.BoardReader.island() == dev.skyglass.board.Island.CRIMSON) goldenFrom = now;
		if (goldenFrom > 0 && now - lastCatch > 600_000 && mc.player.fishing == null) goldenFrom = 0; // stopped fishing
		if (++ticks % 10 != 0) return;
		NEARBY.clear();
		Int2IntOpenHashMap next = new Int2IntOpenHashMap();
		java.util.Set<Integer> seenFights = new java.util.HashSet<>();
		List<net.minecraft.world.phys.Vec3> rareAt = new ArrayList<>();
		if (fishing && GlassConfig.get().fishingNearby && !RARE.isEmpty()) {
			for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(32), x -> x instanceof ArmorStand && x.hasCustomName())) {
				String tag = dev.skyglass.world.NameCache.plain(e);
				if (!tag.contains("❤")) continue;
				for (String r : RARE) {
					if (!tag.contains(r)) continue;
					String hp = tag.substring(tag.indexOf(r) + r.length()).trim();
					NEARBY.add(new String[] {r, hp});
					seenFights.add(e.getId());
					FIGHTS.computeIfAbsent(e.getId(), k -> new Object[] {r, now, 0.0, 0.0, 0.0});
					Object[] f = FIGHTS.get(e.getId());
					f[2] = e.getX();
					f[3] = e.getY();
					f[4] = e.getZ();
					rareAt.add(new net.minecraft.world.phys.Vec3(e.getX(), e.getY() - 2.0, e.getZ()));
					for (Entity body : mc.level.getEntities(e, e.getBoundingBox().inflate(1.5, 4, 1.5), x -> x instanceof LivingEntity && !(x instanceof ArmorStand) && x != mc.player)) {
						next.put(body.getId(), 0xFF55FF);
						rareAt.set(rareAt.size() - 1, body.position());
						break;
					}
					break;
				}
				if (NEARBY.size() >= 5) break;
			}
		}
		glow = next;
		RARE_AT.clear();
		RARE_AT.addAll(rareAt);
		// a rare creature whose tag is gone while you stood close to it: it died - how long the fight took
		for (java.util.Iterator<Map.Entry<Integer, Object[]>> it = FIGHTS.entrySet().iterator(); it.hasNext();) {
			Map.Entry<Integer, Object[]> f = it.next();
			if (seenFights.contains(f.getKey())) continue;
			it.remove();
			Object[] v = f.getValue();
			Entity still = mc.level.getEntity(f.getKey());
			double d = mc.player.position().distanceTo(new net.minecraft.world.phys.Vec3((Double) v[2], (Double) v[3], (Double) v[4]));
			if (still == null && d < 30 && GlassConfig.get().fishingKillTime) {
				double secs = (now - (Long) v[1]) / 1000.0;
				// on screen, not in the chat: a stamp with the creature and how long it took
				dev.skyglass.gui.LuckShow.flash("SLAIN", v[0] + "  " + String.format(Locale.ROOT, "%.1fs", secs), 0xFF7AD9);
			}
		}
		// a Totem of Corruption near you: the time it has left stands on a tag beside it
		String left = null;
		if (GlassConfig.get().fishingTotem) {
			for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(20), x -> x instanceof ArmorStand && x.hasCustomName())) {
				if (!dev.skyglass.world.NameCache.plain(e).contains("Totem of Corruption")) continue;
				for (Entity o : mc.level.getEntities(e, e.getBoundingBox().inflate(1, 3, 1), x -> x instanceof ArmorStand && x.hasCustomName())) {
					String tag = dev.skyglass.world.NameCache.plain(o);
					if (tag.startsWith("Remaining: ")) left = tag.substring(11).trim();
				}
				if (left != null) {
					totemAtPos = new net.minecraft.world.phys.Vec3(e.getX(), e.getY() - 1.5, e.getZ());
					break;
				}
			}
		}
		if (left == null && totem != null && totemLow && now - totemAt < 3000) {
			dev.skyglass.gui.Titles.show("TOTEM", "has run out", 0xAA00AA);
			totemLow = false;
		}
		if (left != null) {
			totemAt = now;
			totemLow = !left.contains("m");
		}
		totem = left;
		if (left == null) totemAtPos = null;
		// how many sea creatures stand around you, and for how long: the cap and the despawn clock
		int count = 0;
		if (fishing && GlassConfig.get().fishingCapAlert) {
			for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(30), x -> x instanceof ArmorStand && x.hasCustomName())) {
				String tag = dev.skyglass.world.NameCache.plain(e);
				if (!tag.contains("\u2764")) continue;
				for (String k : KNOWN) {
					if (tag.contains(k)) {
						count++;
						break;
					}
				}
			}
		}
		if (count > 0 && nearbyCount == 0) nearbySince = now;
		if (count == 0) warned = false;
		nearbyCount = count;
		if (count > 0) dev.skyglass.track.Tracker.fishEvent(); // their drops belong to fishing
		int cap = GlassConfig.get().fishingCap;
		boolean full = count >= cap, old = count > 0 && now - nearbySince > 300_000;
		if ((full || old) && !warned) {
			warned = true;
			dev.skyglass.gui.Titles.show("KILL", full ? count + " sea creatures" : "5 minutes are up", 0xFF5555);
			RareCatchFx.capWarning();
			mc.player.playSound(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, 0.5f);
		}
	}

	/** Lava fishing on the Crimson Isle: since when (for the golden fish), reset when one shows. */
	private static long goldenFrom;

	public static void goldenFish() {
		goldenFrom = System.currentTimeMillis();
	}

	private static float hpFraction(String hp) {
		java.util.regex.Matcher m = dev.skyglass.util.Rx.p("([\\d.,]+)([kKmMbB]?)/([\\d.,]+)([kKmMbB]?)").matcher(hp.replaceAll("\u00a7.", ""));
		if (!m.find()) return -1;
		double cur = num(m.group(1), m.group(2)), max = num(m.group(3), m.group(4));
		return max <= 0 ? -1 : (float) Math.max(0, Math.min(1, cur / max));
	}

	private static double num(String n, String unit) {
		double v;
		try {
			v = Double.parseDouble(n.replace(",", ""));
		} catch (NumberFormatException e) {
			return 0;
		}
		return switch (unit.toLowerCase(Locale.ROOT)) {
			case "k" -> v * 1e3;
			case "m" -> v * 1e6;
			case "b" -> v * 1e9;
			default -> v;
		};
	}

	private static float smooth(String key, float target, float speed) {
		return SMOOTH.computeIfAbsent(key, k -> new dev.skyglass.gui.Fx.Smooth()).to(target, speed);
	}

	/**
	 * The fishing card: a header with the rod, three tiles (catches, per hour, double hooks with a ring), the catches per minute of the last
	 * twenty minutes as bars, the creatures with share bars (the one just caught lights up), and the state around you - since rare, the
	 * cap with its clock, the totem and the rare creatures with their health. Numbers count up, bars grow.
	 */
	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.fishingTracker || mc.player == null || mc.gui.screen() != null) return;
		long now = System.currentTimeMillis();
		Stats s = cfg.fishingTrackerTotal ? all : session;
		boolean active = mc.player.fishing != null || now - lastCatch < 300_000;
		if (!active || (session.total == 0 && NEARBY.isEmpty() && nearbyCount == 0 && totem == null)) return;
		Font font = mc.font;
		List<Map.Entry<String, Integer>> top = new ArrayList<>(s.counts.entrySet());
		top.sort((x1, x2) -> x2.getValue() - x1.getValue());
		int rows = Math.min(cfg.fishingTrackerRows, top.size());
		int w = 176;
		boolean goldenRow = cfg.fishingGoldenTimer && goldenFrom > 0 && dev.skyglass.board.BoardReader.island() == dev.skyglass.board.Island.CRIMSON;
		int statusRows = 1 + (nearbyCount > 0 ? 1 : 0) + (totem != null ? 1 : 0) + NEARBY.size() + (goldenRow ? 1 : 0);
		int h = 18 + 28 + 18 + rows * 11 + (top.size() > rows ? 9 : 0) + 4 + statusRows * 11 + 4;
		int x = 6, y = Math.round(g.guiHeight() * 0.30f);
		HudLayout.begin(g, "fishing", x, y, w, h);
		try {
			int accent = cfg.accent & 0xFFFFFF;
			float pulse = dev.skyglass.gui.Fx.light() ? Math.max(0f, 1f - (now - lastCatch) / 900f) : 0f; // a catch makes the card breathe for a moment
			GlassKit.pane(g, x, y, w, h, Math.max(4, cfg.cornerRadius));
			if (pulse > 0) Glass.outline(g, x, y, w, h, Math.max(4, cfg.cornerRadius), Glass.argb((int) (0xA0 * pulse), 0x7FD7FF));
			// header: rod, title, mode
			g.pose().pushMatrix();
			g.pose().translate(x + 5, y + 3);
			g.pose().scale(0.75f, 0.75f);
			g.item(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FISHING_ROD), 0, 0);
			g.pose().popMatrix();
			Glass.text(g, font, "Fishing", x + 19, y + 5, 0xFF9BE3FF);
			// the streak: catches in a row, hotter as it grows; it bounces when it rises
			int st = now - lastCatch < 45_000 ? streak : 0;
			if (st >= 3) {
				String sl = "\u00d7" + st;
				int heat = st >= 50 ? 0xFF4A4A : st >= 25 ? 0xFF8A2E : st >= 10 ? 0xFFC94A : 0xFFFFFF;
				int sx = x + 19 + font.width("Fishing") + 6;
				float bounce = Math.max(0f, 1f - (now - streakAt) / 400f);
				Fx.sprite(g, Fx.GLOW, sx + font.width(sl) / 2f + 3, y + 9, 26 + 10 * bounce, heat, 0.35f + 0.25f * bounce);
				g.pose().pushMatrix();
				g.pose().translate(sx + 3, y + 5);
				g.pose().scale(1f + 0.25f * bounce, 1f + 0.25f * bounce);
				g.text(font, sl, 0, 0, 0xFF000000 | heat, true);
				g.pose().popMatrix();
			}
			String mode = cfg.fishingTrackerTotal ? "all time" : "session";
			int mw = font.width(mode) + 8;
			Glass.round(g, x + w - 5 - mw, y + 4, mw, 10, 5, cfg.fishingTrackerTotal ? 0x50FF7AD9 : 0x506BE68A);
			Glass.text(g, font, mode, x + w - 1 - mw, y + 5, cfg.fishingTrackerTotal ? 0xFFFFB0E8 : 0xFFB6F5C4);
			// three tiles
			int ty = y + 18, tw = (w - 12 - 8) / 3;
			double hours = s.activeMs / 3_600_000.0;
			float perHour = hours > 0.008 ? (float) (s.total / hours) : 0f;
			float dhRate = s.total - s.doubleHooks > 0 ? (float) s.doubleHooks / (s.total - s.doubleHooks) : 0f;
			String[] labels = {"CATCHES", "PER HOUR", "DOUBLE"};
			for (int i = 0; i < 3; i++) {
				int tx = x + 6 + i * (tw + 4);
				Glass.round(g, tx, ty, tw, 25, 5, 0x30FFFFFF, 0x14FFFFFF);
				Glass.textScaled(g, font, labels[i], tx + 4, ty + 3, 0.7f, 0xFFA9B4C6);
				String v;
				int col;
				if (i == 0) {
					v = String.format(Locale.ROOT, "%,d", Math.round(smooth("total", s.total, 8f)));
					col = 0xFFFFFFFF;
				} else if (i == 1) {
					v = perHour > 0 ? String.format(Locale.ROOT, "%,d", Math.round(smooth("ph", perHour, 3f))) : "-";
					col = 0xFFFFC94A;
				} else {
					float r = smooth("dh", dhRate, 4f);
					v = String.format(Locale.ROOT, "%.0f%%", r * 100);
					col = 0xFF76D8FF;
					// a small ring: the share of catches that were double hooks
					float cx2 = tx + tw - 9, cy2 = ty + 15;
					dev.skyglass.gui.Fx.arc(g, cx2, cy2, 5.5f, 2f, 0, 360, 0x30FFFFFF);
					dev.skyglass.gui.Fx.arc(g, cx2, cy2, 5.5f, 2f, 0, Math.min(360f, r * 360f), 0xFF76D8FF);
				}
				float bump = i == 0 ? pulse : 0f;
				g.pose().pushMatrix();
				g.pose().translate(tx + 4, ty + 12);
				g.pose().scale(1f + 0.15f * bump, 1f + 0.15f * bump);
				g.text(font, v, 0, 0, col, true);
				g.pose().popMatrix();
			}
			// catches per minute, the last twenty minutes, newest on the right
			int by = ty + 30, bh = 12, bars = 20, bw = (w - 12) / bars;
			int[] per = new int[bars];
			for (long t : HISTORY) {
				int ago = (int) ((now - t) / 60_000L);
				if (ago < bars) per[bars - 1 - ago]++;
			}
			int max = 1;
			for (int v2 : per) max = Math.max(max, v2);
			for (int i = 0; i < bars; i++) {
				float hgt = smooth("bar" + i, per[i] / (float) max, 6f) * bh;
				int bx = x + 6 + i * bw;
				g.fill(bx, by + bh - 1, bx + bw - 1, by + bh, 0x20FFFFFF);
				if (hgt >= 0.5f) {
					int c1 = Glass.lerp(0x4FC3F7, 0x9BE3FF, i / (float) bars);
					if (i == bars - 1) c1 = Glass.lerp(c1, 0xFFFFFF, pulse);
					g.fillGradient(bx, Math.round(by + bh - hgt), bx + bw - 1, by + bh, 0xE0000000 | c1, 0x60000000 | c1);
				}
			}
			// the creatures
			int ry = by + bh + 6;
			for (int i = 0; i < rows; i++) {
				Map.Entry<String, Integer> e = top.get(i);
				int c = COLORS.getOrDefault(e.getKey(), 0xE4EAF4);
				float share = e.getValue() / (float) Math.max(1, s.total);
				float sw = smooth("share:" + e.getKey(), share, 5f);
				int rw = w - 12;
				Glass.round(g, x + 6, ry - 1, Math.max(4, Math.round(rw * sw)), 10, 3, Glass.argb(0x38, c));
				float flash = e.getKey().equals(lastName) ? Math.max(0f, 1f - (now - lastNameAt) / 1500f) : 0f;
				if (flash > 0) Glass.round(g, x + 6, ry - 1, rw, 10, 3, Glass.argb((int) (0x70 * flash), 0xFFFFFF));
				g.fill(x + 9, ry + 3, x + 12, ry + 6, 0xFF000000 | c);
				g.text(font, e.getKey(), x + 15, ry + 1, 0xFF000000 | Glass.lighten(c, 0.25f), true);
				String right = String.format(Locale.ROOT, "%d  %.1f%%", Math.round(smooth("n:" + e.getKey(), e.getValue(), 8f)), share * 100);
				g.text(font, right, x + w - 8 - font.width(right), ry + 1, 0xFFE4EAF4, true);
				ry += 11;
			}
			if (top.size() > rows) {
				Glass.textScaled(g, font, "+ " + (top.size() - rows) + " more", x + 15, ry, 0.7f, 0xFF8A94A6);
				ry += 9;
			}
			g.fill(x + 6, ry + 1, x + w - 6, ry + 2, Glass.argb(0x40, accent));
			ry += 5;
			// around you
			int sr = sinceRare;
			int srCol = sr < 60 ? 0xFF6BE68A : sr < 160 ? 0xFFFFC94A : 0xFFFF6A5C;
			g.text(font, "Since rare", x + 6, ry, 0xFFC9D3E3, true);
			String srs = String.valueOf(sr);
			g.text(font, srs, x + w - 6 - font.width(srs), ry, srCol, true);
			ry += 11;
			if (nearbyCount > 0) {
				long sec = (now - nearbySince) / 1000;
				float fill = Math.min(1f, nearbyCount / (float) Math.max(1, cfg.fishingCap));
				int cc = fill >= 1f || sec >= 300 ? 0xFF5555 : fill > 0.7f || sec >= 240 ? 0xFFB454 : 0x6BE68A;
				g.text(font, "Nearby", x + 6, ry, 0xFFC9D3E3, true);
				int barX = x + 46, barW = w - 46 - 50;
				Glass.round(g, barX, ry + 2, barW, 5, 2, 0x30FFFFFF);
				Glass.round(g, barX, ry + 2, Math.max(3, Math.round(barW * smooth("cap", fill, 6f))), 5, 2, 0xFF000000 | cc);
				String clock = nearbyCount + "/" + cfg.fishingCap + " " + sec / 60 + ":" + String.format(Locale.ROOT, "%02d", sec % 60);
				g.text(font, clock, x + w - 6 - font.width(clock), ry, 0xFF000000 | cc, true);
				ry += 11;
			}
			if (totem != null) {
				float blink = totemLow ? 0.6f + 0.4f * (float) Math.sin(now / 150.0) : 1f;
				g.text(font, "Totem", x + 6, ry, 0xFFC9D3E3, true);
				g.text(font, totem, x + w - 6 - font.width(totem), ry, Glass.mulAlpha(totemLow ? 0xFFFF6A5C : 0xFFC792EA, blink), true);
				ry += 11;
			}
			for (String[] n : NEARBY) {
				float glowA = dev.skyglass.gui.Fx.full() ? 0.55f + 0.45f * (float) Math.sin(now / 220.0) : 0.8f;
				g.fill(x + 7, ry + 2, x + 10, ry + 6, Glass.mulAlpha(0xFFFF7AD9, glowA));
				g.text(font, n[0], x + 13, ry, 0xFFFF7AD9, true);
				// "500k/1.2M❤": a bar that drains with its health
				float frac = hpFraction(n[1]);
				if (frac >= 0) {
					int barX = x + 13 + font.width(n[0]) + 5, barW = x + w - 8 - font.width(n[1]) - 4 - barX;
					if (barW > 12) {
						Glass.round(g, barX, ry + 2, barW, 5, 2, 0x30FFFFFF);
						int hc = frac > 0.5f ? 0x6BE68A : frac > 0.2f ? 0xFFC94A : 0xFF5555;
						Glass.round(g, barX, ry + 2, Math.max(2, Math.round(barW * smooth("hp:" + n[0], frac, 8f))), 5, 2, 0xFF000000 | hc);
					}
				}
				g.text(font, n[1], x + w - 6 - font.width(n[1]), ry, 0xFFFF6A5C, true);
				ry += 11;
			}
			if (goldenRow) {
				long since = (now - goldenFrom) / 1000;
				String gt = since / 60 + ":" + String.format(Locale.ROOT, "%02d", since % 60);
				g.text(font, "Golden fish", x + 6, ry, 0xFFC9D3E3, true);
				g.text(font, gt, x + w - 6 - font.width(gt), ry, 0xFFFFC94A, true);
				ry += 11;
			}
		} finally {
			HudLayout.end(g);
		}
	}

	/** In the world: the lootshare range around rare creatures (green while you are inside it), and the reach of a Totem of Corruption. */
	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (mc.player == null) return;
		long now = System.currentTimeMillis();
		float pulse = dev.skyglass.gui.Fx.full() ? 0.6f + 0.4f * (float) Math.sin(now / 300.0) : 0.85f;
		if (cfg.fishingLootshareRing) {
			for (net.minecraft.world.phys.Vec3 at : RARE_AT) {
				boolean inside = mc.player.position().distanceTo(at) <= 30;
				int c = inside ? 0x6BE68A : 0xFF5555;
				int a = (int) (0xC0 * pulse);
				net.minecraft.gizmos.Gizmos.circle(at.add(0, 0.05, 0), 30f, net.minecraft.gizmos.GizmoStyle.stroke((a << 24) | c, 2.5f)).setAlwaysOnTop();
			}
		}
		if (cfg.fishingTotemRing && totemAtPos != null) {
			int c = totemLow ? 0xFF5555 : 0xC792EA;
			net.minecraft.gizmos.Gizmos.circle(totemAtPos.add(0, 0.05, 0), 16f, net.minecraft.gizmos.GizmoStyle.strokeAndFill(0xD0000000 | c, 2.5f, ((int) (0x18 * pulse) << 24) | c)).setAlwaysOnTop();
		}
	}

	private static String hex(int rgb) {
		return String.format("%06X", rgb & 0xFFFFFF);
	}
}
