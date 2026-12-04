package dev.skyglass.ai;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.hud.HudLayout;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.sounds.SoundEvents;

/**
 * "Your answer is ready" (4.26, docs/PHASES-4X.md Phase 14). A question goes on when the window is closed; when its answer arrives and
 * the player is not looking at the AI window: a soft chime, the pet hops and shows the first sentence (and, with "Read answers aloud",
 * says "Done" and reads it). No title in the middle of the screen, no chat line. The answer stays unread until the AI window shows it:
 * a short tap on the talk key, a click on the pet while the chat is open, or /sg ai leads there. Settings > SkyGlass AI > "Tell me
 * when an answer is ready"; the volume is the pet's.
 */
public final class AiNotify {
	private static final long KEPT_MS = 5 * 60 * 1000L;
	private static ChatLog unread;
	private static long unreadAt;

	private AiNotify() {
	}

	public static void init() {
		// the answer is taken the moment it is there, also with every window closed
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (AiChats.busy()) AiChats.poll();
		});
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (screen instanceof ChatScreen) ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> !clicked(mc, e.x(), e.y()));
		});
	}

	/** An answer (or a failure) was just taken into {@code chat}; {@code stopped}: by the player's own "Stop". */
	static void arrived(ChatLog chat, boolean stopped) {
		Minecraft mc = Minecraft.getInstance();
		boolean looking = mc.gui.screen() instanceof AiScreen window && window.shows(chat);
		boolean byPet = AgentPet.takes(chat);
		if (chat.isEmpty() || chat.messages().getLast().user()) return;
		ChatLog.Message last = chat.messages().getLast();
		boolean failed = "error".equals(last.via());
		GlassConfig cfg = GlassConfig.get();
		// the pet's own question is answered in its bubble as it always was; "ready" adds the chime, the hop and the word
		boolean tell = cfg.aiReady && !looking && !stopped;
		if (!looking && !stopped) {
			unread = chat;
			unreadAt = System.currentTimeMillis();
			AgentPet.forget(); // the bubble of an older answer is not this one's
		}
		if (looking || stopped || !tell && !byPet) return;
		if (mc.gui.screen() instanceof AiScreen window) window.say("Your answer is ready: " + chat.title());
		String first = failed ? last.text() : firstSentence(Markdown.plain(AiTodos.split(last.text()).text()));
		if (tell) chime(mc, failed);
		if (cfg.aiPet) {
			AgentPet.answer(first, failed, tell);
			if (!failed) PetSpeech.say(tell ? (AgentPet.de() ? "Fertig. " : "Done. ") + first : first);
		} else if (tell) {
			LuckShow.say(failed ? "SkyGlass AI: no answer - /sg ai" : "SkyGlass AI: your answer is ready - /sg ai", 0x62C4FF);
		}
	}

	private static void chime(Minecraft mc, boolean failed) {
		float v = Math.max(0f, Math.min(1f, GlassConfig.get().aiPetVolume));
		if (mc.player != null && v > 0f) mc.player.playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8f * v, failed ? 0.8f : 1.5f);
	}

	/** The first sentence of an answer (a very short one takes the next along), at most 150 characters. Pure (tests). */
	static String firstSentence(String answer) {
		String t = answer == null ? "" : answer.replace('\n', ' ').replaceAll("\\s+", " ").strip();
		int end = -1;
		for (int i = 0; i < t.length(); i++) {
			char c = t.charAt(i);
			if (c != '.' && c != '!' && c != '?') continue;
			if (i + 1 < t.length() && t.charAt(i + 1) != ' ') continue; // 1.5, e.g
			if (c == '.' && i > 0 && Character.isDigit(t.charAt(i - 1)) && i + 2 < t.length() && Character.isLowerCase(t.charAt(i + 2))) continue; // "am 3. des"
			end = i + 1;
			if (end >= 25) break;
		}
		if (end > 0) t = t.substring(0, end);
		return t.length() > 150 ? t.substring(0, 147).stripTrailing() + "…" : t;
	}

	/** The chat whose answer has not been looked at yet (for five minutes), or null. */
	static ChatLog unread() {
		if (unread != null && System.currentTimeMillis() - unreadAt > KEPT_MS) unread = null;
		return unread;
	}

	/** The AI window shows this chat: its answer is read. */
	static void seen(ChatLog chat) {
		if (unread != null && chat != null && unread.id().equals(chat.id())) {
			unread = null;
			AgentPet.forget();
		}
	}

	/** Opens the unread answer; false when there is none. */
	static boolean openUnread(Minecraft mc) {
		if (unread() == null) return false;
		AgentPet.hush();
		PetSpeech.stop();
		mc.gui.setScreen(new AiScreen(null)); // the window opens on the unread chat
		return true;
	}

	/** A click while the chat is open: on the pet with an unread answer, it opens. */
	private static boolean clicked(Minecraft mc, double x, double y) {
		if (!GlassConfig.get().aiPet || unread() == null || !HudLayout.visible("agentpet")) return false;
		HudLayout.Box b = HudLayout.last("agentpet");
		if (b == null || !b.contains(x, y)) return false;
		mc.execute(() -> openUnread(mc)); // after the chat has had its click
		return true;
	}
}
