package dev.skyglass.tooltip;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.EnchantColors;
import dev.skyglass.data.Prices;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Letters;
import dev.skyglass.gui.QuadBatch;
import dev.skyglass.gui.Theme;
import dev.skyglass.mining.GemColors;
import dev.skyglass.ui.Lux;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/**
 * SkyGlass's own tooltip (25.12.2026, asked for: well laid out, simple, modern): one component in place of all of Minecraft's lines, so the game's placing,
 * its box and every mod that scrolls tooltips work as before. Laid out once - from then on it only draws: all shapes as one element that only moves with the
 * mouse, all symbols as one, then the letters. It reads like Hypixel's own (26.12.2026, asked for: more colour, but clearer and closer to the usual one):
 * everything stands at the left, a value right behind its name, and what a line is about gives it its colour - Strength is red, its number a lighter red.
 * Light is only there where something counts ({@link Lux}): behind the item, and around the highest level of an enchantment. In Classic (and with "Item
 * tooltips in the theme" off) the box and the letters stay Minecraft's, only the order is SkyGlass's.
 */
final class TipCard implements ClientTooltipComponent {
	/** Air between Minecraft's box and the card's content. */
	private static final int PAD_X = 3, PAD_Y = 2;
	private static final int SOCKET = 15;
	/** Text of an item is wrapped at this width unless something else needs more: a name with its value may take the second, nothing takes more than the third. */
	private static final int TEXT = 186, BESIDE = 230, WIDEST = 288, WIDEST_LINE = 340;

	/** {@code field}: stands on a filled field, never with a shadow. */
	private record Letter(FormattedCharSequence text, float x, float y, float size, int argb, boolean field) {
	}

	private record Mark(int sign, float x, float y, float size, int argb) {
	}

	private interface Form {
		void draw(GuiGraphicsExtractor g, float x, float y);
	}

	private final Font font;
	private final ItemStack stack;
	/** From one row of the table to the next, from one line of text to the next, and an empty line: less of each in a card that would not fit the screen. */
	private final int row, line, gap;
	/** The sizes of small text: notes, the side of a value, keys, and a table of three columns. */
	private final float note, small, tiny, third;
	private Grid grid;
	private final boolean plain = TipCards.plain(), numbers, chroma, levels, from;
	/** The field the item lies on, and how much bigger than in a slot it is: by whole pixels of the screen, so it stays sharp. */
	private final int side = plain ? 20 : 28;
	private final float zoom = plain ? 1 : zoom();
	private final List<Letter> letters = new ArrayList<>();
	private final List<Mark> marks = new ArrayList<>();
	/** What stands still - drawn once, then moved - and what flows. */
	private final List<Form> forms = new ArrayList<>(), flowing = new ArrayList<>();
	private QuadBatch.Mesh still;
	private final int inner, height;
	private final boolean tile;
	/** The only component of its tooltip: Minecraft takes two pixels off such a one. */
	boolean alone = true;

	TipCard(Font font, TipReader.Read read, ItemStack stack, boolean tight) {
		GlassConfig cfg = GlassConfig.get();
		this.font = font;
		this.stack = stack;
		row = tight ? 10 : 11;
		line = tight ? 9 : 10;
		gap = tight ? 3 : 5;
		note = size(0.85f);
		small = size(0.8f);
		tiny = size(0.7f);
		third = size(0.9f);
		levels = cfg.enchantColors;
		numbers = levels && cfg.enchantNumbers;
		chroma = levels && cfg.enchantChroma;
		from = cfg.tipStatParts;
		int was = letters();
		try {
			tile = read.item() && stack != null && !stack.isEmpty();
			columns(read.parts());
			float w = 0, flow = 0;
			for (Part p : read.parts()) {
				if (p instanceof Part.Text t && t.flow()) flow = Math.max(flow, width(seq(t.line()), 1));
				else w = Math.max(w, need(p, read.item()));
			}
			inner = flow > w ? wrapped(read.parts(), Math.max(w, Math.min(flow, TEXT)), flow) : (int) Math.ceil(Math.min(w, read.item() ? WIDEST : WIDEST_LINE));
			height = Math.round(lay(read.parts(), read.item()));
		} finally {
			Letters.end(was);
		}
	}

	/** How wide the text runs: a little wider where that saves a line ("... for" / "20s."). */
	private int wrapped(List<Part> parts, float w, float flow) {
		int best = (int) Math.ceil(Math.min(w, WIDEST)), least = Integer.MAX_VALUE;
		for (int i = 0, at = best; i < 4 && at <= WIDEST; i++, at += 10) {
			int n = 0;
			for (Part p : parts) if (p instanceof Part.Text t && t.flow()) n += font.split(t.line().component(this::look), at + 1).size();
			if (n < least) {
				least = n;
				best = at;
			}
			if (at >= flow) break;
		}
		return best;
	}

	/** The game's letters are pixels: each of theirs has to cover whole pixels of the screen, or they look uneven - two at least, to stay readable. */
	private float size(float wanted) {
		return plain || !GlassConfig.get().ownLetters ? Math.min(1, Math.max(2, Math.round(wanted / Glass.hp())) * Glass.hp()) : wanted;
	}

	private static float zoom() {
		int gui = Math.max(1, Math.round(1 / Glass.hp()));
		return Math.max(1, (float) Math.floor(1.5f * gui) / gui);
	}

	/** How far smaller text goes down to stand on the line of the text beside it. */
	private static float drop(float size) {
		return (1 - size) * 5;
	}

	/** From one line of small text to the next. */
	private int notes() {
		return note < 1 ? line - 1 : line;
	}

