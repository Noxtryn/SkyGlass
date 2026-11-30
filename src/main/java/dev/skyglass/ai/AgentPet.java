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
		if (!AiCloud.available() || !GlassConfig.get().aiConsent) {
			set(Mood.LISTEN, 5000, de ? "Erlaube mir einmal das Fragen - dann geht's los." : "Allow me to ask once - then off we go.");
			mc.gui.setScreen(new AiScreen(null));
			return;
		}
		if (AiChats.busy()) {
			set(Mood.THINK, 3000, de ? "Einen Moment, ich denke noch nach." : "One moment, I am still thinking.");
			return;
		}
		ChatLog chat = AiChats.start();
		if (AiChats.ask(chat, rest, null)) {
			asked = chat;
			set(Mood.THINK, 0, de ? "Ich schaue nach …" : "Let me look that up …");
			bubbleUntil = Long.MAX_VALUE;
		}
	}

	private static void open(Minecraft mc, String which) {
		switch (which) {
			case "settings" -> mc.gui.setScreen(new dev.skyglass.settings.SettingsScreen(null));
			case "planner" -> mc.gui.setScreen(new dev.skyglass.planner.DashboardScreen(null));
			case "ai" -> mc.gui.setScreen(new AiScreen(null));
			default -> {
				AiTools.Tool t = AiTools.of(which);
				var s = t == null ? null : t.open(null);
				if (s != null) mc.gui.setScreen(s);
			}
		}
	}

	private static void set(Mood m, long ms, String say) {
		long now = System.currentTimeMillis();
		mood = m;
		moodUntil = now + ms;
		if (say != null) {
			bubble = say;
			bubbleWidth = -1;
			bubbleUntil = now + Math.max(3500, Math.min(12000, 2500 + say.length() * 55L));
		}
	}

	private static boolean de() {
		String l = Minecraft.getInstance().options.languageCode;
		return l != null && l.toLowerCase(Locale.ROOT).startsWith("de");
	}

	/** The answer to the pet's question arrived: its first words in the bubble, the rest in the chat. */
	private static void answered() {
		ChatLog c = asked;
		asked = null;
		if (c.isEmpty()) return;
		ChatLog.Message last = c.messages().getLast();
		if (last.user()) return;
		if ("error".equals(last.via())) {
			set(Mood.IDLE, 0, last.text());
			return;
		}
		String text = AiTodos.split(last.text()).text().replace('\n', ' ').replaceAll("\\s+", " ").strip();
		if (text.length() > 150) text = text.substring(0, 147).stripTrailing() + "…";
		set(Mood.TALK, 2500, text + (de() ? "  (alles: /sg ai)" : "  (all of it: /sg ai)"));
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.aiPet || mc.player == null || mc.gui.screen() != null) return;
		long now = System.currentTimeMillis();
		if (asked != null) {
			AiChats.poll();
			if (!AiChats.busy()) answered();
		}
		Mood m = asked != null && AiChats.busy() ? Mood.THINK : now < moodUntil ? mood : Mood.IDLE;
		int fx = Fx.level();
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
			g.pose().translate(x + size / 2f, y + size);
			if (sway != 0f) g.pose().rotate(sway * 0.5f);
			g.pose().scale(sx * size / (float) CELL, sy * size / (float) CELL);
			g.blit(RenderPipelines.GUI_TEXTURED, SHEET, -CELL / 2, -CELL, (float) (m.ordinal() * CELL), 0f, CELL, CELL, CELL, CELL, SHEET_W, CELL, 0xFFFFFFFF);
			g.pose().popMatrix();
			if (now < bubbleUntil && !bubble.isEmpty()) drawBubble(g, mc.font, x, y, size, now);
		} finally {
			HudLayout.end(g);
		}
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
			Glass.round(g, bx, by, w, h, 8, Ui.fade(0xE62C2C30, a), Ui.fade(0xEC242428, a));
			Glass.outline(g, bx, by, w, h, 8, Ui.fade(0x30FFFFFF, a));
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
