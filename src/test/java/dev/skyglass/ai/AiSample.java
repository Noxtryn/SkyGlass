package dev.skyglass.ai;

import dev.skyglass.config.GlassConfig;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.screens.Screen;

/** The AI window with a talk in it, for the pictures of the themes (look/LookTest): who wrote an answer, and what the owner is told. Nothing is asked for it. */
public final class AiSample {
	private AiSample() {
	}

	/** A member: the free model answers, some of the day's questions are used. */
	public static Screen member() {
		ChatRequest.By free = new ChatRequest.By("free", "Gemma 4 26B", "");
		return window(free, new AiQuota(7, "REGULAR", true, Map.of("REGULAR", 7, "VETERAN", 9)), 4,
				answer("How do I get to the Crystal Nucleus?", "Warp to the **Crystal Hollows** and walk to the middle: the Nucleus lies at the centre, about 60 blocks below the entrance.\n\n- Place all five crystals\n- Take the bundle",
						"wiki, your profile", free));
	}

	/** The owner while Claude has no credit left: the reserve answered, and the window says so in red. */
	public static Screen owner() {
		ChatRequest.By reserve = new ChatRequest.By("reserve", "GPT-OSS 120B", "credit");
		return window(reserve, new AiQuota(500, "OWNER", true, Map.of("OWNER", 500)), 480,
				answer("What does a Hyperion cost right now?", "The cheapest Hyperion on the auction house is listed for **1.02b coins**.", "prices", ChatRequest.By.CLAUDE),
				answer("And with Wither Impact?", "Three Wither Scrolls come on top: about **640m coins** together.", "prices, wiki", reserve));
	}

	/** Somebody who had allowed the AI before the open models were there: asked once more. */
	public static Screen askedAgain(GlassConfig cfg) {
		Screen s = member();
		cfg.aiConsent = true;
		cfg.aiConsentFor = 0;
		return s;
	}

	/** Everything as it was: the address is read from the build again, nobody has answered. */
	public static void back(GlassConfig cfg) {
		cfg.aiConsent = false;
		cfg.aiConsentFor = 0;
		set(AiCloud.class, null, "url", null);
		set(AiCloud.class, null, "by", null);
		set(AiCloud.class, null, "quota", AiQuota.UNKNOWN);
		set(AiCloud.class, null, "left", -1);
		AiChats.reload();
	}

	private static List<ChatLog.Message> answer(String question, String text, String used, ChatRequest.By by) {
		long at = 1_798_000_000_000L;
		return List.of(new ChatLog.Message("user", question, at, null, null, null, null), new ChatLog.Message("assistant", text, at + 4000, null, null, null, null, used, by.line()));
	}

	@SafeVarargs
	private static Screen window(ChatRequest.By by, AiQuota quota, int left, List<ChatLog.Message>... talk) {
		set(AiCloud.class, null, "url", ""); // while the window is made it would ask the service who answers
		AiCloud.allow(GlassConfig.get(), true);
		AiScreen s = new AiScreen(null);
		set(AiCloud.class, null, "url", "https://example.invalid"); // an address that leads nowhere: painting asks nothing
		set(AiCloud.class, null, "by", by);
		set(AiCloud.class, null, "quota", quota);
		set(AiCloud.class, null, "left", left);
		ChatLog log = new ChatLog("20261224-030000-abcd", AiChats.MOD, 1_798_000_000_000L);
		for (List<ChatLog.Message> l : talk) l.forEach(log::add);
		AiChats.Item item = new AiChats.Item(log, AiChats.MOD, true);
		set(AiChats.class, null, "items", List.of(item));
		set(AiScreen.class, s, "chat", log);
		set(AiScreen.class, s, "item", item);
		return s;
	}

	private static void set(Class<?> in, Object o, String field, Object value) {
		try {
			Field f = in.getDeclaredField(field);
			f.setAccessible(true);
			f.set(o, value);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}
}
