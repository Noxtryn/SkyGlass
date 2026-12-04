package dev.skyglass.ai;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * What a question is doing while its answer is made (4.23): the steps Claude takes, the summary of its thinking and the text as it
 * grows - fed by the service's events, read by the window every frame. Written on the network thread, read on the game's: every method
 * is synchronized. Pure, no Minecraft (tested).
 */
public final class AiLive {
	static final int MAX_STEPS = 40, MAX_THINKING = 6000, MAX_TEXT = 30000;

	/** One step: what kind, what it says, when it began (ms). */
	public record Step(String kind, String label, long at) {
	}

	/** Everything at one moment; {@code version} changes with every event. */
	public record View(List<Step> steps, String thinking, String text, long version) {
		public boolean empty() {
			return steps.isEmpty() && thinking.isEmpty() && text.isEmpty();
		}
	}

	private final List<Step> steps = new ArrayList<>();
	private final StringBuilder thinking = new StringBuilder(), text = new StringBuilder();
	private long version;
	private View seen;

	public synchronized void reset() {
		steps.clear();
		thinking.setLength(0);
		text.setLength(0);
		version++;
		seen = null;
	}

	/** One event of the service; unknown ones are ignored. */
	public synchronized void event(JsonObject e, long now) {
		switch (string(e, "t")) {
			case "step" -> {
				String label = string(e, "label").strip();
				if (label.isEmpty()) return;
				if (steps.size() >= MAX_STEPS) steps.remove(0);
				steps.add(new Step(string(e, "kind"), label, now));
			}
			case "think" -> {
				thinking.append(string(e, "d"));
				if (thinking.length() > MAX_THINKING) thinking.delete(0, thinking.length() - MAX_THINKING);
			}
			case "text" -> {
				if (text.length() < MAX_TEXT) text.append(string(e, "d"));
			}
			case "reset" -> text.setLength(0);
			default -> {
				return;
			}
		}
		version++;
		seen = null;
	}

	public synchronized View view() {
		if (seen == null) seen = new View(List.copyOf(steps), thinking.toString(), text.toString(), version);
		return seen;
	}

	/** "Searching the wiki: walkers  · 3 s" for each step; a step lasts until the next one (the last until {@code end}). */
	public static List<String> lines(List<Step> steps, long end) {
		List<String> out = new ArrayList<>(steps.size());
		for (int i = 0; i < steps.size(); i++) {
			long until = i + 1 < steps.size() ? steps.get(i + 1).at() : end;
			long seconds = Math.max(0, (until - steps.get(i).at()) / 1000);
			out.add(steps.get(i).label() + (seconds > 0 ? "  · " + seconds + " s" : ""));
		}
		return out;
	}

	/** "4 steps · 23 s" for the head of a finished answer. */
	public static String summary(List<Step> steps, long end) {
		if (steps.isEmpty()) return "";
		long seconds = Math.max(0, (end - steps.get(0).at()) / 1000);
		return steps.size() + (steps.size() == 1 ? " step" : " steps") + (seconds > 0 ? "  · " + seconds + " s" : "");
	}

	/**
	 * Reads the service's event stream ("data: {...}" lines) until the last event: each event goes to {@code each}, the "done" event is
	 * returned - null when the stream ended without one. Comments and anything unreadable are skipped.
	 */
	public static JsonObject read(BufferedReader in, Consumer<JsonObject> each) throws IOException {
		for (String line; (line = in.readLine()) != null;) {
			if (!line.startsWith("data:")) continue;
			JsonObject o;
			try {
				o = JsonParser.parseString(line.substring(5).strip()).getAsJsonObject();
			} catch (RuntimeException e) {
				continue;
			}
			if (string(o, "t").equals("done")) return o;
			each.accept(o);
		}
		return null;
	}

	private static String string(JsonObject o, String key) {
		JsonElement e = o.get(key);
		return e != null && e.isJsonPrimitive() ? e.getAsString() : "";
	}
}
