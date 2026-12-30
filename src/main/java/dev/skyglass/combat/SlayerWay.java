package dev.skyglass.combat;

import dev.skyglass.board.BoardTracker;
import dev.skyglass.board.SlayerCalc;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import dev.skyglass.nav.Navigator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Your slayer boss is there (24.12.2026, asked for): an alert you do not miss, and the way to it.
 * <ul>
 * <li><b>The alert:</b> a big title with the boss's name, three rising notes, and - as soon as the boss is seen - how far away it is and in
 * which direction.
 * <li><b>The way:</b> the navigator's line on the ground leads to the boss and follows it, until you stand at it or have hit it. In the fight
 * it is gone; it comes back when the boss is far away from you again. Out of sight it leads to where the boss was last seen.
 * </ul>
 * Since SkyBlock 0.28 Hypixel itself lets your own boss glow through walls for you, so where it stands is no secret: no soft cheat, the same in
 * both editions. A way you set yourself is left alone, and one you stop ({@code /sg goto stop}) does not come back for this boss.
 */
public final class SlayerWay {
	private SlayerWay() {
	}

	/** This close you stand at the boss; from this far on it got away from you. */
	static final double NEAR = 5, FAR = 20;
	private static final String TITLE = "BOSS";
	private static final float[] NOTES = {0.8f, 1.0f, 1.2f};

	private static String who = "";
	private static int note = NOTES.length, wait;

	private static ClientLevel world;
	private static long fight;
	private static boolean met, shown, stopped;
	private static String label = "Your boss";
	private static Vec3 last;
	private static Navigator.Target way;

	/** Your boss has just come. */
	static void alert(String name, int rgb) {
		who = name;
		Titles.alarm(TITLE, name, rgb);
		note = GlassConfig.get().luckSounds ? 0 : NOTES.length;
		wait = 0;
	}

	/** Every tick: the notes one after the other, and the distance in the title while that stands. */
	static void tick(Minecraft mc, Entity boss) {
		if (note < NOTES.length && --wait <= 0) {
			dev.skyglass.sound.Tones.play(SoundEvents.NOTE_BLOCK_PLING.value(), 1f, NOTES[note++]);
			wait = 3;
		}
		if (boss == null || who.isEmpty()) return;
		Vec3 me = mc.player.position(), to = boss.position();
		if (!Titles.sub(TITLE, line(who, me.distanceTo(to), Navigator.arrow(me, mc.player.getYRot(), to)))) who = ""; // the title is gone
	}

	/** "Voidgloom Seraph IV  12m ↗"; next to you only the name. */
	static String line(String who, double blocks, String arrow) {
		return blocks < 4 ? who : who + "  " + Math.round(blocks) + "m " + arrow;
	}

	/** Whether the way leads to the boss right now (the straight line to it steps back then). */
	public static boolean leads() {
		return way != null && Navigator.target() == way;
	}

	/**
	 * A few times a second, once the boss was looked for.
	 *
	 * @param boss your boss, {@code null} while it is not there or out of sight
	 * @param from when this fight began
	 * @param hitAt when the boss last lost health
	 */
	static void lead(Minecraft mc, Entity boss, String name, int rgb, long from, long hitAt) {
		if (mc.level != world) { // another world: nothing of the last one counts
			world = mc.level;
			off();
		}
		if (boss != null) {
			if (from != fight) {
				fight = from;
				met = shown = stopped = false;
				label = "Your boss";
			}
			if (!name.isEmpty()) label = name;
			last = ground(mc.level, boss.position());
		} else if (last == null || !stillUp()) {
			off();
			return;
		}
		double d = mc.player.position().distanceTo(last);
		if (d <= NEAR && boss == null) { // you are where it was last seen, and it is not
			off();
			return;
		}
		if (d <= NEAR || hitAt > fight) met = true;
		shown = show(shown, met, d);
		Navigator.Target cur = Navigator.target();
		if (way != null && cur != way) { // stopped by you, or another way of your own
			stopped |= cur == null;
			way = null;
		}
		if (!shown || stopped || !GlassConfig.get().slayerPath) {
			end();
			return;
		}
		if (cur != null && cur != way) return;
		if (way != null && way.pos().distanceToSqr(last) < 1 && way.name().equals(label)) return;
		Navigator.Target to = new Navigator.Target(label, last, rgb, 3, true);
		Navigator.walk(to);
		Navigator.plain(to); // it glows already: no box around it
		Navigator.follow(to);
		way = to;
	}

	/** Whether the way is shown: until you have been at the boss or hit it, then only once it is far away - and until you are near it again. */
	static boolean show(boolean showing, boolean met, double blocks) {
		return blocks > (!met ? NEAR : showing ? 2 * NEAR : FAR);
	}

	/** The quest still says that the boss is there. */
	private static boolean stillUp() {
		SlayerCalc.Info in = BoardTracker.slayer.info();
		return in != null && in.phase() == SlayerCalc.Phase.BOSS;
	}

	/** The ground under a boss that hovers (the Demonlord, a Voidgloom with its laser): that is where the way can end. */
	private static Vec3 ground(ClientLevel level, Vec3 p) {
		BlockPos.MutableBlockPos b = BlockPos.containing(p).mutable();
		for (int i = 0; i <= 6; i++, b.move(0, -1, 0)) { // from the block it stands in (a slab, a stair) down
			if (!level.getBlockState(b).getCollisionShape(level, b).isEmpty()) return i < 2 ? p : new Vec3(p.x, b.getY() + 1, p.z);
		}
		return p;
	}

	private static void end() {
		if (leads()) Navigator.stop();
		way = null;
	}

	/** No boss any more. */
	static void off() {
		end();
		last = null;
		shown = false;
	}
}
