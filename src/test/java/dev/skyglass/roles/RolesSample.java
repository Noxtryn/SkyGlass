package dev.skyglass.roles;

import dev.skyglass.roles.RolesCloud.Listed;
import java.util.ArrayList;
import java.util.List;

/** Made-up people for the tests of the owner's list. */
final class RolesSample {
	private RolesSample() {
	}

	static final long H = 3_600_000L, D = 24 * H;
	private static final String[] NAMES = {"Maple", "Otter", "Juniper", "Pebble", "Sparrow", "Clover", "Marmot", "Thistle", "Heron", "Bramble", "Lichen", "Badger", "Willow", "Finch",
			"Acorn", "Newt", "Sorrel", "Vole", "Rowan", "Plover"};

	/** {@code days}: since the first sign-in, {@code ago}: since the last sight (hours), {@code played} in hours. */
	static Listed one(String name, Role role, long now, double days, double ago, double played, int visits, String mod) {
		return new Listed("0", name, role, "", now - Math.round(days * D), now - Math.round(ago * H), Math.round(played * H), visits, mod);
	}

	/** Eighteen who use it, thirty who started it once, seven who stayed away. */
	static List<Listed> all(long now, boolean visits) {
		List<Listed> out = new ArrayList<>();
		String[] mods = {"6.4", "6.4", "6.3", "6.1", "5.9"};
		Role[] roles = {Role.VETERAN, Role.REGULAR, Role.MEMBER, Role.MEMBER, Role.ELITE};
		for (int i = 0; i < 55; i++) {
			String name = NAMES[i % NAMES.length] + (i < NAMES.length ? "" : "_" + i);
			if (i < 18) out.add(one(name, roles[i % 5], now, 3 + i * 1.7, 0.2 + i * i * 0.9, 1.2 + (18 - i) * 3.1, visits ? 3 + i : 0, mods[i % 5]));
			else if (i < 48) out.add(one(name, Role.NEW, now, 1 + (i - 18) * 0.6, 24 + (i - 18) * 14.4 - 0.4, 0.3, visits ? 1 : 0, i % 3 == 0 ? "6.1" : "5.8.1"));
			else out.add(one(name, Role.MEMBER, now, 40, 24 * (15 + i - 48), 4, visits ? 5 : 0, "5.1"));
		}
		return out;
	}
}
