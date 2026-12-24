package dev.skyglass.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

/**
 * One saved chat in the format all three mods share (SkyGlass, SkyAttribute, SkyForge; SkyGlass AI reads the other two):
 * {@code config/<mod>/chats/<id>.json} =
 * <pre>
 * {"format":"skyglass-chat","version":1,"id":"20261130-153012-a1b2","mod":"skyforge","title":"…","project":"",
 *  "created":1764513012000,"updated":1764513100000,
 *  "messages":[{"role":"user","text":"…","at":…},{"role":"assistant","text":"…","at":…,"via":"cloud","items":["MITHRIL"]}]}
 * </pre>
 * {@code role} is {@code user} or {@code assistant}; {@code via} (answers only) says who answered (rules, local, key, cloud);
 * {@code items} are item ids shown as pictures. SkyGlass also writes {@code images} (file names in {@code chats/img/}) and, on answers,
 * {@code sources} ([{"title","url"}] from the web search), {@code used} (what was looked up) and {@code by} (which model wrote it);
 * SkyAttribute and SkyForge ignore them.
 * Since AI 14 an answer of SkyGlass AI is Markdown ({@link Markdown}) and may be long (24,000 characters; the other two keep 6,000). Readers ignore fields they do not
 * know. Pure Java (no Minecraft), so the tests check it. Same class in SkyAttribute and SkyForge ({@code chat.ChatLog}) - keep them
 * alike.
 */
