package dev.skyglass.data;

import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

/**
 * Enchantments in item tooltips coloured by their level: the highest level shimmers in rainbow colours (or pink), every lower level is
 * gold (5.2, the owner's wish); ultimate enchantments are pink and bold. Works on Hypixel's enchantment lines - one enchantment per line
 * or a comma list - and leaves every other line alone. Levels and limits: {@link Enchants}.
 * <p>
 * 5.2: an enchantment you cannot use yet (your Enchanting level is too low - Hypixel writes it gray and says so in red under the
 * list) gets the same colour as any other. Before, one such enchantment at the start of a line left the whole line untouched,
 * so an account with a low Enchanting level saw a gray list.
 * <p>
 * Hide descriptions: when an item lists one enchantment per line, Hypixel puts each one's description (gray lines) under it; those lines
 * are dropped, so the enchantments stand together like a list.
 */
public final class EnchantColors {
	private EnchantColors() {
	}

	// The server appends counts such as "254,130" or "1.4M" to stacking enchantments.
	private static final Pattern SEPARATOR = Pattern.compile(",(?![0-9])");
	private static final Pattern TOKEN = Pattern.compile("^(.+?) +([IVXLCDM]{1,6}|\\d{1,2})(?: +((?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?[kKmMbB]?))?$");
	static final int BLUE = 0x5555FF;
	static final int PINK = 0xFF55FF;
	static final int GOLD = 0xFFAA00;
	static final int GRAY = 0xAAAAAA;

	public static void init() {
		ItemTooltipCallback.EVENT.register((stack, ctx, flag, lines) -> {
			GlassConfig cfg = GlassConfig.get();
			if (PriceTooltip.untouched()) return;
			// 5.2: Hypixel gives its tools a real enchantment (Efficiency, for the speed of breaking) and does not hide it, so the game
			// wrote it once more above the item's own list - only on SkyBlock items, where the lore lists every enchantment already
			if (!SbKey.idOf(stack).isEmpty()) dropGameLines(lines);
			if (dev.skyglass.tooltip.TipCards.on()) return; // SkyGlass's card lists them in its own order and colours
			if (!(cfg.enchantColors || cfg.enchantHideDesc) || !Enchants.loaded()) return;
			try {
				apply(lines, cfg.enchantColors, cfg.enchantHideDesc, isAxe(stack));
				if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("tip.data.EnchantColors");
			} catch (RuntimeException dbgEx) {
				dev.skyglass.debug.DebugLog.error("data.EnchantColors:39", dbgEx);
				// a strange line must never break the tooltip
			}
		});
	}

	/** Takes out the game's own enchantment lines ("Efficiency V" made from the item's enchantments, not from its lore). */
	static void dropGameLines(List<Component> lines) {
		for (int i = lines.size() - 1; i >= 1; i--) if (gameLine(lines.get(i))) lines.remove(i);
	}

	/** A line the game wrote for an enchantment: its text is the translated name of one ("enchantment.minecraft.efficiency"). */
	static boolean gameLine(Component line) {
		if (enchantKey(line)) return true;
		List<Component> sib = line.getSiblings();
		return line.getContents() == net.minecraft.network.chat.contents.PlainTextContents.EMPTY && !sib.isEmpty() && enchantKey(sib.get(0));
	}

	private static boolean enchantKey(Component c) {
		return c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t && t.getKey().startsWith("enchantment.")
				&& !t.getKey().startsWith("enchantment.level.");
	}

	public static void apply(List<Component> lines) {
		apply(lines, true, GlassConfig.get().enchantHideDesc);
	}

	public static void apply(List<Component> lines, boolean colors, boolean hideDesc) {
		apply(lines, colors, hideDesc, false);
	}

	/**
	 * An axe (1.59.29): Efficiency stops at V there - Silex, which takes it higher, cannot be put on an axe - so V is the highest level
	 * and gets the rainbow like every other maxed enchantment. Told by the item itself or by the tooltip's last line ("LEGENDARY AXE").
	 */
	private static final Pattern AXE_LINE = Pattern.compile("\\b(?:COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL)\\b.*\\b(?:AXE|SHOVEL|SPADE)\\b");

	public static boolean isAxe(net.minecraft.world.item.ItemStack stack) {
		if (stack == null || stack.isEmpty()) return false;
		// 3.2 (asked for): the same on a shovel - Diana's spades too: Efficiency V is the most a shovel takes
		if (stack.is(net.minecraft.tags.ItemTags.AXES) || stack.is(net.minecraft.tags.ItemTags.SHOVELS)) return true;
		String id = SbKey.idOf(stack);
		return id.equals("AXE") || id.endsWith("_AXE") || id.startsWith("AXE_") || id.contains("_AXE_") || id.contains("SHOVEL") || id.endsWith("_SPADE");
	}

