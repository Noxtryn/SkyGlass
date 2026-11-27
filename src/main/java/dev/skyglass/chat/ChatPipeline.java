package dev.skyglass.chat;

import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * Every line on its way into the chat passes through here (see ChatComponentMixin):
 * <ol>
 * <li>the filter hides known spam ({@link ChatFilter});</li>
 * <li>reward blocks framed by separator lines (powder and loot chests, tree gifts, commissions) become one line, the full block is the hover text
 * ({@link ChatBlocks});</li>
 * <li>a line that is the same as one shown in the last minute replaces it and gets a counter: "Mining Speed Boost is now available! (3)".</li>
 * </ol>
 */
public final class ChatPipeline {
	private ChatPipeline() {
	}

	/** What the vanilla chat offers (its members are private); implemented by the mixin. */
	public interface Access {
		void skyglass$add(Component c, MessageSignature sig, GuiMessageSource src, GuiMessageTag tag);

		List<GuiMessage> skyglass$all();

		void skyglass$refresh();
	}

	private record Pending(Component c, MessageSignature sig, GuiMessageSource src, GuiMessageTag tag) {
	}

	private record Dup(GuiMessage msg, int count, long at) {
	}

	private static final long DUP_WINDOW = 60_000;
	private static boolean replaying;
	private static Access chat;
	private static List<Pending> block;
	private static long blockStart;
	private static String heading;
	private static final Map<String, Dup> RECENT = new LinkedHashMap<>(64, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Dup> e) {
			return size() > 60;
		}
	};

	private static final java.util.regex.Pattern STASH = java.util.regex.Pattern.compile("^\\s*You have ([\\d,]+) (materials?|items?) stashed away!");
	private static final java.util.regex.Pattern STASH_REST = java.util.regex.Pattern.compile("^\\s*(\\(This totals .* stashed!\\)|>>> CLICK HERE to pick (them|it) up! <<<)\\s*$");
	private static long stashAt;
	private static boolean splitting;

	/** The lines of a message, each with the styles its text had. */
	static List<Component> splitLines(Component c) {
		List<Component> out = new ArrayList<>();
		MutableComponent[] cur = {Component.empty()};
		c.visit((style, text) -> {
			int from = 0;
			for (int i = text.indexOf('\n'); i >= 0; i = text.indexOf('\n', from)) {
				if (i > from) cur[0].append(Component.literal(text.substring(from, i)).withStyle(style));
				out.add(cur[0]);
				cur[0] = Component.empty();
				from = i + 1;
			}
			if (from < text.length()) cur[0].append(Component.literal(text.substring(from)).withStyle(style));
			return java.util.Optional.empty();
		}, Style.EMPTY);
		out.add(cur[0]);
		return out;
	}

	public static boolean isSeparator(String plain) {
		String s = plain.strip();
		if (s.length() < 12) return false;
		for (int i = 0; i < s.length(); i++) {
			char ch = s.charAt(i);
			if (ch != '▬' && ch != '-' && ch != '=' && ch != '─' && ch != '━' && ch != ' ') return false;
		}
		return true;
	}

	/** @return true when the line was taken (the caller cancels vanilla's add) */
	public static boolean onAdd(Access access, Component c, MessageSignature sig, GuiMessageSource src, GuiMessageTag tag) {
		if (replaying) return false;
		chat = access;
		GlassConfig cfg = GlassConfig.get();
		// Hypixel often writes colours as old § codes inside the text itself: they are no part of what a line says
		String plain = c.getString().replaceAll("\u00a7.", "").strip();
		// a tree gift (one message of many lines) as one line; hovering it shows the whole message. The foraging card and the moments
		// still read every line of it
		if (!splitting && cfg.compactGift && plain.contains("TREE GIFT") && plain.contains("You helped cut")) {
			Component gift = dev.skyglass.foraging.Foraging.compactGift(plain, c);
			if (gift != null) {
				dev.skyglass.foraging.Foraging.onChat(plain);
				add(access, new Pending(gift, sig, src, tag));
				return true;
			}
		}
		// Hypixel sends some blocks (the stash reminder, level-ups) as one message with line breaks: each line is handled like a message
		// of its own, so they can be hidden, compacted and folded like the others
		if (!splitting && c.getString().indexOf('\n') >= 0) {
			List<Component> parts = splitLines(c);
			if (parts.size() > 1) {
				splitting = true;
				try {
					for (Component part : parts) {
						if (!onAdd(access, part, sig, src, tag)) add(access, new Pending(part, sig, src, tag));
					}
				} finally {
					splitting = false;
				}
				return true;
			}
		}
		try {
			Component fishLine = dev.skyglass.fishing.FishingChat.rewrite(plain, c);
			if (fishLine == dev.skyglass.fishing.FishingChat.HIDE) return true;
			if (fishLine != null) {
				add(access, new Pending(fishLine, sig, src, tag));
				return true;
			}
			if (dev.skyglass.foraging.Foraging.onChat(plain)) return true;
			if (ChatFilter.hidden(plain)) return true;
			if (cfg.chatCompactStash) {
				// "You have 156 materials stashed away!" + two more lines -> one line with a button
				java.util.regex.Matcher st = STASH.matcher(plain);
				if (st.find()) { // one line of three, or all three in one message
					stashAt = System.currentTimeMillis();
					// one sentence, the way SkyHanni words it: how many, and where to click
					MutableComponent line = Component.literal("You have ").withStyle(ChatFormatting.GRAY)
							.append(Component.literal(st.group(1)).withStyle(ChatFormatting.DARK_AQUA))
							.append(Component.literal(" " + st.group(2) + " in stash. ").withStyle(ChatFormatting.GRAY))
							.append(Component.literal("Click here").withStyle(s2 -> s2.withColor(ChatFormatting.DARK_AQUA).withBold(true)
									.withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/pickupstash"))
									.withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(Component.literal("/pickupstash")))))
							.append(Component.literal(" to pick them up.").withStyle(ChatFormatting.GRAY));
					Dup d = RECENT.get("stash");
					if (d != null && d.msg() != null) remove(access, d.msg()); // only the newest one stays
					add(access, new Pending(line, sig, src, tag));
					List<GuiMessage> all = access.skyglass$all();
					RECENT.put("stash", new Dup(all.isEmpty() ? null : all.get(0), 1, System.currentTimeMillis()));
					return true;
				}
				if (System.currentTimeMillis() - stashAt < 1500 && (plain.isEmpty() || STASH_REST.matcher(plain).matches())) return true;
			}
			Component shortLine = dev.skyglass.gui.Titles.onChat(plain);
			if (shortLine != null) {
				add(access, new Pending(shortLine, sig, src, tag));
				return true;
			}
			Component go = dev.skyglass.nav.Waypoints.withGoButton(c);
			if (go != null) {
				add(access, new Pending(go, sig, src, tag));
				return true;
			}
			Pending p = new Pending(c, sig, src, tag);
			if (block != null) {
				block.add(p);
				if (isSeparator(plain) && block.size() > 1) finishBlock();
				else if (heading == null && !plain.isEmpty()) {
					heading = plain;
					if (!ChatBlocks.wants(heading)) flushBlock();
				} else if (block.size() > 30) flushBlock();
				return true;
			}
			if (cfg.chatCompactBlocks && isSeparator(plain)) {
				block = new ArrayList<>();
				block.add(p);
				blockStart = System.currentTimeMillis();
				heading = null;
				return true;
			}
			if (cfg.chatCompact && countable(plain)) {
				Dup d = RECENT.get(plain);
				long now = System.currentTimeMillis();
				if (d != null && now - d.at() < DUP_WINDOW && remove(access, d.msg())) {
					int n = d.count() + 1;
					MutableComponent counted = c.copy().append(Component.literal(" (" + n + ")").withStyle(ChatFormatting.GRAY));
					add(access, new Pending(counted, sig, src, tag));
					List<GuiMessage> all = access.skyglass$all();
					RECENT.put(plain, new Dup(all.isEmpty() ? null : all.get(0), n, now));
					return true;
				}
			}
		} catch (RuntimeException e) {
			block = null; // whatever went wrong, the line still shows
		}
		return false;
	}

	/** After vanilla added a line: remember it for the counter. */
	public static void afterAdd(Access access, Component c) {
		if (replaying || !GlassConfig.get().chatCompact) return;
		String plain = c.getString().strip();
		if (!countable(plain)) return;
		List<GuiMessage> all = access.skyglass$all();
		if (!all.isEmpty()) RECENT.put(plain, new Dup(all.get(0), 1, System.currentTimeMillis()));
	}

	private static boolean countable(String plain) {
		return !plain.isEmpty() && !isSeparator(plain) && plain.length() < 300;
	}

	private static boolean remove(Access access, GuiMessage msg) {
		if (msg == null) return false;
		List<GuiMessage> all = access.skyglass$all();
		for (Iterator<GuiMessage> it = all.iterator(); it.hasNext(); ) {
			if (it.next() == msg) {
				it.remove();
				access.skyglass$refresh();
				return true;
			}
		}
		return false;
	}

	private static void add(Access access, Pending p) {
		replaying = true;
		try {
			access.skyglass$add(p.c(), p.sig(), p.src(), p.tag());
		} finally {
			replaying = false;
		}
	}

	/** The block is complete: one compact line if it is a known reward block, else every line as it came. */
	private static void finishBlock() {
		List<Pending> b = block;
		block = null;
		List<Component> lines = new ArrayList<>();
		for (int i = 1; i < b.size() - 1; i++) lines.add(b.get(i).c());
		Component compact = ChatBlocks.compact(heading, lines);
		heading = null;
		if (compact == null) {
			for (Pending p : b) add(chat, p);
			return;
		}
		MutableComponent full = Component.empty();
		for (int i = 0; i < b.size(); i++) {
			if (i > 0) full.append("\n");
			full.append(b.get(i).c());
		}
		Pending first = b.get(1 < b.size() ? 1 : 0);
		MutableComponent line = compact.copy().withStyle(Style.EMPTY.withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(full)));
		add(chat, new Pending(line, null, first.src(), first.tag()));
	}

	private static void flushBlock() {
		List<Pending> b = block;
		block = null;
		heading = null;
		if (b != null) for (Pending p : b) add(chat, p);
	}

	/** A block whose closing line never came is shown as it was after a second. */
	public static void tick() {
		if (block != null && System.currentTimeMillis() - blockStart > 1000) flushBlock();
	}

	public static void reset() {
		RECENT.clear();
		block = null;
		heading = null;
	}

	/** The component without its leading spaces (SkyBlock indents block lines), styles kept. */
	static MutableComponent trimmed(Component c) {
		MutableComponent out = Component.empty();
		boolean[] lead = {true};
		c.visit((style, text) -> {
			String t = text;
			if (lead[0]) {
				int i = 0;
				while (i < t.length() && (t.charAt(i) == ' ' || t.charAt(i) == ' ')) i++;
				t = t.substring(i);
				if (!t.isEmpty()) lead[0] = false;
			}
			if (!t.isEmpty()) out.append(Component.literal(t).withStyle(style));
			return Optional.empty();
		}, Style.EMPTY);
		return out;
	}
}
