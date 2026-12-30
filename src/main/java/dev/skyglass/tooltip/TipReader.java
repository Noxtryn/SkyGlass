package dev.skyglass.tooltip;

import dev.skyglass.data.EnchantColors;
import dev.skyglass.data.Enchants;
import dev.skyglass.data.Gems;
import dev.skyglass.data.Prices;
import dev.skyglass.data.Rarity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.nbt.CompoundTag;

/**
 * Reads the lines of an item's tooltip into {@link Part}s (25.12.2026). Knows how Hypixel writes stats, gemstone slots, enchantments, abilities, bonuses,
 * pet levels and the line of rarity; a line it does not know stays text where it stands, so nothing is ever lost. Draws nothing.
 */
final class TipReader {
	/** What is known of the item besides its text. {@code data} and {@code slots} may be null. */
	record Known(CompoundTag data, List<Prices.GemSlot> slots, boolean hideAbout, boolean axe, boolean progress) {
		static final Known NOTHING = new Known(null, null, false, false, true);
	}

	/** {@code item}: a SkyBlock item with its rarity; else a menu's icon or anything else that has a name and lines. */
	record Read(boolean item, List<Part> parts) {
	}

	private static final int BLUE = 0x5555FF, PINK = 0xFF55FF, GRAY = 0xAAAAAA, DARK = 0x555555, YELLOW = 0xFFFF55, RED = 0xFF5555;

	private static final Pattern RARITY = Pattern.compile(
			"^(?:\\S{1,2} )?(VERY SPECIAL|UNCOMMON|COMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL|ULTIMATE|SUPREME|ADMIN)((?: [A-Z][A-Z'’-]*)*(?: \\(ID [A-Z0-9]+\\))?)(?: \\S{1,2})?$");
	private static final Pattern LEVEL = Pattern.compile("\\[Lvl (\\d+)] *(?:\\[[^\\]]{1,8}] *)?");
	private static final Pattern STAT = Pattern.compile("^[^\\p{L}\\d(\\[]{0,3}([A-Z][A-Za-z' ]+): ([+-]?\\d[\\d.,]*[%smhkMB]?)((?: ?\\([^()]*\\))*)$");
	private static final Pattern FROM = Pattern.compile("\\(([^()]*)\\)");
	private static final Pattern SOCKETS = Pattern.compile("^(?:Gemstones?: *)?((?:\\[[^\\[\\]]{0,4}] *)+)$");
	private static final Pattern ENCHANT = Pattern.compile("^(.+?) +([IVXLCDM]{1,6}|\\d{1,2})(?: +((?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?[kKmMbB]?))?$");
	private static final Pattern COMMA = Pattern.compile(",(?![0-9])");
	private static final Pattern ABILITY = Pattern.compile("^\\P{L}{0,3}(?:Item )?Ability: (.+?)(?: +([A-Z]{3,}(?:[ -][A-Z]{2,})*))?$");
	private static final Pattern BONUS = Pattern.compile("^(Full Set Bonus|Tiered Bonus|Set Bonus|Piece Bonus|Full Set Ability|Passive|Passive Ability): (.+?)(?: \\((\\d+)/(\\d+)\\))?$");
	private static final Pattern COST = Pattern.compile("^((?:Mana|Overflow Mana|Soulflow|Health) Cost|Cooldown): (.{1,14})$");
	private static final Pattern SHARE = Pattern.compile("^ {2}(\\S.*?) ([\\d.,]+[kMB]?) {2}([\\d.]+%)$");
	private static final Pattern PROGRESS = Pattern.compile("^(Progress to .+|.+ Progress): ([\\d.]+)%$");
	private static final Pattern FUEL = Pattern.compile("^(Fuel): ([\\d.,]+)(k?)/([\\d.,]+)(k?)$");
	private static final Pattern AMOUNT = Pattern.compile("([\\d,.]+[kMB]?/[\\d,.]+[kMB]?)$");
	private static final Pattern PET_XP = Pattern.compile("^\\P{L}{0,3}?([\\d,.]+[kMB]? XP)$");
	private static final Pattern BOUND = Pattern.compile("^\\* *(.*[Ss]oulbound.*?) *\\*$");
	private static final Pattern NEED = Pattern.compile("^[^\\p{L}\\d]{0,3}(?:Requires|You do not have a high enough|You need) .+");
	private static final Pattern PAIR = Pattern.compile("^([A-Z][^:]{1,34}): (\\S.*)$");
	private static final Pattern CLICK = Pattern.compile("(?i)^(?:(?:shift|ctrl|sneak|double|middle|left|right|drop)[ -]?)*click\\b.*");
	/** An axe and a shovel: Efficiency ends at V on them, told by the kind of the item where nothing else does. */
	private static final Pattern AXE = Pattern.compile("\\b(?:Axe|Shovel|Spade)\\b");
	/** What a line of a list starts with: it never belongs to the line before. */
	private static final String BULLETS = "•‣▸▶►◆◇➜→»·■□●○✔✖✘✓-*";