	private static boolean axeLine(List<Component> lines) {
		for (int i = lines.size() - 1; i >= Math.max(1, lines.size() - 4); i--) { // the rarity line stands at the very end
			if (AXE_LINE.matcher(lines.get(i).getString()).find()) return true;
		}
		return false;
	}

	public static void apply(List<Component> lines, boolean colors, boolean hideDesc, boolean axe) {
		axe = axe || axeLine(lines);
		// 0 = other line, 1 = a line with exactly one enchantment, 2 = a list of enchantments
		int[] kind = new int[lines.size()];
		for (int i = 1; i < lines.size(); i++) {
			Recolored r = parse(lines.get(i), axe);
			if (r == null) continue;
			kind[i] = r.count() == 1 ? 1 : 2;
			if (colors) lines.set(i, r.line());
		}
		if (!hideDesc) return;
		List<Component> out = new ArrayList<>(lines.size());
		for (int i = 0; i < lines.size(); i++) {
			out.add(lines.get(i));
			if (kind[i] != 1) continue;
			int j = i + 1;
			// the description under it - every line up to the next enchantment or the empty line, whatever its colour ("+12 Foraging
			// Fortune.", a stacking enchantment's "1M logs to tier up!", "Woodland mobs by 30%."); the progress SkyGlass adds at the
			// bottom of the tooltip stays
			while (j < lines.size() && kind[j] == 0 && isDescriptionLine(lines.get(j))) j++;
			if (j > i + 1 && j + 1 < lines.size() && lines.get(j).getString().isBlank() && kind[j + 1] != 0) j++; // the gap to the next one
			i = j - 1;
		}
		if (out.size() != lines.size()) {
			lines.clear();
			lines.addAll(out);
		}
	}

	/**
	 * A line of an enchantment's description: not empty, and not the start of the next part of the tooltip (an ability, a set bonus, the
	 * rarity line) - Hypixel puts an empty line before those, this is only the guard for when it does not.
	 */
	static boolean isDescriptionLine(Component line) {
		return describes(line.getString());
	}

	public static boolean describes(String text) {
		String s = text.strip();
		if (s.isEmpty()) return false;
		if (s.startsWith("Ability:") || s.startsWith("Full Set Bonus") || s.startsWith("Piece Bonus") || s.contains("RIGHT CLICK") || s.contains("LEFT CLICK")) return false;
		return !s.matches("^(?:a )?(?:VERY SPECIAL|UNCOMMON|COMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL|ULTIMATE|ADMIN)\\b.*");
	}

	private record Tok(String text, Enchants.Ench ench, int level, String counter) {
	}

	/** A line of enchantments: coloured, and how many enchantments are on it. */
	record Recolored(Component line, int count) {
	}

	/** The line with coloured enchantments, or null when it is not a line of enchantments. */
	static Component recolor(Component line) {
		Recolored r = parse(line);
		return r == null ? null : r.line();
	}

	static Recolored parse(Component line) {
		return parse(line, false);
	}

	static Recolored parse(Component line, boolean axe) {
		GlassConfig cfg = GlassConfig.get();
		return parse(line, axe, cfg.enchantNumbers, cfg.enchantChroma);
	}

	/** The colour of each letter of the line as Hypixel sent it (-1: none). */
	static int[] colours(Component line, int length) {
		int[] out = new int[length];
		int[] at = {0};
		line.visit((style, text) -> {
			TextColor tc = style.getColor();
			int c = tc == null ? -1 : tc.getValue();
			for (int i = 0; i < text.length() && at[0] < length; i++) out[at[0]++] = c;
			return Optional.empty();
		}, Style.EMPTY);
		return out;
	}

