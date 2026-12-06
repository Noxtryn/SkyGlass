package dev.skyglass.combat;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * Arachne in the Spider's Den (6.12.2026, the owner: "Spider's Den features"; the ideas from SkyHanni's feature list - her spawn countdown,
 * how long the kill took, her lines out of the chat away from her Sanctuary, a glow on her and her brood - the code is SkyGlass's own).
 * Everything is read from her chat lines, as the owner's game logs have them (5.12.2026):
 * <ul>
 * <li>"☄ god_lion placed an Arachne's Calling! (1/4)" … "Something is awakening! (4/4)": four callings summon her; "☄ You placed an
 * Arachne Crystal! Something is awakening!" summons the stronger one at once;</li>
 * <li>then four lines of hers, six seconds apart (callings: "Ahhhh...A Calling..." with the fourth calling, up to "A befitting welcome!";
 * a crystal: "So it is time." six seconds after it, up to "Let us complete the ritual.") - she comes with the fourth;</li>
 * <li>"ARACHNE DOWN!" when she dies.</li>
 * </ul>
 * The board's Spider's Den part shows the callings on the altar, the seconds until she comes, the fight's time and, for a minute, how
 * long the kill took; a title says when she comes.
 */
public final class Arachne {
	private Arachne() {
	}

	/** "☄ god_lion placed an Arachne's Calling! (3/4)", "… Something is awakening! (4/4)" (a repeat may end in " (2)"). */
	static final Pattern CALLING = Pattern.compile("^☄ \\S{1,16} placed an Arachne's Calling!(?: Something is awakening!)? \\(([1-4])/4\\)(?: \\(\\d+\\))?$");
	/** "☄ You placed an Arachne Crystal! Something is awakening!" */
	static final Pattern CRYSTAL = Pattern.compile("^☄ \\S{1,16} placed an Arachne Crystal! Something is awakening!(?: \\(\\d+\\))?$");
	static final String BOSS = "[BOSS] Arachne: ";
	private static final Pattern REPEAT = Pattern.compile(" \\(\\d+\\)$");
	/** Her four lines before she comes after the fourth calling (the first comes with it) ... */
	static final List<String> CALLING_LINES = List.of("Ahhhh...A Calling...", "For me...", "That smell...human flesh...and blood.", "A befitting welcome!");
	/** ... and after a crystal (the first about six seconds after it). */
	static final List<String> CRYSTAL_LINES = List.of("So it is time.", "I have been waiting.", "The Era of Spiders begins now.", "Let us complete the ritual.");
	/** What she says while she fights: she is there (when her coming was missed - you came late, or her first lines did not reach you). */
	static final List<String> FIGHT_LINES = List.of("Spiders in my Den, can you count to ten?", "A tough fight!", "I have to stretch my legs.",
			"Arise my children!", "Quit human, don't try to resist my venom.", "With your sacrifice.",
			"A combative dinner, I wouldn't have it any other way!", "Can you compete with this!", "Don't you see? You are trapped.");
	/** Six seconds between her lines. */
	static final long STEP = 6000;
	/** How long a missing line may be late before she counts as there anyway (her lines wait while the last one's death lines run). */
	static final long GRACE = 4000;
	/** How long the kill's time stays on the board. */
	static final long SHOW_DOWN = 60_000;
	/** Callings or a fight that nothing has been heard of for this long are forgotten. */
	static final long FORGET = 5 * 60_000;

	enum Phase { NONE, CALLING, SUMMONING, FIGHT, DOWN }

