package dev.skyglass.seal;

import dev.skyglass.events.SbEvents;
import dev.skyglass.events.SbTime;

/** The Year of the Seal (27.12.2026): every twelfth SkyBlock year, and all of it - five days and four hours of ours. */
public final class SealYear {
	private SealYear() {
	}

	private static SbEvents.Slot slot;

	/** The one that runs, or the next one. */
	public static SbEvents.Slot slot(long now) {
		if (slot == null || now >= slot.end() || slot.start() - now > 13 * SbTime.YEAR_MS) {
			slot = SbEvents.YEAR_OF_THE_SEAL.rule().next(now, 1).get(0);
		}
		return slot;
	}

	public static boolean on(long now) {
		return slot(now).running(now);
	}

	/** What so many Fishy Treats mean in beach balls: 40 bounces are 20 of them. */
	public static String balls(long treats) {
		long n = (treats + 19) / 20;
		return n + (n == 1 ? " beach ball" : " beach balls") + " with " + BeachText.ENOUGH + " bounces";
	}

	/** The SkyBlock year of a moment. */
	static int year(long now) {
		return (int) Math.floorDiv(now - SbTime.EPOCH_MS, SbTime.YEAR_MS) + 1;
	}
}
