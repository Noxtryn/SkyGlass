package dev.skyglass.roles;

import java.util.ArrayList;
import java.util.List;

/**
 * Achievements (3.4, docs/PARTY-ROLES-PLAN.md R4): each one reached is a point - one more day and two more hours towards the next
 * role. The ids are the service's (it takes no others); what they ask for is worked out here from the numbers SkyGlass keeps.
 */
public final class Achievements {
	private Achievements() {
	}

	/** One achievement: its id, its title, what it takes. */
	public record One(String id, String title, String how) {
	}

	public static final List<One> ALL = List.of(
			new One("burrows_100", "Digger", "100 burrows"), new One("burrows_1000", "Excavator", "1,000 burrows"),
			new One("burrows_10000", "Archaeologist", "10,000 burrows"), new One("inquisitor_1", "First Inquisitor", "Dig out a Minos Inquisitor"),
			new One("inquisitor_25", "Inquisitor Hunter", "25 Minos Inquisitors"), new One("chimera_1", "Chimera!", "Drop a Chimera"),
			new One("chimera_5", "Chimera Collector", "5 Chimeras"), new One("rare_all", "Mythologist", "All four rare mobs dug out"),
			new One("feathers_50", "Plumage", "50 Griffin Feathers"), new One("play_10h", "Settled in", "10 hours played with SkyGlass"),
			new One("play_100h", "At home", "100 hours played with SkyGlass"), new One("styled", "Dressed up", "Give your name a look"));

	/** The numbers the achievements look at (events/Diana fills them). */
	public record Numbers(long burrows, long inquisitors, long chimeras, long feathers, boolean allRare, boolean styled) {
	}

	/** The ids reached with these numbers and that much play time. Pure. */
	public static List<String> reached(Numbers n, long playMs) {
		List<String> out = new ArrayList<>();
		if (n.burrows() >= 100) out.add("burrows_100");
		if (n.burrows() >= 1000) out.add("burrows_1000");
		if (n.burrows() >= 10_000) out.add("burrows_10000");
		if (n.inquisitors() >= 1) out.add("inquisitor_1");
		if (n.inquisitors() >= 25) out.add("inquisitor_25");
		if (n.chimeras() >= 1) out.add("chimera_1");
		if (n.chimeras() >= 5) out.add("chimera_5");
		if (n.allRare()) out.add("rare_all");
		if (n.feathers() >= 50) out.add("feathers_50");
		if (playMs >= 10L * 3_600_000) out.add("play_10h");
		if (playMs >= 100L * 3_600_000) out.add("play_100h");
		if (n.styled()) out.add("styled");
		return out;
	}

	/** The ids reached right now. */
	static List<String> reached(long playMs) {
		dev.skyglass.config.GlassConfig cfg = dev.skyglass.config.GlassConfig.get();
		boolean styled = cfg.nameStyle != null && !cfg.nameStyle.cleaned().isDefault();
		return reached(dev.skyglass.events.Diana.achievementNumbers(styled), playMs);
	}
}
