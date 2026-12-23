package dev.skyglass.events;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.world.NameCache;
import dev.skyglass.world.Soft;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Diana's four rare mobs near you (3.2, docs/DIANA-PLAN.md phase D3) - Minos Inquisitor, Sphinx, King Minos, Manticore, yours or
 * anyone's, found by their name tag while the ritual runs:
 * <ul>
 * <li>a box around the mob in its own colour ({@link DianaColors}) and its name with its health above it; with the soft cheats unlocked
 * also through walls, with a line to it;</li>
 * <li>a ring of 30 blocks around it - where a kill still gives you loot share - green while you stand inside;</li>
 * <li>a title when it is almost dead (hit it now for your share), and when it is down, after how long.</li>
 * </ul>
 * The rare-mob and Shuriken displays share a name-tag scan four times a second in the Hub; ten times while a mob is marked (events/DianaParty
 * wants to know at once when it is down).
 */
public final class DianaMobs {
	private DianaMobs() {
	}

	private static final Pattern HP = Pattern.compile("([\\d.,]+)([kKmMbB]?)\\s*/\\s*([\\d.,]+)([kKmMbB]?)");
	private static final Pattern ZERO = Pattern.compile("(?:^|\\s)0(?:\\.0+)?[kKmMbB]?\\s*❤");
	/** While King Minos cannot be hurt his tag counts blows and shows no health ("8 Hits"). A Jerry's does as well. */
	private static final Pattern KING_HITS = Pattern.compile("\\b\\d+\\s+Hits\\b");
	private static final int GREEN = 0x5BEA6A;
	/** Where a kill still shares its loot, and how high a name tag floats above the mob's feet. */
	private static final double SHARE = 30, TAG = 2.4;

	enum ShurikenStatus {
		INACTIVE, MISSING, TAGGED
	}

	private record ShurikenTarget(ArmorStand stand, Component name, ShurikenStatus status) {
	}

	private static ShurikenTarget shurikenTarget;

	private static final class Mob {
		final String name;
		Vec3 pos;
		/** The name tag itself: the box reads its position every frame from it, not from the 4 Hz scan. */
		Entity tag;
		String hp = "";
		float frac = 1f;
		long firstSeen, lastSeen;
		boolean lowSaid;
		/** You dug it out yourself. */
		boolean own;
		/** The share of health last told to the party by itself (2 = half, 1 = a quarter, 0 = a tenth; 3: none yet). */
		int told = 3;

		Mob(String name, long now) {
			this.name = name;
			this.firstSeen = now;
		}
	}

	/** By the name tag's entity id. */
	private static final Int2ObjectOpenHashMap<Mob> MOBS = new Int2ObjectOpenHashMap<>();
	private static int ticks;
	private static Level observedLevel;

	/** The last rare mob that went down around you, and when. */
	private static String downName;
	private static long downAt;

	/**
	 * The rare mob of somebody else that just went down around you, for a loot share nobody had told you of; null when there is none (or
	 * several it can have been).
	 */
	static String fallen(long now) {
		if (downName != null && now - downAt < 3000) return downName;
		Minecraft mc = Minecraft.getInstance();
		Mob best = null;
		int alive = 0;
		for (Mob m : MOBS.values()) {
			if (m.own || m.pos == null || now - m.lastSeen > 3000 || mc.player == null || m.pos.distanceToSqr(mc.player.position()) > 40 * 40) continue;
			alive++;
			if (best == null || m.frac < best.frac) best = m;
		}
		return best != null && (alive == 1 || best.frac <= 0.1f) ? best.name : null;
	}

	/** Whether a rare mob is drawn at its own place, through walls: then its shared waypoint has nothing to add. */
	static boolean marks(java.util.UUID tag) {
		if (tag == null || !GlassConfig.get().dianaMobs || !through()) return false;
		for (Mob m : MOBS.values()) if (m.tag != null && m.tag.getUUID().equals(tag)) return true;
		return false;
	}

