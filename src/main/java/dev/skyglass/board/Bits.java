package dev.skyglass.board;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * Bits still to farm (6.12.2026, docs/PHASES-53.md phase 1). The Booster Cookie menu (recorded) says how many bits you can still
 * farm while the cookie buff lasts ("Bits Available: 61,678/82,080") and what one cookie adds ("Per Cookie: +9,120 bits available").
 * SkyGlass keeps both per profile; every rise of the board's Bits line is farmed from what is available, so the number counts down
 * without the menu. Shown as the board line "Bits available", a title when none are left (eat a cookie to farm on), and "+9,120 Bits
 * available" in a Booster Cookie's tooltip. Nothing guessed: before the menu was opened once on a profile, nothing is shown.
 */
public final class Bits {
	private Bits() {
	}

	private static final Pattern AVAILABLE = Pattern.compile("^Bits Available: ([\\d,]+)/[\\d,]+$");
	private static final Pattern PER_COOKIE = Pattern.compile("^Per Cookie: \\+([\\d,]+) bits available$");

	// ------------------------------------------------------------------------------------------------ deciding (no game needed)

	/** {available, per cookie} as the Booster Cookie menu's Bits item says them; -1 where it says nothing. */
	static long[] menu(List<String> lore) {
		long available = -1, perCookie = -1;
		for (String raw : lore) {
			String l = raw.strip();
			Matcher m = AVAILABLE.matcher(l);
			if (m.matches()) available = Long.parseLong(m.group(1).replace(",", ""));
			else if ((m = PER_COOKIE.matcher(l)).matches()) perCookie = Long.parseLong(m.group(1).replace(",", ""));
		}
		return new long[] {available, perCookie};
	}

	/**
	 * Bits still to farm after the purse went from {@code before} to {@code now}: a rise was farmed from them - at 0 a cookie was
	 * eaten, which added {@code perCookie} (when known); a fall was spent and changes nothing.
	 */
	static long after(long available, long perCookie, long before, long now) {
		if (now <= before) return available;
		long from = available <= 0 && perCookie > 0 ? perCookie : available;
		return Math.max(0, from - (now - before));
	}

	// ------------------------------------------------------------------------------------------------ in the game

	private static long lastPurse = -1;
	private static String lastProfile = "";

	/** With each board read: a rise of the Bits line counts down what is available; a title when it reaches 0. */
	static void onBoard(BoardState st, String profile) {
		if (BoardReader.isDemo()) return;
		BoardState.Entry e = st.stats.get(BoardState.Stat.BITS);
		double v = e == null ? Double.NaN : BoardParser.number(e.value());
		if (Double.isNaN(v)) return;
		long purse = (long) v;
		if (!profile.equals(lastProfile)) { // another profile: its purse is no gain
			lastProfile = profile;
			lastPurse = purse;
			return;
		}
		long before = lastPurse;
		lastPurse = purse;
		long available = BoardTracker.bitsAvailable();
		if (before < 0 || purse == before || available < 0) return;
		long now = after(available, BoardTracker.bitsPerCookie(), before, purse);
		if (now == available) return;
		BoardTracker.bits(now, -1);
		if (now == 0 && GlassConfig.get().bitsLeft) {
			long per = BoardTracker.bitsPerCookie();
			dev.skyglass.gui.LuckShow.alert("No bits left to farm", per > 0 ? "A Booster Cookie adds " + fmt(per) : "Eat a Booster Cookie", 0x55E6E6);
		}
	}

	/** The Booster Cookie menu is open (BoardHooks): its Bits item. */
	static void onMenu(Map<Integer, MenuData.Item> items) {
		for (MenuData.Item it : items.values()) {
			if (!dev.skyglass.util.Rx.noCodes(it.name()).strip().equals("Bits")) continue;
			long[] b = menu(it.lore());
			if (b[0] >= 0) BoardTracker.bits(b[0], b[1]);
			return;
		}
	}

	/** The board line's number, or null before the Booster Cookie menu was seen on this profile. */
	static String line() {
		long n = BoardTracker.bitsAvailable();
		return n < 0 ? null : fmt(n);
	}

	private static String fmt(long n) {
		return String.format(Locale.ROOT, "%,d", n);
	}

	/** "+9,120 Bits available" in a Booster Cookie's tooltip. */
	public static void init() {
		ItemTooltipCallback.EVENT.register((stack, ctx, flag, lines) -> {
			try {
				if (!GlassConfig.get().bitsLeft || stack.isEmpty() || !"BOOSTER_COOKIE".equals(SbKey.idOf(stack))) return;
				long per = BoardTracker.bitsPerCookie();
				if (per <= 0) return;
				lines.add(Component.literal("+" + fmt(per) + " Bits available").withStyle(ChatFormatting.AQUA));
			} catch (RuntimeException e) {
				dev.skyglass.debug.DebugLog.error("board.Bits:tooltip", e);
				// an odd item never breaks its tooltip
			}
		});
	}
}