	private int letters() {
		return plain ? Letters.beginGame() : Letters.begin();
	}

	// ------------------------------------------------------------------------------------------------ what Minecraft asks for

	@Override
	public int getWidth(Font font) {
		return inner + 2 * PAD_X;
	}

	@Override
	public int getHeight(Font font) {
		return height + 2 * PAD_Y + (alone ? 2 : 0);
	}

	@Override
	public void extractText(GuiGraphicsExtractor g, Font font, int x, int y) {
		int was = letters();
		x += PAD_X;
		y += PAD_Y;
		try {
			if (still == null && !forms.isEmpty()) still = Glass.mesh(() -> {
				for (Form f : forms) f.draw(g, 0, 0);
			});
			Glass.begin();
			try {
				Glass.stamp(g, still, x, y);
				for (Form f : flowing) f.draw(g, x, y);
			} finally {
				Glass.end(g);
			}
			Signs.begin();
			for (Mark m : marks) Signs.draw(m.sign, x + m.x, y + m.y, m.size, m.argb);
			Signs.end(g);
			boolean shadow = plain || Theme.textShadow();
			for (Letter l : letters) {
				if (l.size == 1 && l.x == Math.rint(l.x) && l.y == Math.rint(l.y) && !l.field) {
					g.text(font, l.text, x + (int) l.x, y + (int) l.y, l.argb, shadow);
					continue;
				}
				g.pose().pushMatrix();
				g.pose().translate(x + l.x, y + l.y);
				g.pose().scale(l.size, l.size);
				g.text(font, l.text, 0, 0, l.argb, shadow && !l.field);
				g.pose().popMatrix();
			}
		} catch (RuntimeException | LinkageError e) {
			Glass.abort();
			TipCards.fail(e);
		} finally {
			Letters.end(was);
		}
	}

	@Override
	public void extractImage(Font font, int x, int y, int w, int h, GuiGraphicsExtractor g) {
		if (!tile) return;
		float in = (side - 16 * zoom) / 2;
		g.pose().pushMatrix();
		g.pose().translate(x + PAD_X + in, y + PAD_Y + in);
		g.pose().scale(zoom, zoom);
		g.item(stack, 0, 0);
		g.pose().popMatrix();
	}

	// ------------------------------------------------------------------------------------------------ colours

	/** Hypixel's sixteen colours as they go together on dark glass: the dark ones light enough to read, the loud ones a little calmer. */
	private static int soft(int rgb) {
		return switch (rgb) {
			case 0xFFFFFF -> 0xF4F6FA;
			case 0xAAAAAA -> 0xB3BBCA;
			case 0x555555 -> 0x7D8494;
			case 0x000000 -> 0x5A6070;
			case 0xFFAA00 -> 0xFFBC4A;
			case 0xFFFF55 -> 0xFFE372;
			case 0x55FF55 -> 0x74E592;
			case 0x00AA00 -> 0x4FC56E;
			case 0x55FFFF -> 0x6FDDF7;
			case 0x00AAAA -> 0x45C4C9;
			case 0x5555FF -> 0x8098FF;
			case 0x0000AA -> 0x6F86F5;
			case 0xFF5555 -> 0xFF7367;
			case 0xAA0000 -> 0xEC5F55;
			case 0xFF55FF -> 0xF58BEA;
			case 0xAA00AA -> 0xC583F7;
			default -> dev.skyglass.ui.Bands.readable(rgb);
		};
	}

	private int tone(int rgb) {
		return 0xFF000000 | (plain ? rgb : soft(rgb));
	}

	/** Own colours in Glassy, the game's nearest in Classic. */
	private int ink(int glassy, int classic) {
		return 0xFF000000 | (plain ? classic : glassy);
	}

	private Style look(Style s) {
		if (plain) return s;
		TextColor c = s.getColor();
		return (c == null ? s : s.withColor(soft(c.getValue()))).withBold(false).withItalic(false);
	}

	private FormattedCharSequence seq(TipLine line) {
		return line.component(this::look).getVisualOrderText();
	}

	/** The line in one colour, whatever it was. */
	private FormattedCharSequence seq(TipLine line, int argb) {
		return line.component(s -> look(s).withColor(argb & 0xFFFFFF)).getVisualOrderText();
	}

	private static FormattedCharSequence seq(String s) {
		return Component.literal(s).getVisualOrderText();
	}

	// ------------------------------------------------------------------------------------------------ measuring

	private float width(FormattedCharSequence s, float size) {
		return font.width(s) * size;
	}

	private float width(String s, float size) {
		return font.width(s) * size;
	}

	/** The columns of where a stat comes from ({@link #column}): one per colour, so potato books stand under potato books. */
	private final List<Integer> fromRgb = new ArrayList<>();
	private final List<Float> fromW = new ArrayList<>();
	/** The widest name and value of a stat; the same of what an item's worth is made of. */
	private float nameW, valueW, shareW, coinsW, percentW;
	/** Where the values of pairs that follow each other stand: right behind the longest of their names. */
	private final Map<Part, Float> behind = new IdentityHashMap<>();
	/** How much bigger than its name what an item is worth is written. */
	private static final float WORTH = 1.15f;

	private static boolean worth(Part.Pair p) {
		return p.name().text.equals("Est. value");
	}

	private float value(Part.Pair p) {
		return width(seq(p.value()), worth(p) && !plain ? WORTH : 1);
	}

