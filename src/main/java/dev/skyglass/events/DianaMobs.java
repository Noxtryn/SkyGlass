package dev.skyglass.events;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import dev.skyglass.world.Soft;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Diana's four rare mobs near you (3.2, docs/DIANA-PLAN.md phase D3) - Minos Inquisitor, Sphinx, King Minos, Manticore, yours or
 * anyone's, found by their name tag while the ritual runs:
 * <ul>
 * <li>a box around the mob and its name with its health above it; with the soft cheats unlocked also through walls, with a line to it;</li>
 * <li>a ring of 30 blocks around it - where a kill still gives you loot share - green while you stand inside;</li>
 * <li>a title when it is almost dead (hit it now for your share), and when it is down, after how long.</li>
 * </ul>
 * Looked for four times a second, only in the Hub and only while you dug in the last ten minutes. It shows and tells; it never aims or
 * hits.
 */
public final class DianaMobs {
	private DianaMobs() {
	}

	private static final Pattern HP = Pattern.compile("([\\d.,]+)([kKmMbB]?)/([\\d.,]+)([kKmMbB]?)❤");
	private static final int GOLD = 0xFFAA00, GREEN = 0x5BEA6A, RED = 0xFF5555;
	private static final double SHARE = 30;

	private static final class Mob {
		final String name;
		Vec3 pos;
		String hp = "";
		float frac = 1f;
		long firstSeen, lastSeen;
		boolean lowSaid;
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

	private static boolean looking;

	/** Whether the rare mobs are being looked for right now (only then "it is not there" means something). */
	static boolean looking() {
		return looking;
	}

