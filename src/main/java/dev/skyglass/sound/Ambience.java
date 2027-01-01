package dev.skyglass.sound;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.pace.Beat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/**
 * The air of an island to hear (1.1.2027, phase 5 of the visual plan): one quiet loop of wind, rock, leaves or embers, without a melody, made
 * by tools/dev/ambience.py. It fades in when you arrive and out when you leave, and the game's Ambient slider counts for it.
 */
public final class Ambience {
	enum Air {
		WIND, CAVE, ICE, FOREST, EMBER, VOID, WATER;

		final SoundEvent event = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("skyglass", "air_" + name().toLowerCase(java.util.Locale.ROOT)));
	}

	/** Off, Quiet, Normal. */
	static final float[] LOUD = {0f, .28f, .6f};
	private static final float STEP = 1 / 60f; // three seconds from nothing to all
	private static Loop now;

	private Ambience() {
	}

	/** null: silence. */
	static Air of(Island island) {
		return switch (island) {
			case HUB, PRIVATE, GARDEN, FARMING, WINTER, SPIDER -> Air.WIND;
			case GOLD_MINE, DEEP_CAVERNS, DWARVEN, HOLLOWS, DUNGEON_HUB, CATACOMBS -> Air.CAVE;
			case MINESHAFT -> Air.ICE;
			case PARK, GALATEA, TORRHUS, SAFARI -> Air.FOREST;
			case CRIMSON, KUUDRA -> Air.EMBER;
			case END, RIFT -> Air.VOID;
			case BAYOU, LOTUS -> Air.WATER;
			default -> null;
		};
	}

	public static void init() {
		Beat.end("sound.Ambience", Ambience::tick);
	}

	private static void tick(Minecraft mc) {
		int level = Math.clamp(GlassConfig.get().ambience, 0, 2);
		Air air = level == 0 || mc.level == null ? null : of(BoardReader.island());
		if (now != null && (now.air != air || now.level != mc.level || now.isStopped())) {
			now.leave();
			now = null;
		}
		if (now != null) {
			now.goal = LOUD[level];
			// the sound engine drops everything when it loads anew: look once a second
			if (++now.age % 20 == 0 && now.age > 40 && !mc.getSoundManager().isActive(now)) now = null;
		}
		if (now == null && air != null && mc.level.getGameTime() % 20 == 0) mc.getSoundManager().play(now = new Loop(air, mc.level, LOUD[level]));
	}

	private static final class Loop extends AbstractTickableSoundInstance {
		final Air air;
		final Object level;
		float goal;
		int age;

		Loop(Air air, Object level, float goal) {
			super(air.event, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
			this.air = air;
			this.level = level;
			this.goal = goal;
			looping = true;
			delay = 0;
			relative = true;
			attenuation = Attenuation.NONE;
			volume = .001f;
		}

		void leave() {
			goal = 0;
		}

		@Override
		public boolean canStartSilent() {
			return true;
		}

		@Override
		public void tick() {
			volume += Math.clamp(goal - volume, -STEP, STEP);
			if (goal == 0 && volume <= .002f) stop();
		}
	}
}
