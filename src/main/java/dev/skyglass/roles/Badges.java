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

/** Apply Chroma styling to the player name while preserving surrounding server text. */
public final class Badges {
	private Badges() {
	}

	/** Guard against styling our own IRC messages twice. */
	static boolean own;
	/** The name before the ": " of a chat line - after a level, a rank, a channel; before a sign or a guild tag. */
	private static final Pattern SPEAKER = Pattern.compile("^[^:]{0,60}?\\b(\\w{2,16})(?: [^\\w\\s:]{1,3})?(?: \\[[^\\]]{1,8}\\])?: ");
	/** A player's line in SkyBlock's tab list: "[312] Name ♲". */
	private static final Pattern TAB = Pattern.compile("^\\s*\\[\\d{1,4}\\] (\\w{2,16})\\b");

	public static boolean on() {
		return GlassConfig.get().roleBadges && RolesCloud.any();
	}

	public static MutableComponent styled(RolesCloud.Entry e, String shown, long now) {
		MutableComponent out = Component.empty();
		appendName(out, e, shown, now);
		return out;
	}

	private static void appendName(MutableComponent out, RolesCloud.Entry e, String shown, long now) {
		NameStyle s = e.style();
		Role role = e.role();
		boolean custom = GlassConfig.get().roleNames && !s.isDefault();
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

	/** Return null when the name is already rendered as custom glyphs. */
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
		if (found == null) return null;
		int codes = found[0], at = found[1];
		boolean plain = !e.role().gradient() && !e.role().bold && (!GlassConfig.get().roleNames || e.style().isDefault());
		run(out, raw, styles, 0, codes);
		if (plain) { // the name exactly as the game coloured it: its colour codes stay in front of it
			run(out, raw, styles, codes, raw.length());
			return out;
		}
		appendName(out, e, name, now);
		run(out, raw, styles, at + name.length(), raw.length());
		return out;
	}

	/**
	 * Where a player's name stands in a line as the game wrote it: {where the colour codes right before it begin, where the name
	 * begins}, or null. The name is a whole word - and Hypixel writes old colour codes into the text ("§bName"), so the letter of a
	 * code right before the name is not part of a word.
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
