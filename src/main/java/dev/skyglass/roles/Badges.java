package dev.skyglass.roles;

import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * The diamond in front of a SkyGlass user's name, and the name in its look (3.4, docs/PARTY-ROLES-PLAN.md R2 / C3 - asked for: "vor
 * dem Namen jedes Spielers ein Diamond Icon in der Farbe der Rolle ... in Tab-Liste, im Spiel, im Chat und im Scoreboard"). One place
 * makes the text for all four: {@link #apply} takes a line as the game made it, finds the player's name in it, and puts the diamond
 * before it and the look on it - everything else of the line stays as it was.
 * <p>
 * Cheap: who is not on the roster costs one map lookup. What is made is kept per place and made anew only when the line, the roster or
 * (for looks that move) the tenth of a second changed.
 */
public final class Badges {
	private Badges() {
	}

	public static final String DIAMOND = "◆";
	/** Set while SkyGlass adds a line of its own (roles/Irc): it has its diamond already. */
	static boolean own;
	/** The name before the ": " of a chat line - after a level, a rank, a channel; before a sign or a guild tag. */
	private static final Pattern SPEAKER = Pattern.compile("^[^:]{0,60}?\\b(\\w{2,16})(?: [^\\w\\s:]{1,3})?(?: \\[[^\\]]{1,8}\\])?: ");
	/** A player's line in SkyBlock's tab list: "[312] Name ♲". */
	private static final Pattern TAB = Pattern.compile("^\\s*\\[\\d{1,4}\\] (\\w{2,16})\\b");

	public static boolean on() {
		return GlassConfig.get().roleBadges && RolesCloud.any();
	}

	/** The diamond of a role, alone (for lists and the settings). */
	public static MutableComponent diamond(Role role, long now) {
		return Component.literal(DIAMOND).withStyle(Style.EMPTY.withColor(role.colorAt(0f, now)).withBold(role.bold));
	}

	/** A name in its look, with the diamond before it: "◆ ★Name★". */
	public static MutableComponent styled(RolesCloud.Entry e, String shown, long now) {
		MutableComponent out = Component.empty();
		out.append(diamond(e.role(), now)).append(Component.literal(" "));
		appendName(out, e, shown, now);
		return out;
	}

	private static void appendName(MutableComponent out, RolesCloud.Entry e, String shown, long now) {
		NameStyle s = e.style();
		Role role = e.role();
		boolean custom = GlassConfig.get().roleNames && !s.isDefault(); // looks can be switched off: then only the diamond shows
		boolean bold = role.bold || custom && s.bold;
		Style base = Style.EMPTY.withBold(bold);
		if (custom && s.italic) base = base.withItalic(true);
		if (!custom) {
			// the name keeps the game's colour unless the role itself colours it (a gradient role, Friend, Owner)
			if (role.gradient()) gradient(out, shown, base, t -> role.colorAt(t, now));
			else out.append(Component.literal(shown).withStyle(bold ? base : Style.EMPTY));
			return;
		}
		String text = s.text.isEmpty() ? shown : s.text;
		int first = s.colorAt(role, 0f, now);
		if (!s.prefix.isEmpty()) out.append(Component.literal(s.prefix + " ").withStyle(base.withColor(first)));
		if (s.colors.size() > 1 || s.motion == NameStyle.RAINBOW || s.colors.isEmpty() && role.gradient()) gradient(out, text, base, t -> s.colorAt(role, t, now));
		else out.append(Component.literal(text).withStyle(base.withColor(first)));
		if (!s.suffix.isEmpty()) out.append(Component.literal(" " + s.suffix).withStyle(base.withColor(s.colorAt(role, 1f, now))));
	}

	private interface At {
		int rgb(float t);
	}

	/** One literal per letter, each in its colour along the text. */
	private static void gradient(MutableComponent out, String text, Style base, At at) {
		int n = text.codePointCount(0, text.length()), k = 0;
		for (int i = 0; i < text.length(); ) {
			int cp = text.codePointAt(i);
			i += Character.charCount(cp);
			out.append(Component.literal(Character.toString(cp)).withStyle(base.withColor(at.rgb(n <= 1 ? 0f : k / (float) (n - 1)))));
			k++;
		}
	}

	/**
	 * A line with the diamond before the player's name and the look on the name. The name is looked for as a whole word; when the line
	 * does not hold it, the diamond goes to the front. Null when there is nothing to do.
	 */
	public static Component apply(Component line, RolesCloud.Entry e, long now) {
		if (e == null) return null;
		StringBuilder raw = new StringBuilder();
		List<Style> styles = new ArrayList<>();
		line.visit((style, text) -> {
			raw.append(text);
			for (int i = 0; i < text.length(); i++) styles.add(style);
			return Optional.empty();
		}, Style.EMPTY);
		String name = e.name();
		int[] found = find(raw, name);
		MutableComponent out = Component.empty();
		if (found == null) return beforeName(line, raw, e, now);
		int codes = found[0], at = found[1];
		boolean plain = !e.role().gradient() && !e.role().bold && (!GlassConfig.get().roleNames || e.style().isDefault());
		run(out, raw, styles, 0, codes);
		out.append(diamond(e.role(), now)).append(Component.literal(" "));
		if (plain) { // the name exactly as the game coloured it: its colour codes stay in front of it
			run(out, raw, styles, codes, raw.length());
			return out;
		}
		appendName(out, e, name, now);
		run(out, raw, styles, at + name.length(), raw.length());
		return out;
	}

	/** "[287] " or "[287] [MVP+] " at the start of a line, colour codes and all: the name comes right after it. */
	private static final Pattern LEAD = Pattern.compile("^(?:\\s|§.)*\\[(?:§.)*\\d{1,4}(?:§.)*\\](?:§.)* (?:(?:§.)*\\[[^\\]]{2,12}\\](?:§.)* )?");

	/** How far the level (and rank) at the start of a line reach - where a name would begin; 0 when the line does not begin so. Pure. */
	static int lead(CharSequence raw) {
		Matcher m = LEAD.matcher(raw);
		return m.find() ? m.end() : 0;
	}

	/** A line as its pieces, each with its own style. */
	private static List<Component> pieces(Component line) {
		List<Component> out = new ArrayList<>();
		line.visit((style, text) -> {
			if (!text.isEmpty()) out.add(Component.literal(text).withStyle(style));
			return Optional.empty();
		}, Style.EMPTY);
		return out;
	}

	/**
	 * The name is not in the line as text - another mod drew it in its own way (the owner's Chroma mod replaces the name with its
	 * own glyphs). The line is left exactly as it is, piece by piece, and the diamond goes between the level and what stands for the
	 * name; where the pieces do not end there, to the front.
	 */
	private static Component beforeName(Component line, CharSequence raw, RolesCloud.Entry e, long now) {
		MutableComponent out = Component.empty();
		Component mark = diamond(e.role(), now).append(Component.literal(" "));
		int lead = lead(raw);
		List<Component> parts = lead > 0 ? pieces(line) : List.of();
		int at = 0, cut = -1;
		for (int i = 0; i < parts.size() && cut < 0; i++) {
			at += parts.get(i).getString().length();
			if (at == lead) cut = i + 1;
			else if (at > lead) break;
		}
		if (cut < 0) return out.append(mark).append(line);
		for (int i = 0; i < parts.size(); i++) {
			if (i == cut) out.append(mark);
			out.append(parts.get(i));
		}
		return out;
	}

	/**
	 * Where a player's name stands in a line as the game wrote it: {where the colour codes right before it begin, where the name
	 * begins}, or null. The name is a whole word - and Hypixel writes old colour codes into the text ("§bName"), so the letter of a
	 * code right before the name is not part of a word (3.7 took it for one: the diamond went to the front of the line and the name
	 * kept its old colour). Pure (tested).
	 */
	static int[] find(CharSequence raw, String name) {
		String text = raw.toString();
		for (int at = text.indexOf(name); at >= 0; at = text.indexOf(name, at + 1)) {
			int end = at + name.length();
			boolean code = at >= 2 && text.charAt(at - 2) == '§';
			boolean left = at == 0 || code || !word(text.charAt(at - 1));
			boolean right = end >= text.length() || !word(text.charAt(end));
			if (!left || !right) continue;
			int codes = at;
			while (codes >= 2 && text.charAt(codes - 2) == '§') codes -= 2;
			return new int[] {codes, at};
		}
		return null;
	}

	/** A text without the old colour codes. */
	static String strip(String s) {
		return s.indexOf('§') < 0 ? s : dev.skyglass.util.Rx.noCodes(s);
	}

	private static boolean word(char c) {
		return Character.isLetterOrDigit(c) || c == '_';
	}

	/** A stretch of the line as it was: runs of the same style as one literal each. */
	private static void run(MutableComponent out, StringBuilder raw, List<Style> styles, int from, int to) {
		int start = from;
		for (int i = from + 1; i <= to; i++) {
			if (i < to && styles.get(i).equals(styles.get(start))) continue;
			if (i > start) out.append(Component.literal(raw.substring(start, i)).withStyle(styles.get(start)));
			start = i;
		}
	}

	// ------------------------------------------------------------------------------------------------ the four places

	/** What was made for one place: from which line, with which roster, when. */
	private static final class Made {
		String from;
		Component out;
		int roster;
		long slot;
	}

	private static final Map<Object, Made> TAGS = new HashMap<>(), ROWS = new HashMap<>();

	private static Component cached(Map<Object, Made> cache, Object key, Component line, RolesCloud.Entry e) {
		long now = System.currentTimeMillis();
		boolean moves = GlassConfig.get().roleNames && e.style().moves(e.role()) || e.role().moving;
		long slot = moves ? now / 100 : 0;
		Made m = cache.get(key);
		String text = line.getString();
		if (m != null && m.roster == RolesCloud.version() && m.slot == slot && m.from.equals(text)) return m.out;
		if (m == null) {
			if (cache.size() > 400) cache.clear();
			cache.put(key, m = new Made());
		}
		m.from = text;
		m.roster = RolesCloud.version();
		m.slot = slot;
		m.out = apply(line, e, now);
		return m.out;
	}

	/** The name tag above a player's head (mixin/EntityRendererMixin). Null: leave it. */
	public static Component nameTag(UUID id, Component tag) {
		if (tag == null || !on()) return null;
		RolesCloud.Entry e = RolesCloud.of(id);
		return e == null ? null : cached(TAGS, id, tag, e);
	}

	private static final Map<Object, Made> LATE = new HashMap<>();

	/**
	 * The same at the very last moment, right before the tag is drawn: when another mod has put its own tag in place of the one
	 * SkyGlass made (it has no diamond then), the diamond is put into that one. Null: it has it already, or it is nobody's.
	 */
	public static Component nameTagLate(UUID id, Component tag) {
		if (tag == null || !on()) return null;
		RolesCloud.Entry e = RolesCloud.of(id);
		if (e == null) return null;
		Made m = LATE.get(id);
		if (m != null && m.out == tag) return null; // ours, from the frame before
		if (tag.getString().indexOf(DIAMOND.charAt(0)) >= 0) return null;
		return cached(LATE, id, tag, e);
	}

	/**
	 * A row of the tab list (gui/GlassTab): by the account in lobbies, by the name in SkyBlock's own player list ("[312] Name").
	 * Null: leave it.
	 */
	public static Component tabRow(UUID id, String profileName, Component shown) {
		if (shown == null || !on()) return null;
		RolesCloud.Entry e = id != null && id.version() == 4 ? RolesCloud.of(id) : null;
		if (e == null) {
			Matcher m = TAB.matcher(strip(shown.getString()));
			if (m.find()) e = RolesCloud.ofName(m.group(1));
			else if (id == null || id.version() != 4) return null;
		}
		return e == null ? null : cached(ROWS, profileName == null ? shown.getString() : profileName, shown, e);
	}

	/** A chat line (chat/ChatPipeline): the one who speaks. Null: leave it. The look stands still in the chat. */
	public static Component chat(String plain, Component line) {
		if (own || !on() || plain.length() < 4) return null;
		Matcher m = SPEAKER.matcher(plain);
		if (!m.find()) return null;
		RolesCloud.Entry e = RolesCloud.ofName(m.group(1));
		return e == null ? null : apply(line, e, System.currentTimeMillis());
	}

	/** For a name on the scoreboard (party, dungeon team): the role's colour, or -1 when the player is not on the roster. */
	public static int boardColor(String name) {
		if (!on()) return -1;
		RolesCloud.Entry e = RolesCloud.ofName(name);
		return e == null ? -1 : 0xFF000000 | e.role().colorAt(0f, 0);
	}
}