	/** {@code numbers}: levels as digits; {@code chroma}: the highest level flows through the colours. */
	static Recolored parse(Component line, boolean axe, boolean numbers, boolean chroma) {
		String plain = line.getString();
		if (plain.isBlank() || plain.length() > 220) return null;
		int first = firstColor(line);
		// Hypixel writes enchantments blue (ultimate ones pink) - and gray the ones your Enchanting level is too low for
		if (first != BLUE && first != PINK && first != GRAY) return null;
		String body = plain.strip();
		String lead = plain.substring(0, plain.indexOf(body.charAt(0)));
		boolean comma = body.endsWith(",");
		if (comma) body = body.substring(0, body.length() - 1);
		List<Tok> toks = new ArrayList<>();
		for (String part : SEPARATOR.split(body, -1)) {
			String name = part.strip();
			Matcher m = TOKEN.matcher(name);
			if (!m.matches()) return null;
			Enchants.Ench e = Enchants.byName(m.group(1));
			int lvl = level(m.group(2));
			if (e == null || lvl <= 0) return null;
			String counter = m.group(3);
			if (counter != null && e.kind() != Enchants.Kind.STACKING) return null;
			String text = (e.kind() == Enchants.Kind.STACKING ? e.name() : m.group(1)) + " " + (numbers ? Integer.toString(lvl) : m.group(2));
			toks.add(new Tok(text, e, lvl, counter));
		}
		if (toks.isEmpty()) return null;
		MutableComponent out = Component.literal(lead);
		int at = 0;
		for (int k = 0; k < toks.size(); k++) {
			Tok t = toks.get(k);
			String punctuation = k < toks.size() - 1 || comma ? "," : "";
			String text = t.text() + (t.counter() == null ? punctuation : "");
			int tier = tier(t.ench(), t.level());
			if (axe && t.level() >= 5 && "efficiency".equalsIgnoreCase(t.ench().name())) tier = 3; // on an axe V is the highest there is
			if (t.ench().kind() == Enchants.Kind.ULTIMATE) out.append(Component.literal(text).withStyle(Style.EMPTY.withColor(PINK).withBold(true).withItalic(false)));
			else if (tier == 3 && chroma) out.append(rainbow(text, at));
			else out.append(Component.literal(text).withStyle(Style.EMPTY.withColor(color(tier)).withItalic(false)));
			if (t.counter() != null) {
				String progress = " · " + t.counter() + punctuation;
				out.append(Component.literal(progress).withStyle(Style.EMPTY.withColor(0x929BAD).withBold(false).withItalic(false)));
				at += progress.length();
			}
			if (k < toks.size() - 1) out.append(Component.literal(" "));
			at += text.length() + 1;
		}
		return new Recolored(out, toks.size());
	}

	/** 3 = highest level, 2 = above good, 1 = good, 0 = below. */
	public static int tier(Enchants.Ench e, int level) {
		if (level >= e.max()) return 3;
		if (level > e.good()) return 2;
		if (level == e.good()) return 1;
		return 0;
	}

	/** 5.2 (the owner's wish): the highest level pink, every lower one gold. */
	static int color(int tier) {
		return tier == 3 ? PINK : GOLD;
	}

	/** Each letter a little further along the colour wheel, the whole word flowing over time. */
	static MutableComponent rainbow(String text, int start) {
		MutableComponent c = Component.empty();
		float base = (System.currentTimeMillis() % 3000L) / 3000f;
		for (int i = 0; i < text.length(); i++) {
			float hue = base - (start + i) * 0.045f;
			hue -= (float) Math.floor(hue);
			c.append(Component.literal(String.valueOf(text.charAt(i))).withStyle(Style.EMPTY.withColor(hsv(hue, 0.5f, 1f)).withItalic(false)));
		}
		return c;
	}

	public static int hsv(float h, float s, float v) {
		float r, g, b;
		float hh = h * 6f;
		int sector = (int) hh % 6;
		float f = hh - (int) hh;
		float p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
		switch (sector) {
			case 0 -> { r = v; g = t; b = p; }
			case 1 -> { r = q; g = v; b = p; }
			case 2 -> { r = p; g = v; b = t; }
			case 3 -> { r = p; g = q; b = v; }
			case 4 -> { r = t; g = p; b = v; }
			default -> { r = v; g = p; b = q; }
		}
		return (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
	}

	/** The colour of the first visible piece of the line, -1 for none. */
	static int firstColor(Component line) {
		int[] out = {-1};
		line.visit((style, text) -> {
			if (text.isBlank()) return Optional.empty();
			TextColor tc = style.getColor();
			out[0] = tc == null ? -1 : tc.getValue();
			return Optional.of(Boolean.TRUE);
		}, Style.EMPTY);
		return out[0];
	}

	/** "VII" -> 7, "12" -> 12. */
	public static int level(String s) {
		if (Character.isDigit(s.charAt(0))) return Integer.parseInt(s);
		int total = 0, prev = 0;
		for (int i = s.length() - 1; i >= 0; i--) {
			int v = switch (s.charAt(i)) {
				case 'I' -> 1;
				case 'V' -> 5;
				case 'X' -> 10;
				case 'L' -> 50;
				case 'C' -> 100;
				case 'D' -> 500;
				case 'M' -> 1000;
				default -> 0;
			};
			if (v < prev) total -= v;
			else {
				total += v;
				prev = v;
			}
		}
		return total;
	}

	public static String roman(int n) {
		String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
		return n >= 0 && n < r.length ? r[n] : String.valueOf(n);
	}
}
