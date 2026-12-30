package dev.skyglass.chat;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.util.Rx;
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
import net.minecraft.network.chat.ComponentContents;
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
 * Before the filter, catch lines (fishing/FishingChat) and shard and contest lines (foraging/HuntingChat) are shown in their short form.
 */
public final class ChatPipeline {
	private ChatPipeline() {
	}

	/** What the vanilla chat offers (its members are private); implemented by the mixin. */
	public interface Access {
		void skyglass$add(Component c, MessageSignature sig, GuiMessageSource src, GuiMessageTag tag);

		List<GuiMessage> skyglass$all();

		/** This message has just left {@link #skyglass$all()}: its rows go as well. */
		void skyglass$gone(GuiMessage msg);
	}

	private record Pending(Component c, MessageSignature sig, GuiMessageSource src, GuiMessageTag tag) {
	}

	private record Dup(GuiMessage msg, int count, long at) {
	}

	private static final long DUP_WINDOW = 60_000;
	private static boolean replaying;
	private static Access chat;
	/** 5.2: a visitor's thanks being gathered (garden/VisitorChat), when it began, and whether its "REWARDS" line came. */
	private static List<Pending> visitorBlock;
	private static long visitorAt;
	private static boolean visitorRewards;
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
	/** The last powder chest line (1.59.35): a chest without a drop takes its place with the amounts added up. */
	private static GuiMessage powderLine;

	/** The ghost drops' line (3.2): common drops join it while it is in the chat. */
	private static GuiMessage ghostLine;

	private static boolean shown(GuiMessage line) {
		if (line == null || chat == null) return false;
		for (GuiMessage m : chat.skyglass$all()) if (m == line) return true;
		return false;
	}

	/** Whether the last powder chest line is still in the chat. */
	static boolean powderLineShown() {
		if (powderLine == null || chat == null) return false;
		for (GuiMessage m : chat.skyglass$all()) if (m == powderLine) return true;
		return false;
	}

	/** The lines of a message, each with the styles its text had. */
	static List<Component> splitLines(Component c) {
		List<Component> out = new ArrayList<>();
		MutableComponent[] cur = {Component.empty()};
		Iterator<ComponentContents> pictures = LinePictures.of(c);
		c.visit((style, text) -> {
			int from = 0;
			for (int i = text.indexOf('\n'); i >= 0; i = text.indexOf('\n', from)) {
				if (i > from) LinePictures.append(cur[0], text.substring(from, i), style, pictures);
				out.add(cur[0]);
				cur[0] = Component.empty();
				from = i + 1;
			}
			if (from < text.length()) LinePictures.append(cur[0], text.substring(from), style, pictures);
			return java.util.Optional.empty();
		}, Style.EMPTY);
		out.add(cur[0]);
		return out;
	}