	private void columns(List<Part> parts) {
		for (int i = 0; i < parts.size(); i++) {
			Part p = parts.get(i);
			if (p instanceof Part.Pair && !behind.containsKey(p)) {
				float w = 0;
				int to = i;
				for (; to < parts.size() && parts.get(to) instanceof Part.Pair q; to++) w = Math.max(w, (worth(q) ? 11 : 0) + width(q.name().text, 1));
				for (int k = i; k < to; k++) behind.put(parts.get(k), w > 0 ? w + 9 : 0);
			}
			if (p instanceof Part.Share x) {
				shareW = Math.max(shareW, width(x.name(), note));
				coinsW = Math.max(coinsW, width(x.coins(), note));
				percentW = Math.max(percentW, width(x.percent(), small));
			}
			if (!(p instanceof Part.Stat s)) continue;
			nameW = Math.max(nameW, width(s.name(), 1));
			valueW = Math.max(valueW, width(s.value().text, 1));
			if (!from) continue;
			int last = -1;
			for (int k = 0; k < s.from().size(); k++) {
				int key = column(s.from(), k), c = fromRgb.indexOf(key);
				if (c < 0) {
					c = last + 1;
					fromRgb.add(c, key);
					fromW.add(c, 0f);
				}
				fromW.set(c, Math.max(fromW.get(c), width(s.from().get(k).text, small)));
				last = c;
			}
		}
	}

	/** The column of a bonus: its colour - and which one of that colour it is, so two of one stat never stand on each other. */
	private static int column(List<TipLine> from, int i) {
		int rgb = from.get(i).color(), n = 0;
		for (int k = 0; k < i; k++) if (from.get(k).color() == rgb) n++;
		return rgb & 0x1FFFFFF | n << 25;
	}

	private float columnsW() {
		float w = 0;
		for (float f : fromW) w += f + 5;
		return w;
	}

	private String level(int level) {
		return numbers ? Integer.toString(level) : EnchantColors.roman(level);
	}

	private float need(Part part, boolean item) {
		return switch (part) {
			case Part.Head h -> {
				float left = tile ? side + (plain ? 5 : 7) : 0, name = width(seq(h.name()), 1), w = left + (plain ? name : Math.max(name, Math.min(name * 1.2f, 150))) + (h.level() == null ? 0 : width(h.level(), small) + 14);
				float kind = left + (h.stars().length > 0 ? h.stars().length * 7 + (plain ? 3 : 5) : 0) + (h.kind() == null ? 0 : width(plain ? h.kind() : h.kind().toUpperCase(Locale.ROOT), small) + 3) + (h.raised() ? 9 : 0);
				for (TipLine u : h.under()) kind = Math.max(kind, left + width(u.text, small));
				yield Math.max(w, kind);
			}
			case Part.Stat s -> 12 + nameW + 8 + valueW + (from ? columnsW() : 0);
			case Part.Sockets s -> s.all().size() * (SOCKET + 3) - 3 + 2 * (beside(s) + 14); // in the middle, so there is as much room at the left
			case Part.Enchants e -> {
				float w = 0;
				boolean about = false;
				List<Part.Ench> rest = new ArrayList<>();
				for (Part.Ench x : e.all()) {
					float one = width(x.name(), 1) + 6 + pill(x, 1);
					if (x.ultimate()) w = Math.max(w, 11 + one);
					else if (x.stacking()) w = Math.max(w, 11 + one + 7 + width(count(x), small));
					else rest.add(x);
					about |= !x.about().isEmpty();
					for (TipLine a : x.about()) w = Math.max(w, Math.min(TEXT, width(seq(a), note)));
				}
				grid = grid(rest, about);
				yield Math.max(w, grid.w());
			}
			case Part.Title t -> 11 + width(seq(t.name()), 1) + (t.key() == null ? 0 : 7 + width(t.key(), small)) + (t.what() == null ? 0 : 7 + width(t.what(), small)) + (t.of() > 0 ? 6 + t.of() * 6 : 0);
			case Part.Costs c -> {
				float w = 0;
				for (Part.Pair p : c.all()) w += 20 + width(p.value().text + " " + costName(p), note);
				yield w;
			}
			case Part.Pair p -> {
				float w = behind.get(p) + value(p);
				yield w <= BESIDE ? w : TEXT; // else its value stands under its name
			}
			case Part.Share x -> 11 + shareW + 9 + coinsW + 7 + percentW;
			case Part.Bar b -> Math.max(item ? 120 : 110, width(seq(b.name()), 1) + (b.value().isEmpty() ? 0 : 8 + width(b.value(), 1)) + (b.numbers().isEmpty() ? 0 : 8 + width(b.numbers(), small)));
			case Part.Text t -> width(seq(t.line()), 1);
			case Part.Small s -> Math.min(TEXT, 10 + width(s.line().text, note));
			case Part.Action a -> Math.min(TEXT, 10 + width(a.line().text, note));
			case Part.Gap g -> 0;
		};
	}

	/** The table of the enchantments that are neither ultimate nor stacking: read down, then to the right. */
	private record Grid(List<Part.Ench> all, int rows, float size, float[] cols, float gutter) {
		float w() {
			float w = gutter * Math.max(0, cols.length - 1);
			for (float c : cols) w += c;
			return w;
		}
	}

	private Grid grid(List<Part.Ench> all, boolean about) {
		if (about || all.size() < 2) return grid(all, 1, 1, 0);
		Grid two = grid(all, 2, 1, 14);
		if (all.size() < 9) return two;
		Grid three = grid(all, 3, third, 10);
		return three.w() <= WIDEST ? three : two;
	}

