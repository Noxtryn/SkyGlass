package dev.skyglass.ai;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * The Agent Pet of SkyGlass AI (AI 7 + 8, 30.11.2026, the owner's wish): a small glass spirit bottom right (the owner's pictures,
 * docs/brand/agent-pet/). It lives quietly - its belly rises and falls as it breathes (Effects Minimal and Full), it blinks and sways a
 * little (Full only), and stands still with Effects off. Write "hey <name> …" in the chat: the line is not sent to the server; the pet
 * listens, opens what is asked from a fixed list ({@link PetCommands}: storage pages, backpacks, warps, menus, SkyGlass's windows - one
 * command, on your word, never a click) or asks SkyGlass AI in a new chat and says the start of the answer in a small bubble (the whole
 * answer is in /sg ai). No chat lines from SkyGlass: everything it says is in its bubble.
 * Since 4.26: while a question runs the bubble says the step and the seconds, and when the answer is ready the pet hops
 * ({@link AiNotify}).
 * <p>AI 10.1: push to talk ({@link PetVoice}) - while the key is held a red recording dot with the seconds sits above the pet; what it
 * heard goes the same way as "hey <name> …" ({@link #heard}). AI 10.2: with "Read answers aloud" it reads its bubble ({@link PetSpeech}).
 */
public final class AgentPet {
	private static final Identifier SHEET = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/agent_pet.png");
	private static final int CELL = 256, SHEET_W = 1536;

	/** The pictures of the sheet, in its order. */
	enum Mood {
		IDLE, BLINK, TALK, LISTEN, THINK, HAPPY
	}

	private static Mood mood = Mood.IDLE;
	private static long moodUntil, bubbleUntil, blinkAt, nextBlink;
	private static String bubble = "";
	private static List<String> bubbleLines = List.of();
	private static int bubbleWidth = -1;
	/** The chat the pet asked in (its answer becomes the bubble), or null. */
	private static ChatLog asked;
	/** The pet's last chat: a question within {@link #FOLLOW_UP_MS} of its last answer goes on there (AI 10.3, owner 30.11.2026). */
	private static ChatLog talk;
	/** When the pet last hopped for a ready answer; whether the bubble shows the running step right now. */
	private static long hopAt;
	private static boolean stepping;
	/** The bubble of an answer that has not been looked at, or null: shown again while the chat is open. */
	private static String waiting;
	static final long FOLLOW_UP_MS = 2 * 60 * 1000L;

	private AgentPet() {
	}

	public static void init() {
		ClientSendMessageEvents.ALLOW_CHAT.register(AgentPet::onChat);
	}

	/** The pet's name as the player set it (Settings > AI Tools > SkyGlass AI). */
	public static String name() {
		String n = GlassConfig.get().aiPetName;
		return n == null || n.isBlank() ? "Glassy" : n.strip();
	}

	/** "hey glassy, open storage 2" → "open storage 2"; "glassy: hi" → "hi"; null when the line is not for the pet. Pure (tests). */
	public static String forPet(String line, String name) {
		if (line == null || name == null || name.isBlank()) return null;
		String n = Pattern.quote(name.strip());
		Matcher m = Pattern.compile("^\\s*(?:(?:hey|hi|hallo|hello|ok|okay|yo|he)\\s+" + n + "|" + n + "\\s*[,:])(?![\\p{L}\\d])[\\s,!.:\\-]*(.*)$",
				Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(line);
		return m.matches() ? m.group(1).strip() : null;
	}

	/** A chat line: for the pet → handled here and not sent (false); else it goes out as always. */
	private static boolean onChat(String message) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.aiPet) return true;
		String rest = forPet(message, name());
		if (rest == null) return true;
		Minecraft mc = Minecraft.getInstance();
		// the chat closes right after sending: what opens a window waits for the next tick
		mc.execute(() -> handle(mc, rest));
		return false;
	}

	private static void handle(Minecraft mc, String rest) {
		boolean de = de();
		if (rest.isEmpty()) {
			set(Mood.LISTEN, 4000, de ? "Ja? Frag mich etwas." : "Yes? Ask me anything.");
			mc.gui.setScreen(new AiScreen(null));
			return;
		}
		PetCommands.Command c = PetCommands.parse(rest);
		if (c != null && c.find() != null) {
			if (find(mc, c.find())) return;
			c = null; // nothing like it anywhere: a question for SkyGlass AI after all
		}
		if (c != null) {
			if (c.command() != null) {
				if (mc.player == null) return;
				mc.player.connection.sendCommand(c.command());
				set(Mood.HAPPY, 2500, (de ? "Öffne " : "Opening ") + c.label() + " …");
			} else {
				open(mc, c.local());
				set(Mood.HAPPY, 2000, c.label());
			}
			return;
		}
		if (!AiCloud.available() || !AiCloud.allowed()) {
			set(Mood.LISTEN, 5000, de ? "Erlaube mir einmal das Fragen - dann geht's los." : "Allow me to ask once - then off we go.");
			mc.gui.setScreen(new AiScreen(null));
			return;
		}
		if (AiChats.busy()) {
			set(Mood.THINK, 3000, de ? "Einen Moment, ich denke noch nach." : "One moment, I am still thinking.");
			return;
		}
		ChatLog chat = followUp(System.currentTimeMillis());
		if (chat == null) chat = AiChats.start();
		if (AiChats.ask(chat, rest, null)) {
			asked = chat;
			talk = chat;
			set(Mood.THINK, 0, de ? "Ich schaue nach …" : "Let me look that up …");
			bubbleUntil = Long.MAX_VALUE;
		}
	}

	/**
	 * AI 10.4: "hol meinen Figstone Splitter aus der Storage" - where it lies ({@link PetFind}): a storage page is opened with the item
	 * marked (the player moves it), the sacks get one /gfs (only when asked to fetch), the inventory is just said. False when nothing like it
	 * is known and the player named no place (then it goes to SkyGlass AI as a question).
	 */
	private static boolean find(Minecraft mc, PetCommands.Find f) {
		boolean de = de();
		PetFind.Spot s = PetFind.find(f.item(), f.from());
		if (s == null) {
			if (f.from().isEmpty()) return false;
			boolean sacks = f.from().equals("sacks");
			set(Mood.LISTEN, 6000, de ? "Hab ich in " + (sacks ? "deinen Sacks" : "deiner Storage") + " nicht gesehen. Öffne sie einmal, dann merke ich sie mir."
					: "I haven't seen that in your " + (sacks ? "sacks" : "storage") + ". Open it once and I'll remember.");
			return true;
		}
		if (mc.player == null) return true;
		switch (s.where()) {
			case "inventory" -> set(Mood.HAPPY, 4000, de ? s.name() + " ist schon in deinem Inventar." : s.name() + " is already in your inventory.");
			case "sacks" -> {
				if (!f.fetch() || s.id() == null || s.id().isBlank()) {
					set(Mood.HAPPY, 5000, (de ? "In deinen Sacks: " : "In your sacks: ") + s.count() + "× " + s.name() + ".");
				} else {
					long n = Math.min(f.amount() > 0 ? f.amount() : 64, s.count());
					mc.player.connection.sendCommand("gfs " + s.id() + " " + n);
					set(Mood.HAPPY, 4000, (de ? "Hole " : "Getting ") + n + "× " + s.name() + (de ? " aus den Sacks." : " from your sacks."));
				}
			}
			default -> {
				boolean ec = s.where().equals("ec");
				mc.player.connection.sendCommand((ec ? "ec " : "bp ") + s.page());
				dev.skyglass.inventory.MenuSearch.preset(s.name());
				dev.skyglass.storage.StorageOverlay.search(s.name());
				String page = ec ? (de ? "Ender Chest Seite " : "Ender Chest page ") + s.page() : "Backpack " + s.page();
				set(Mood.HAPPY, 6000, page + ": " + s.name() + (de ? " ist markiert - zieh es selbst ins Inventar." : " is marked - move it into your inventory."));
			}
		}
		return true;
	}

	private static void open(Minecraft mc, String which) {
		switch (which) {
			case "settings" -> mc.gui.setScreen(new dev.skyglass.settings.SettingsScreen(null));
			case "planner" -> mc.gui.setScreen(new dev.skyglass.planner.DashboardScreen(null));
			case "coach" -> mc.gui.setScreen(new dev.skyglass.coach.CoachScreen(null));
			case "ai" -> mc.gui.setScreen(new AiScreen(null));
			default -> {
				AiTools.Tool t = AiTools.of(which);
				var s = t == null ? null : t.open(null);
				if (s != null) mc.gui.setScreen(s);
			}
		}
	}

	static void set(Mood m, long ms, String say) {
		long now = System.currentTimeMillis();
		mood = m;
		moodUntil = now + ms;
		if (say != null) {
			stepping = false;
			bubble = say;
			bubbleWidth = -1;
			bubbleUntil = now + Math.max(3500, Math.min(12000, 2500 + say.length() * 55L));
		}
	}

	static boolean de() {
		String l = Minecraft.getInstance().options.languageCode;
		return l != null && l.toLowerCase(Locale.ROOT).startsWith("de");
	}

	/** The pet's last chat when it is still fresh (answered at most 2 minutes ago) and not deleted, else null - then a new chat. */
	private static ChatLog followUp(long now) {
		ChatLog c = talk;
		if (!continues(c == null ? 0 : c.updated(), now)) return null;
		for (AiChats.Item i : AiChats.all()) if (i.own() && i.log().id().equals(c.id())) return i.log();
		return null; // deleted in /sg ai
	}

	/** Does a question at {@code now} go on in a chat last changed at {@code updated}? Pure (tests). */
	static boolean continues(long updated, long now) {
		return updated > 0 && now - updated >= 0 && now - updated <= FOLLOW_UP_MS;
	}

	/** Clears the bubble (a cancelled recording). */
	static void hush() {
		bubble = "";
		bubbleUntil = 0;
		stepping = false;
	}

	/** What the pet heard by voice (AI 10.1): like "hey <name> …"; a question keeps the heard words in the bubble while it thinks. */
	static void heard(Minecraft mc, String text) {
		String rest = forPet(text, name());
		handle(mc, (rest != null ? rest : text).replaceAll("[.!]+$", "").strip()); // Whisper ends sentences with a full stop
		if (asked != null) {
			bubble = "„" + text + "“";
			bubbleWidth = -1;
			moodUntil = System.currentTimeMillis() + 3000; // what it heard stays a moment before the steps
		}
	}

	/** No answer waits to be shown again (a new one is coming, or it was read). */
	static void forget() {
		waiting = null;
	}

	/** Whether this chat's question was the pet's own; if so, it is done with it (its "thinking" bubble goes). */
	static boolean takes(ChatLog c) {
		if (asked == null || c == null || !asked.id().equals(c.id())) return false;
		asked = null;
		hush();
		return true;
	}

	/** A ready answer in the bubble: its first sentence; {@code tell}: with a hop, and it stays longer. */
	static void answer(String first, boolean failed, boolean tell) {
		long now = System.currentTimeMillis();
		String say = failed ? first : first + (de() ? "  (alles: /sg ai)" : "  (all of it: /sg ai)");
		set(failed ? Mood.IDLE : Mood.TALK, failed ? 0 : 2500, say);
		waiting = say;
		if (tell) {
			hopAt = now;
			bubbleUntil = Math.max(bubbleUntil, now + 12000);
		}
	}

	/** While a question runs and nothing else is being said: the step and how long it has been. */
	private static void step(long now) {
		String stage = AiCloud.stage();
		long s = Math.max(0, (now - AiChats.startedAt()) / 1000);
		String line = (stage.isEmpty() ? de() ? "Ich denke nach" : "Thinking" : stage) + (s > 2 ? "  · " + s + " s" : "");
		if (!stepping || !line.equals(bubble)) {
			bubble = line;
			bubbleWidth = -1;
			stepping = true;
		}
		bubbleUntil = Long.MAX_VALUE;
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.aiPet || mc.player == null) return;
		// over the open chat only while an answer waits to be read: there it can be clicked
		boolean overChat = mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen && AiNotify.unread() != null;
		if (mc.gui.screen() != null && !overChat) return;
		long now = System.currentTimeMillis();
		boolean busy = AiChats.busy();
		if (busy && now >= moodUntil && !PetVoice.recording() && !PetVoice.sending()) step(now);
		else if (!busy && stepping) hush(); // stopped, or answered while the window was open
		if (overChat && waiting != null && !busy) {
			if (!waiting.equals(bubble)) {
				bubble = waiting;
				bubbleWidth = -1;
			}
			bubbleUntil = Math.max(bubbleUntil, now + 1000);
		}
		int fx = Fx.level();
		boolean talking = PetSpeech.speaking();
		if ((talking || PetSpeech.loading()) && bubbleUntil != Long.MAX_VALUE) bubbleUntil = Math.max(bubbleUntil, now + 1500); // the bubble stays while it reads
		Mood m = PetVoice.recording() ? Mood.LISTEN : PetVoice.sending() || busy && now >= moodUntil ? Mood.THINK
				: talking ? (fx >= 2 && (now / 180) % 3 == 2 ? Mood.IDLE : Mood.TALK) // Full: the mouth moves a little
				: now < moodUntil ? mood : Mood.IDLE;
		if (m == Mood.IDLE && fx >= 2) { // blinking: Full only
			if (nextBlink == 0) nextBlink = now + 2500;
			if (now >= nextBlink) {
				blinkAt = now;
				nextBlink = now + 3200 + ThreadLocalRandom.current().nextInt(3500);
			}
			if (now - blinkAt < 140) m = Mood.BLINK;
		}
		int size = switch (cfg.aiPetSize) {
			case 0 -> 40;
			case 2 -> 66;
			default -> 52;
		};
		int x = g.guiWidth() - size - 4, y = g.guiHeight() - size - 2;
		HudLayout.begin(g, "agentpet", x, y, size, size);
		try {
			// the breath: the belly rises and falls (4 s), the body a touch narrower as it rises; Full: a slow, tiny sway
			float t = (now % 4000) / 4000f, b = fx >= 1 ? (float) Math.sin(t * Math.PI * 2) : 0f;
			float sy = 1f + 0.018f * b, sx = 1f - 0.008f * b;
			float sway = fx >= 2 ? (float) Math.sin((now % 7000) / 7000.0 * Math.PI * 2) * 0.02f : 0f;
			g.pose().pushMatrix();
			// a ready answer: three small hops, each lower (not with Effects off)
			float hop = fx >= 1 && now - hopAt < 1200 ? (float) (Math.abs(Math.sin((now - hopAt) / 1200.0 * Math.PI * 3)) * 9 * (1 - (now - hopAt) / 1200.0)) : 0f;
			g.pose().translate(x + size / 2f, y + size - hop);
			if (sway != 0f) g.pose().rotate(sway * 0.5f);
			g.pose().scale(sx * size / (float) CELL, sy * size / (float) CELL);
			g.blit(RenderPipelines.GUI_TEXTURED, SHEET, -CELL / 2, -CELL, (float) (m.ordinal() * CELL), 0f, CELL, CELL, CELL, CELL, SHEET_W, CELL, 0xFFFFFFFF);
			g.pose().popMatrix();
			if (PetVoice.recording()) drawRecording(g, mc.font, x, y, size, now, fx); // the pill says it: no bubble meanwhile
			else if (now < bubbleUntil && !bubble.isEmpty()) drawBubble(g, mc.font, x, y, size, now);
		} finally {
			HudLayout.end(g);
		}
	}

	/** AI 10.1: the microphone is open - a red dot and the seconds in a dark pill above the pet (pulsing with Effects Minimal/Full). */
	private static void drawRecording(GuiGraphicsExtractor g, Font font, int x, int y, int size, long now, int fx) {
		long s = PetVoice.recordedMs() / 1000, max = PetVoice.MAX_MS / 1000;
		String t = "REC " + s + "/" + max + "s";
		int w = 8 + 8 + 4 + font.width(t) + 6, h = 14;
		int px = x + size / 2 - w / 2, py = Math.max(2, y - h - 2);
		float pulse = fx >= 1 ? 0.65f + 0.35f * (float) Math.abs(Math.sin((now % 1200) / 1200.0 * Math.PI)) : 1f;
		Glass.begin();
		try {
			ground(g, px, py, w, h, 1f, Ui.fade(0xFF000000 | Ui.RED, 0.55f));
			Glass.round(g, px + 5, py + 3, 8, 8, 4, Ui.fade(0xFF000000 | Ui.RED, pulse));
		} finally {
			Glass.end(g);
		}
		g.text(font, t, px + 17, py + 3, Ui.LABEL, false);
	}

	/** What its words stand on: dense glass; in Classic a flat dark field, always - one has to read them. */
	private static void ground(GuiGraphicsExtractor g, int x, int y, int w, int h, float fade, int rim) {
		if (dev.skyglass.gui.Theme.classic()) {
			Glass.rect(g, x, y, x + w, y + h, Ui.fade(0xB8000000, fade));
			return;
		}
		int tint = dev.skyglass.gui.Theme.tint();
		Glass.glass(g, x, y, w, h, Math.min(h / 2, 8), fade, rim, Math.max(0.9f, dev.skyglass.gui.Theme.opacity()), Glass.lighten(tint, 0.09f), tint);
	}

	/** The bubble left of the pet: glass, at most three lines, fading out at the end. */
	private static void drawBubble(GuiGraphicsExtractor g, Font font, int x, int y, int size, long now) {
		int max = 150;
		if (bubbleWidth != max) {
			List<String> lines = Texts.wrap(font, bubble, max - 14);
			if (lines.size() > 3) {
				lines = new java.util.ArrayList<>(lines.subList(0, 3));
				lines.set(2, Texts.fit(font, lines.get(2) + " …", max - 14));
			}
			bubbleLines = lines;
			bubbleWidth = max;
		}
		int w = 0;
		for (String l : bubbleLines) w = Math.max(w, font.width(l));
		w += 14;
		int h = bubbleLines.size() * 10 + 10;
		int bx = x - w - 2, by = Math.max(2, y + size / 3 - h);
		float a = bubbleUntil == Long.MAX_VALUE ? 1f : Math.min(1f, (bubbleUntil - now) / 400f);
		Glass.begin();
		try {
			ground(g, bx, by, w, h, a, 0);
		} finally {
			Glass.end(g);
		}
		int ty = by + 6;
		for (String l : bubbleLines) {
			g.text(font, l, bx + 7, ty, Ui.fade(Ui.LABEL, a), false);
			ty += 10;
		}
	}
}
