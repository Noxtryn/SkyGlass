package dev.skyglass.foraging;

import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

/**
 * Hypixel's hunting and contest lines, shorter (the chat pipeline asks for every line; nothing is written by SkyGlass itself):
 * <ul>
 * <li><b>Shard lines</b> (Hunting > Short shard lines in chat) - "CAPTURE! You caught a Birries and gained a Birries Shard!", a charm, a
 * loot share and "You caught x2 … Shards!" become "◆ Birries Shard"; the same shard again within a minute takes the place of the line
 * before and counts up ("◆ Birries Shard ×5"). Hovering shows Hypixel's line. Floor drops, fusions and boss shards stay as they are.</li>
 * <li><b>Contest result</b> (Tree gifts in chat > Contest result in one chat line) - the lines Agatha or Miria say when a Starlyn contest
 * ends (bracket, points, personal best, where to claim) become one line that grows as they come in: "◆ Agatha's contest · Gold bracket ·
 * 2,345 points · personal best · claim at …". Hovering shows all of them.</li>
 * </ul>
 * The texts are the game's (as listed in the SkyHanni-REPO, MIT). A line that does not match stays as it is.
 */
public final class HuntingChat {
	private HuntingChat() {
	}

	/**
	 * What becomes of a line: {@code line} is shown and remembered under {@code key}; with {@code replace} it takes the place of the line
	 * shown under that key before.
	 */
	public record Out(Component line, String key, boolean replace) {
	}

	private static final int SHARD = 0x55FFFF;
	private static final long FOLD_MS = 60_000, CONTEST_MS = 5000;

	/** The shard line shown last: its key (how it came and which shard), how many shards and lines it stands for, and when. */
	private static String foldKey = "";
	private static int foldCount, foldLines;
	private static long foldAt;

	private static final Pattern BRACKET = Pattern.compile("^\\[NPC] (.+?): You reached the (\\w+) Bracket in my contest!$");
	private static final Pattern POINTS = Pattern.compile("^\\[NPC] (.+?): You earned a total of ([\\d,]+) points!( That's a new PERSONAL BEST!?)?$");
	private static final Pattern PREVIOUS = Pattern.compile("^\\[NPC] (.+?): Your previous Personal Best was ([\\d,]+)\\.$");
	private static final Pattern CLAIM = Pattern.compile("^\\[NPC] (.+?): Come see me at (.+?)\\s+to claim your rewards!$");
	private static final Pattern COLLECTION = Pattern.compile("^PERSONAL BEST: You increased your \\w+ Collection by [\\d,]+ during the contest! .*$");
	private static final Pattern SWEEP = Pattern.compile("^Your total .{0,3}Sweep is now increased by [\\d.]+%!$");

	/** The contest result being put together: Hypixel's lines so far, who holds the contest, and what they said. */
	private static final List<Component> contest = new ArrayList<>();
	private static String sister = "", bracket = "", points = "", claim = "";
	private static boolean best;
	private static long contestAt;

	/** The line to show instead of this one, or null to leave it as it is. */
	public static Out rewrite(String plain, Component original) {
		if (plain.isEmpty()) return null;
		GlassConfig cfg = GlassConfig.get();
		if (cfg.contestOneLine) {
			Out c = contest(plain, original);
			if (c != null) return c;
		}
		return cfg.huntingCompactChat && plain.contains(" Shard") ? shard(plain, original) : null;
	}

	// ------------------------------------------------------------------------------------------------ shard lines