	private final Known known;
	private final List<TipLine> lines;
	private final List<Part> out = new ArrayList<>();
	private final List<Part.Ench> enchants = new ArrayList<>();
	/** The gemstone slots, of all the lines that list them. */
	private final List<Box> boxes = new ArrayList<>();
	private int enchantsAt = -1;
	private TipLine flow, last;
	private boolean listed, axe;
	private int at;

	private TipReader(List<TipLine> lines, Known known) {
		this.lines = lines;
		this.known = known;
		axe = known.axe;
	}

	static Read read(List<TipLine> lines, Known known) {
		if (lines.isEmpty()) return new Read(false, List.of());
		return new TipReader(lines, known).all();
	}

	/** Any other tooltip: its lines as they are. */
	static Read lines(List<TipLine> lines) {
		List<Part> out = new ArrayList<>();
		for (TipLine l : lines) out.add(l.blank() ? new Part.Gap(false) : new Part.Text(l, false));
		return new Read(false, out);
	}

	private Read all() {
		int rarityAt = -1;
		for (int i = lines.size() - 1; i >= 1 && rarityAt < 0; i--) if (rarity(lines.get(i)) != null) rarityAt = i;
		boolean item = rarityAt > 0;
		head(item ? lines.get(rarityAt) : null);
		if (item) {
			while (at < rarityAt) body();
			end();
			at = rarityAt + 1;
			gap(false);
		}
		while (at < lines.size()) if (item) after();
		else menu();
		end();
		if (enchantsAt >= 0) out.set(enchantsAt, new Part.Enchants(sorted()));
		while (!out.isEmpty() && out.getLast() instanceof Part.Gap) out.removeLast();
		return new Read(item, List.copyOf(out));
	}

	private static Matcher rarity(TipLine line) {
		if (line.length() > 60) return null;
		Matcher m = RARITY.matcher(line.text.strip());
		return m.matches() ? m : null;
	}

	// ------------------------------------------------------------------------------------------------ the head

	private void head(TipLine rarity) {
		TipLine name = lines.get(0).strip();
		at = 1;
		String level = null;
		Matcher lvl = LEVEL.matcher(name.text);
		if (lvl.find()) {
			level = "Lvl " + lvl.group(1);
			boolean[] gone = new boolean[name.length()];
			java.util.Arrays.fill(gone, lvl.start(), lvl.end(), true);
			String extra = lvl.group().substring(lvl.group().indexOf(']') + 1).strip(); // "[207✦]": levels bought on top
			if (!extra.isEmpty()) level += " " + extra.substring(1, extra.length() - 1);
			name = name.without(gone).strip();
		}
		List<Integer> stars = new ArrayList<>();
		int master = 0;
		boolean[] gone = new boolean[name.length()];
		for (int i = 0; i < name.length(); i++) {
			char c = name.text.charAt(i);
			if (c == '✪') stars.add(name.color(i));
			else if (c >= '➊' && c <= '➎') master = c - '➊' + 1;
			else continue;
			gone[i] = true;
		}
		if (stars.isEmpty() && master == 0) gone = null;
		else { // the gap they leave
			for (int i = name.length() - 1; i >= 0 && (gone[i] || name.text.charAt(i) == ' '); i--) gone[i] = true;
			for (int i = 1; i < name.length(); i++) if (name.text.charAt(i) == ' ' && gone[i - 1]) gone[i] = true;
			name = name.without(gone).strip();
			int s = name.text.indexOf('✦');
			if (s > 0 && name.text.charAt(s - 1) != ' ') name = name.sub(0, s).join(name.sub(s));
		}
		int[] star = new int[Math.max(stars.size(), master)];
		for (int i = 0; i < star.length; i++) star[i] = i < master ? RED : i < stars.size() && stars.get(i) >= 0 ? stars.get(i) : 0xFFAA00;
		List<TipLine> under = new ArrayList<>();
		if (rarity != null) {
			while (at < lines.size() && !lines.get(at).blank() && lines.get(at).color() == DARK && rarity(lines.get(at)) == null) under.add(lines.get(at++).strip());
			// the name of a skin stands right under a name with ✦
			if (under.isEmpty() && name.text.endsWith("✦") && at + 1 < lines.size() && !lines.get(at).blank() && lines.get(at + 1).blank()) under.add(lines.get(at++).strip());
		}
		String kind = null;
		int rgb = -1;
		boolean raised = false;
		if (rarity != null) {
			TipLine r = rarity.strip();
			Matcher m = rarity(r);
			Rarity which = Rarity.valueOf(m.group(1).replace(' ', '_'));
			kind = words(m.group(1) + m.group(2));
			axe |= AXE.matcher(kind).find();
			int c = r.color(m.start(1));
			rgb = c >= 0 ? c : which.rgb;
			raised = m.start(1) > 0;
		}
		out.add(new Part.Head(name, star, level, kind, rgb, raised, under));
		if (at < lines.size() && lines.get(at).blank()) at++;
	}