	/** Whether a rare mob of that name is in sight. */
	static boolean sees(String name) {
		for (Mob m : MOBS.values()) if (m.name.equals(name)) return true;
		return false;
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(DianaMobs::tick);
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
		if (best == null) return null;
		return best.name + " " + Math.round(best.frac * 100) + "%" + (best.hp.isEmpty() ? "" : " - " + best.hp + " left") + " | x: " + (int) Math.floor(best.pos.x) + ", y: "
				+ (int) Math.floor(best.pos.y) + ", z: " + (int) Math.floor(best.pos.z);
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

	/** Which of the four a name tag names, or null. */
	static String rareIn(String tag) {
		for (String r : Diana.RARE) if (tag.contains(r)) return r;
		return null;
	}

	/** The share of health left in a name tag ("... 12.5M/50M❤"), or -1 when it shows none. */
	static float healthLeft(String tag) {
		Matcher m = HP.matcher(tag);
		if (!m.find()) return -1;
		double now = amount(m.group(1), m.group(2)), max = amount(m.group(3), m.group(4));
		return now < 0 || max <= 0 ? -1 : (float) Math.max(0, Math.min(1, now / max));
	}

	private static void tick(Minecraft mc) {
		if (++ticks % 5 != 0) return;
		GlassConfig cfg = GlassConfig.get();
		long now = System.currentTimeMillis();
		boolean inHub = mc.player != null && mc.level != null && cfg.diana && BoardReader.island() == Island.HUB;
		DianaParty.flush(now, inHub && cfg.dianaAutoHealth);
		// Scan for your own mob or a party waypoint, even when your own mob highlights are off.
		if (!inHub || !((cfg.dianaMobs || cfg.dianaAutoHealth) && Diana.recent()
				|| cfg.dianaShared && DianaParty.latest(now) != null)) {
			if (!MOBS.isEmpty()) MOBS.clear();
			looking = false;
			return;
		}
		looking = true;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof ArmorStand) || !e.hasCustomName()) continue;
			Component c = e.getCustomName();
			if (c == null) continue;
			String tag = c.getString();
			if (tag.length() < 6 || tag.indexOf('❤') < 0) continue; // a mob's tag carries its health
			String rare = rareIn(tag);
			if (rare == null) continue;
			Mob m = MOBS.get(e.getId());
			if (m == null) MOBS.put(e.getId(), m = new Mob(rare, now));
			m.pos = e.position();
			m.lastSeen = now;
			float f = healthLeft(tag);
			if (f >= 0) {
				m.frac = f;
				Matcher hm = HP.matcher(tag);
				if (hm.find()) m.hp = hm.group(1) + hm.group(2);
			}
			// your own mob: its health goes to the party by itself at half, a quarter and a tenth (asked for; one line each)
			if (cfg.dianaAutoHealth && m.frac > 0 && rare.equals(Diana.myRare(now))) {
				int step = m.frac <= 0.1f ? 0 : m.frac <= 0.25f ? 1 : m.frac <= 0.5f ? 2 : 3;
				if (step < m.told) {
					m.told = step;
					DianaParty.autoHealth(rare + " " + Math.round(m.frac * 100) + "%" + (m.hp.isEmpty() ? "" : " - " + m.hp + " left") + " | x: " + (int) Math.floor(m.pos.x) + ", y: "
							+ (int) Math.floor(m.pos.y) + ", z: " + (int) Math.floor(m.pos.z), now);
				}
			}
			if (cfg.dianaMobs && !m.lowSaid && m.frac > 0 && m.frac <= 0.1f && mc.player.position().distanceTo(m.pos) < 64) { // almost dead: your hit for the loot share
				m.lowSaid = true;
				Titles.show(rare.toUpperCase(Locale.ROOT), "almost dead - " + m.hp + " left", RED);
				mc.player.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), 1f, 1.6f);
			}
		}
		var it = MOBS.int2ObjectEntrySet().iterator();
		while (it.hasNext()) {
			Mob m = it.next().getValue();
			if (now - m.lastSeen < 1500) continue;
			it.remove();
			// your own mob, gone while it was nearly through: the party hears that it is down (their waypoint goes)
			if (cfg.dianaAutoHealth && m.frac <= 0.25f && m.name.equals(Diana.myRare(now)) && mc.player.position().distanceTo(m.pos) < 64)
				DianaParty.autoHealth(m.name + " down | x: " + (int) Math.floor(m.pos.x) + ", y: " + (int) Math.floor(m.pos.y) + ", z: " + (int) Math.floor(m.pos.z), now);
			// gone while you stood near and it was nearly through: it died (one that walked out of sight is just gone)
			if (cfg.dianaMobs && m.frac <= 0.25f && mc.player.position().distanceTo(m.pos) < 48) {
				Titles.show(m.name.toUpperCase(Locale.ROOT) + " DOWN", "after " + Math.max(1, (m.lastSeen - m.firstSeen) / 1000) + " s in your sight", GOLD);
				DianaScan.tone(net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, 1.6f);
			}
		}
	}

	public static void emit() {
		if (MOBS.isEmpty() || !GlassConfig.get().dianaMobs) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		boolean through = Soft.on() && !Soft.sightOnly() && GlassConfig.get().dianaMobEsp;
		Vec3 me = mc.player.position();
		for (Mob m : MOBS.values()) {
			Vec3 p = m.pos;
			if (p == null) continue;
			double d = me.distanceTo(p);
			boolean inside = d <= SHARE;
			int c = inside ? GREEN : GOLD;
			var box = Gizmos.cuboid(new AABB(p.x - 0.6, p.y - 2.6, p.z - 0.6, p.x + 0.6, p.y + 0.2, p.z + 0.6), GizmoStyle.strokeAndFill(0xF0000000 | c, 2.6f, 0x30000000 | c));
			var text = Gizmos.billboardText(m.name + (m.hp.isEmpty() ? "" : "  " + m.hp + "❤"), p.add(0, 0.9, 0), TextGizmo.Style.forColorAndCentered(0xFF000000 | c).withScale(0.7f));
			if (through) {
				box.setAlwaysOnTop();
				text.setAlwaysOnTop();
				if (d > 6) Gizmos.line(me.add(0, 0.15, 0), p.add(0, -1.2, 0), 0xD0000000 | c, 2.5f).setAlwaysOnTop();
			}
			if (d < 96) ring(new Vec3(p.x, p.y - 2.4, p.z), SHARE, 0xC0000000 | c); // where a kill still shares its loot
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
