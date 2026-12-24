package dev.skyglass.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/**
 * What goes to the SkyGlass service ({@code POST /v1/chat}, SkyGlass-Cloud/src/chat.js) and what comes back - pure Java, so the
 * tests check the limits the service enforces: at most 12 messages that take turns (player first and last), 1,000 characters per
 * question, 6,000 per answer, 20,000 together; a picture only on the last question. Since AI 16 (30.11.2026) the service may answer
 * with a {@link Need}: the model asks a tool of the mod (SkyForge, SkyAttribute, the player's items); the mod runs it and sends the
 * results with the signed state ({@link #resume}).
 */
public final class ChatRequest {
	public static final int MAX_MESSAGES = 12, MAX_USER = 1000, MAX_ASSISTANT = 6000, MAX_TOTAL = 20000, MAX_CONTEXT = 4000, MAX_RESULT = 11000;

	private ChatRequest() {
	}

	public record Turn(String role, String text) {
	}

	/**
	 * An answer: the text (Markdown), its sources, how many questions are left today, whether it was cut short, what was looked up for it
	 * ("Wiki · Prices · 4 web searches", "" when nothing), and who wrote it.
	 */
	public record Answer(String text, List<ChatLog.Source> sources, int left, boolean cut, String used, By by) {
		public Answer(String text, List<ChatLog.Source> sources, int left, boolean cut) {
			this(text, sources, left, cut, "", By.CLAUDE);
		}
	}

	/**
	 * Who writes the answers (24.12.2026): Claude with the owner's key for Friends and the owner, its free reserve while Claude cannot, a
	 * free open model for everyone else - the service decides by the role. {@code way}: "claude", "reserve", "free"; {@code model}: its name;
	 * {@code why}: why it was not Claude ("credit", "key" ...), which only the owner is told. A service that says nothing asks Claude.
	 */
	public record By(String way, String model, String why) {
		public static final By CLAUDE = new By("claude", "", "");

		/** From an answer, or the "chat" of the status; an empty way in there: nobody answers before the day is over. */
		static By read(JsonObject o) {
			return o == null || !o.has("by") ? CLAUDE : new By(str(o, "by"), str(o, "model"), str(o, "why"));
		}

		/** "Claude Opus 5.5", "Reserve · GPT-OSS 120B", "Free model · Gemma 4 26B". */
		public String line() {
			return switch (way) {
				case "reserve" -> named("Reserve");
				case "free" -> named("Free model");
				case "" -> "Used up for today";
				default -> model.isEmpty() ? "Claude" : model;
			};
		}

		private String named(String kind) {
			return model.isEmpty() ? kind : kind + " · " + model;
		}

		/** What keeps Claude from the owner and who answers instead; "" when nothing does, and for everyone else. */
		public String trouble() {
			String what = switch (why) {
				case "" -> "";
				case "credit" -> "Claude has no credit left";
				case "spend" -> "Claude's spending limit is reached";
				case "month" -> "Claude's limit for this month is reached";
				case "budget" -> "Today's budget for Claude is used up";
				case "key", "denied" -> "Claude does not take the key";
				case "model" -> "Claude's model is not available";
				default -> "Claude did not answer";
			};
			return what.isEmpty() ? "" : what + (way.equals("reserve") ? " - the reserve answers" : way.equals("free") ? " - the free model answers" : "");
		}

		/** Whether that stays until the owner does something about it. */
		public boolean stuck() {
			return switch (why) {
				case "credit", "spend", "key", "denied", "model" -> true;
				default -> false;
			};
		}
	}

	/** The foot of an answer: who wrote it and what was looked up for it; both may be null or empty. */
	public static String foot(String by, String used) {
		String looked = used == null || used.isEmpty() ? "" : "Looked up: " + used;
		return by == null || by.isEmpty() ? looked : looked.isEmpty() ? by : by + "  ·  " + looked;
	}

	/** A tool of the mod the model wants run: its call id, the tool's name and what it asks. */
	public record Call(String id, String name, JsonObject input) {
		/** A text field of the input, "" when missing. */
		public String arg(String key) {
			JsonElement e = input == null ? null : input.get(key);
			return e != null && e.isJsonPrimitive() ? e.getAsString() : "";
		}
	}