	static Phase phase = Phase.NONE;
	static boolean crystal;
	static int placed, heard;
	/** When she is expected (summoning), came (fight; 0 = not known) and died; the last line of any of it. */
	static long expect, spawnAt, downAt, lastAt;
	/** How long the last kill took, or -1 when her coming was not seen. */
	static long fight = -1;
	/** She came just now (read by the tick: one title). */
	private static boolean cameNow;

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
			if (overlay || BoardReader.island() != Island.SPIDER) return;
			String t = msg.getString();
			if (t.indexOf("Arachne") < 0 && t.indexOf("ARACHNE") < 0) return; // the cheap test first: almost every line has no Arachne
			onChat(t, System.currentTimeMillis());
		});
		ClientTickEvents.END_CLIENT_TICK.register(Arachne::tick);
	}

	/** A chat line, its plain text, at {@code now}. */
	static void onChat(String t, long now) {
		Matcher m = CALLING.matcher(t);
		if (m.matches()) {
			int n = m.group(1).charAt(0) - '0';
			if (n == 4) summon(false, now);
			else if (phase != Phase.FIGHT && phase != Phase.SUMMONING) { // a calling for the next one while she fights: the fight stays
				phase = Phase.CALLING;
				placed = n;
				lastAt = now;
			}
			return;
		}
		if (CRYSTAL.matcher(t).matches()) {
			summon(true, now);
			return;
		}
		if (t.startsWith(BOSS)) {
			String said = REPEAT.matcher(t.substring(BOSS.length()).strip()).replaceAll("");
			if (phase == Phase.SUMMONING) {
				List<String> lines = crystal ? CRYSTAL_LINES : CALLING_LINES;
				int i = lines.indexOf(said);
				if (i >= 0) {
					lastAt = now;
					heard = Math.max(heard, i + 1);
					if (heard >= lines.size()) spawn(now);
					else expect = now + (lines.size() - heard) * STEP;
				} else if (FIGHT_LINES.contains(said)) {
					spawn(now);
				}
				// anything else: the last one's death lines ("No, this is impossible...") - they do not count
			} else if (FIGHT_LINES.contains(said)) {
				lastAt = now;
				if (phase != Phase.FIGHT && (phase != Phase.DOWN || now - downAt > 10_000)) {
					phase = Phase.FIGHT; // she was there before you came: the fight's start is not known
					spawnAt = 0;
				}
			}
			return;
		}
		if (t.strip().equals("ARACHNE DOWN!") && (phase == Phase.FIGHT || phase == Phase.SUMMONING)) {
			fight = phase == Phase.FIGHT && spawnAt > 0 ? now - spawnAt : -1;
			phase = Phase.DOWN;
			downAt = now;
			lastAt = now;
		}
	}

	private static void summon(boolean isCrystal, long now) {
		phase = Phase.SUMMONING;
		crystal = isCrystal;
		placed = 4;
		heard = 0;
		// the callings' first line comes with the fourth calling, a crystal's six seconds later: four lines, she comes with the last
		expect = now + (isCrystal ? 4 : 3) * STEP;
		lastAt = now;
		spawnAt = 0;
	}

	private static void spawn(long at) {
		phase = Phase.FIGHT;
		spawnAt = at;
		lastAt = Math.max(lastAt, at);
		cameNow = true;
	}

	/** Nothing known (for the tests). */
	static void reset() {
		phase = Phase.NONE;
		placed = heard = 0;
		expect = spawnAt = downAt = lastAt = 0;
		fight = -1;
		cameNow = false;
	}

	/** The time goes on: she comes when her lines are over (or late), forgotten things go. */
	static void advance(long now) {
		switch (phase) {
			case SUMMONING -> {
				if (now >= expect + GRACE) spawn(expect); // her last lines did not reach you: she came when they should have ended
			}
			case CALLING, FIGHT -> {
				if (now - lastAt > FORGET) phase = Phase.NONE;
			}
			case DOWN -> {
				if (now - downAt > SHOW_DOWN) phase = Phase.NONE;
			}
			default -> {
			}
		}
	}

	private static void tick(Minecraft mc) {
		if (phase == Phase.NONE) return;
		if (mc.player == null || BoardReader.island() != Island.SPIDER) { // left the Den: nothing of it stays
			phase = Phase.NONE;
			cameNow = false;
			return;
		}
		advance(System.currentTimeMillis());
		if (cameNow) {
			cameNow = false;
			if (GlassConfig.get().arachneTitle) dev.skyglass.gui.Titles.show("ARACHNE", crystal ? "the crystal's Arachne is here" : "is here", 0xFF5050);
		}
	}

	/** The board's value for her (callings, seconds until she comes, the fight's time, the kill's time), or null when there is nothing. */
	public static String board() {
		return GlassConfig.get().arachneTimer ? board(System.currentTimeMillis()) : null;
	}

	static String board(long now) {
		return switch (phase) {
			case CALLING -> "Callings " + placed + "/4";
			case SUMMONING -> "in " + Math.max(0, (expect - now + 999) / 1000) + "s";
			case FIGHT -> spawnAt > 0 ? "fighting " + clock(now - spawnAt) : "fighting";
			case DOWN -> fight >= 0 ? "down in " + clock(fight) : "down";
			default -> null;
		};
	}

	/** The colour of that value: waiting yellow, fighting red, down green. */
	public static int boardColor() {
		return switch (phase) {
			case SUMMONING -> 0xFFD76B;
			case FIGHT -> 0xFF6A5C;
			case DOWN -> 0x6BE68A;
			default -> 0xE4EAF4;
		};
	}

	static String clock(long ms) {
		long s = Math.max(0, ms) / 1000;
		return s / 60 + ":" + String.format(Locale.ROOT, "%02d", s % 60);
	}

	// ------------------------------------------------------------------------------------------------ her lines out of the chat

	/** Her altar ("Arachne Summon" in the Den's graph), where her lines are worth reading. */
	private static Vec3 altar;
	private static final Vec3 ALTAR = new Vec3(-282.5, 50, -178.5);
	/** Farther from her altar than this, her lines are hidden (with the switch). */
	private static final double NEAR = 60;

	/** Whether this chat line (plain) is one of hers said while you are away from her Sanctuary, and hidden. */
	public static boolean hideLine(String plain) {
		if (!plain.startsWith(BOSS)) return false;
		if (!GlassConfig.get().arachneChatHide || BoardReader.island() != Island.SPIDER) return false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return false;
		BoardState st = BoardReader.state();
		if (st != null && st.location != null && st.location.contains("Arachne")) return false; // her Sanctuary, her Burrow
		if (altar == null) {
			Vec3 a = dev.skyglass.nav.IslandGraph.find(Island.SPIDER, "Arachne Summon");
			altar = a != null ? a : ALTAR;
		}
		return mc.player.position().distanceToSqr(altar) > NEAR * NEAR;
	}

	// ------------------------------------------------------------------------------------------------ the glow (a soft cheat)

	/** The glow for a name tag (plain): Arachne red, her brood orange, her keepers violet; -1 for every other. */
	static int glow(String name) {
		int i = name.indexOf("Arachne");
		if (i < 0) return -1;
		if (name.startsWith("'s Brood", i + 7)) return 0xFF9A3D;
		if (name.startsWith("'s Keeper", i + 7)) return 0xB57BFF;
		if (name.startsWith("'s", i + 7)) return -1; // anything else of hers ("Arachne's Calling" on the ground)
		return name.contains("❤") || name.contains("[Lv") ? 0xFF3B3B : -1; // her own tag: level or health, not a sign with her name
	}
}