	/** "MYTHIC DUNGEON SWORD" -> "Mythic Dungeon Sword"; "(ID C4)" stays. */
	static String words(String s) {
		StringBuilder b = new StringBuilder();
		for (String w : s.strip().split(" ")) {
			if (!b.isEmpty()) b.append(' ');
			b.append(w.startsWith("(") || w.endsWith(")") || w.length() < 2 ? w : w.charAt(0) + w.substring(1).toLowerCase(Locale.ROOT));
		}
		return b.toString();
	}

	// ------------------------------------------------------------------------------------------------ the lines

	/** An item's line above its rarity. */
	private void body() {
		TipLine raw = lines.get(at), line = raw.strip();
		String s = line.text;
		if (blank(raw) || rule(raw) || enchants(line) || stat(line) || sockets(line) || title(line) || costs(line) || bar(raw)) return;
		Matcher bound = BOUND.matcher(s);
		if (bound.matches()) small(line.sub(bound.start(1), bound.end(1)), false);
		else if (NEED.matcher(s).matches()) small(line, true);
		else if (s.equals("This item can be reforged!") || s.equals("Scroll Abilities:")) small(line, false);
		else if (click(line)) act(line);
		else if (!cost(line) && !pair(line, 26, false)) text(line, true);
	}

	/** An item's line below its rarity: prices, what a click does, what SkyGlass and others added. */
	private void after() {
		TipLine raw = lines.get(at), line = raw.strip();
		if (blank(raw) || rule(raw) || bar(raw)) return;
		if (NEED.matcher(line.text).matches()) small(line, true);
		else if (click(line)) act(line);
		else if (!share(raw) && !cost(line) && !pair(line, 60, true)) text(raw, false);
	}

	/** A line of a menu's icon: as it is. */
	private void menu() {
		TipLine raw = lines.get(at), line = raw.strip();
		if (blank(raw) || rule(raw) || bar(raw)) return;
		if (click(line) && line.color() == YELLOW) act(line);
		else if (!cost(line)) text(raw, false);
	}

	private boolean blank(TipLine line) {
		if (!line.blank() || strike(line) > 6) return false;
		end();
		listed = false;
		gap(false);
		at++;
		return true;
	}

	private void gap(boolean rule) {
		if (out.size() == 1 || out.size() == 2 && out.getLast() instanceof Part.Sockets) return; // right under the head: there is a line already
		if (!out.isEmpty() && out.getLast() instanceof Part.Gap g) {
			if (rule && !g.rule()) out.set(out.size() - 1, new Part.Gap(true));
		} else out.add(new Part.Gap(rule));
	}

	/** "-----------------" */
	private boolean rule(TipLine line) {
		String s = line.text.strip();
		if (s.length() < 8 || !s.chars().allMatch(c -> c == '-' || c == '─' || c == '▬' || c == '=')) return false;
		end();
		gap(true);
		at++;
		return true;
	}