	/** The service waits for the mod: the calls to run, and the talk so far as the service signed it (sent back untouched). */
	public record Need(List<Call> calls, String state, String sig) {
	}

	/** The result of one call. */
	public record Done(String id, String text) {
	}

	/**
	 * The talk so far for the model: only questions that got a real answer (failed ones and notes stay out), the newest first kept,
	 * then the new question. Routes are left out of old answers (the model does not need hundreds of coordinates again).
	 */
	public static List<Turn> history(List<ChatLog.Message> messages, String question) {
		List<Turn> pairs = new ArrayList<>();
		for (int i = 0; i + 1 < messages.size(); i++) {
			ChatLog.Message q = messages.get(i), a = messages.get(i + 1);
			if (!q.user() || a.user() || "error".equals(a.via()) || q.text().isBlank() || a.text().isBlank()) continue;
			String answer = cut(Markdown.forHistory(a.text()), MAX_ASSISTANT);
			i++;
			if (answer.isBlank()) continue;
			pairs.add(new Turn("user", cut(q.text(), MAX_USER)));
			pairs.add(new Turn("assistant", answer));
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

	/** The same with the player who asks (see below), without tools of the mod. */
	public static JsonObject body(String install, String version, String context, List<Turn> turns, String jpegBase64, String player, String profile) {
		return body(install, version, context, turns, jpegBase64, player, profile, List.of(), null);
	}

	/**
	 * The whole question. {@code player} / {@code profile}: the Minecraft name and SkyBlock profile of the one who asks (both may be
	 * null) so the service can read their profile; names the service would turn away are left out. {@code tools}: the tools this mod
	 * can run for the model right now ("skyforge", "skyattribute", "my_items"). {@code game}: the Minecraft version ("26.2") for mod
	 * and pack searches. "fmt":"md" says this mod draws Markdown.
	 */
	public static JsonObject body(String install, String version, String context, List<Turn> turns, String jpegBase64, String player, String profile,
			List<String> tools, String game) {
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
		o.addProperty("fmt", "md");
		if (tools != null && !tools.isEmpty()) {
			JsonArray t = new JsonArray();
			for (String name : tools) t.add(name);
			o.add("tools", t);
		}
		if (game != null && game.matches("\\d{1,2}\\.\\d{1,2}(?:\\.\\d{1,2})?")) o.addProperty("game", game);
		return o;
	}

	/** The body that goes on after the mod ran its tools: the state as it came, and a result for every call. */
	public static JsonObject resume(String install, String version, Need need, List<Done> results) {
		JsonObject o = new JsonObject();
		o.addProperty("v", 1);
		o.addProperty("install", install);
		o.addProperty("mod", version);
		o.addProperty("app", "skyglass");
		o.addProperty("state", need.state());
		o.addProperty("sig", need.sig());
		JsonArray arr = new JsonArray();
		for (Done d : results) {
			JsonObject r = new JsonObject();
			r.addProperty("id", d.id());
			r.addProperty("text", cut(d.text() == null || d.text().isBlank() ? "(nothing)" : d.text(), MAX_RESULT));
			arr.add(r);
		}
		o.add("results", arr);
		return o;
	}

	/** Reads what the service wants from the mod; null when it is an answer (or something else). */
	public static Need need(JsonObject o) {
		if (o == null || !(o.get("need") instanceof JsonArray a)) return null;
		String state = str(o, "state"), sig = str(o, "sig");
		if (state.isEmpty() || sig.isEmpty()) return null;
		List<Call> calls = new ArrayList<>();
		for (JsonElement e : a) {
			if (!(e instanceof JsonObject c)) continue;
			String id = str(c, "id"), name = str(c, "name");
			if (id.isEmpty() || name.isEmpty() || calls.size() >= 8) continue;
			calls.add(new Call(id, name, c.get("input") instanceof JsonObject in ? in : new JsonObject()));
		}
		return calls.isEmpty() ? null : new Need(List.copyOf(calls), state, sig);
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
		return new Answer(t.getAsString(), sources, left(o), o.get("cut") != null && o.get("cut").isJsonPrimitive() && o.get("cut").getAsBoolean(), used(o), By.read(o));
	}

	/** "Wiki · Prices · SkyForge · 4 web searches": what the answer looked up, from the service's "tools", "searches" and "fetches". */
	public static String used(JsonObject o) {
		List<String> parts = new ArrayList<>();
		if (o != null && o.get("tools") instanceof JsonArray a) {
			for (JsonElement e : a) {
				String n = e.isJsonPrimitive() ? toolName(e.getAsString()) : null;
				if (n != null && !parts.contains(n)) parts.add(n);
			}
		}
		int searches = count(o, "searches"), fetches = count(o, "fetches");
		if (searches > 0) parts.add(searches + (searches == 1 ? " web search" : " web searches"));
		if (fetches > 0) parts.add(fetches + (fetches == 1 ? " page read" : " pages read"));
		return String.join(" · ", parts);
	}

	private static String toolName(String tool) {
		return switch (tool) {
			case "wiki" -> "Wiki";
			case "item" -> "Items";
			case "prices" -> "Prices";
			case "skyblock_profile" -> "Profile";
			case "bingo" -> "Bingo";
			case "find_mods" -> "Modrinth";
			case "mining_route" -> "Routes";
			case "skyglass_help" -> "SkyGlass";
			case "skyforge" -> "SkyForge";
			case "skyattribute" -> "SkyAttribute";
			case "my_items" -> "Your items";
			default -> null;
		};
	}

	private static int count(JsonObject o, String key) {
		try {
			return o != null && o.get(key) != null && o.get(key).isJsonPrimitive() ? Math.max(0, o.get(key).getAsInt()) : 0;
		} catch (RuntimeException e) {
			return 0;
		}
	}

	static String str(JsonObject o, String key) {
		JsonElement e = o.get(key);
		return e != null && e.isJsonPrimitive() ? e.getAsString() : "";
	}

	/** Questions left today, or -1 when the answer does not say. */
	public static int left(JsonObject o) {
		try {
			return o != null && o.get("left") != null && o.get("left").isJsonPrimitive() ? o.get("left").getAsInt() : -1;
		} catch (RuntimeException e) {
			return -1;
		}
	}

	/** Whether this player's own questions of the day are used up - not a budget of the service or the day's free answers for everyone. */
	static boolean ownLimit(int status, JsonObject o) {
		if (status != 429 || o == null || !"limit".equals(str(o, "error"))) return false;
		String scope = str(o, "scope");
		return !scope.equals("free") && !scope.endsWith("budget");
	}

	/** The words for a failed question (English, short; the service sends a code). */
	public static String why(int status, JsonObject o) {
		String code = o != null && o.get("code") != null && o.get("code").isJsonPrimitive() ? o.get("code").getAsString() : "";
		String error = o != null && o.get("error") != null && o.get("error").isJsonPrimitive() ? o.get("error").getAsString() : "";
		if (status == 429 && "limit".equals(error)) {
			// 5.12.2026: the service's daily budgets (SkyGlass-Cloud/src/store.js) - each says what helps
			String scope = o != null ? str(o, "scope") : "";
			return switch (scope) {
				case "budget" -> "The AI's budget for today is used up - more tomorrow.";
				case "guest-budget" -> "Today's questions for players who are not signed in are used up - with Roles online you have your own.";
				case "ip-budget" -> "Your connection has used today's AI budget - more tomorrow.";
				case "free" -> "The free AI answers of today are used up - more tomorrow.";
				default -> "That was all questions for today - more tomorrow.";
			};
		}
		if (status == 429 && "slow".equals(error)) return "Too many questions at once - wait a minute.";
		if ("off".equals(error)) {
			String msg = o.get("message") != null && o.get("message").isJsonPrimitive() ? o.get("message").getAsString() : "";
			return msg.isBlank() ? "SkyGlass AI is paused right now." : msg;
		}
		if (status == 400 && error.startsWith("unknown field")) return "The SkyGlass service is older than this build - try again in a little while.";
		return switch (code) {
			case "rate", "busy" -> "The AI is busy right now - try again in a minute.";
			case "timeout" -> "No answer in time - try again.";
			case "refused" -> "The AI did not answer that one.";
			case "state" -> "That took too long - ask again.";
			default -> status == 0 ? "Could not reach the SkyGlass service." : "Something went wrong (" + status + ") - try again.";
		};
	}

	private static String cut(String s, int max) {
		return s.length() <= max ? s : s.substring(0, max);
	}
}
