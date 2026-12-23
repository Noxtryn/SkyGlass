package dev.skyglass.gui;
import dev.skyglass.board.ModApi;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.Rarity;
import dev.skyglass.data.Sacks;
import dev.skyglass.debug.DebugLog;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.util.Rx;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.events.DianaRoll;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * The status bars above the hotbar, in three layers: the hotbar at the bottom, the experience bar on top of it (same width), and above
 * that health (left half) and mana (right half) with a small gap in the middle. All are glass tracks with a light fill that really
 * shows the progress, and a small outlined number on top. Vanilla's hearts / armour / food and its experience bar are hidden while this is on.
 * Health and mana come from SkyBlock's action bar ("1,500/1,500❤  120/500✎ Mana"); without it health falls back to vanilla's value.
 */
public final class HudBars {
	private HudBars() {
	}

	/** "+3.5 Mining (37.58%)" or "+6.0 Combat (1,234.5/5,000)": the skill XP line that SkyBlock puts into the middle of the action bar. */
	private static final Pattern SKILL = Pattern.compile("\\+\\s*([\\d,]+(?:\\.\\d+)?)\\s+([A-Za-z][A-Za-z' ]*?)\\s*\\(([^)]*)\\)");
	/** A number, or current / maximum. */
	private static final Pattern NUM = Pattern.compile("(\\d[\\d,]*(?:\\.\\d+)?)(?:\\s*/\\s*(\\d[\\d,]*(?:\\.\\d+)?))?");

	private static long hp = -1;
	private static long hpMax = -1;
	private static long hpAt;
	private static long mana = -1;
	private static long manaMax = -1;
	private static long manaAt;
	private static long def = -1;
	private static long defAt;
	private static long vit = -1;
	private static long vitMax = -1;
	private static long vitAt;
	/**
	 * Charges of the weapon in hand (a Felthorn Reaper ...), from the action bar: as pips ("ⓩⓩⓩⓩⓩ", the lit ones in colour) or as text
	 * ("Charges: 3/5"); max -1 when only a count came. {@link #chargeRgb}: the colour of a lit pip, so the card shows them as Hypixel does.
	 */
	private static long charge = -1;
	private static long chargeMax = -1;
	private static long chargeAt;
	private static int chargeRgb = 0x6BE68A;
	private static final Fx.Smooth CHARGE_GLIDE = new Fx.Smooth();
	/** "Charges: 3/5", "Chisel Charges: 12/20" in an item's lore - the held weapon's charges when the action bar has none. */
	private static final Pattern LORE_CHARGES = Pattern.compile("^(?:[A-Za-z' ]{1,24} )?Charges?: (\\d[\\d,]*)\\s*/\\s*(\\d[\\d,]*)");
	private static final java.util.Map<net.minecraft.world.item.ItemStack, Object[]> HELD_CHARGES = new java.util.WeakHashMap<>();
	private static String skillName = "";
	private static String skillGain = "";
	private static float skillFrac;
	private static long skillAt;
	private static long skillStart;
	/** The skill bar's shown fraction, gliding towards the real one; a new streak starts it at the real one. */
	private static final Fx.Smooth SKILL_GLIDE = new Fx.Smooth();
	private static float pctFor = Float.NaN;
	private static String pctText = "";
	/** The skill bar stays this long after the last XP gain. */
	private static final long SKILL_SHOW_MS = 5000;

	/**
	 * Shown fractions (they glide towards the real ones): health, mana, experience, defense, vitality. Each keeps its own clock (1.56.29:
	 * one shared clock was read again by the side bars right after the bars had set it, so defense and vitality barely moved).
	 */
	private static final Fx.Smooth[] GLIDE = {new Fx.Smooth(), new Fx.Smooth(), new Fx.Smooth(), new Fx.Smooth(), new Fx.Smooth()};
	private static final NumText HP_TEXT = new NumText(), MANA_TEXT = new NumText(), XP_TEXT = new NumText();

	/** A bar's number as text, written anew only when the number changes (1.56.29: String.format ran for every bar every frame). */
	private static final class NumText {
		private long value;
		private boolean grouped;
		private String text;

		String of(long v, boolean group) {
			if (text == null || v != value || group != grouped) {
				value = v;
				grouped = group;
				text = group ? String.format(Locale.ROOT, "%,d", v) : Long.toString(v);
			}
			return text;
		}
	}

	/** A part of the action bar: words separated by single spaces (parts are split by two or more). */
	private static final Pattern SEGMENT = Pattern.compile("\\S+(?: \\S+)*");
	/** What else the action bar said (charges, an ability, ...), shown above the bars while SkyBlock's own is hidden. */
	private static Component rest;
	private static long restAt;
	private static final long REST_MS = 2500;

	private static final int HP_K = 1;
	private static final int DEF_K = 2;
	private static final int MANA_K = 3;
	private static final int VIT_K = 4;

	private static double dbl(String s) {
		return Double.parseDouble(s.replace(",", ""));
	}

	/** What was read last, for the tests: health, its maximum, mana, its maximum, defense, vitality, its maximum (-1: not yet). */
	static long[] read() {
		return new long[] {hp, hpMax, mana, manaMax, def, vit, vitMax};
	}

	/** Forgets it all (tests). */
	static void forget() {
		hp = hpMax = mana = manaMax = def = vit = vitMax = -1;
		rest = null;
	}

	static String rest() {
		return rest == null ? "" : rest.getString();
	}

	/** The action bar as the server sent it: the plain text plus the colour of every character, so the parts can be told apart without knowing their symbols. */
	public static void onActionBar(Component message) {
		try {
			StringBuilder sb = new StringBuilder();
			List<Integer> cols = new ArrayList<>();
			message.visit((style, text) -> {
				int base = style.getColor() == null ? -1 : style.getColor().getValue();
				int rgb = base;

				for (int kx = 0; kx < text.length(); kx++) {
					char ch = text.charAt(kx);
					if (ch == 167 && kx + 1 < text.length()) {
						char code = Character.toLowerCase(text.charAt(++kx));
						int lc = legacyColor(code);
						if (lc >= 0) {
							rgb = lc;
						} else if (code == 'r') {
							rgb = base;
						}
					} else {
						sb.append(ch);
						cols.add(rgb);
					}
				}

				return Optional.empty();
			}, Style.EMPTY);
			int[] c = new int[cols.size()];

			for (int k = 0; k < c.length; k++) {
				c[k] = cols.get(k);
			}

			checkLevel(Minecraft.getInstance().level);
			parse(sb.toString(), c);
		} catch (RuntimeException var5) {
			DebugLog.error("gui.HudBars:133", var5);
		}
	}