	private static boolean through() {
		return Soft.on() && !Soft.sightOnly() && GlassConfig.get().dianaMobEsp;
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(DianaMobs::tick);
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> DianaParty.disconnect());
	}

	/**
	 * The rare mob nearest to you as one line for the party: its name, the health it has left and where it is ("Minos Inquisitor 12% -
	 * 1.2M left | x: 10, y: 70, z: -4"). Null when none is in sight.
	 */
	static String healthLine() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || MOBS.isEmpty()) return null;
		Mob best = null;
		double bd = Double.MAX_VALUE;
		for (Mob m : MOBS.values()) {
			if (m.pos == null) continue;
			double d = m.pos.distanceToSqr(mc.player.position());
			if (d < bd) {
				bd = d;
				best = m;
			}
		}
		return best == null ? null : told(best);
	}

	/** A mob as a party line tells of it. */
	private static String told(Mob m) {
		return m.name + " " + percent(m.frac) + (m.hp.isEmpty() ? "" : " - " + m.hp.replace("❤", "") + " left") + " | x: " + (int) Math.floor(m.pos.x) + ", y: "
				+ (int) Math.floor(m.pos.y - TAG) + ", z: " + (int) Math.floor(m.pos.z);
	}

	/** "12%" - never "0%" for a mob that still lives. */
	private static String percent(float left) {
		return (left > 0 ? Math.max(1, Math.round(left * 100)) : 0) + "%";
	}

	private static double amount(String n, String unit) {
		try {
			double v = Double.parseDouble(n.replace(",", ""));
			return switch (unit.toLowerCase(Locale.ROOT)) {
				case "k" -> v * 1e3;
				case "m" -> v * 1e6;
				case "b" -> v * 1e9;
				default -> v;
			};
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	/** Which of the four a name tag belongs to, or null. */
	static String rareIn(String tag) {
		for (String r : Diana.RARE) if (tag.contains(r)) return r;
		return hits(tag) != null ? KING : null;
	}

	private static final String KING = "King Minos";

	/** King Minos's "8 Hits", or null. */
	static String hits(String tag) {
		if (!tag.contains("Hits") || tag.contains("Jerry")) return null;
		Matcher m = KING_HITS.matcher(tag);
		return m.find() ? m.group() : null;
	}

	/** The health behind a mob's name in its tag. */
	private static Matcher health(String tag, String mob) {
		int at = tag.indexOf(mob);
		return HP.matcher(at < 0 ? tag : tag.substring(at + mob.length()));
	}

	/** The health fraction in a matched name tag, or -1 for an invalid value. */
	private static float healthLeft(Matcher m) {
		double now = amount(m.group(1), m.group(2)), max = amount(m.group(3), m.group(4));
		return now < 0 || max <= 0 ? -1 : (float) Math.max(0, Math.min(1, now / max));
	}

	static ShurikenStatus shurikenStatus(String tag) {
		String rare = rareIn(tag);
		if (rare == null) return ShurikenStatus.INACTIVE;
		Matcher hp = health(tag, rare);
		return shurikenStatus(tag, hp.find() ? healthLeft(hp) : -1);
	}

	/** The server marks the mob's name tag with the current Magic Find glyph or the legacy star. */
	private static ShurikenStatus shurikenStatus(String tag, float health) {
		if (health == 0 || health < 0 && hits(tag) == null) return ShurikenStatus.INACTIVE;
		return tag.indexOf('\uE01A') >= 0 || tag.indexOf('✯') >= 0 ? ShurikenStatus.TAGGED : ShurikenStatus.MISSING;
	}

	/** Named Diana mob with a server-confirmed zero HP tag, not a missing or rounded percentage. */
	static float rollHealth(String tag, String mob) {
		if (!tag.contains(mob)) return -1;
		Matcher hp = health(tag, mob);
		return hp.find() ? healthLeft(hp) : -1;
	}

	static boolean zeroHealth(String tag, String mob) {
		int start = tag.indexOf(mob);
		if (start < 0) return false;
		String tail = tag.substring(start + mob.length());
		Matcher hp = HP.matcher(tail);
		if (hp.find()) return healthLeft(hp) == 0f;
		return ZERO.matcher(tail).find();
	}

	/**
	 * The mob a name tag tells of, for the marked ones; null for any other tag. A tag without a health counts only for the two that have
	 * times without one: a Sphinx that asks its riddle, King Minos while he counts blows.
	 */
	static String marked(String tag, boolean body) {
		for (String mob : DianaParty.MOBS) if (tag.contains(mob)) return body || tag.indexOf('❤') >= 0 || mob.equals("Sphinx") || hits(tag) != null ? mob : null;
		return hits(tag) != null ? KING : null;
	}

	private static void tick(Minecraft mc) {
		GlassConfig cfg = GlassConfig.get();
		long now = System.currentTimeMillis();
		boolean inHub = mc.player != null && mc.level != null && cfg.diana && BoardReader.island() == Island.HUB;
		if (observedLevel != mc.level) {
			observedLevel = mc.level;
			MOBS.clear();
			downName = null;
			DianaParty.resetObservations();
		}
		DianaParty.tick(now);
		boolean watching = inHub && DianaParty.watching(now); // a marked mob: its death counts at once
		if (++ticks % (watching ? 2 : 5) != 0) return;
		boolean looking = inHub && ((cfg.dianaMobs || cfg.dianaAutoHealth) && Diana.recent() || watching);
		boolean scanShuriken = inHub && cfg.dianaShurikenHud;
		shurikenTarget = null;
		if (!looking) MOBS.clear();
		if (!looking && !scanShuriken) return;
		double nearestShuriken = SHARE * SHARE;
		Iterable<Entity> entities = looking ? mc.level.entitiesForRendering()
				: mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(SHARE), e -> e instanceof ArmorStand);
		java.util.List<DianaParty.Observation> observations = watching ? new java.util.ArrayList<>() : java.util.List.of();
		for (Entity e : entities) {
			if (watching && e.hasCustomName()) {
				String named = NameCache.plain(e);
				boolean body = !(e instanceof ArmorStand) && e instanceof LivingEntity;
				String mob = marked(named, body);
				if (mob != null) {
					boolean dead = zeroHealth(named, mob) || body && ((LivingEntity) e).isDeadOrDying();
					float left = rollHealth(named, mob);
					// a name tag floats above the mob it belongs to
					observations.add(new DianaParty.Observation(mob, e.getUUID(), body ? e.position() : e.position().add(0, -TAG, 0), left < 0 ? "" : percent(left), dead));
				}
			}
			if (!(e instanceof ArmorStand stand) || !stand.hasCustomName()) continue;
			double distance = scanShuriken ? mc.player.distanceToSqr(stand) : Double.MAX_VALUE;
			boolean checkShuriken = distance < nearestShuriken && stand.isAlive();
			if (!looking && !checkShuriken) continue;
			Component c = stand.getCustomName();
			if (c == null) continue;
			String tag = NameCache.plain(stand);
			String hits = hits(tag);
			boolean trackHealth = looking && (tag.indexOf('❤') >= 0 || hits != null);
			if (!trackHealth && !checkShuriken) continue;
			String rare = rareIn(tag);
			if (rare == null) continue;
			Matcher hp = health(tag, rare);
			float f = hp.find() ? healthLeft(hp) : -1;
			if (checkShuriken) {
				ShurikenStatus status = shurikenStatus(tag, f);
				if (status != ShurikenStatus.INACTIVE && mc.player.hasLineOfSight(stand)) {
					shurikenTarget = new ShurikenTarget(stand, c, status);
					nearestShuriken = distance;
				}
			}
			if (!trackHealth) continue;
			Mob m = MOBS.get(e.getId());
			if (m == null) MOBS.put(e.getId(), m = new Mob(rare, now));
			m.pos = e.position();
			m.tag = e;
			m.lastSeen = now;
			m.own |= DianaParty.isOwn(e.getUUID());
			if (f >= 0) {
				m.frac = f;
				m.hp = hp.group(1) + hp.group(2) + "❤";
			} else if (hits != null) m.hp = hits;
			// your own mob: its health goes to the party by itself at half, a quarter and a tenth (asked for; one line each)
			if (cfg.dianaAutoHealth && m.frac > 0 && m.own) {
				int step = m.frac <= 0.1f ? 0 : m.frac <= 0.25f ? 1 : m.frac <= 0.5f ? 2 : 3;
				if (step < m.told) {
					m.told = step;
					DianaParty.autoHealth(told(m), now);
				}
			}
			if (cfg.dianaMobs && !m.lowSaid && m.frac > 0 && m.frac <= 0.1f && mc.player.position().distanceTo(m.pos) < 64) { // almost dead: your hit for the loot share
				m.lowSaid = true;
				DianaColors.title(rare, "", "almost dead  ·  " + m.hp.replace("❤", "") + " left");
				mc.player.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), 1f, 1.6f);
			}
		}
		if (watching) DianaParty.observe(observations, now);
		var it = MOBS.int2ObjectEntrySet().iterator();
		while (it.hasNext()) {
			Mob m = it.next().getValue();
			if (now - m.lastSeen < 1500) continue;
			it.remove();
			// gone while you stood near and it was nearly through: it died (one that walked out of sight is just gone)
			if (m.own || m.frac > 0.25f || mc.player.position().distanceTo(m.pos) >= 48) continue; // your own one has its title with its time (events/Diana)
			downName = m.name;
			downAt = m.lastSeen;
			if (cfg.dianaMobs) {
				DianaColors.title(m.name, "down", "after " + Math.max(1, (m.lastSeen - m.firstSeen) / 1000) + " s in your sight");
				DianaScan.tone(net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, 1.6f);
			}
		}
	}

	/** A small blue capsule just above the crosshair, while a live rare mob is nearby. */
	public static void renderShuriken(GuiGraphicsExtractor g) {
		ShurikenTarget target = shurikenTarget;
		if (target == null) return;
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		ArmorStand stand = target.stand();
		if (!cfg.diana || !cfg.dianaShurikenHud || mc.gui.screen() != null || mc.player == null || !mc.player.isAlive()
				|| mc.level != stand.level() || !stand.isAlive() || mc.player.distanceToSqr(stand) > SHARE * SHARE) return;
		Component name = stand.getCustomName();
		if (name == null) return;
		if (name != target.name()) {
			// A zero-HP update can arrive between scans. Read the new name once before drawing.
			ShurikenStatus status = shurikenStatus(NameCache.plain(stand));
			if (status == ShurikenStatus.INACTIVE) {
				shurikenTarget = null;
				return;
			}
			shurikenTarget = target = new ShurikenTarget(stand, name, status);
		}
		boolean tagged = target.status() == ShurikenStatus.TAGGED;
		String text = tagged ? "Shuriken on mob" : "No shuriken";
		Font font = mc.font;
		float scale = Theme.classic() ? 1f : 0.9f;
		int w = Math.round(font.width("Shuriken on mob") * scale) + 22;
		int h = 14, x = (g.guiWidth() - w) / 2, y = g.guiHeight() / 2 - 25;
		int textX = x + (w - Math.round(font.width(text) * scale) + 9) / 2;
		Glass.begin();
		try {
			Glass.surface(g, x, y, w, h, h / 2, 1f, 0xAD69B3FF); // Classic: the words alone
			if (!Theme.classic()) Theme.star(g, textX - 6, y + h / 2f, 2.6f, 0xFF9CD6FF);
		} finally {
			Glass.end(g);
		}
		Glass.textScaled(g, font, text, textX, y + (h - font.lineHeight * scale) / 2f, scale, tagged ? 0xFFA8FFBE : 0xFFFFAAAA);
	}

	public static void emit() {
		if (MOBS.isEmpty() || !GlassConfig.get().dianaMobs) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		boolean through = through();
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 me = mc.player.getPosition(pt);
		for (Mob m : MOBS.values()) {
			// live position, interpolated between ticks: the box sits on the mob instead of trailing the scan
			Entity tag = m.tag;
			Vec3 p = tag != null && tag.isAlive() && tag.level() == mc.level ? tag.getPosition(pt) : m.pos;
			if (p == null) continue;
			double d = me.distanceTo(p);
			boolean inside = d <= SHARE;
			DianaColors.Look look = DianaColors.of(m.name);
			int c = look.line();
			var box = Gizmos.cuboid(new AABB(p.x - 0.6, p.y - 2.6, p.z - 0.6, p.x + 0.6, p.y + 0.2, p.z + 0.6), GizmoStyle.strokeAndFill(0xF0000000 | c, 2.6f, 0x30000000 | c));
			var text = Gizmos.billboardText(m.name + (m.hp.isEmpty() ? "" : "  " + m.hp), p.add(0, 0.9, 0), TextGizmo.Style.forColorAndCentered(0xFF000000 | look.text()).withScale(0.7f));
			if (through) {
				box.setAlwaysOnTop();
				text.setAlwaysOnTop();
				if (d > 6) Gizmos.line(me.add(0, 0.15, 0), p.add(0, -1.2, 0), 0xD0000000 | c, 2.5f).setAlwaysOnTop();
			}
			if (d < 96) ring(new Vec3(p.x, p.y - TAG, p.z), SHARE, 0xC0000000 | (inside ? GREEN : c)); // where a kill still shares its loot
		}
	}

	private static void ring(Vec3 c, double r, int argb) {
		Vec3 prev = new Vec3(c.x + r, c.y, c.z);
		for (int i = 1; i <= 48; i++) {
			double a = Math.PI * 2 * i / 48;
			Vec3 next = new Vec3(c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r);
			Gizmos.line(prev, next, argb, 2f);
			prev = next;
		}
	}
}