	private Grid grid(List<Part.Ench> all, int cols, float size, float gutter) {
		int rows = (all.size() + cols - 1) / cols;
		float[] w = new float[Math.min(cols, Math.max(1, all.size()))];
		for (int i = 0; i < all.size(); i++) w[i / rows] = Math.max(w[i / rows], width(all.get(i).name(), size) + 5 + pill(all.get(i), size));
		return new Grid(all, rows, size, w, gutter);
	}

	private float pill(Part.Ench e, float size) {
		return Math.max(11, width(level(e.level()), size(note * size)) + 6);
	}

	/** "2.94M XP", "812k / 1M blocks". */
	private static String count(Part.Ench e) {
		if (e.count() < 0) return "";
		return Prices.fmt(e.count()) + (e.next() > 0 ? " / " + Prices.fmt(e.next()) : "") + " " + e.unit();
	}

	private static String costName(Part.Pair p) {
		String s = p.name().text;
		return s.equals("Cooldown") ? "cooldown" : s.equals("Cost") ? "" : s.replace(" Cost", "").toLowerCase(java.util.Locale.ROOT);
	}

	// ------------------------------------------------------------------------------------------------ laying out

	private void text(FormattedCharSequence s, float x, float y, float size, int argb) {
		letters.add(new Letter(s, x, y, size, argb, false));
	}

	/** Right-aligned at {@code right}; returns where it starts. */
	private float right(FormattedCharSequence s, float right, float y, float size, int argb) {
		float x = right - width(s, size);
		text(s, x, y, size, argb);
		return x;
	}

	private void mark(int sign, float x, float y, float size, int rgb) {
		marks.add(new Mark(sign, x, y, size, 0xFF000000 | rgb));
	}

	private void hairline(float y) {
		int c = plain ? 0x30FFFFFF : Ui.SEPARATOR;
		float h = Ui.hair();
		forms.add((g, ox, oy) -> Glass.shape(g, ox, oy + y, inner, h, 0, (px, py) -> c));
	}

	/** The line under the head: in the colours of the item, running out. */
	private void rule(float y, int rarity) {
		forms.add((g, ox, oy) -> Lux.rule(g, ox, oy + y, inner, rarity < 0 ? Ui.accent() : rarity, 0.5f));
	}

	private float lay(List<Part> parts, boolean item) {
		float y = 0;
		for (int i = 0; i < parts.size(); i++) {
			Part p = parts.get(i);
			y = switch (p) {
				case Part.Head h -> {
					float to = head(h);
					if (i + 1 >= parts.size()) yield to;
					if (parts.get(i + 1) instanceof Part.Sockets) yield to + 4; // they bring that line
					if (plain) hairline(to + 4);
					else rule(to + 4, h.rarity());
					yield to + 9;
				}
				case Part.Stat s -> stat(s, y);
				case Part.Sockets s -> sockets(s, y, parts.getFirst() instanceof Part.Head h ? h.rarity() : -1);
				case Part.Enchants e -> enchants(e, y);
				case Part.Title t -> title(t, y);
				case Part.Costs c -> costs(c, y);
				case Part.Pair q -> pair(q, y);
				case Part.Share x -> share(x, y);
				case Part.Bar b -> bar(b, y);
				case Part.Text t -> paragraph(t.line(), 0, y, 1, line);
				case Part.Small s -> small(s, y);
				case Part.Action a -> action(a, y);
				case Part.Gap g -> {
					if (g.rule()) hairline(y + gap / 2f);
					yield y + (g.rule() ? gap + 2 : gap);
				}
			};
		}
		return y - (parts.getLast() instanceof Part.Head ? 0 : 1);
	}

	private float paragraph(TipLine line, float x, float y, float size, float pitch) {
		for (FormattedCharSequence s : font.split(line.component(this::look), Math.max(20, (int) ((inner - x) / size) + 1))) {
			text(s, x, y, size, 0xFFFFFFFF);
			y += pitch;
		}
		return y;
	}

	private float head(Part.Head h) {
		if (!plain) return shining(h);
		float x = tile ? side + 5 : 0;
		boolean second = h.kind() != null || h.stars().length > 0;
		float y = tile && !second && h.under().isEmpty() ? 6 : 1;
		float room = inner - x;
		if (h.level() != null) {
			float w = width(h.level(), small) + 8;
			text(seq(h.level()), inner - w + 4, 2, small, 0xFFAAAAAA);
			room -= w + 6;
		}
		FormattedCharSequence name = seq(h.name());
		float size = Math.max(0.6f, Math.min(1, room / Math.max(1, width(name, 1))));
		text(name, x, y + (1 - size) * 4, size, 0xFFFFFFFF);
		y += 11;
		if (second) {
			float at = x;
			for (int star : h.stars()) {
				mark(Signs.STAR, at, y - 0.5f, 7, tone(star));
				at += 7;
			}
			if (at > x) at += 3;
			if (h.kind() != null) {
				text(seq(h.kind()), at, y, small, 0xFF000000 | (h.rarity() < 0 ? 0xAAAAAA : h.rarity()));
				at += width(h.kind(), small) + 2;
			}
			if (h.raised()) mark(Signs.UP, at, y - 0.5f, 7, h.rarity() < 0 ? 0xF4F6FA : soft(h.rarity()));
			y += 9;
		}
		for (TipLine u : h.under()) {
			text(seq(u, 0x555555), x, y, small, 0xFFFFFFFF);
			y += small < 1 ? 8 : 9;
		}
		return Math.max(tile ? side : 0, y - 1);
	}