	private void add(Part p) {
		end();
		out.add(p);
		at++;
	}

	private void small(TipLine line, boolean need) {
		at++;
		if (need) { // "❣ Requires ...": the symbol is drawn anew; the end of it may stand on the next line
			int from = 0;
			while (from < line.length() && !Character.isLetter(line.text.charAt(from))) from++;
			line = rest(line.sub(from));
		}
		at--;
		add(new Part.Small(line, need));
	}

	private void act(TipLine line) {
		at++;
		line = rest(line);
		at--;
		add(new Part.Action(line));
	}

	/** The line together with the next ones that only finish its sentence. */
	private TipLine rest(TipLine line) {
		TipLine before = line;
		while (at < lines.size() && !line.text.endsWith(".") && !line.text.endsWith("!")) {
			TipLine next = lines.get(at).strip();
			if (next.blank() || next.color() != line.color(line.length() - 1) && next.color() != line.color() || !goesOn(before, next) || click(next) || rarity(next) != null) break;
			line = line.join(next);
			before = next;
			at++;
		}
		return line;
	}

	private static boolean click(TipLine line) {
		return line.length() < 70 && CLICK.matcher(line.text).matches();
	}

	private void end() {
		if (flow != null) out.add(new Part.Text(flow, true));
		flow = last = null;
	}

	/** Text of an item flows: a line Hypixel broke because the next word had no room goes on in the same paragraph. */
	private void text(TipLine line, boolean item) {
		at++;
		if (!item) {
			end();
			out.add(new Part.Text(line, false));
			return;
		}
		if (flow != null && goesOn(last, line)) flow = flow.join(line);
		else {
			end();
			flow = line;
		}
		last = line;
	}

	static boolean goesOn(TipLine a, TipLine b) {
		String s = a.text, t = b.text;
		if (s.isEmpty() || t.isEmpty() || BULLETS.indexOf(t.charAt(0)) >= 0 || s.endsWith(":")) return false;
		int word = t.indexOf(' ');
		if (s.length() + 1 + (word < 0 ? t.length() : word) <= 30) return false; // it had room: the line ends there on purpose
		int c = a.color(), d = b.color();
		if (c < 0 || c == d || c == GRAY || c == DARK || c == 0xFFFFFF) return true;
		for (int i = 0; i < s.length(); i++) if (s.charAt(i) != ' ' && a.color(i) != c) return true;
		return false; // a heading: all of it in a colour of its own
	}

	// ------------------------------------------------------------------------------------------------ stats and sockets

	private boolean stat(TipLine line) {
		Matcher m = STAT.matcher(line.text);
		if (!m.matches()) return false;
		String name = m.group(1), value = m.group(2);
		if (!StatLook.known(name) && value.charAt(0) != '+' && value.charAt(0) != '-') return false;
		List<TipLine> from = new ArrayList<>();
		Matcher f = FROM.matcher(line.text);
		int i = m.start(3);
		while (i >= 0 && i < line.length() && f.find(i)) {
			from.add(line.sub(f.start(1), f.end(1)));
			i = f.end();
		}
		add(new Part.Stat(name, line.sub(m.start(2), m.end(2)), from));
		return true;
	}

	private static final String[] KIND = {"RUBY", "AMBER", "TOPAZ", "JADE", "SAPPHIRE", "AMETHYST", "JASPER", "OPAL", "ONYX", "AQUAMARINE", "CITRINE", "PERIDOT"};
	private static final int[] KIND_RGB = {0xFF5555, 0xFFAA00, 0xFFFF55, 0x55FF55, 0x55FFFF, 0xAA00AA, 0xFF55FF, 0xFFFFFF, DARK, 0x00AAAA, 0xAA0000, 0x00AA00};

	/** A gemstone slot as Hypixel writes it: the colour of its brackets and of the sign between them. */
	private record Box(int edge, int sign) {
		/** The brackets come in the colour of the stone's quality, those of an empty slot are grey: null. */
		String quality() {
			return switch (edge) {
				case 0xFFFFFF -> "ROUGH";
				case 0x55FF55 -> "FLAWED";
				case BLUE -> "FINE";
				case 0xAA00AA -> "FLAWLESS";
				case 0xFFAA00 -> "PERFECT";
				default -> null;
			};
		}