public final class ChatLog {
	public static final String FORMAT = "skyglass-chat";
	public static final int VERSION = 1;
	public static final int MAX_MESSAGES = 400, MAX_TEXT = 24000, MAX_TITLE = 60, MAX_ITEMS = 24, MAX_USED = 160, MAX_BY = 60;
	private static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9-]{0,47}");
	private static final Pattern IMAGE = Pattern.compile("[a-z0-9][a-z0-9-]{0,63}\\.(?:png|jpg)");
	public static final int MAX_IMAGES = 4, MAX_SOURCES = 8;
	private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);

	/** A web page the answer used. */
	public record Source(String title, String url) {
	}

	/**
	 * {@code used} (answers of SkyGlass AI only): what was looked up for it ("Wiki · Prices · 4 web searches"), or null; {@code by}: who
	 * wrote it ("Claude Opus 5.5", "Free model · Gemma 4 26B"), or null.
	 */
	public record Message(String role, String text, long at, String via, List<String> items, List<String> images, List<Source> sources, String used, String by) {
		public Message {
			used = used == null || used.isBlank() ? null : cap(oneLine(used), MAX_USED);
			by = by == null || by.isBlank() ? null : cap(oneLine(by), MAX_BY);
			role = "assistant".equals(role) ? "assistant" : "user";
			text = cap(text == null ? "" : text, MAX_TEXT);
			via = via == null || via.isBlank() ? null : via;
			items = items == null ? List.of() : List.copyOf(items.size() > MAX_ITEMS ? items.subList(0, MAX_ITEMS) : items);
			images = images == null ? List.of() : images.stream().filter(ChatLog::validImage).limit(MAX_IMAGES).toList();
			sources = sources == null ? List.of() : sources.stream().filter(x -> x != null && x.url() != null && x.url().matches("https?://\\S{3,300}"))
					.map(x -> new Source(cap(x.title() == null || x.title().isBlank() ? x.url() : x.title(), 120), x.url())).limit(MAX_SOURCES).toList();
		}

		public Message(String role, String text, long at, String via, List<String> items, List<String> images, List<Source> sources) {
			this(role, text, at, via, items, images, sources, null, null);
		}

		public Message(String role, String text, long at, String via, List<String> items) {
			this(role, text, at, via, items, null, null, null, null);
		}

		public boolean user() {
			return "user".equals(role);
		}
	}

	private final String id, mod;
	private final long created;
	private String title = "", project = "";
	private long updated;
	private final List<Message> messages = new ArrayList<>();

	public ChatLog(String id, String mod, long created) {
		if (!validId(id)) throw new IllegalArgumentException("bad chat id: " + id);
		this.id = id;
		this.mod = mod == null ? "" : mod;
		this.created = created;
		this.updated = created;
	}

	/** A new chat with a fresh id (time + four random letters, sorts by time). */
	public static ChatLog start(String mod, long now) {
		String rnd = Integer.toHexString(ThreadLocalRandom.current().nextInt(0x1000, 0x10000));
		return new ChatLog(STAMP.format(Instant.ofEpochMilli(now)) + "-" + rnd, mod, now);
	}

	/** Only these ids become file names (no paths, no dots). */
	public static boolean validId(String id) {
		return id != null && ID.matcher(id).matches();
	}

	/** Only these image names (no paths). */
	public static boolean validImage(String name) {
		return name != null && IMAGE.matcher(name).matches();
	}

	public String id() {
		return id;
	}

	public String mod() {
		return mod;
	}

	public long created() {
		return created;
	}

	public long updated() {
		return updated;
	}

	public String title() {
		return title;
	}

	public String project() {
		return project;
	}

	public void title(String t) {
		title = cap(oneLine(t), MAX_TITLE);
	}

	public void project(String p) {
		project = cap(oneLine(p), MAX_TITLE);
	}

	public List<Message> messages() {
		return Collections.unmodifiableList(messages);
	}

	public boolean isEmpty() {
		return messages.isEmpty();
	}

	/** Adds a message; the first question becomes the title. The oldest messages fall out past {@link #MAX_MESSAGES}. */
	public void add(Message m) {
		messages.add(m);
		while (messages.size() > MAX_MESSAGES) messages.remove(0);
		updated = Math.max(updated, m.at());
		if (title.isEmpty() && m.user() && !m.text().isBlank()) title(m.text());
	}

	public void user(String text, long at) {
		add(new Message("user", text, at, null, null));
	}

	public void assistant(String text, long at, String via, List<String> items) {
		add(new Message("assistant", text, at, via, items));
	}

	/** Removes the last message (a question whose answer failed and is asked again). */
	public void dropLast() {
		if (!messages.isEmpty()) messages.remove(messages.size() - 1);
	}

	public JsonObject toJson() {
		JsonObject o = new JsonObject();
		o.addProperty("format", FORMAT);
		o.addProperty("version", VERSION);
		o.addProperty("id", id);
		o.addProperty("mod", mod);
		o.addProperty("title", title);
		o.addProperty("project", project);
		o.addProperty("created", created);
		o.addProperty("updated", updated);
		JsonArray arr = new JsonArray();
		for (Message m : messages) {
			JsonObject j = new JsonObject();
			j.addProperty("role", m.role());
			j.addProperty("text", m.text());
			j.addProperty("at", m.at());
			if (m.via() != null) j.addProperty("via", m.via());
			if (!m.items().isEmpty()) {
				JsonArray it = new JsonArray();
				m.items().forEach(it::add);
				j.add("items", it);
			}
			if (!m.images().isEmpty()) {
				JsonArray im = new JsonArray();
				m.images().forEach(im::add);
				j.add("images", im);
			}
			if (!m.sources().isEmpty()) {
				JsonArray so = new JsonArray();
				for (Source x : m.sources()) {
					JsonObject sj = new JsonObject();
					sj.addProperty("title", x.title());
					sj.addProperty("url", x.url());
					so.add(sj);
				}
				j.add("sources", so);
			}
			if (m.used() != null) j.addProperty("used", m.used());
			if (m.by() != null) j.addProperty("by", m.by());
			arr.add(j);
		}
		o.add("messages", arr);
		return o;
	}

	/** Reads a chat; null when it is not one (other format, newer major version, bad id). Unknown fields are ignored. */
	public static ChatLog fromJson(JsonObject o) {
		if (o == null || !FORMAT.equals(str(o, "format")) || num(o, "version") < 1) return null;
		String id = str(o, "id");
		if (!validId(id)) return null;
		ChatLog c = new ChatLog(id, str(o, "mod"), num(o, "created"));
		c.title(str(o, "title"));
		c.project(str(o, "project"));
		if (o.get("messages") instanceof JsonArray arr) {
			for (JsonElement e : arr) {
				if (!(e instanceof JsonObject j)) continue;
				List<String> items = new ArrayList<>(), images = new ArrayList<>();
				List<Source> sources = new ArrayList<>();
				if (j.get("items") instanceof JsonArray it) for (JsonElement x : it) if (x.isJsonPrimitive()) items.add(x.getAsString());
				if (j.get("images") instanceof JsonArray im) for (JsonElement x : im) if (x.isJsonPrimitive()) images.add(x.getAsString());
				if (j.get("sources") instanceof JsonArray so) for (JsonElement x : so) if (x instanceof JsonObject sj) sources.add(new Source(str(sj, "title"), str(sj, "url")));
				c.messages.add(new Message(str(j, "role"), str(j, "text"), num(j, "at"), str(j, "via"), items, images, sources, str(j, "used"), str(j, "by")));
			}
		}
		while (c.messages.size() > MAX_MESSAGES) c.messages.remove(0);
		c.updated = Math.max(c.created, num(o, "updated"));
		return c;
	}

	private static String str(JsonObject o, String k) {
		JsonElement e = o.get(k);
		return e != null && e.isJsonPrimitive() ? e.getAsString() : "";
	}

	private static long num(JsonObject o, String k) {
		try {
			JsonElement e = o.get(k);
			return e != null && e.isJsonPrimitive() ? e.getAsLong() : 0;
		} catch (NumberFormatException ex) {
			return 0;
		}
	}

	private static String oneLine(String s) {
		return s == null ? "" : s.replaceAll("\\s+", " ").strip();
	}

	private static String cap(String s, int max) {
		return s.length() <= max ? s : s.substring(0, max - 1).stripTrailing() + "…";
	}
}