	/** The head in Glassy: the item big in a little light, its name bigger than the rest, under it what it is in the colour of its rarity, as Hypixel writes it. */
	private float shining(Part.Head h) {
		float x = tile ? side + 7 : 0;
		int rgb = h.rarity() < 0 ? 0xF4F6FA : h.rarity(), one = Lux.first(rgb), ink = h.rarity() < 0 ? 0xB3BBCA : soft(rgb);
		if (tile) forms.add((g, ox, oy) -> {
			Glass.shape(g, ox, oy, side, side, 6, (px, py) -> 0x34000000);
			Lux.spot(g, ox, oy, side, side, 6, ox + side / 2f, oy + side * 0.62f, side * 0.75f, side * 0.75f, one, h.rarity() < 0 ? 0.16f : 0.38f);
			Lux.rim(g, ox, oy, side, side, 6, 1f, rgb, 0.8f, 0.28f);
		});
		boolean second = h.kind() != null || h.stars().length > 0;
		float y = !tile ? 1 : second ? 3 : h.under().isEmpty() ? side / 2f - 5 : 5, room = inner - x;
		if (h.level() != null) {
			float w = width(h.level(), small);
			text(seq(h.level()), inner - w, y + drop(small), small, 0xFFB3BBCA);
			room -= w + 8;
		}
		FormattedCharSequence name = seq(h.name());
		float size = Math.max(0.6f, Math.min(1.2f, room / Math.max(1, width(name, 1))));
		text(name, x, y + (1 - size) * 5, size, 0xFFFFFFFF);
		y += 12;
		if (second) {
			float at = x;
			if (h.kind() != null) {
				String kind = h.kind().toUpperCase(Locale.ROOT);
				text(seq(kind), at, y + drop(small) - 0.2f, small, 0xFF000000 | ink);
				at += width(kind, small) + 3;
			}
			if (h.raised()) {
				mark(Signs.UP, at - 0.5f, y, 7, ink);
				at += 9;
			}
			if (h.stars().length > 0 && at > x) at += 2;
			for (int c : h.stars()) {
				mark(Signs.STAR, at, y - 0.2f, 7.4f, tone(c));
				at += 7;
			}
			y += 10;
		}
		for (TipLine u : h.under()) {
			text(seq(u, 0x949CAD), x, y + 0.5f, small, 0xFFFFFFFF);
			y += 8;
		}
		return Math.max(tile ? side : 0, y);
	}

	/** Its symbol, its name and its value in its colour, the value right behind the names; after that, small, where it comes from. */
	private float stat(Part.Stat s, float y) {
		StatLook look = StatLook.of(s.name());
		float at = 12 + nameW + 8 + valueW;
		mark(look.sign(), 0, plain ? y : y + 0.2f, plain ? 8 : 7.6f, look.rgb());
		text(seq(s.name()), 12, y, 1, ink(look.rgb(), 0xAAAAAA));
		right(seq(s.value(), ink(Glass.lighten(look.rgb(), 0.45f), look.rgb())), at, y, 1, 0xFFFFFFFF);
		if (from) for (int c = 0; c < fromRgb.size(); c++) {
			at += 5 + fromW.get(c);
			for (int i = 0; i < s.from().size(); i++) if (column(s.from(), i) == fromRgb.get(c)) right(seq(s.from().get(i)), at, y + drop(small), small, 0xD0FFFFFF);
		}
		return y + (plain ? row : line);
	}

	// ------------------------------------------------------------------------------------------------ gemstones

	private static int quality(String q) {
		return switch (q) {
			case "ROUGH" -> 0xC9CFDA;
			case "FLAWED" -> 0x6ED889;
			case "FINE" -> 0x64B6F8;
			case "FLAWLESS" -> 0xC583F7;
			case "PERFECT" -> 0xFFC04D;
			default -> 0x8E96A6;
		};
	}

	/** The quality all the stones have, null when they differ or one is missing: then the edge of each says it. */
	private static String oneQuality(Part.Sockets s) {
		String q = s.all().getFirst().quality();
		return q != null && s.all().stream().allMatch(k -> q.equals(k.quality())) ? q : null;
	}

	/** How many of how many are set, "" when all are. */
	private static String missing(Part.Sockets s) {
		long set = s.all().stream().filter(k -> k.kind() != null).count();
		return set == s.all().size() ? "" : set + " / " + s.all().size();
	}

	/** How wide that is, at the right of the stones. */
	private float beside(Part.Sockets s) {
		String q = oneQuality(s);
		return q == null ? width(missing(s), small) : plain ? width(TipReader.words(q), small) : width(TipReader.words(q).toUpperCase(Locale.ROOT), tiny);
	}

	/** The gemstones in the middle, set into the line under the name like the stones of a ring; at the right what they have in common. */
	private float sockets(Part.Sockets s, float y, int rarity) {
		float px = plain ? 1 : Glass.hp(), w = s.all().size() * (SOCKET + 3) - 3, beside = beside(s);
		float x = Math.round(Math.max(0, Math.min((inner - w) / 2, beside > 0 ? inner - beside - 8 - w : inner)) / px) * px; // a dozen of them leave little room for the words
		float to = x - 5, on = x + w + 5, end = inner - (beside > 0 ? beside + 6 : 0), mid = y + SOCKET / 2f;
		forms.add((g, ox, oy) -> {
			if (plain) {
				float h = Ui.hair();
				if (to > 0) Glass.shape(g, ox, oy + mid, to, h, 0, (qx, qy) -> 0x30FFFFFF);
				if (end > on) Glass.shape(g, ox + on, oy + mid, end - on, h, 0, (qx, qy) -> 0x30FFFFFF);
				return;
			}
			int rgb = rarity < 0 ? Ui.accent() : rarity;
			if (to > 0) Lux.wing(g, ox + to, ox, oy + mid, rgb, 0.5f);
			if (end > on) Lux.wing(g, ox + on, ox + end, oy + mid, rgb, 0.5f);
		});
		for (int i = 0; i < s.all().size(); i++) {
			Part.Socket k = s.all().get(i);
			float at = x + i * (SOCKET + 3);
			forms.add((g, ox, oy) -> socket(g, ox + at, oy + y, k));
		}
		String same = oneQuality(s);
		if (same != null && !plain) text(seq(TipReader.words(same).toUpperCase(Locale.ROOT)), inner - beside, y + 4.7f, tiny, 0xFF000000 | quality(same));
		else if (same != null) right(seq(TipReader.words(same)), inner, y + 4 + drop(small), small, 0xFF000000 | quality(same));
		else if (beside > 0) right(seq(missing(s)), inner, y + 4 + drop(small), small, ink(0x7D8494, 0xAAAAAA));
		return y + SOCKET + gap - 1;
	}