		/** Whether a stone sits in it. The sign alone cannot tell (27.12.2026): Onyx is as grey as an empty slot. */
		boolean set() {
			return quality() != null || sign != GRAY && sign != DARK;
		}

		String kind() {
			for (int i = 0; i < KIND.length; i++) if (KIND_RGB[i] == sign) return KIND[i];
			return sign == GRAY ? "ONYX" : null;
		}
	}

	private boolean sockets(TipLine line) {
		if (line.text.equals("Gemstones:") && at + 1 < lines.size() && SOCKETS.matcher(lines.get(at + 1).strip().text).matches()) { // its stones go under the name: nothing would stand below it
			end();
			at++;
			return true;
		}
		Matcher m = SOCKETS.matcher(line.text);
		if (!m.matches()) return false;
		boolean more = !boxes.isEmpty();
		for (int i = m.start(1); i < line.length(); i++) {
			if (line.text.charAt(i) == '[') boxes.add(line.text.charAt(i + 1) == ']' ? new Box(DARK, GRAY) : new Box(line.color(i), line.color(i + 1)));
		}
		end();
		Part.Sockets all = new Part.Sockets(stones());
		if (more) out.set(1, all); // another line of them
		else {
			if (enchantsAt > 0) enchantsAt++;
			out.add(1, all); // right under the name, above the stats (25.12.2026, asked for)
		}
		at++;
		return true;
	}

	/** What sits in the slots, of all their lines together: the item's own data says it exactly, the colours where it does not. */
	private List<Part.Socket> stones() {
		List<Gems.Gem> left = new ArrayList<>(Gems.in(known.data));
		boolean exact = known.slots != null && known.slots.size() == boxes.size();
		Set<String> open = Gems.open(known.data);
		Map<String, Integer> index = new HashMap<>();
		List<Part.Socket> all = new ArrayList<>();
		for (int i = 0; i < boxes.size(); i++) {
			Box b = boxes.get(i);
			String kind = b.kind();
			boolean locked = b.edge == DARK && b.sign == DARK;
			Gems.Gem g = null;
			if (exact) {
				Prices.GemSlot s = known.slots.get(i);
				String key = s.type() + "_" + (index.merge(s.type(), 1, Integer::sum) - 1);
				for (Gems.Gem x : left) if (x.slot().equals(key)) g = x;
				locked = !s.free() && !open.contains(key);
			} else if (b.set()) {
				for (Gems.Gem x : left) if (g == null && (kind == null || x.kind().equals(kind))) g = x;
				left.remove(g);
			}
			if (g != null) all.add(new Part.Socket(g.kind(), g.quality(), false));
			else if (b.set()) all.add(new Part.Socket(kind == null ? "OPAL" : kind, b.quality() == null ? "FINE" : b.quality(), false));
			else all.add(new Part.Socket(null, null, locked));
		}
		return List.copyOf(all);
	}

	// ------------------------------------------------------------------------------------------------ enchantments

	/** The enchantments a line lists, null when it is any other line. {@code more}: the line above listed some. */
	private List<Part.Ench> list(TipLine line, boolean more) {
		String s = line.text.endsWith(",") ? line.text.substring(0, line.length() - 1) : line.text;
		if (s.length() > 220 || !Enchants.loaded()) return null;
		String[] parts = COMMA.split(s, -1);
		int c = line.color();
		if (parts.length == 1 && c != BLUE && c != PINK && c != GRAY && c != -1 && c != 0xFFAA00) return null; // one alone may be any text
		List<Part.Ench> found = new ArrayList<>();
		int known = 0, at = 0;
		for (String part : parts) {
			int start = at;
			at += part.length() + 1;
			Matcher m = ENCHANT.matcher(part.strip());
			if (!m.matches()) return null;
			Enchants.Ench e = Enchants.byName(m.group(1));
			int level = EnchantColors.level(m.group(2));
			if (level <= 0) return null;
			if (e == null) { // new in the game, or not in the list: between others it is one all the same
				if (m.group(3) != null || m.group(1).length() > 28 || !Character.isUpperCase(m.group(1).charAt(0))) return null;
				boolean pink = line.sub(start, start + part.length()).color() == PINK;
				found.add(new Part.Ench(m.group(1), level, pink, false, false, -1, 0, 0, "", new ArrayList<>()));
				continue;
			}
			known++;
			boolean stacking = e.kind() == Enchants.Kind.STACKING;
			if (m.group(3) != null && !stacking) return null;
			boolean max = EnchantColors.tier(e, level) == 3 || axe && level >= 5 && e.name().equalsIgnoreCase("efficiency");
			long count = -1, from = 0, next = 0;
			if (stacking && this.known.progress) {
				if (this.known.data != null && this.known.data.contains(e.counter())) count = this.known.data.getLongOr(e.counter(), 0L);
				if (level < e.max() && level < e.steps().length) {
					from = e.steps()[level - 1];
					next = e.steps()[level];
				}
			}
			found.add(new Part.Ench(e.name(), level, e.kind() == Enchants.Kind.ULTIMATE, stacking, max, count, from, next, unit(e.counter()), new ArrayList<>()));
		}
		return known > 0 || more && c == BLUE ? found : null;
	}

