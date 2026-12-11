package dev.skyglass.ui;

/**
 * The colour of each part of SkyBlock, the same on the scoreboard and on every card (7.12.2026): the wallet is gold, mining cyan, slayer red. Chosen
 * so that the ones that stand on a scoreboard together are far apart.
 */
public final class Hues {
	private Hues() {
	}

	public static final int MONEY = 0xFFC63F, MINING = 0x35CFE0, POWDER = 0xFF7EC0, COMMISSIONS = 0x5CE08A, FORGE = 0xFF8B3D, SLAYER = 0xFF4E63, COMBAT = 0xFF8A4A, FARMING = 0x6ADB4F,
			FORAGING = 0x2FD59A, WHISPERS = 0x3FB8D8, FISHING = 0x3FA9FF, END = 0xC58CFF, SPIDER = 0xD98A5C, CRIMSON = 0xFF7038, DUNGEON = 0xC77DFF, RIFT = 0xF26BFF, EVENTS = 0xFF74B8,
			SKILL = 0x4FE0C0, MAYOR = 0xC5E04A, SESSION = 0x7E93FF, PERKS = 0xA98BFF, ISLAND = 0x6CC4FF, ALERT = 0xFF5A4D, ACCOUNT = 0x8EE3EF, OBJECTIVE = 0xFFA071;

	/** Coins beside an item; what got more or went well; what cost something or went wrong. */
	public static final int COINS = 0xFFE2A8, GOOD = 0x6BE68A, BAD = 0xFF6A5C;
}
