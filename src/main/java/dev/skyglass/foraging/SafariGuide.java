package dev.skyglass.foraging;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.nav.Navigator;
import dev.skyglass.ui.Ui;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * The Safari guide (1.54.3): the navigator's path line to what you should go for next - you walk, SkyGlass shows the way.
 * <ol>
 * <li>the nearest critter of a kind you have not caught yet, in the biome you are in first (area by area: a critter of another biome
 * counts as farther away), one without a name tag after the ones with;</li>
 * <li>while the Honeybug is missing: the nearest full beehive you have not punched yet;</li>
 * <li>while the Gemzie, the Doomspiral or the Gimmiegold is missing: the nearest floor drop (their items);</li>
 * <li>while a bird is missing and you carry its food: the Birdfeeder.</li>
 * </ol>
 * The target is kept unless another one is clearly nearer, so the line does not jump between two critters. It steps back for any other
 * route (a waypoint, the fairy souls) and stops when you leave the Safari. A key under Keys switches it off and on.
 */
public final class SafariGuide {
	private SafariGuide() {
	}

	private static final String PREFIX = "Safari: ";
	private static boolean paused;
	private static int ticks;
	private static Entity followed;
	private static Vec3 spot;
	private static long movedAt;
	private static String next = "";

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(SafariGuide::tick);
	}

	/** The key: the guide off, or on again. */
	public static void toggle() {
		paused = !paused;
		LuckShow.say(paused ? "Safari guide off" : "Safari guide on", Ui.MINT);
		if (paused) release();
	}

	/** "Foxtrot · 23 m" for the Safari card, or "". */
	static String next() {
		return next;
	}

	private static void release() {
		Navigator.Target t = Navigator.target();
		if (t != null && t.name().startsWith(PREFIX)) Navigator.stop();
		followed = null;
		spot = null;
		next = "";
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || !GlassConfig.get().safariGuide || !dev.skyglass.world.Soft.on() || paused || !SafariRun.active() || !HuntingEsp.inSafari()) { // 2.0: it leads to critters it sees through walls - a soft cheat
			if (followed != null || spot != null || !next.isEmpty()) release();
			return;
		}
		// the critter you go for was caught or is gone: let go at once (not half a second later)
		if (followed != null && (!followed.isAlive() || followed.isRemoved())) {
			release();
			ticks = 9; // pick the next one right away
		}
		if (++ticks % 10 != 0) return;
		Navigator.Target t = Navigator.target();
		if (t != null && !t.name().startsWith(PREFIX)) { // another route has the say
			next = "";
			return;
		}
		pick(mc);
	}

	private static void pick(Minecraft mc) {
		Vec3 me = mc.player.position();
		SafariData.Biome here = biomeAround(me);
		// 1) a critter of a kind you do not have yet
		Entity[] best = {null};
		SafariData.Critter[] bestKind = {null};
		double[] bestScore = {Double.MAX_VALUE};
		HuntingEsp.critters((e, kind) -> {
			if (kind != null && SafariRun.caught(kind.name())) return;
			double score = e.distanceTo(mc.player);
			if (kind == null) score *= 1.5; // no tag: maybe a hidden one, after the known ones
			else if (here != null && kind.biome() != here) score *= 1.6; // area by area
			if (e == followed) score *= 0.7; // keep the one you go for unless another is clearly nearer
			if (score < bestScore[0]) {
				bestScore[0] = score;
				best[0] = e;
				bestKind[0] = kind;
			}
		});
		if (best[0] != null) {
			SafariData.Critter k = bestKind[0];
			go(k == null ? "Critter" : k.name(), best[0].position(), k == null ? 0x55FF55 : k.rarity().rgb, best[0], me);
			return;
		}
		// 2) the Honeybug: a full beehive; 3) the item critters: a floor drop; 4) the birds: the Birdfeeder
		if (!SafariRun.caught("Honeybug") && go("Full beehive", nearest(SafariEsp.fullHives(), me), 0xFFC94A, null, me)) return;
		boolean items = !SafariRun.caught("Gemzie") || !SafariRun.caught("Doomspiral") || !SafariRun.caught("Gimmiegold");
		if (items && go("Floor drop", nearest(SafariEsp.floorDrops(), me), 0xFF6EC7, null, me)) return;
		boolean birds = !SafariRun.caught("Bluebird") && SafariRun.item("Yogi Berry") > 0 || !SafariRun.caught("Parakeet") && SafariRun.item("Wriggleworm") > 0
				|| !SafariRun.caught("Macaw") && SafariRun.item("Bag of Seeds") > 0;
		if (birds && go("Birdfeeder", SafariEsp.feeder(), 0x6BE68A, null, me)) return;
		release();
	}

	/**
	 * Shows the way to a target (false when there is none). Its own box is drawn elsewhere, the navigator only draws the path. A critter
	 * that walks on moves the target only once it is 4 blocks away from where the path goes, and at most once a second - every move plans
	 * the path anew, which costs frames.
	 */
	private static boolean go(String name, Vec3 pos, int rgb, Entity e, Vec3 me) {
		if (pos == null) return false;
		long now = System.currentTimeMillis();
		boolean same = e != null ? e == followed : spot != null && spot.distanceToSqr(pos) < 0.25;
		next = name + " · " + Math.round(pos.distanceTo(me)) + " m";
		if (same && spot != null && (spot.distanceToSqr(pos) < 16 || now - movedAt < 1000)) return true; // close enough: keep the path
		Navigator.Target t = new Navigator.Target(PREFIX + name, pos, rgb, 3.5, true);
		Navigator.plain(t);
		Navigator.follow(t);
		followed = e;
		spot = pos;
		movedAt = now;
		return true;
	}

	private static Vec3 nearest(List<Vec3> list, Vec3 me) {
		Vec3 best = null;
		double bd = Double.MAX_VALUE;
		for (Vec3 v : list) {
			double d = v.distanceToSqr(me);
			if (d < bd) {
				bd = d;
				best = v;
			}
		}
		return best;
	}

	/** The biome you are in: the one most of the known critters within 48 blocks belong to (null: none around). */
	private static SafariData.Biome biomeAround(Vec3 me) {
		Map<SafariData.Biome, Integer> count = new EnumMap<>(SafariData.Biome.class);
		HuntingEsp.critters((e, kind) -> {
			if (kind != null && e.position().distanceToSqr(me) < 48 * 48) count.merge(kind.biome(), 1, Integer::sum);
		});
		SafariData.Biome best = null;
		int bc = 0;
		for (Map.Entry<SafariData.Biome, Integer> en : count.entrySet()) {
			if (en.getValue() > bc) {
				bc = en.getValue();
				best = en.getKey();
			}
		}
		return best;
	}
}