	/** A cut stone in its setting: the stone in its own colour, the setting's edge in the colour of its quality. */
	private void socket(GuiGraphicsExtractor g, float x, float y, Part.Socket k) {
		boolean stone = k.kind() != null;
		int edge = stone ? quality(k.quality()) : 0x8E96A6, body = stone ? GemColors.bright(k.kind()) : edge;
		int alpha = stone ? 0xE0 : k.locked() ? 0x30 : 0x70;
		if (stone && !plain) {
			Glass.shape(g, x, y, SOCKET, SOCKET, 4.5f, (px, py) -> 0x5A000000);
			Lux.spot(g, x, y, SOCKET, SOCKET, 4.5f, x + SOCKET / 2f, y + SOCKET / 2f, SOCKET * 0.72f, SOCKET * 0.72f, body, 0.45f);
		} else Glass.shape(g, x, y, SOCKET, SOCKET, 4.5f, (px, py) -> stone ? Glass.argb(0x2C, body) : 0x24000000);
		Glass.stroke(g, x, y, SOCKET, SOCKET, 4.5f, (px, py) -> Glass.argb(Math.round(alpha * (1 - 0.35f * (py - y) / SOCKET)), edge));
		float cx = x + SOCKET / 2f, cy = y + SOCKET / 2f;
		if (!stone) {
			if (k.locked()) lock(g, cx, cy, Glass.argb(0x80, 0xB3BBCA));
			else octagon(g, cx, cy, 3.4f, 2.7f, Glass.argb(0x66, 0xB3BBCA));
			return;
		}
		stone(g, cx, cy, 4.9f, body);
	}

	/** A small padlock. */
	private static void lock(GuiGraphicsExtractor g, float cx, float cy, int argb) {
		Glass.shape(g, cx - 2.6f, cy - 0.6f, 5.2f, 3.9f, 1.1f, (px, py) -> argb);
		Glass.line(g, cx - 1.6f, cy - 0.6f, cx - 1.6f, cy - 1.9f, 0.8f, argb);
		Glass.line(g, cx + 1.6f, cy - 0.6f, cx + 1.6f, cy - 1.9f, 0.8f, argb);
		Glass.line(g, cx - 1.6f, cy - 1.9f, cx - 0.7f, cy - 2.9f, 0.8f, argb);
		Glass.line(g, cx + 1.6f, cy - 1.9f, cx + 0.7f, cy - 2.9f, 0.8f, argb);
		Glass.line(g, cx - 0.8f, cy - 2.9f, cx + 0.8f, cy - 2.9f, 0.8f, argb);
	}

	private static final float[] COS = new float[9], SIN = new float[9];

	static {
		for (int i = 0; i <= 8; i++) {
			double a = Math.PI / 8 + i * Math.PI / 4;
			COS[i] = (float) Math.cos(a);
			SIN[i] = (float) Math.sin(a);
		}
	}

	/** A ring of eight straight sides. */
	private static void octagon(GuiGraphicsExtractor g, float cx, float cy, float out, float in, int argb) {
		for (int i = 0; i < 8; i++) {
			Glass.quad(g, cx + COS[i] * out, cy + SIN[i] * out, argb, cx + COS[i + 1] * out, cy + SIN[i + 1] * out, argb, cx + COS[i + 1] * in, cy + SIN[i + 1] * in, argb,
					cx + COS[i] * in, cy + SIN[i] * in, argb);
		}
	}

	/** A brilliant from above: eight sides that catch the light from the top left, and the flat face in the middle. */
	private static void stone(GuiGraphicsExtractor g, float cx, float cy, float r, int rgb) {
		float in = r * 0.56f;
		octagon(g, cx, cy, r + 0.35f, r - 0.2f, Glass.argb(0x70, rgb)); // softens its edge
		for (int i = 0; i < 8; i++) {
			double a = Math.PI / 4 + i * Math.PI / 4; // the way this side faces
			float light = (float) (Math.cos(a) * -0.6 + Math.sin(a) * -0.8);
			int c = 0xFF000000 | (light > 0 ? Glass.lerp(0xFF000000 | rgb, 0xFFFFFFFF, light * 0.5f) : Glass.lerp(0xFF000000 | rgb, 0xFF000000, -light * 0.5f)) & 0xFFFFFF;
			Glass.quad(g, cx + COS[i] * r, cy + SIN[i] * r, c, cx + COS[i + 1] * r, cy + SIN[i + 1] * r, c, cx + COS[i + 1] * in, cy + SIN[i + 1] * in, c, cx + COS[i] * in, cy + SIN[i] * in, c);
		}
		int top = 0xFF000000 | Glass.lighten(rgb, 0.42f), low = 0xFF000000 | Glass.lighten(rgb, 0.12f);
		for (int i = 0; i < 8; i += 2) { // the face, as four pieces around its middle
			int k = (i + 2) % 8;
			Glass.quad(g, cx, cy, Glass.lerp(top, low, 0.5f) | 0xFF000000, cx + COS[i] * in, cy + SIN[i] * in, SIN[i] < 0 ? top : low, cx + COS[i + 1] * in, cy + SIN[i + 1] * in, SIN[i + 1] < 0 ? top : low,
					cx + COS[k] * in, cy + SIN[k] * in, SIN[k] < 0 ? top : low);
		}
	}