	private boolean enchants(TipLine line) {
		List<Part.Ench> found = list(line, listed);
		listed = found != null;
		if (found == null) return false;
		end();
		if (enchantsAt < 0) {
			enchantsAt = out.size();
			out.add(new Part.Enchants(List.of()));
		}
		enchants.addAll(found);
		at++;
		if (found.size() != 1) return true;
		// one enchantment alone on its line: what it does stands under it
		List<TipLine> about = found.getFirst().about();
		TipLine before = null;
		while (at < lines.size() && !lines.get(at).blank() && EnchantColors.describes(lines.get(at).text) && list(lines.get(at).strip(), false) == null && rarity(lines.get(at)) == null
				&& !SOCKETS.matcher(lines.get(at).strip().text).matches()) {
			TipLine next = lines.get(at++).strip();
			if (known.hideAbout) continue;
			if (before != null && goesOn(before, next)) about.set(about.size() - 1, about.getLast().join(next));
			else about.add(next);
			before = next;
		}
		if (at + 1 < lines.size() && lines.get(at).blank() && list(lines.get(at + 1).strip(), false) != null) at++; // the gap to the next one
		return true;
	}

	private List<Part.Ench> sorted() {
		List<Part.Ench> all = new ArrayList<>(enchants);
		all.sort(java.util.Comparator.comparingInt((Part.Ench e) -> e.ultimate() ? 0 : e.stacking() ? 1 : 2).thenComparingInt(e -> -e.level()).thenComparing(Part.Ench::name));
		return List.copyOf(all);
	}

	private static String unit(String counter) {
		return switch (counter) {
			case "compact_blocks" -> "blocks";
			case "absorb_logs_chopped" -> "logs";
			case "farmed_cultivating" -> "crops";
			case "expertise_kills" -> "kills";
			case "hecatomb_s_runs" -> "S runs";
			default -> "XP";
		};
	}

	// ------------------------------------------------------------------------------------------------ abilities, costs, bars, pairs

	private boolean title(TipLine line) {
		Matcher m = ABILITY.matcher(line.text);
		if (m.matches()) {
			add(new Part.Title(null, line.sub(m.start(1), m.end(1)), m.group(2), 0, 0));
			return true;
		}
		m = BONUS.matcher(line.text);
		if (!m.matches()) return false;
		add(new Part.Title(m.group(1), line.sub(m.start(2), m.end(2)), null, m.group(3) == null ? 0 : Integer.parseInt(m.group(3)), m.group(4) == null ? 0 : Integer.parseInt(m.group(4))));
		return true;
	}

	private boolean costs(TipLine line) {
		Matcher m = COST.matcher(line.text);
		if (!m.matches()) return false;
		Part.Pair p = new Part.Pair(line.sub(0, m.end(1)), line.sub(m.start(2)));
		end();
		at++;
		if (!out.isEmpty() && out.getLast() instanceof Part.Costs c && c.all().size() < 3) {
			List<Part.Pair> all = new ArrayList<>(c.all());
			all.add(p);
			out.set(out.size() - 1, new Part.Costs(List.copyOf(all)));
		} else out.add(new Part.Costs(List.of(p)));
		return true;
	}

