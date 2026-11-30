package dev.skyglass.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/**
 * What goes to the SkyGlass service ({@code POST /v1/chat}, SkyAttribute/cloud/src/chat.js) and what comes back - pure Java, so the
 * tests check the limits the service enforces: at most 12 messages that take turns (player first and last), 1,000 characters per
 * question, 3,000 per answer, 12,000 together; a picture only on the last question.
 */
public final class ChatRequest {
	public static final int MAX_MESSAGES = 12, MAX_USER = 1000, MAX_ASSISTANT = 3000, MAX_TOTAL = 12000, MAX_CONTEXT = 1500;

	private ChatRequest() {
	}

	public record Turn(String role, String text) {
	}

	/** An answer: the text, its sources, how many questions are left today, whether it was cut short. */
	public record Answer(String text, List<ChatLog.Source> sources, int left, boolean cut) {
	}

	/**
	 * The talk so far for the model: only questions that got a real answer (failed ones and notes stay out), the newest first kept,
	 * then the new question.
	 */
	public static List<Turn> history(List<ChatLog.Message> messages, String question) {
		List<Turn> pairs = new ArrayList<>();
		for (int i = 0; i + 1 < messages.size(); i++) {
			ChatLog.Message q = messages.get(i), a = messages.get(i + 1);
			if (!q.user() || a.user() || "error".equals(a.via()) || q.text().isBlank() || a.text().isBlank()) continue;
			pairs.add(new Turn("user", cut(q.text(), MAX_USER)));
			pairs.add(new Turn("assistant", cut(a.text(), MAX_ASSISTANT)));
			i++;
		}
		String q = cut(question.strip(), MAX_USER);
		int total = q.length();
		List<Turn> out = new ArrayList<>();
		for (int i = pairs.size() - 2; i >= 0 && out.size() + 3 <= MAX_MESSAGES; i -= 2) {
			int add = pairs.get(i).text().length() + pairs.get(i + 1).text().length();
			if (total + add > MAX_TOTAL) break;
			total += add;
			out.add(0, pairs.get(i + 1));
			out.add(0, pairs.get(i));
		}
		out.add(new Turn("user", q));
		return out;
	}

	/** The body for the service; {@code jpegBase64} (or null) goes with the last question. */
	public static JsonObject body(String install, String version, String context, List<Turn> turns, String jpegBase64) {
		return body(install, version, context, turns, jpegBase64, null, null);
	}

	/**
	 * The same with the player who asks (their Minecraft name and SkyBlock profile, both may be null): the service links their SkyCrypt
	 * page so Claude can read the profile. Names the service would turn away are left out.
	 */
	public static JsonObject body(String install, String version, String context, List<Turn> turns, String jpegBase64, String player, String profile) {
		JsonObject o = new JsonObject();
		o.addProperty("v", 1);
		o.addProperty("install", install);
		o.addProperty("mod", version);
		o.addProperty("app", "skyglass");
		o.addProperty("context", cut(context == null ? "" : context, MAX_CONTEXT));
		JsonArray arr = new JsonArray();
		for (int i = 0; i < turns.size(); i++) {
			JsonObject m = new JsonObject();
			m.addProperty("role", turns.get(i).role());
			m.addProperty("text", turns.get(i).text());
			if (i == turns.size() - 1 && jpegBase64 != null) m.addProperty("image", jpegBase64);
			arr.add(m);
		}
		o.add("messages", arr);
		if (player != null && player.matches("[A-Za-z0-9_]{2,16}")) {
			JsonObject p = new JsonObject();
			p.addProperty("name", player);
			if (profile != null && profile.matches("[A-Za-z]{1,20}")) p.addProperty("profile", profile);
			o.add("player", p);
		}
		return o;
	}

	/** Reads an answer; null when the service said something else. */
	public static Answer answer(JsonObject o) {
		if (o == null || !(o.get("text") instanceof JsonElement t) || !t.isJsonPrimitive() || t.getAsString().isBlank()) return null;
		List<ChatLog.Source> sources = new ArrayList<>();
		if (o.get("sources") instanceof JsonArray a) {
			for (JsonElement e : a) {
				if (e instanceof JsonObject s && s.get("url") != null && s.get("url").isJsonPrimitive())
					sources.add(new ChatLog.Source(s.get("title") != null && s.get("title").isJsonPrimitive() ? s.get("title").getAsString() : "", s.get("url").getAsString()));
			}
		}
		return new Answer(t.getAsString(), sources, left(o), o.get("cut") != null && o.get("cut").isJsonPrimitive() && o.get("cut").getAsBoolean());
	}

	/** Questions left today, or -1 when the answer does not say. */
	public static int left(JsonObject o) {
		try {
			return o != null && o.get("left") != null && o.get("left").isJsonPrimitive() ? o.get("left").getAsInt() : -1;
		} catch (RuntimeException e) {
			return -1;
		}
	}

	/** The words for a failed question (English, short; the service sends a code). */
	public static String why(int status, JsonObject o) {
		String code = o != null && o.get("code") != null && o.get("code").isJsonPrimitive() ? o.get("code").getAsString() : "";
		String error = o != null && o.get("error") != null && o.get("error").isJsonPrimitive() ? o.get("error").getAsString() : "";
		if (status == 429 && "limit".equals(error)) return "That was all questions for today - more tomorrow.";
		if ("off".equals(error)) {
			String msg = o.get("message") != null && o.get("message").isJsonPrimitive() ? o.get("message").getAsString() : "";
			return msg.isBlank() ? "SkyGlass AI is paused right now." : msg;
		}
		return switch (code) {
			case "rate", "busy" -> "Claude is busy right now - try again in a minute.";
			case "timeout" -> "No answer in time - try again.";
			case "refused" -> "Claude did not answer that one.";
			default -> status == 0 ? "Could not reach the SkyGlass service." : "Something went wrong (" + status + ") - try again.";
		};
	}

	private static String cut(String s, int max) {
		return s.length() <= max ? s : s.substring(0, max);
	}
}