	// ------------------------------------------------------------------------------------------------ enchantments

	private float enchants(Part.Enchants all, float y) {
		for (Part.Ench e : all.all()) {
			if (!e.ultimate() && !e.stacking()) continue;
			mark(e.ultimate() ? Signs.STAR : Signs.CHART, 0, y, 8, e.ultimate() ? Levels.ULTIMATE : 0x74E592);
			float to = ench(e, 11, y);
			String count = e.stacking() ? count(e) : "";
			if (!count.isEmpty()) text(seq(count), to + 7, y + drop(small), small, ink(0x949CAD, 0xAAAAAA));
			y += row;
			if (e.next() > 0 && e.count() >= 0) {
				float at = y - 0.5f, share = Math.max(0, Math.min(1, (e.count() - e.from()) / (float) (e.next() - e.from())));
				forms.add((g, ox, oy) -> meter(g, ox, oy + at, inner, 2, share, 0x55FF55));
				y += 5;
			}
			for (TipLine a : e.about()) y = paragraph(a, 11, y, note, notes());
		}
		List<Part.Ench> rest = grid.all();
		if (rest.isEmpty()) return y;
		if (grid.cols().length == 1) {
			for (Part.Ench e : rest) {
				ench(e, 0, y);
				y += row;
				for (TipLine a : e.about()) y = paragraph(a, 0, y, note, notes());
			}
			return y;
		}
		float x = 0, gutter = (inner - (grid.w() - grid.gutter() * (grid.cols().length - 1))) / (grid.cols().length - 1), pitch = grid.size() < 1 ? line : row;
		for (int c = 0; c < grid.cols().length; c++) {
			float w = grid.cols()[c];
			for (int r = 0; r < grid.rows() && c * grid.rows() + r < rest.size(); r++) ench(rest.get(c * grid.rows() + r), x, x + w, y + r * pitch, grid.size());
			x += w + gutter;
		}
		return y + grid.rows() * pitch + (grid.size() < 1 ? 1 : 0);
	}

	/** Smooth and shining in Glassy, the theme's own bar in Classic. */
	private void meter(GuiGraphicsExtractor g, float x, float y, float w, float h, float share, int rgb) {
		if (plain) Glass.meter(g, x, y, w, h, share, soft(rgb), 1);
		else Lux.bar(g, x, y, w, h, share, rgb, 1);
	}

	/** With its level right behind its name; returns where that ends. */
	private float ench(Part.Ench e, float x, float y) {
		float to = x + width(e.name(), 1) + 4 + pill(e, 1);
		ench(e, x, to, y, 1);
		return to;
	}

	/** Name at the left, level at the right, both in the colour of the level; around the highest there is a little light. */
	private void ench(Part.Ench e, float x, float right, float y, float size) {
		int rgb = !levels ? 0xC2C9D6 : e.ultimate() ? Levels.ULTIMATE : Levels.of(e.level());
		int name = e.ultimate() ? rgb : e.max() ? Glass.lighten(rgb, 0.62f) : Glass.lerp(0xFF000000 | rgb, 0xFFC2C9D6, 0.42f) & 0xFFFFFF;
		text(seq(e.name()), x, y + drop(size), size, ink(name, e.ultimate() ? 0xFF55FF : 0xAAAAAA));
		String level = level(e.level());
		float s = size(note * size), w = pill(e, size), lx = right - w, tw = width(level, s), ty = y + drop(s), h = size < 1 ? 8.5f : 9, r = plain ? 1.5f : 3f;
		if (e.max()) {
			boolean flow = chroma && !e.ultimate();
			(flow ? flowing : forms).add((g, ox, oy) -> {
				float t = flow ? (System.currentTimeMillis() % 6000L) / 6000f : 0;
				Glass.Paint color = (px, py) -> flow ? EnchantColors.hsv(((px + py) * 0.006f - t) % 1f, plain ? 0.42f : 0.5f, 1f) : rgb;
				Glass.shape(g, ox + lx, oy + y - 0.5f, w, h, r, (px, py) -> Glass.argb(plain ? 0xFF : 0x46, color.at(px, py)));
				if (!plain) Glass.stroke(g, ox + lx, oy + y - 0.5f, w, h, r, 1f, (px, py) -> Glass.argb(0x9C, color.at(px, py)));
			});
			letters.add(new Letter(seq(level), lx + (w - tw) / 2 + 0.2f, ty, s, plain ? 0xFF14161C : 0xFF000000 | Glass.lighten(rgb, 0.7f), true));
			return;
		}
		text(seq(level), plain ? lx + (w - tw) / 2 + 0.2f : right - tw - 3, ty, s, 0xFF000000 | rgb);
	}

	// ------------------------------------------------------------------------------------------------ the rest