	/** How many letters of the line are struck through: Hypixel's bars are spaces with a line through them. */
	private static int strike(TipLine line) {
		int n = 0;
		for (int i = 0; i < line.length(); i++) if (line.text.charAt(i) == ' ' && line.style(i).isStrikethrough()) n++;
		return n;
	}

	private boolean bar(TipLine raw) {
		TipLine line = raw.strip();
		Matcher m = PROGRESS.matcher(line.text);
		if (m.matches()) {
			String numbers = "";
			at++;
			end();
			if (at < lines.size()) { // the bar itself stands under it, with the numbers at its end
				TipLine next = lines.get(at);
				Matcher n = AMOUNT.matcher(next.text.strip());
				if (n.matches() || strike(next) > 6) {
					at++;
					if (n.find(0)) numbers = n.group(1).replace("/", " / ");
				}
			}
			out.add(new Part.Bar(line.sub(0, m.end(1)), m.group(2) + "%", numbers, number(m.group(2)) / 100));
			return true;
		}
		m = FUEL.matcher(line.text);
		if (m.matches()) {
			double have = number(m.group(2)) * (m.group(3).isEmpty() ? 1 : 1000), of = number(m.group(4)) * (m.group(5).isEmpty() ? 1 : 1000);
			add(new Part.Bar(line.sub(0, m.end(1)), "", m.group(2) + m.group(3) + " / " + m.group(4) + m.group(5), of <= 0 ? 0 : have / of));
			return true;
		}
		if (line.text.equals("MAX LEVEL")) {
			Matcher n = at + 1 < lines.size() ? PET_XP.matcher(lines.get(at + 1).text.strip()) : null;
			boolean xp = n != null && n.matches();
			add(new Part.Bar(line, "", xp ? n.group(1) : "", 1));
			if (xp) at++;
			return true;
		}
		int struck = strike(raw);
		if (struck < 10) return false;
		int first = -1, lit = 0;
		for (int i = 0; i < raw.length(); i++) {
			if (raw.text.charAt(i) != ' ' || !raw.style(i).isStrikethrough()) continue;
			if (first < 0) first = raw.color(i);
			if (raw.color(i) == first) lit++;
		}
		// all of it in one colour: a line across, or a bar that is empty (grey) or full
		boolean one = lit == struck, grey = first == GRAY || first == DARK || first == 0xFFFFFF || first < 0;
		if (one && grey && line.blank()) {
			end();
			gap(true);
			at++;
			return true;
		}
		add(new Part.Bar(TipLine.EMPTY, "", line.text.replace("/", " / ").strip(), grey ? 0 : lit / (double) struck));
		return true;
	}

	private static double number(String s) {
		try {
			return Double.parseDouble(s.replace(",", ""));
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	/** "Obtained: 3 Mar 2024": a name and a short value in another colour. {@code same}: a very short one may have the colour of its name. */
	private boolean pair(TipLine line, int longest, boolean same) {
		Matcher m = PAIR.matcher(line.text);
		if (!m.matches() || m.end(2) - m.start(2) > longest) return false;
		int c = line.color(m.start(1)), d = line.color(m.start(2));
		if (c >= 0 && c == d && !(same && line.length() <= 32)) return false; // a sentence with a colon stays a sentence
		if (flow != null && goesOn(last, line)) return false; // in the middle of a sentence
		add(new Part.Pair(line.sub(0, m.end(1)), line.sub(m.start(2))));
		return true;
	}

	/** "Cost" and under it what it costs, one thing a line: those stand at the right. */
	private boolean cost(TipLine line) {
		if (!line.text.equals("Cost") && !line.text.equals("Cost:")) return false;
		int to = at + 1;
		while (to < lines.size() && !lines.get(to).blank() && !click(lines.get(to).strip()) && rarity(lines.get(to)) == null) to++;
		if (to == at + 1 || to - at > 14) return false;
		end();
		for (int i = at + 1; i < to; i++) out.add(new Part.Pair(i == at + 1 ? line.sub(0, 4) : TipLine.EMPTY, lines.get(i).strip()));
		at = to;
		return true;
	}

	/** A part of the estimated value (data/PriceTooltip). */
	private boolean share(TipLine raw) {
		Matcher m = SHARE.matcher(raw.text);
		if (!m.matches()) return false;
		add(new Part.Share(m.group(1), m.group(2), m.group(3)));
		return true;
	}
}