	/**
	 * What a line says: its text without pictures, without the § colour codes Hypixel writes into the text itself and without the blanks
	 * around it. Every step reads lines this one way, so keys and headings match (1.56.29: some steps kept the codes).
	 */
	public static String plain(Component c) {
		return Rx.noCodes(LinePictures.text(c)).strip();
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
		// this runs inside vanilla's addMessage while a chat packet is handled: nothing may escape from here (1.56.29: the tree gift and the
		// splitting of a message were outside the guard)
		try {
			GlassConfig cfg = GlassConfig.get();
			String raw = LinePictures.text(c);
			// Hypixel often writes colours as old § codes inside the text itself: they are no part of what a line says
			String plain = Rx.noCodes(raw).strip();
			dev.skyglass.mining.WormTracker.spawnLine(plain);
			// a tree gift (one message of many lines) as one line; hovering it shows the whole message. The foraging card and the moments
			// still read every line of it
			if (!splitting && cfg.compactGift && plain.contains("TREE GIFT") && plain.contains("You helped cut")) {
				Component gift = dev.skyglass.foraging.Foraging.compactGift(plain, c);
				if (gift != null) {
					dev.skyglass.foraging.Foraging.onChat(plain);
					add(access, new Pending(gift, sig, src, tag));
					return took("pipeline.treeGift", plain);
				}
			}
			// Hypixel sends some blocks (the stash reminder, level-ups) as one message with line breaks: each line is handled like a message
			// of its own, so they can be hidden, compacted and folded like the others
			if (!splitting && raw.indexOf('\n') >= 0) {
				List<Component> parts = splitLines(c);
				if (parts.size() > 1) {
					splitting = true;
					if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("chat.pipeline.split");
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
			// 5.2: a visitor's thanks (OFFER ACCEPTED, REWARDS, the rewards) becomes one line - its lines wait here until the block is over
			if (visitorBlock != null) {
				if (visitorBlock.size() < dev.skyglass.garden.VisitorChat.MAX_LINES
						&& dev.skyglass.garden.VisitorChat.part(plain, dev.skyglass.garden.VisitorChat.indent(raw), visitorRewards)) {
					if (plain.equals("REWARDS")) visitorRewards = true;
					visitorBlock.add(new Pending(c, sig, src, tag));
					return took("VisitorChat.block", plain);
				}
				finishVisitor(); // the block is over: its one line first, then this line as always
			}
			if (cfg.visitorChatCompact && plain.startsWith("OFFER ACCEPTED") && dev.skyglass.garden.VisitorChat.accepted(plain) != null) {
				visitorBlock = new ArrayList<>();
				visitorBlock.add(new Pending(c, sig, src, tag));
				visitorAt = System.currentTimeMillis();
				visitorRewards = false;
				return took("VisitorChat.start", plain);
			}
			// 3.2: the player's own rules first - hide the line, replace a text in it, or let it through with a title or a sound
			ChatRules.Hit rule = ChatRules.isEmpty() ? null : ChatRules.match(plain, dev.skyglass.board.BoardReader.island() == null ? null : dev.skyglass.board.BoardReader.island().name());
			if (rule == null || rule.rule().action() != ChatRules.Action.HIDE) CoopChat.onLine(plain); // 5.8.2: a co-op member wrote
			if (rule != null) {
				switch (rule.rule().action()) {
					case HIDE -> {
						return took("ChatRules.hide", plain);
					}
					case REPLACE -> {
						add(access, new Pending(Component.literal(rule.line()), sig, src, tag));
						return took("ChatRules.replace", plain);
					}
					case GRAY -> { // 5.2: the line as it came, all of it gray - its clicks and hovers stay
						MutableComponent gray = Component.empty();
						c.visit((style, text) -> {
							gray.append(Component.literal(text).withStyle(style.withColor(ChatFormatting.DARK_GRAY)));
							return Optional.empty();
						}, Style.EMPTY);
						add(access, new Pending(LinePictures.back(gray, c), sig, src, tag));
						return took("ChatRules.gray", plain);
					}
					case ACTIONBAR -> { // 5.2: in the action bar instead of the chat
						net.minecraft.client.Minecraft.getInstance().gui.hud.setOverlayMessage(c, false);
						return took("ChatRules.actionbar", plain);
					}
					case TITLE -> dev.skyglass.gui.Titles.show(plain.length() > 36 ? plain.substring(0, 35) + "…" : plain, "", cfg.accent);
					case SOUND -> {
						net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
						if (mc.player != null) dev.skyglass.sound.Tones.play(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), 1f, 1.3f);
					}
				}
			}
			Component fishLine = dev.skyglass.fishing.FishingChat.rewrite(plain, c);
			if (fishLine == dev.skyglass.fishing.FishingChat.HIDE) return took("FishingChat.hide", plain);
			if (fishLine != null) {
				add(access, new Pending(fishLine, sig, src, tag));
				return took("FishingChat.rewrite", plain);
			}
			if (dev.skyglass.foraging.Foraging.onChat(plain)) return took("Foraging.onChat", plain);
			// shard lines short and a contest's result in one line: a repeat or the next line of the result takes the earlier line's place
			dev.skyglass.foraging.HuntingChat.Out hunt = dev.skyglass.foraging.HuntingChat.rewrite(plain, c);
			if (hunt != null) {
				Dup before = hunt.replace() ? RECENT.get(hunt.key()) : null;
				if (before != null) remove(access, before.msg());
				add(access, new Pending(hunt.line(), sig, src, tag));
				List<GuiMessage> all = access.skyglass$all();
				RECENT.put(hunt.key(), new Dup(all.isEmpty() ? null : all.get(0), 1, System.currentTimeMillis()));
				return took("HuntingChat.rewrite", plain);
			}
			// 3.2: a ghost drop in the Mist as one coloured line that later drops join (before the step that hides a flying drop's line)
			dev.skyglass.combat.GhostChat.Out ghost = dev.skyglass.combat.GhostChat.rewrite(plain, shown(ghostLine));
			if (ghost != null) {
				if (ghost.replace()) remove(access, ghostLine);
				add(access, new Pending(ghost.line(), sig, src, tag));
				List<GuiMessage> all = access.skyglass$all();
				ghostLine = ghost.group() && !all.isEmpty() ? all.get(0) : null;
				return took("GhostChat.rewrite", plain);
			}
			Component asked = dev.skyglass.party.PartyBoard.rewrite(plain); // 6.4: your own whisper to a leader, without its long number
			if (asked != null) {
				add(access, new Pending(asked, sig, src, tag));
				return took("PartyBoard.rewrite", plain);
			}
			Component dig = dev.skyglass.events.DianaChat.rewrite(plain);
			// the loot roll is running (3.4): the line of that drop waits until the roll has stopped, then it appears as it would have
			long hold = dev.skyglass.events.DianaRoll.holdUntil(plain);
			if (hold > 0 && dig != dev.skyglass.events.DianaChat.HIDE) {
				LATER.add(new Later(new Pending(dig != null ? dig : c, sig, src, tag), hold));
				return took("DianaRoll.hold", plain);
			}
			if (dig != null) {
				if (dig == dev.skyglass.events.DianaChat.HIDE) return took("DianaChat.hide", plain);
				add(access, new Pending(dig, sig, src, tag));
				return took("DianaChat.rewrite", plain);
			}
			if (ChatFilter.hidden(plain)) return took("ChatFilter.hidden", plain);
			if (dev.skyglass.combat.Alerts.dropLineHidden(plain)) return took("Alerts.dropLineHidden", plain); // the drop flies into the inventory instead (1.56.10)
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
					return took("pipeline.stash", plain);
				}
				if (System.currentTimeMillis() - stashAt < 1500 && (plain.isEmpty() || STASH_REST.matcher(plain).matches())) return took("pipeline.stash", plain);
			}
			// 6.12.2026 (docs/PHASES-53.md phase 5): the experiments' claims in one line that grows while you claim (chat/ExperimentClaims)
			String claimed = cfg.chatCompactExperiments ? ExperimentClaims.experiment(plain) : null;
			if (claimed != null) {
				Dup d = RECENT.get("experiments");
				if (ExperimentClaims.add(claimed, System.currentTimeMillis()) && d != null && d.msg() != null) remove(access, d.msg());
				add(access, new Pending(Component.literal(ExperimentClaims.line()).withColor(colorOf(c, 0x55FF55)), sig, src, tag));
				List<GuiMessage> all = access.skyglass$all();
				RECENT.put("experiments", new Dup(all.isEmpty() ? null : all.get(0), 1, System.currentTimeMillis()));
				return took("pipeline.experiments", plain);
			}
			Component shortLine = dev.skyglass.gui.Titles.onChat(plain);
			if (shortLine != null) {
				add(access, new Pending(shortLine, sig, src, tag));
				return took("Titles.onChat", plain);
			}
			// an empty line on its own (Hypixel frames many messages with them): left out when chosen; inside a held block it stays
			if (cfg.chatHideEmpty && plain.isEmpty() && block == null) return took("pipeline.emptyLine", plain);
			// a player's line without the brackets around the level and without the rank (1.58): from here on the tidy line is the line
			boolean tidied = false;
			Component came = c;
			Component tidy = PlayerLine.clean(plain, c);
			if (tidy != null) {
				c = tidy;
				plain = plain(tidy);
				tidied = true;
				if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("chat.PlayerLine.clean");
			}
			// a SkyGlass user speaks: the diamond of the role before the name, the name in its look (3.4, roles/Badges)
			Component badged = dev.skyglass.roles.Badges.chat(plain, c);
			if (badged != null) {
				c = badged;
				plain = plain(badged);
				tidied = true;
			}
			// 5.2: long coin numbers short ("1,234,567 coins" - "1.23M coins"), colours and clicks kept
			Component marked = dev.skyglass.social.People.chat(plain, c);
			if (marked != null) {
				c = marked;
				tidied = true;
			}
			if (cfg.chatShortCoins) {
				Component sc = ShortCoins.shorten(c);
				if (sc != null) {
					c = sc;
					plain = plain(sc);
					tidied = true;
				}
			}
			if (tidied) c = LinePictures.back(c, came); // the heads other mods drew into it
			Component go = dev.skyglass.nav.Waypoints.withGoButton(c);
			if (go != null) {
				add(access, new Pending(go, sig, src, tag));
				return took("Waypoints.goButton", plain);
			}
			Pending p = new Pending(c, sig, src, tag);
			if (block != null) {
				block.add(p);
				if (isSeparator(plain) && block.size() > 1) finishBlock();
				else if (heading == null && !plain.isEmpty()) {
					heading = plain;
					if (!ChatBlocks.wants(heading)) flushBlock();
				} else if (block.size() > 30) flushBlock();
				return took("pipeline.block", plain);
			}
			if (cfg.chatCompactBlocks && isSeparator(plain)) {
				block = new ArrayList<>();
				block.add(p);
				blockStart = System.currentTimeMillis();
				heading = null;
				return took("pipeline.block", plain);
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
					return took("pipeline.counter", plain + "  (" + n + ")");
				}
			}
			if (tidied) { // vanilla would add the line as it came: the tidy one is added here, and remembered for the counter
				add(access, new Pending(c, sig, src, tag));
				if (cfg.chatCompact && countable(plain)) {
					List<GuiMessage> all = access.skyglass$all();
					if (!all.isEmpty()) RECENT.put(plain, new Dup(all.get(0), 1, System.currentTimeMillis()));
				}
				return true;
			}
		} catch (RuntimeException e) {
			dev.skyglass.debug.DebugLog.error("chat.ChatPipeline:239", e);
			block = null; // whatever went wrong, the line still shows
		}
		return false;
	}

	/** The line was taken (hidden, replaced or held back); the debug recording notes which step did it. */
	private static boolean took(String step, String plain) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.chat(step, plain);
		return true;
	}

	/** After vanilla added a line: remember it for the counter. */
	public static void afterAdd(Access access, Component c) {
		if (replaying || !GlassConfig.get().chatCompact) return;
		String plain = plain(c); // the key onAdd looks it up with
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
				access.skyglass$gone(msg);
				return true;
			}
		}
		return false;
	}

	/**
	 * Takes the rows of a message out of the chat ({@code rows}: newest first) and says where the scroll position is then: an open chat that is
	 * scrolled up keeps the rows it shows. (23.12.2026; Minecraft's own way wraps all hundred messages again and ends at the newest row.)
	 * -1: none of its rows were there.
	 */
	public static int takeRows(List<GuiMessage.Line> rows, GuiMessage msg, int scroll) {
		int from = 0, size = rows.size();
		while (from < size && rows.get(from).parent() != msg) from++;
		if (from == size) return -1;
		int to = from + 1; // they stand together
		while (to < size && rows.get(to).parent() == msg) to++;
		rows.subList(from, to).clear();
		return scroll - Math.max(0, Math.min(to, scroll) - from);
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
		boolean chest = heading != null && heading.toUpperCase(java.util.Locale.ROOT).contains("CHEST LOCKPICKED");
		Component compact = ChatBlocks.compact(heading, lines);
		boolean join = chest && dev.skyglass.mining.PowderLoot.takeMerged();
		heading = null;
		if (compact == null) {
			for (Pending p : b) add(chat, p);
			return;
		}
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.chat("ChatBlocks.compact", b.size() + " lines -> " + compact.getString());
		MutableComponent full = Component.empty();
		for (int i = 0; i < b.size(); i++) {
			if (i > 0) full.append("\n");
			full.append(b.get(i).c());
		}
		Pending first = b.get(1 < b.size() ? 1 : 0);
		MutableComponent line = compact.copy().withStyle(Style.EMPTY.withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(full)));
		if (join) remove(chat, powderLine); // the chest joined the last powder chest line: the new line stands for both
		add(chat, new Pending(line, null, first.src(), first.tag()));
		if (chest) {
			List<GuiMessage> all = chat.skyglass$all();
			powderLine = all.isEmpty() ? null : all.get(0);
		}
	}

	/** A visitor's thanks as one line (hovering it shows the block); every line as it came when it cannot be read. */
	private static void finishVisitor() {
		List<Pending> b = visitorBlock;
		visitorBlock = null;
		if (b == null || b.isEmpty() || chat == null) return;
		List<Component> lines = new ArrayList<>(b.size());
		for (Pending p : b) lines.add(p.c());
		Component one = dev.skyglass.garden.VisitorChat.line(lines);
		if (one == null) {
			for (Pending p : b) add(chat, p);
			return;
		}
		MutableComponent full = Component.empty();
		for (int i = 0; i < b.size(); i++) {
			if (i > 0) full.append("\n");
			full.append(b.get(i).c());
		}
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.chat("VisitorChat.line", b.size() + " lines -> " + one.getString());
		add(chat, new Pending(one.copy().withStyle(Style.EMPTY.withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(full))), null, b.get(0).src(), b.get(0).tag()));
	}

	private static void flushBlock() {
		List<Pending> b = block;
		block = null;
		heading = null;
		if (b != null) for (Pending p : b) add(chat, p);
	}

	/** A line that is shown later (the loot roll's), and when. */
	private record Later(Pending line, long at) {
	}

	private static final List<Later> LATER = new java.util.ArrayList<>();

	/** A block whose closing line never came is shown as it was after a second; a line held for the loot roll when its time has come. */
	public static void tick() {
		long now = System.currentTimeMillis();
		if (block != null && now - blockStart > 1000) flushBlock();
		if (visitorBlock != null && now - visitorAt > 1500) finishVisitor(); // 5.2: nothing came after the rewards
		if (!LATER.isEmpty() && chat != null) {
			for (int i = 0; i < LATER.size(); i++) {
				if (LATER.get(i).at() > now) continue;
				add(chat, LATER.remove(i--).line());
			}
		}
	}

	public static void reset() {
		LATER.clear();
		visitorBlock = null;
		RECENT.clear();
		ExperimentClaims.reset();
		powderLine = null;
		block = null;
		heading = null;
	}

	/** The colour of a line's first coloured text (RGB), or {@code fallback} when it has none. */
	private static int colorOf(Component c, int fallback) {
		int[] rgb = {-1};
		c.visit((style, text) -> {
			if (style.getColor() != null && !text.isBlank()) {
				rgb[0] = style.getColor().getValue();
				return Optional.of(Boolean.TRUE);
			}
			return Optional.empty();
		}, Style.EMPTY);
		return rgb[0] >= 0 ? rgb[0] : fallback;
	}

	/** The component without its leading spaces (SkyBlock indents block lines), styles kept. */
	public static MutableComponent trimmed(Component c) {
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
