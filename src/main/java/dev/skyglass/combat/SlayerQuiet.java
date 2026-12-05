package dev.skyglass.combat;

import dev.skyglass.combat.SlayerHelper.Kind;
import dev.skyglass.config.GlassConfig;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Quiet while slaying (5.2, phase 6 of {@code docs/PHASES-5X.md}), each on its own switch, all off unless chosen:
 * <ul>
 * <li><b>Sounds of your boss fight</b> - while your boss is there, the noise of its kind is left out: Blaze (blazes, fireballs, lightning),
 * Spider (spiders, bats, silverfish, skeletons), Wolf, Enderman, Zombie.</li>
 * <li><b>Enderman particles</b> - the purple portal swirl around endermen, in the End.</li>
 * <li><b>Cheap drop lines</b> - a plain "RARE DROP!" of an item worth less than 100k (and not Epic or better) while a quest runs.</li>
 * </ul>
 * Only what your client makes: the server's sounds and particles still arrive, nothing that reads them changes.
 */
public final class SlayerQuiet {
	private SlayerQuiet() {
	}

	/** The sounds (by the start of their name) that belong to a kind of boss fight. */
	static String[] sounds(String kind) {
		return switch (kind) {
			case "INFERNO" -> new String[] {"entity.blaze.", "entity.ghast.shoot", "item.firecharge.use", "entity.lightning_bolt.", "block.fire."};
			case "TARANTULA" -> new String[] {"entity.spider.", "entity.bat.", "entity.silverfish.", "entity.skeleton."};
			case "SVEN" -> new String[] {"entity.wolf."};
			case "VOID" -> new String[] {"entity.enderman.", "entity.endermite."};
			case "REVENANT" -> new String[] {"entity.zombie."};
			default -> new String[0];
		};
	}

	/** Whether a sound of this name is left out in a fight against this kind of boss. */
	static boolean muted(String kind, String path) {
		if (kind == null) return false;
		for (String s : sounds(kind)) if (path.startsWith(s)) return true;
		return false;
	}

	private static String name(Kind k) {
		return k == null ? null : k.name();
	}

	/** Asked by the sound engine for every sound. */
	public static boolean mutes(String path) {
		return GlassConfig.get().muteSlayerSounds && muted(name(SlayerHelper.fightKind()), path);
	}

	/** Asked by the particle engine for every particle: the portal swirl, in the End. */
	public static boolean hidesParticle(ParticleOptions options) {
		return GlassConfig.get().hideEndermanParticles && options != null && options.getType() == ParticleTypes.PORTAL
				&& dev.skyglass.board.BoardReader.island() == dev.skyglass.board.Island.END;
	}

	/** Whether a drop line is too cheap to keep: a plain RARE DROP, not worth showing, under 100k - only while a quest runs. */
	static boolean cheap(String kind, boolean worthShowing, double value) {
		return kind.equals("RARE") && !worthShowing && value < 100_000;
	}

	public static boolean hidesDrop(String kind, boolean worthShowing, double value) {
		return GlassConfig.get().hideCheapDrops && SlayerHelper.slaying() && cheap(kind, worthShowing, value);
	}
}