	private static Out shard(String plain, Component original) {
		Matcher m;
		String how;
		if ((m = Shards.CAPTURE.matcher(plain)).matches()) how = "";
		else if ((m = Shards.CHARM.matcher(plain)).matches()) how = "charm";
		else if ((m = Shards.SHARE.matcher(plain)).matches()) how = "loot share";
		else if ((m = Shards.CAUGHT.matcher(plain)).matches()) how = "";
		else return null;
		String name = m.group(2).strip();
		int n = Shards.n(m.group(1));
		long now = System.currentTimeMillis();
		String key = "\u0000shard:" + how + ":" + name;
		boolean again = key.equals(foldKey) && now - foldAt < FOLD_MS;
		if (again) {
			foldCount += n;
			foldLines++;
		} else {
			foldKey = key;
			foldCount = n;
			foldLines = 1;
		}
		foldAt = now;
		MutableComponent line = Component.literal("◆ " + name + " Shard").withColor(SHARD);
		if (foldCount > 1) line.append(Component.literal(" ×" + foldCount).withStyle(ChatFormatting.WHITE));
		if (!how.isEmpty()) line.append(Component.literal(" · " + how).withStyle(ChatFormatting.DARK_GRAY));
		Component hover = foldLines == 1 ? original
				: Component.empty().append(original).append("\n").append(Component.literal(foldLines + " lines in the last minute").withStyle(ChatFormatting.GRAY));
		return new Out(line.withStyle(s -> s.withHoverEvent(new HoverEvent.ShowText(hover))), key, again);
	}

	// ------------------------------------------------------------------------------------------------ the contest result

	private static Out contest(String plain, Component original) {
		char first = plain.charAt(0);
		if (first != '[' && first != 'P' && first != 'Y') return null; // nearly every line ends here
		long now = System.currentTimeMillis();
		boolean open = !contest.isEmpty() && now - contestAt < CONTEST_MS;
		Matcher m;
		if (first == '[') {
			if (!plain.startsWith("[NPC] ")) return null;
			if ((m = BRACKET.matcher(plain)).matches()) {
				if (!open || !bracket.isEmpty() || !m.group(1).equals(sister)) start(m.group(1));
				bracket = m.group(2);
			} else if ((m = POINTS.matcher(plain)).matches()) {
				if (!open || !points.isEmpty() || !m.group(1).equals(sister)) start(m.group(1));
				points = m.group(2);
				best = m.group(3) != null;
			} else if (open && (m = CLAIM.matcher(plain)).matches() && m.group(1).equals(sister)) {
				claim = m.group(2).strip();
			} else if (!open || !(m = PREVIOUS.matcher(plain)).matches() || !m.group(1).equals(sister)) return null; // the previous best: only in the hover text
		} else if (!open || !(first == 'P' ? COLLECTION : SWEEP).matcher(plain).matches()) return null; // these two only in the hover text
		contest.add(original);
		contestAt = now;
		MutableComponent line = Component.literal("◆ ").withStyle(ChatFormatting.GREEN)
				.append(Component.literal(sister + "'s contest").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
		if (!bracket.isEmpty()) {
			String up = bracket.toUpperCase(Locale.ROOT);
			line.append(dot()).append(Component.literal(up.charAt(0) + up.substring(1).toLowerCase(Locale.ROOT) + " bracket").withColor(GalateaInfo.bracketColor(up)));
		}
		if (!points.isEmpty()) line.append(dot()).append(Component.literal(points + " points").withStyle(ChatFormatting.GOLD));
		if (best) line.append(dot()).append(Component.literal("personal best").withStyle(ChatFormatting.YELLOW));
		if (!claim.isEmpty()) line.append(dot()).append(Component.literal("claim at " + claim).withStyle(ChatFormatting.GRAY));
		MutableComponent hover = Component.empty();
		for (int i = 0; i < contest.size(); i++) {
			if (i > 0) hover.append("\n");
			hover.append(contest.get(i));
		}
		return new Out(line.withStyle(s -> s.withHoverEvent(new HoverEvent.ShowText(hover))), "\u0000contest", contest.size() > 1);
	}

	private static Component dot() {
		return Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY);
	}

	private static void start(String who) {
		contest.clear();
		sister = who;
		bracket = "";
		points = "";
		claim = "";
		best = false;
	}
}