	private static int legacyColor(char code) {
		int i = "0123456789abcdef".indexOf(code);
		if (i < 0) return -1;
		int[] c = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};
		return c[i];
	}

	/** The words in front of a number, back to the last gap of two spaces ("Charges: " in "Charges: 3/5"), lower case. */
	private static String head(String t, int to) {
		int k = to - 1;
		while (k >= 0 && to - k <= 24 && !(t.charAt(k) == ' ' && k > 0 && t.charAt(k - 1) == ' ')) k--;
		return t.substring(k + 1, to).toLowerCase(Locale.ROOT);
	}

	/** The text that follows a number: up to the next number or the next gap of two spaces (its symbol or label, e.g. "❤" or "✎ Mana"). */
	private static String tail(String t, int from) {
		StringBuilder sb = new StringBuilder();
		for (int k = from; k < t.length() && sb.length() < 16; k++) {
			char ch = t.charAt(k);
			if (Character.isDigit(ch) || ch == '+') break;
			if (ch == ' ' && k + 1 < t.length() && t.charAt(k + 1) == ' ') break;
			sb.append(ch);
		}
		return sb.toString().toLowerCase(Locale.ROOT);
	}

	/** What a number is: by its label or symbol where there is one, else by its colour (aqua mana, green defense, red health / vitality). 0 = unknown, -1 = red (health or vitality by order), -2 = no information. */
	private static int kindOf(String around, int rgb, boolean pair) {
		// overflow mana is a single aqua number; a current/max with the same mark is not (1.56.32: the vitality, "124/124" with a mark like
		// it, was taken for overflow mana and stayed in the line above the bars)
		if (!pair && (around.contains("overflow") || around.contains("\u02AC") || around.contains("\u0291"))) return 0;
		if (around.contains("mana") || around.contains("✎")) return MANA_K;
		if (around.contains("defense") || around.contains("❈")) return DEF_K;
		if (around.contains("vitality") || around.contains("♨") || around.contains("ⓥ")) return VIT_K;
		if (around.contains("health") || around.contains("hp") || around.contains("❤") || around.contains("♥") || around.contains("♡")) return HP_K;
		if (word(around)) return 0; // a name of its own, "3/7 Secrets", "10m 20s": none of the four, whatever its colour
		if (rgb < 0) return -2;
		int r = (rgb >> 16) & 255;
		int g = (rgb >> 8) & 255;
		int b = rgb & 255;
		if (g >= 0xB0 && b >= 0xB0 && r <= 0xA0) return pair ? MANA_K : 0; // the mana is always "current/max"; a lone aqua number is something else
		if (g >= 0xB0 && r <= 0xA0 && b <= 0xA0) return pair ? 0 : DEF_K; // a green current/max (drill fuel, ...) is not the defense
		// red with a sign not known here: the health comes first, the vitality after it (23.12.2026: with Hypixel's new heart the health was
		// taken for the vitality, and the bar had none)
		if (r >= 0x90 && g <= 0x90 && b <= 0xA0) return pair ? -1 : 0;
		// gold: the health while you have absorption ("2,731/3,230" in orange) - whatever heart a resource pack's font draws (1.57.3: it
		// stayed as text above the bars and the bar fell back to vanilla's hearts)
		if (pair && r >= 0xE0 && g >= 0x80 && g <= 0xD0 && b <= 0x60) return HP_K;
		return 0;
	}

	private static boolean word(String around) {
		for (int i = 0; i < around.length(); i++) if (Character.isLetter(around.charAt(i))) return true;
		return false;
	}

	/** Reads health, mana, defense, vitality and the skill XP line out of an action bar line; whatever is not in it keeps its last value. */
	static void parse(String plain, int[] cols) {
		long now = System.currentTimeMillis();
		StringBuilder work = new StringBuilder(dev.skyglass.util.Glyphs.old(plain));
		List<int[]> shownParts = new ArrayList<>(); // what the bars show; everything else is the rest (keepRest)
		Matcher sk = SKILL.matcher(plain);
		if (sk.find()) {
			shownParts.add(new int[] {sk.start(), sk.end()});
			skillGain = sk.group(1);
			skillName = sk.group(2).strip();
			String prog = sk.group(3);
			Matcher pm = NUM.matcher(prog);
			float f = 0f;
			if (pm.find()) {
				if (prog.contains("%")) f = (float) (dbl(pm.group(1)) / 100.0);
				else if (pm.group(2) != null && dbl(pm.group(2)) > 0) f = (float) (dbl(pm.group(1)) / dbl(pm.group(2)));
			}
			skillFrac = Math.max(0f, Math.min(1f, f));
			if (now - skillAt > SKILL_SHOW_MS) { // a new streak: it fades in once, then stays while the xp keeps coming
				skillStart = now;
				SKILL_GLIDE.reset();
			}
			skillAt = now;
			for (int k = sk.start(); k < sk.end(); k++) work.setCharAt(k, ' '); // its "(12,345/50,000)" is not health
		}
		String t = work.toString();
		int[] pip = pips(t, cols);
		if (pip != null) { // a weapon's charges as pips: on the card, not in the line above the bars
			charge = pip[2];
			chargeMax = pip[3];
			chargeAt = now;
			chargeRgb = pip[4] >= 0 ? pip[4] : CHARGE_RGB;
			shownParts.add(new int[] {pip[0], pip[1]});
		}
		Matcher m = NUM.matcher(t);
		int pairs = 0;
		boolean hpTaken = false;
		while (m.find()) {
			boolean pair = m.group(2) != null;
			double a = dbl(m.group(1));
			double b = pair ? dbl(m.group(2)) : -1;
			String around = tail(t, m.end());
			if (m.start() > 0 && !Character.isWhitespace(t.charAt(m.start() - 1)) && !Character.isLetterOrDigit(t.charAt(m.start() - 1))) {
				around = t.substring(m.start() - 1, m.start()).toLowerCase(Locale.ROOT) + around; // a symbol in front: "❤ 1,500/1,500"
			}
			// a drill's fuel ("23,424/25k Drill Fuel", 1.59.26): never health - and while the fuel card beside the hotbar is on, not in the
			// line above the bars either (it stood there twice, asked for)
			if (around.contains("fuel")) {
				if (GlassConfig.get().hudSideBars) shownParts.add(new int[] {m.start(), m.end()});
				continue;
			}
			if (around.contains("charge") || head(t, m.start()).contains("charge")) { // a weapon's charges: their own bar (1.56.29), not health
				charge = Math.round(a);
				chargeMax = pair ? Math.round(b) : Math.max(chargeMax, Math.round(a));
				chargeAt = now;
				shownParts.add(new int[] {m.start(), m.end()});
				continue;
			}
			int rgb = cols != null && m.start() < cols.length ? cols[m.start()] : -1;
			int kind = kindOf(around, rgb, pair);
			if (kind == -1) kind = hpTaken ? VIT_K : HP_K;
			if (kind == -2) kind = !pair ? DEF_K : pairs == 0 ? HP_K : pairs == 1 ? MANA_K : VIT_K;
			// the first current/max of the line is the health, whatever colour it has (absorption, a pack's font) and whatever heart follows
			if (kind == 0 && pair && pairs == 0 && !hpTaken && !around.isBlank() && !word(around)) kind = HP_K;
			if (pair) pairs++;
			if (kind >= HP_K && kind <= VIT_K || around.contains("overflow") || around.contains("ʬ") || around.contains("ʑ")) {
				shownParts.add(new int[] {m.start(), m.end() + 1});
			}
			switch (kind) {
				case HP_K -> {
					hp = Math.round(a);
					if (pair) hpMax = Math.round(b);
					hpAt = now;
					hpTaken = true;
				}
				case MANA_K -> {
					mana = Math.round(a);
					if (pair) manaMax = Math.round(b);
					manaAt = now;
				}
				case DEF_K -> {
					def = Math.round(a);
					defAt = now;
				}
				case VIT_K -> {
					vit = Math.round(a);
					vitMax = pair ? Math.round(b) : vitMax > 0 ? vitMax : Math.round(a);
					vitAt = now;
				}
				default -> {
				}
			}
		}
		keepRest(plain, cols, shownParts);
	}

	/**
	 * A weapon's charges as pips (1.56.31): three or more of the same symbol in a row (a single space between them allowed) - Hypixel
	 * writes a Felthorn Reaper's charges as green circled letters - the lit ones in colour, the used ones grey or dark. Never a letter, a
	 * digit or a sign that belongs to a number, nor a stat symbol. {start, end, lit, all, colour of a lit one (-1: none)} or null.
	 */
	private static int[] pips(String t, int[] cols) {
		int i = 0;
		while (i < t.length()) {
			int cp = t.codePointAt(i);
			int len = Character.charCount(cp);
			if (!pipSymbol(cp)) {
				i += len;
				continue;
			}
			int j = i + len, all = 1;
			while (true) { // the same symbol again, right after it or after one space
				int k = j < t.length() && t.charAt(j) == ' ' ? j + 1 : j;
				if (k >= t.length() || t.codePointAt(k) != cp) break;
				j = k + len;
				all++;
			}
			// Hypixel writes the used charges as another symbol right behind the ready ones ("ⓩⓩⓩⓄⓄ", seen in a recording of 28.11.): that
			// second run belongs to the row and is all used (1.57.13: only the longer run counted, so 2 ready + 3 used read as "3 ready")
			int used = 0, end = j;
			{
				int k = j < t.length() && t.charAt(j) == ' ' ? j + 1 : j;
				if (k < t.length()) {
					int cp2 = t.codePointAt(k);
					if (cp2 != cp && pipSymbol(cp2)) {
						int len2 = Character.charCount(cp2);
						while (k < t.length() && t.codePointAt(k) == cp2) {
							used++;
							end = k + len2;
							k = end < t.length() && t.charAt(end) == ' ' ? end + 1 : end;
						}
					}
				}
			}
			if (used > 0 && all + used >= 3) {
				int c = cols != null && i < cols.length ? cols[i] : -1;
				return new int[] {i, end, all, all + used, c};
			}
			if (all >= 3 && "Ⓞⓞ○◯".indexOf(cp) >= 0) return new int[] {i, j, 0, all, -1}; // only empty ones: none ready
			if (all >= 3) {
				int lit = 0, rgb = -1;
				for (int k = i; k < j; ) {
					if (t.charAt(k) == ' ') {
						k++;
						continue;
					}
					int c = cols != null && k < cols.length ? cols[k] : -1;
					if (!usedPip(c)) {
						lit++;
						if (rgb < 0) rgb = c;
					}
					k += len;
				}
				return new int[] {i, j, lit, all, rgb};
			}
			i = j;
		}
		return null;
	}

	private static boolean pipSymbol(int cp) {
		return !Character.isLetterOrDigit(cp) && !Character.isWhitespace(cp) && "/,.+-()%:!?#*'\"[]|❤✎❈".indexOf(cp) < 0;
	}

	/** A pip in grey, dark grey or black is a used one; any colour (white too) or none is lit. */
	private static boolean usedPip(int rgb) {
		if (rgb < 0) return false;
		int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
		int hi = Math.max(r, Math.max(g, b)), lo = Math.min(r, Math.min(g, b));
		return hi - lo < 0x20 && hi <= 0xB0;
	}

	/** SkyBlock's own action bar is hidden while the glass bars are on (its numbers are on the bars; the skill XP line has its own bar). */
	public static boolean hidesActionBar() {
		return GlassConfig.get().hudHideActionBar && active();
	}

	/** Whether the glass bars replace vanilla's: on, and (by default) only while on a SkyBlock board. */
	public static boolean active() {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.hudBars) {
			return false;
		} else if (!cfg.hudBarsOnlySkyblock) {
			return true;
		} else {
			BoardState st = BoardReader.state();
			return skyVisible(ModApi.skyblock() || BoardReader.isDemo() || st != null && st.skyblock, System.currentTimeMillis(), skySeenAt);
		}
	}

	/** Height of the inventory panel and the clear gap between it and what is below it. */
	public static final int INV_H = 62;
	public static final int INV_GAP = 30; // the skill XP bar and the rest of the action bar show in this gap

	/** Everything above the hotbar: the status bars (when on) and, clearly above them, the inventory panel. */
	public static void renderAll(GuiGraphicsExtractor g) {
		Theme.hud = true;
		try {
			all(g);
		} finally {
			Theme.hud = false;
		}
	}

	private static void all(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p != null && mc.gameMode != null && !p.isSpectator()) {
			GlassConfig cfg = GlassConfig.get();
			int top = g.guiHeight() - 22;
			checkLevel(mc.level);
			boolean on = active();
			if (cfg.hudBars) {
				boolean xp = on && mc.gameMode.hasExperience();
				int barsTop = !on ? g.guiHeight() - 69 : (xp ? g.guiHeight() - 22 - 3 - 8 - 6 : g.guiHeight() - 22 - 3) - 10 - 6;
				HudLayout.begin(g, "bars", g.guiWidth() / 2.0F - 91.0F, barsTop, 182.0F, g.guiHeight() - 25 - barsTop);

				try {
					top = Math.min(top, bars(g, mc, p, on));
				} finally {
					HudLayout.end(g);
				}
			}

			if (on && cfg.hudSideBars) {
				sideBars(g, mc, p);
			}

			boolean skill = on && cfg.hudSkillBar && skillBar(g, mc, top);
			if (on && hidesActionBar()) {
				rest(g, mc, top, skill);
			}

			if (inventoryShown()) {
				inventory(g, mc, p, top - 30 - 62);
			}
		}
	}

	/** The inventory panel belongs to SkyBlock, like the other cards. */
	private static boolean onSkyblock() {
		dev.skyglass.board.BoardState st = dev.skyglass.board.BoardReader.state();
		return st != null && st.skyblock;
	}

	/**
	 * True when the inventory panel is drawn: switched on, on SkyBlock, no container open (and a player who is not spectating). The selected
	 * item's name then sits above it. The one condition for both (1.56.29: the name asked only the setting and floated too high elsewhere).
	 */
	public static boolean inventoryShown() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		return GlassConfig.get().hudInventory && p != null && mc.gameMode != null && !p.isSpectator() && onSkyblock()
				&& !(mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>);
	}

	/** The 27 slots of the main inventory (the hotbar is the bar below), as a glass panel laid out like the hotbar: same width, 20 px pitch. */
	private static void inventory(GuiGraphicsExtractor g, Minecraft mc, LocalPlayer p, int y) {
		int x = g.guiWidth() / 2 - 91;
		dev.skyglass.hud.HudLayout.begin(g, "inventory", x, y, 182, INV_H);
		try {
			slots(g, mc, p, x, y);
		} finally {
			dev.skyglass.hud.HudLayout.end(g);
		}
	}

	private static void slots(GuiGraphicsExtractor g, Minecraft mc, LocalPlayer p, int x, int y) {
		Inventory inventory = p.getInventory();
		// the panel, the 27 wells and the rarity tiles as one element; the items after it
		Glass.begin();
		try {
			GlassKit.pane(g, x, y, 182, INV_H, Math.max(4, Math.min(GlassConfig.get().cornerRadius, 8)));
			for (int row = 0; row < 3; row++) {
				for (int col = 0; col < 9; col++) {
					int sx = x + 2 + col * 20;
					int sy = y + 2 + row * 20;
					GlassKit.tile(g, sx, sy, 18, 18, 3);
					int slot = 9 + row * 9 + col;
					ItemStack s = DianaRoll.hudItem(inventory, slot, inventory.getItem(slot));
					if (!s.isEmpty()) dev.skyglass.data.Rarity.paint(g, s, sx, sy, 18, 18);
				}
			}
		} finally {
			Glass.end(g);
		}
		Font font = mc.font;
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				int slot = 9 + row * 9 + col;
				ItemStack s = DianaRoll.hudItem(inventory, slot, inventory.getItem(slot));
				if (s.isEmpty()) continue;
				int sx = x + 2 + col * 20;
				int sy = y + 2 + row * 20;
				g.item(s, sx + 1, sy + 1);
				g.itemDecorations(font, s, sx + 1, sy + 1);
			}
		}
	}

	/** Draws the bars; returns the y of the top edge of the topmost one. */
	private static int bars(GuiGraphicsExtractor g, Minecraft mc, LocalPlayer p, boolean full) {
		int topEdge = g.guiHeight() - 22;
		boolean xp = full && mc.gameMode.hasExperience();
		GlassConfig cfg = GlassConfig.get();
		Font font = mc.font;
		long now = System.currentTimeMillis();
		int w = 182;
		int gap = 3;
		int xpH = 8;
		int barH = 10;
		int x0 = g.guiWidth() / 2 - 91;
		int xpY = g.guiHeight() - 22 - 3 - 8;
		int barsY = !full ? g.guiHeight() - 63 : (xp ? xpY - 6 : g.guiHeight() - 22 - 3) - 10;
		topEdge = xp ? xpY : topEdge;
		boolean text = cfg.hudBarText;
		float xs = 0.0F;
		String xpText = null;
		if (xp) {
			xs = GLIDE[2].to(Math.max(0.0F, Math.min(1.0F, p.experienceProgress)), 9.0F);
			xpText = XP_TEXT.of(p.experienceLevel, false);
		}

		String hpText = null;
		String manaText = null;
		float hs = 0.0F;
		float ms = 0.0F;
		int half = 4;
		int hw = 182;
		boolean demo = BoardReader.isDemo();
		boolean detected = demo || onSkyblock() || ModApi.skyblock();
		if (detected) {
			skySeenAt = now;
		}

		boolean sky = skyVisible(detected, now, skySeenAt);
		float hpFrac;
		if (sky && hp >= 0L && hpMax > 0L && now - hpAt < 1500L) {
			hpFrac = (float)hp / (float)hpMax;
			hpText = HP_TEXT.of(hp, true);
		} else if (demo) {
			hpFrac = 0.62F + 0.38F * (float)Math.sin(now / 2600.0);
			hpText = HP_TEXT.of(Math.round(hpFrac * 1500.0F), true);
		} else {
			float max = Math.max(1.0F, p.getMaxHealth());
			hpFrac = p.getHealth() / max;
			if (hpMax > 0L && sky) {
				hpText = HP_TEXT.of(Math.round(Math.min(1.0F, hpFrac) * (float)hpMax), true);
			} else if (sky && hp >= 0L) {
				// 20.12.2026: the health came without its max ("2,345❤"): that number, the fill from vanilla's share
				hpText = HP_TEXT.of(hp, true);
			} else if (sky) {
				// on SkyBlock never vanilla's hearts as a number ("29" for thousands of health): their share, until the action bar says it
				hpText = HP_TEXT.of(Math.round(100f * Math.min(1f, hpFrac)), false) + "%";
			} else {
				hpText = HP_TEXT.of(Math.round(p.getHealth()), false);
			}
		}

		float manaFrac = 0.0F;
		if (sky && !demo) {
			if (mana >= 0L && manaMax > 0L) {
				manaFrac = (float)mana / (float)manaMax;
			}

			manaText = manaLabel(mana, now - manaAt);
		} else if (demo) {
			manaFrac = 0.55F + 0.45F * (float)Math.sin(now / 1900.0 + 1.0);
			manaText = MANA_TEXT.of(Math.round(manaFrac * 500.0F), true);
		}

		hw = manaText == null ? 182 : (182 - half) / 2;
		hs = GLIDE[0].to(Math.max(0.0F, Math.min(1.0F, hpFrac)), 24.0F);
		if (manaText != null) {
			ms = GLIDE[1].to(Math.max(0.0F, Math.min(1.0F, manaFrac)), 9.0F);
		}

		int mw = 182 - hw - half;
		int manaX = x0 + hw + half;
		Glass.begin();

		try {
			if (xp) {
				GlassKit.bar(g, x0, xpY, 182, 8, xs, 8183946);
				if (text) {
					numberGlass(g, font, xpText, x0 + 91, xpY, 8183946);
				}
			}

			GlassKit.bar(g, x0, barsY, hw, 10, hs, 16739179);
			if (text) {
				numberGlass(g, font, hpText, x0 + hw / 2, barsY, 16739179);
			}

			if (manaText != null) {
				GlassKit.bar(g, manaX, barsY, mw, 10, ms, 7063807);
				if (text) {
					numberGlass(g, font, manaText, manaX + mw / 2, barsY, 7063807);
				}
			}
		} finally {
			Glass.end(g);
		}

		if (text) {
			if (xp) {
				numberText(g, font, xpText, x0 + 91, xpY, 8183946);
			}

			numberText(g, font, hpText, x0 + hw / 2, barsY, 16739179);
			if (manaText != null) {
				numberText(g, font, manaText, manaX + mw / 2, barsY, 7063807);
			}
		}

		return barsY;
	}

	private static final int VIT_RGB = 0xE0455F, CHARGE_RGB = 0x6BE68A, FUEL_RGB = 0x6BE68A, USED_RGB = 0x8E8E93;
	/** One small card beside the hotbar, and the step up to the next one above it. */
	private static final int SIDE_W = 74, SIDE_H = 14, SIDE_PITCH = 16;
	/** More charges than this are a bar with a number, not circles. */
	private static final int MAX_PIPS = 10;
	private static final NumText VIT_TEXT = new NumText(), VIT_MAX_TEXT = new NumText(), CHARGE_TEXT = new NumText(), CHARGE_MAX_TEXT = new NumText();
	private static final Fx.Smooth FUEL_GLIDE = new Fx.Smooth();
	/** "Fuel: 2,000/10k" in a drill's lore. */
	private static final Pattern LORE_FUEL = Pattern.compile("^Fuel: ([\\d,.]+)([kKmM]?)\\s*/\\s*([\\d,.]+)([kKmM]?)");
	private static final java.util.Map<net.minecraft.world.item.ItemStack, Object[]> HELD_FUEL = new java.util.WeakHashMap<>();
	/** "Active Arrow: Flint Arrow (2,304)" in the lore of the item Hypixel puts into the last hotbar slot. */
	private static final Pattern ACTIVE = Pattern.compile("^Active (?:Arrow|Bait): (.+?) \\((\\d[\\d,]*)\\)");

	/**
	 * Beside the hotbar (1.57.3, as asked: single cards, each movable in the HUD editor). Right of it, from the bottom: the vitality (a red
	 * bar with "124/124"), your weapon's charges (circles in the accent colour, a used one grey) and the fuel of the drill in your hand (a
	 * green bar, "2k/10k"). Left of it: the arrows in your quiver while you hold a bow, or your bait while you hold a rod, with the item's
	 * own icon. A card shows only while it has something to show, and the ones above it move down into the free place.
	 */
	private static void sideBars(GuiGraphicsExtractor g, Minecraft mc, LocalPlayer p) {
		long now = System.currentTimeMillis();
		boolean demo = BoardReader.isDemo();
		Font font = mc.font;
		int x0 = g.guiWidth() / 2 - 91, x1 = g.guiWidth() / 2 + 91;
		boolean off = !p.getOffhandItem().isEmpty();
		boolean leftHanded = p.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT;
		// past the off-hand slot and the attack indicator, on the side where they sit
		boolean indicator = mc.options.attackIndicator().get() == net.minecraft.client.AttackIndicatorStatus.HOTBAR;
		int rightX = x1 + 6 + (off && leftHanded ? 29 : 0) + (indicator && !leftHanded ? 22 : 0);
		int leftX = x0 - 6 - SIDE_W - (off && !leftHanded ? 29 : 0) - (indicator && leftHanded ? 22 : 0);
		int base = g.guiHeight() - SIDE_H - 1;
		// vitality: current / maximum from the action bar
		float v = -1f;
		String vText = null;
		if (vit >= 0 && now - vitAt < 90_000) {
			v = vitMax > 0 ? vit / (float) vitMax : 1f;
			vText = vitMax > 0 ? VIT_TEXT.of(vit, true) + "/" + VIT_MAX_TEXT.of(vitMax, true) : VIT_TEXT.of(vit, true);
		} else if (demo) {
			v = 0.7f + 0.3f * (float) Math.sin(now / 2300.0 + 2.0);
			vText = VIT_TEXT.of(Math.round(v * 124), true) + "/124";
		}
		// charges: from the action bar while it shows them, else from the held weapon's lore
		long cNow = -1, cMax = -1;
		net.minecraft.world.item.ItemStack inHand = p.getMainHandItem();
		if (inHand.getItem() != pipItem) { // another item in the hand: its charges start over
			pipItem = inHand.getItem();
			pipCap = 0;
			chargeAt = 0;
		}
		if (now - chargeAt < 3000 && charge >= 0) {
			cNow = charge;
			pipCap = Math.max(pipCap, Math.max(5, chargeMax)); // Hypixel shows only the charges left: the row keeps its full length
			cMax = pipCap;
		} else if (pipCap > 0) { // this item showed charges and now shows none: all used
			cNow = 0;
			cMax = pipCap;
		} else {
			long[] held = heldCharges(p);
			if (held != null) {
				cNow = held[0];
				cMax = held[1];
			} else if (demo) {
				cNow = 3;
				cMax = 5;
			}
		}
		Object[] fuel = heldFuel(p);
		int slot = 0;
		if (v >= 0f) barCard(g, font, "vitality", rightX, base - SIDE_PITCH * slot++, GLIDE[4].to(Math.max(0f, Math.min(1f, v)), 9f), VIT_RGB, vText);
		if (cNow >= 0) chargeCard(g, font, rightX, base - SIDE_PITCH * slot++, cNow, cMax);
		else CHARGE_GLIDE.reset();
		if (fuel != null) barCard(g, font, "fuel", rightX, base - SIDE_PITCH * slot, FUEL_GLIDE.to((Float) fuel[0], 9f), FUEL_RGB, (String) fuel[1]);
		else FUEL_GLIDE.reset();
		// left: what Hypixel shows in the last hotbar slot while you hold a bow (your arrows) or a rod (your bait)
		net.minecraft.world.item.ItemStack held = p.getMainHandItem();
		boolean bow = held.getItem() instanceof net.minecraft.world.item.BowItem, rod = held.getItem() instanceof net.minecraft.world.item.FishingRodItem;
		if ((bow || rod) && onSkyblock()) {
			net.minecraft.world.item.ItemStack s = p.getInventory().getItem(8);
			if (!s.isEmpty() && s != held && !s.is(net.minecraft.world.item.Items.NETHER_STAR)) itemCard(g, font, bow ? "arrows" : "bait", leftX, base, s, rod ? p : null);
		}
	}

	/** A card with one bar: the glass, the track and its rounded fill as one element, the value on it. */
	private static void barCard(GuiGraphicsExtractor g, Font font, String id, int x, int y, float frac, int rgb, String text) {
		dev.skyglass.hud.HudLayout.begin(g, id, x, y, SIDE_W, SIDE_H);
		try {
			Glass.begin();
			try {
				GlassKit.pane(g, x, y, SIDE_W, SIDE_H, Math.max(4, Math.min(GlassConfig.get().cornerRadius, 7)));
				GlassKit.bar(g, x + 3, y + 3, SIDE_W - 6, SIDE_H - 6, frac, rgb);
			} finally {
				Glass.end(g);
			}
			if (text != null) sideValue(g, font, text, x + 3, y + 3, SIDE_W - 6, SIDE_H - 6, 0.66f);
		} finally {
			dev.skyglass.hud.HudLayout.end(g);
		}
	}

	/** The charges' card: circles while there are few (ten or less), else a bar with the number. */
	private static void chargeCard(GuiGraphicsExtractor g, Font font, int x, int y, long cNow, long cMax) {
		boolean circles = cMax > 0 && cMax <= MAX_PIPS;
		int accent = GlassConfig.get().accent & 0xFFFFFF;
		float cs = circles ? 0f : CHARGE_GLIDE.to(Math.max(0f, Math.min(1f, cMax > 0 ? cNow / (float) cMax : 1f)), 9f);
		dev.skyglass.hud.HudLayout.begin(g, "charges", x, y, SIDE_W, SIDE_H);
		try {
			Glass.begin();
			try {
				GlassKit.pane(g, x, y, SIDE_W, SIDE_H, Math.max(4, Math.min(GlassConfig.get().cornerRadius, 7)));
				if (circles) drawCircles(g, x + 4, y, SIDE_W - 8, (int) Math.min(cNow, cMax), (int) cMax, accent);
				else GlassKit.bar(g, x + 3, y + 3, SIDE_W - 6, SIDE_H - 6, cs, accent);
			} finally {
				Glass.end(g);
			}
			if (!circles) {
				String cText = cMax > 0 ? CHARGE_TEXT.of(cNow, true) + "/" + CHARGE_MAX_TEXT.of(cMax, true) : CHARGE_TEXT.of(cNow, true);
				sideValue(g, font, cText, x + 3, y + 3, SIDE_W - 6, SIDE_H - 6, 0.66f);
			}
		} finally {
			dev.skyglass.hud.HudLayout.end(g);
		}
	}

	/** Each circle's shown state (0 used .. 1 ready): it eases, so a charge fades to grey and comes back instead of blinking. */
	private static final float[] PIP_FILL = new float[MAX_PIPS];
	private static long pipAt;
	/** The item whose charges the action bar showed, and the most circles it ever showed (at least five): the row never changes its length. */
	private static net.minecraft.world.item.Item pipItem;
	private static long pipCap;

	/**
	 * A row of {@code all} glassy circles across {@code w}, into the open batch (1.57.3, as asked): the ready ones filled with the accent
	 * colour at 55 %, a used one grey. They are used up from the right and come back from the left - the first {@code lit} are ready. Each
	 * has a lighter top, a small shine and a thin rim. Effects Off: no easing.
	 */
	private static void drawCircles(GuiGraphicsExtractor g, int x, int y, int w, int lit, int all, int accent) {
		long now = System.nanoTime();
		float dt = pipAt == 0 ? 1f : Math.min(0.1f, (now - pipAt) / 1e9f);
		pipAt = now;
		boolean snap = Fx.none();
		int d = all <= 6 ? 8 : 5;
		// fixed places from the left edge to the right edge: a circle never moves, it only changes between filled and grey
		float step = all > 1 ? (w - d) / (float) (all - 1) : 0f;
		int py = y + (SIDE_H - d) / 2, r = d / 2;
		for (int i = 0; i < all; i++) {
			int px = x + Math.round(step * i);
			float target = i < lit ? 1f : 0f;
			float f = snap ? target : PIP_FILL[i] + (target - PIP_FILL[i]) * Math.min(1f, dt * 12f);
			if (Math.abs(target - f) < 0.01f) f = target;
			PIP_FILL[i] = f;
			int rgb = Glass.lerp(USED_RGB, accent, f);
			int a = Math.round(255 * (0.32f + 0.23f * f)); // a ready one at 55 %, a used one fainter
			Glass.round(g, px, py, d, d, r, Glass.argb(a, Glass.lighten(rgb, 0.32f)), Glass.argb(a, rgb));
			if (d >= 8) Glass.round(g, px + 2, py + 1, d - 4, 2, 1, Glass.argb(Math.round(0x30 + 0x38 * f), 0xFFFFFF), Glass.argb(0x08, 0xFFFFFF)); // its shine
			Glass.outline(g, px, py, d, d, r, Glass.argb(Math.round(0x48 + 0x48 * f), Glass.lighten(rgb, 0.5f)));
		}
	}

	/** The fuel of the drill in your hand {fraction, "2k/10k"}, or null (no drill, or one without fuel); worked out once per stack and lore. */
	private static Object[] heldFuel(LocalPlayer p) {
		net.minecraft.world.item.ItemStack s = p.getMainHandItem();
		if (s.isEmpty()) return null;
		Object lore = s.get(net.minecraft.core.component.DataComponents.LORE);
		Object[] cached = HELD_FUEL.get(s);
		if (cached != null && cached[0] == lore) return (Object[]) cached[1];
		Object[] found = null;
		for (String l : dev.skyglass.data.ItemUtil.lore(s)) {
			Matcher m = LORE_FUEL.matcher(l.strip());
			if (!m.find()) continue;
			try {
				double a = amount(m.group(1), m.group(2)), b = amount(m.group(3), m.group(4));
				if (b > 0) found = new Object[] {(float) Math.max(0.0, Math.min(1.0, a / b)), compact(a) + "/" + compact(b)};
			} catch (NumberFormatException ignored) {
				// not a number after all: no fuel bar
			}
			break;
		}
		HELD_FUEL.put(s, new Object[] {lore, found});
		return found;
	}

	/** "2,000" → 2000, "10" with "k" → 10000. */
	private static double amount(String number, String unit) {
		double v = Double.parseDouble(number.replace(",", ""));
		return unit.equalsIgnoreCase("k") ? v * 1e3 : unit.equalsIgnoreCase("m") ? v * 1e6 : v;
	}

	/** 2000 → "2k", 2500 → "2.5k", 950 → "950". */
	private static String compact(double v) {
		if (v >= 1e6) return trim(v / 1e6) + "M";
		if (v >= 1e3) return trim(v / 1e3) + "k";
		return Long.toString(Math.round(v));
	}

	private static String trim(double v) {
		String s = String.format(Locale.ROOT, "%.1f", v);
		return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
	}

	/** The last item card's texts {name cut to its room, count}, written anew only when its stack changes. */
	private static net.minecraft.world.item.ItemStack infoFor;
	private static Object infoLore;
	private static int infoCount;
	private static long infoAlso;
	private static String[] info;

	/**
	 * All of a bait you have (11.12.2026, asked for): since SkyBlock 0.27.2 it comes out of the Bait Sack (the Fishing Bag is gone), and the last hotbar slot shows one
	 * stack of it - 64. So: what the sack holds (as SkyGlass last read it, kept up to date by the "[Sacks]" lines) and the loose ones in your inventory. A sack never
	 * read: what Hypixel shows ({@code shown}).
	 */
	static long baitTotal(LocalPlayer p, String name, long shown) {
		Long sack = dev.skyglass.data.Sacks.stored().get(name);
		if (sack == null) return shown;
		long loose = 0;
		var inv = p.getInventory();
		for (int i = 0; i < 36; i++) {
			if (i == 8) continue; // the item Hypixel puts there to show the bait
			net.minecraft.world.item.ItemStack it = inv.getItem(i);
			if (!it.isEmpty() && name.equals(dev.skyglass.util.Rx.noCodes(it.getHoverName().getString()).strip())) loose += it.getCount();
		}
		return sack + loose;
	}

	/** A card with an item: its own icon (the active resource pack's), its name and how many you have. */
	/** {@code baitOf}: the player whose bait it is (the count is all of it, see {@link #baitTotal}); null for the arrows. */
	private static void itemCard(GuiGraphicsExtractor g, Font font, String id, int x, int y, net.minecraft.world.item.ItemStack s, LocalPlayer baitOf) {
		String[] t = itemInfo(font, s, baitOf);
		float cs = 1f, ns = 0.6f;
		dev.skyglass.hud.HudLayout.begin(g, id, x, y, SIDE_W, SIDE_H);
		try {
			// no card behind it (1.57.5, as asked): the icon in full size, the count beside it, the name small above the count
			g.item(s, x + SIDE_W - 17, y - 2);
			float cw = font.width(t[1]) * cs;
			g.pose().pushMatrix();
			g.pose().translate(x + SIDE_W - 20 - cw, y + 5);
			g.pose().scale(cs, cs);
			g.text(font, t[1], 0, 0, 0xFFF2F4F8, true);
			g.pose().popMatrix();
			if (!t[0].isEmpty()) {
				g.pose().pushMatrix();
				g.pose().translate(x + SIDE_W - 20 - font.width(t[0]) * ns, y - 2);
				g.pose().scale(ns, ns);
				g.text(font, t[0], 0, 0, 0xFFB8BEC9, true);
				g.pose().popMatrix();
			}
		} finally {
			dev.skyglass.hud.HudLayout.end(g);
		}
	}

	private static String[] itemInfo(Font font, net.minecraft.world.item.ItemStack s, LocalPlayer baitOf) {
		Object lore = s.get(net.minecraft.core.component.DataComponents.LORE);
		// the bait's count also changes with the sack and the inventory
		long also = (baitOf == null ? 0 : (long) dev.skyglass.data.Sacks.version() << 32 | baitOf.getInventory().getTimesChanged() & 0xFFFFFFFFL) * 31 + AmmoCount.version();
		if (s == infoFor && lore == infoLore && s.getCount() == infoCount && also == infoAlso && info != null) return info;
		String name = dev.skyglass.util.Rx.noCodes(s.getHoverName().getString()).strip();
		long n = s.getCount();
		for (String l : dev.skyglass.data.ItemUtil.lore(s)) {
			Matcher m = ACTIVE.matcher(l.strip());
			if (!m.find()) continue;
			name = m.group(1);
			try {
				n = Long.parseLong(m.group(2).replace(",", ""));
			} catch (NumberFormatException ignored) {
				// keeps the stack's own count
			}
			break;
		}
		// the bait straight from the sack (a cast or a catch does not always use one, 14.12.2026); the arrows counted down with every own
		// shot until Hypixel tells the number again (gui/AmmoCount)
		n = baitOf != null ? baitTotal(baitOf, name, n) : AmmoCount.arrows(name, n);
		String count = String.format(Locale.ROOT, "%,d", n);
		int room = Math.round((SIDE_W - 22) / 0.6f);
		infoFor = s;
		infoLore = lore;
		infoCount = s.getCount();
		infoAlso = also;
		info = new String[] {room > 14 ? Glass.ellipsize(font, name, room) : "", count};
		return info;
	}

	/** A bar's value, small and centred on it, light with a shadow so it reads on the fill and on the empty track. */
	private static void sideValue(GuiGraphicsExtractor g, Font font, String s, int x, int y, int w, int h, float sc) {
		Glass.textScaled(g, font, s, x + (w - font.width(s) * sc) / 2f, y + (h - 8 * sc) / 2f, sc, 0xFFF2F4F8);
	}

	/** The held weapon's charges from its lore {current, maximum}, or null; worked out once per stack and lore. */
	private static long[] heldCharges(LocalPlayer p) {
		net.minecraft.world.item.ItemStack s = p.getMainHandItem();
		if (s.isEmpty()) return null;
		Object lore = s.get(net.minecraft.core.component.DataComponents.LORE);
		Object[] cached = HELD_CHARGES.get(s);
		if (cached != null && cached[0] == lore) return (long[]) cached[1];
		long[] found = null;
		for (String l : dev.skyglass.data.ItemUtil.lore(s)) {
			Matcher m = LORE_CHARGES.matcher(l.strip());
			if (!m.find()) continue;
			try {
				found = new long[] {Long.parseLong(m.group(1).replace(",", "")), Long.parseLong(m.group(2).replace(",", ""))};
			} catch (NumberFormatException ignored) {
				// a number too long for a charge count: none
			}
			break;
		}
		HELD_CHARGES.put(s, new Object[] {lore, found});
		return found;
	}

	/**
	 * What else SkyBlock puts into its action bar - the charges of a Felthorn Reaper or another weapon, an ability's name and cost, a
	 * stack counter, ... (1.56.20): while the glass bars hide the action bar this rest is shown as one centred line above the bars, in its
	 * own colours, so nothing of it is lost. Only health, mana, defense, vitality and the skill XP (which have their bars) are left out.
	 * It fades out when the server stops sending it.
	 */
	private static void rest(GuiGraphicsExtractor g, Minecraft mc, int top, boolean skill) {
		Component r = rest;
		if (r == null) return;
		long age = System.currentTimeMillis() - restAt;
		if (age > REST_MS) return;
		float alpha = Math.max(0f, Math.min(1f, (REST_MS - age) / 400f));
		Font font = mc.font;
		int w = font.width(r);
		int y = skill ? top - 7 - 11 - 3 - 9 : top - 7 - 9;
		int a = Math.max(4, Math.round(255 * alpha));
		g.text(font, r, g.guiWidth() / 2 - w / 2, y, (a << 24) | 0xFFFFFF, true);
	}

	/** Builds the rest of an action bar: every part (parts are split by two or more spaces) that none of the bars shows. */
	private static void keepRest(String plain, int[] cols, List<int[]> shown) {
		net.minecraft.network.chat.MutableComponent out = Component.empty();
		boolean any = false;
		Matcher seg = SEGMENT.matcher(plain);
		while (seg.find()) {
			int s = seg.start(), e = seg.end();
			boolean known = false;
			for (int[] k : shown) {
				if (k[0] < e && k[1] > s) {
					known = true;
					break;
				}
			}
			if (known) continue;
			if (any) out.append("   ");
			any = true;
			int runStart = s;
			for (int k = s + 1; k <= e; k++) { // runs of one colour
				int prev = cols != null && k - 1 < cols.length ? cols[k - 1] : -1;
				int cur = k < e && cols != null && k < cols.length ? cols[k] : -1;
				if (k == e || cur != prev) {
					net.minecraft.network.chat.MutableComponent part = Component.literal(plain.substring(runStart, k));
					if (prev >= 0) part.withStyle(st -> st.withColor(prev));
					out.append(part);
					runStart = k;
				}
			}
		}
		rest = any ? out : null;
		restAt = System.currentTimeMillis();
	}

	/** The skill XP gain: a slim glass bar in its own style, centred above health and mana (narrower than they are), fading in and out. Returns whether it shows. */
	private static boolean skillBar(GuiGraphicsExtractor g, Minecraft mc, int top) {
		long now = System.currentTimeMillis();
		long age = now - skillAt;
		long since = now - skillStart;
		boolean demo = BoardReader.isDemo();
		String name = skillName;
		String gain = skillGain;
		float frac = skillFrac;
		if (skillAt == 0 || age > SKILL_SHOW_MS) {
			SKILL_GLIDE.reset();
			if (!demo) return false;
			name = "Mining"; // demo boards show the bar all the time
			gain = "3.5";
			frac = 0.5f + 0.4f * (float) Math.sin(now / 2700.0);
			age = 0;
			since = 10_000;
		}
		// fade in once when the xp starts, stay solid while it keeps coming, fade out only after 5 s without xp
		float alpha = Math.max(0f, Math.min(1f, Math.min(since / 220f, (SKILL_SHOW_MS - age) / 450f)));
		if (alpha <= 0.01f) return false;
		frac = SKILL_GLIDE.to(frac, 7f);
		Font font = mc.font;
		int rgb = skillColor(name);
		int w = 112;
		int h = 11;
		int x = g.guiWidth() / 2 - w / 2;
		int y = top - 7 - h;
		int r = h / 2;
		Glass.begin(); // the bar as one element, its words after it
		try {
			Glass.shadow(g, x, y, w, h, r, 2, Math.round(34 * alpha));
			Glass.round(g, x, y, w, h, r, Glass.mulAlpha(Glass.argb(0xD0, Glass.lerp(Theme.tint(), rgb, 0.16f)), alpha), Glass.mulAlpha(Glass.argb(0xE0, Glass.lerp(Theme.tint(), 0x000000, 0.35f)), alpha));
			int fw = Math.round((w - 2) * Math.max(0f, Math.min(1f, frac)));
			if (fw > 0) {
				fw = Math.max(fw, 5);
				Glass.round(g, x + 1, y + 1, fw, h - 2, r - 1, Glass.mulAlpha(Glass.argb(0xB8, Glass.lighten(rgb, 0.25f)), alpha), Glass.mulAlpha(Glass.argb(0xB8, rgb), alpha));
				Glass.round(g, x + 2, y + 2, Math.max(2, fw - 2), 3, 1, Glass.mulAlpha(0x55FFFFFF, alpha), Glass.mulAlpha(0x08FFFFFF, alpha));
			}
			Glass.outline(g, x, y, w, h, r, Glass.mulAlpha(Glass.argb(0xB0, Glass.lerp(0xFFFFFF, rgb, 0.5f)), alpha));
		} finally {
			Glass.end(g);
		}
		float sc = 0.78f;
		String left = name + " +" + gain;
		if (frac != pctFor) { // written anew only while the bar moves
			pctFor = frac;
			pctText = String.format(Locale.ROOT, "%.1f%%", frac * 100f);
		}
		String right = pctText;
		float ty = y + (h - 9 * sc) / 2f + 0.3f;
		int txt = Glass.mulAlpha(0xFFEEF2F8, alpha);
		Glass.textScaled(g, font, left, x + 7, ty, sc, txt);
		Glass.textScaled(g, font, right, x + w - 7 - font.width(right) * sc, ty, sc, txt);
		return true;
	}

	private static int skillColor(String name) {
		return switch (name.toLowerCase(Locale.ROOT)) {
			case "combat" -> 0xFF7A7A;
			case "mining" -> 0xFFB347;
			case "farming" -> 0xA8E063;
			case "foraging" -> 0x4CC38A;
			case "fishing" -> 0x4FC3F7;
			case "enchanting" -> 0xC77DFF;
			case "alchemy" -> 0xFF7EB6;
			case "taming" -> 0xFFD54F;
			case "carpentry" -> 0xD7A86E;
			case "runecrafting" -> 0xB39DDB;
			case "social" -> 0x80DEEA;
			default -> 0x4DD0E1;
		};
	}

	// the number of a bar: its scale and the height of its capsule
	private static final float NUM_SC = 0.85f;
	private static final int NUM_H = 11;

	/**
	 * The number of a bar (just the current value): a small dark glass capsule on the top edge of the bar (half above it, half over it) with plain light-grey text and a
	 * thin rim in the bar's colour. A capsule reads on every background, unlike text with an outline. This is its glass (into the bars'
	 * element); {@link #numberText} writes the number on it afterwards.
	 */
	private static void numberGlass(GuiGraphicsExtractor g, Font font, String s, int cx, int cy, int rgb) {
		int w = Math.round(font.width(s) * NUM_SC) + 9;
		int x = cx - w / 2;
		int y = cy - NUM_H / 2;
		if (Theme.classic()) return; // the number alone, in the bar's colour
		Glass.shadow(g, x, y, w, NUM_H, 3, 2, 0x38);
		Glass.round(g, x, y, w, NUM_H, 3, Glass.argb(0xE0, Glass.lerp(Theme.tint(), 0x000000, 0.1f)), Glass.argb(0xF0, Glass.lerp(Theme.tint(), 0x000000, 0.5f)));
		Glass.outline(g, x, y, w, NUM_H, 3, Glass.argb(0x80, Glass.lighten(rgb, 0.2f)));
	}

	/** The number on its capsule (see {@link #numberGlass}). */
	private static void numberText(GuiGraphicsExtractor g, Font font, String s, int cx, int cy, int rgb) {
		if (Theme.classic()) {
			g.text(font, s, cx - font.width(s) / 2, cy - 5, 0xFF000000 | Theme.vivid(rgb), true);
			return;
		}
		int w = Math.round(font.width(s) * NUM_SC) + 9;
		int x = cx - w / 2;
		int y = cy - NUM_H / 2;
		Glass.textScaled(g, font, s, x + (w - font.width(s) * NUM_SC) / 2f, y + (NUM_H - 9 * NUM_SC) / 2f + 0.3f, NUM_SC, 0xFFDDE2EA);
	}

	private static long skySeenAt = -1L;

	private static WeakReference<Object> manaLevel = new WeakReference<>(null);

	private static void checkLevel(Object level) {
		if (manaLevel.get() != level) {
			manaLevel = new WeakReference<>(level);
			skySeenAt = -1L;
			manaMax = -1L;
			mana = -1L;
			hpAt = 0L;
			manaAt = 0L;
			// 20.12.2026: the health's max stays over a change of server (it is the same player); the next action bar corrects it
			GLIDE[1].reset();
		}
	}

	static boolean skyVisible(boolean detected, long now, long lastSeen) {
		return detected || lastSeen >= 0L && now - lastSeen <= 10000L;
	}

	static String manaLabel(long current, long age) {
		if (current < 0L) {
			return "–";
		} else {
			String value = MANA_TEXT.of(current, true);
			return age > 20000L ? "~" + value : value;
		}
	}
}