	private float title(Part.Title t, float y) {
		boolean ability = t.what() == null;
		mark(ability ? Signs.BOLT : Signs.SPARKLE, 0, y, 8, ability ? 0xFFBC4A : 0x74E592);
		FormattedCharSequence name = seq(t.name(), plain ? ability ? 0xFFAA00 : 0x55FF55 : ability ? 0xFFBC4A : 0x74E592);
		text(name, 11, y, 1, 0xFFFFFFFF);
		float x = 11 + width(name, 1);
		if (t.key() != null) {
			text(seq(t.key()), x + 7, y + drop(small), small, ink(0xFFE372, 0xFFFF55));
			x += 7 + width(t.key(), small);
		}
		if (!ability) {
			text(seq(t.what()), x + 7, y + drop(small), small, ink(0x949CAD, 0xAAAAAA));
			x += 7 + width(t.what(), small);
		}
		for (int i = 0; i < t.of(); i++) {
			int c = i < t.worn() ? 0xFF74E592 : 0x40FFFFFF;
			float dx = x + 6 + i * 6;
			forms.add((g, ox, oy) -> Glass.shape(g, ox + dx, oy + y + 1.5f, 4.5f, 4.5f, 2.25f, (px, py) -> c));
		}
		return y + (plain ? row : line);
	}

	private float costs(Part.Costs c, float y) {
		float x = 0;
		for (Part.Pair p : c.all()) {
			String name = costName(p);
			int sign = name.equals("cooldown") ? Signs.CLOCK : name.equals("mana") ? Signs.SPARKLE : name.equals("health") ? Signs.HEART : name.equals("soulflow") ? Signs.GHOST : Signs.COIN;
			int rgb = name.equals("cooldown") ? 0xA9B1C0 : name.equals("mana") ? 0x6FDDF7 : name.equals("health") ? 0xFF7367 : name.equals("soulflow") ? 0x45C4C9 : 0xFFBC4A;
			mark(sign, x, y + 0.5f, 7, rgb);
			FormattedCharSequence value = seq(p.value());
			text(value, x + 9, y + drop(note), note, 0xFFFFFFFF);
			x += 9 + width(value, note) + 2.5f;
			text(seq(name), x, y + drop(note), note, ink(Glass.lerp(0xFF000000 | rgb, 0xFF7D8494, 0.45f) & 0xFFFFFF, 0xAAAAAA));
			x += width(name, note) + 9;
		}
		return y + line;
	}

	/** A name and, right behind it, its value; those that follow each other are read down like a table. */
	private float pair(Part.Pair p, float y) {
		boolean worth = worth(p);
		float x = 0, size = worth && !plain ? WORTH : 1;
		if (worth) {
			mark(Signs.COIN, 0, y, 8, 0xFFBC4A);
			x = 11;
		}
		if (!p.name().text.isEmpty()) text(seq(p.name(), worth ? ink(0xFFD78A, 0xAAAAAA) : ink(0x9AA2B3, 0xAAAAAA)), x, y, 1, 0xFFFFFFFF);
		FormattedCharSequence value = seq(p.value());
		float w = value(p), own = x + width(p.name().text, 1) + (p.name().text.isEmpty() ? 0 : 7), at = behind.get(p) + w <= inner + 0.5f ? behind.get(p) : own;
		if (at + w > inner + 0.5f) return paragraph(p.value(), 8, y + line, 1, line); // too long to stand beside its name
		text(value, at, y + (1 - size) * 5, size, 0xFFFFFFFF);
		return y + line;
	}

	private float share(Part.Share s, float y) {
		int dim = ink(0x7D8494, 0xAAAAAA);
		float coins = 11 + shareW + 9 + coinsW;
		text(seq(s.name()), 11, y + drop(note), note, dim);
		right(seq(s.coins()), coins, y + drop(note), note, ink(0xFFE372, 0xFFFF55));
		right(seq(s.percent()), coins + 7 + percentW, y + drop(small), small, dim);
		return y + notes();
	}

	private float bar(Part.Bar b, float y) {
		boolean head = !b.name().text.isEmpty() || !b.value().isEmpty() || !b.numbers().isEmpty();
		if (head) {
			text(seq(b.name().text.equals("MAX LEVEL") ? TipLine.of("Max level", 0x55FF55) : b.name()), 0, y, 1, 0xFFFFFFFF);
			float right = inner;
			if (!b.value().isEmpty()) right = right(seq(b.value()), right, y, 1, ink(0xF4F6FA, 0xFFFF55)) - 6;
			if (!b.numbers().isEmpty()) right(seq(b.numbers()), right, y + drop(small), small, ink(0x8D95A6, 0xAAAAAA));
			y += line;
		}
		float at = y, share = (float) Math.max(0, Math.min(1, b.share()));
		forms.add((g, ox, oy) -> meter(g, ox, oy + at + (plain ? 0 : 0.5f), inner, plain ? 3 : 3.5f, share, share >= 1 ? 0x55FF55 : 0x55FFFF));
		return y + (plain ? 6 : 7);
	}

	private float small(Part.Small s, float y) {
		boolean anvil = s.line().text.contains("reforged");
		mark(s.need() ? Signs.KEY : anvil ? Signs.ANVIL : s.line().text.endsWith(":") ? Signs.SPARKLE : Signs.CHAIN, 0, y + 0.5f, 7, s.need() ? 0xFF7367 : 0x7D8494);
		return paragraph(s.need() ? s.line() : TipLine.of(s.line().text, plain ? 0x555555 : 0x7D8494), 10, y + drop(note), note, notes());
	}

	private float action(Part.Action a, float y) {
		mark(Signs.ARROW, 0, y + 0.5f, 7, plain ? 0xFFFF55 : 0xFFE372);
		return paragraph(a.line(), 10, y + drop(note), note, notes());
	}
}
