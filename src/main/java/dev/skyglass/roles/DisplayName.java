package dev.skyglass.roles;

import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.util.StringDecomposer;

/** Display-only substitution. Incoming messages, profiles, signatures and command arguments stay intact. */
public final class DisplayName {
	private static volatile DisplayName current;
	private final String name, alias;
	private final Pattern words;
	private final RolesCloud.Entry entry;

	DisplayName(String name, String alias, RolesCloud.Entry entry) {
		this.name = name;
		this.alias = alias;
		this.entry = entry;
		// Skip a previously substituted alias, even if it includes the original name.
		String skip = alias.length() >= name.length() ? Pattern.quote(alias) + "|" : "";
		words = Pattern.compile(skip + "(?<![a-zA-Z0-9_])((?i:" + Pattern.quote(name) + "))(?![a-zA-Z0-9_])");
	}

	static void update(Minecraft mc) {
		var cfg = GlassConfig.get();
		var user = mc.getUser();
		var self = user == null || !cfg.roleBadges || !cfg.roleNames || !cfg.rolesOnline || !RolesCloud.signedIn()
				? null : RolesCloud.of(user.getProfileId());
		if (self == null || self.style().text.isBlank() || self.name().isEmpty() || self.name().equals(self.style().text)) {
			current = null;
		} else if (current == null || current.entry != self || !current.alias.equals(self.style().text)) {
			current = new DisplayName(self.name(), self.style().text, self);
		}
	}

	public static String show(String text) {
		DisplayName d = current;
		return d == null || text == null ? text : d.replace(text);
	}

	String replace(String text) {
		if (text.length() < name.length()) return text;
		if (text.indexOf('§') >= 0) {
			// Match visible characters across legacy colour codes, retaining codes for subsequent text.
			StringBuilder visible = new StringBuilder();
			int[] offsets = new int[text.length()];
			for (int i = 0; i < text.length(); i++) {
				if (text.charAt(i) == '§' && i + 1 < text.length()) { i++; continue; }
				offsets[visible.length()] = i;
				visible.append(text.charAt(i));
			}
			Matcher m = words.matcher(visible);
			StringBuilder result = new StringBuilder();
			int last = 0;
			while (m.find()) if (m.start(1) >= 0) {
				int from = offsets[m.start()], to = offsets[m.end() - 1] + 1;
				result.append(text, last, from).append(alias);
				for (int i = from; i < to; i++) if (text.charAt(i) == '§') {
					result.append(text, i, i + 2);
					i++;
				}
				last = to;
			}
			return last == 0 ? text : result.append(text, last, text.length()).toString();
		}
		Matcher m = words.matcher(text);
		StringBuilder result = null;
		int last = 0;
		while (m.find()) if (m.start(1) >= 0) {
			if (result == null) result = new StringBuilder();
			result.append(text, last, m.start()).append(alias);
			last = m.end();
		}
		return result == null ? text : result.append(text, last, text.length()).toString();
	}

	public static FormattedText show(FormattedText text) {
		DisplayName d = current;
		if (d == null || text == null) return text;
		MutableComponent out = d.rewrite(sink -> StringDecomposer.iterateFormatted(text, Style.EMPTY, sink));
		return out == null ? text : out;
	}

	public static FormattedCharSequence show(FormattedCharSequence text) {
		DisplayName d = current;
		if (d == null || text == null) return text;
		MutableComponent out = d.rewrite(text);
		return out == null ? text : out.getVisualOrderText();
	}

	// Most strings contain no account name. Avoid building a component or storing styles for those.
	private final class Probe implements FormattedCharSink {
		int matched;
		boolean insideWord;
		@Override public boolean accept(int index, Style style, int cp) {
			int lower = Character.toLowerCase(cp);
			if ((!insideWord || matched > 0) && lower == Character.toLowerCase(name.charAt(matched))) matched++;
			else matched = 0;
			insideWord = lower >= 'a' && lower <= 'z' || lower >= '0' && lower <= '9' || lower == '_';
			return matched < name.length();
		}
	}

	MutableComponent rewrite(FormattedCharSequence text) {
		Probe probe = new Probe();
		if (text.accept(probe) || probe.matched != name.length()) return null;
		StringBuilder raw = new StringBuilder();
		List<Style> styles = new ArrayList<>();
		text.accept((index, style, cp) -> {
			raw.appendCodePoint(cp);
			while (styles.size() < raw.length()) styles.add(style);
			return true;
		});
		Matcher m = words.matcher(raw);
		MutableComponent out = null;
		int last = 0;
		while (m.find()) if (m.start(1) >= 0) {
			if (out == null) out = Component.empty();
			Badges.run(out, raw, styles, last, m.start());
			// Inherit hover and click events from the original name, including compact gift details.
			MutableComponent replacement = entry == null ? Component.literal(alias)
					: Badges.styled(entry, name, System.currentTimeMillis());
			out.append(replacement.setStyle(styles.get(m.start())));
			last = m.end();
		}
		if (out != null) Badges.run(out, raw, styles, last, raw.length());
		return out;
	}
}
