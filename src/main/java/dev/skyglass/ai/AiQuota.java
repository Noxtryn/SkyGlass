package dev.skyglass.ai;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.skyglass.roles.Role;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The AI questions a day that go with a SkyGlass role (4.21), as the service tells them - the numbers are the service's, nothing is
 * decided here. Pure, no Minecraft (tested).
 *
 * @param limit  the questions a day for who asked; -1 unlimited; 0 not told (an older service)
 * @param role   the role the service counted ("NONE" for someone not signed in)
 * @param tiers  role -> questions a day, for what other roles have
 */
public record AiQuota(int limit, String role, boolean signed, Map<String, Integer> tiers) {
	public static final AiQuota UNKNOWN = new AiQuota(0, "", false, Map.of());

	/** From the "quota" of an answer or the "chat" of the status; {@link #UNKNOWN} when it carries none. */
	public static AiQuota read(JsonElement element) {
		if (!(element instanceof JsonObject o) || !o.has("role") || !o.has("limit")) return UNKNOWN;
		try {
			Map<String, Integer> tiers = new LinkedHashMap<>();
			if (o.get("tiers") instanceof JsonObject t) {
				for (Map.Entry<String, JsonElement> e : t.entrySet()) tiers.put(e.getKey(), e.getValue().getAsInt());
			}
			return new AiQuota(o.get("limit").isJsonNull() ? -1 : o.get("limit").getAsInt(), o.get("role").getAsString(),
					o.has("signed") && o.get("signed").getAsBoolean(), Map.copyOf(tiers));
		} catch (RuntimeException e) {
			return UNKNOWN;
		}
	}

	public boolean known() {
		return limit != 0;
	}

	public boolean unlimited() {
		return limit < 0;
	}

	private static String title(String role) {
		Role r = Role.of(role);
		return r == null ? "" : r.title;
	}

	/** The next role that has more questions than yours, or null (the best one, a given one, or nothing told). */
	public Role better() {
		Role mine = Role.of(role);
		if (mine == null || !mine.earned() || !known() || unlimited()) return null;
		for (Role r = mine.next(); r != null; r = r.next()) {
			Integer n = tiers.get(r.name());
			if (n != null && (n < 0 || n > limit)) return r;
		}
		return null;
	}

	private String count(Role r) {
		Integer n = tiers.get(r.name());
		return n == null ? "" : n < 0 ? "unlimited" : String.valueOf(n);
	}

	/** What stands under the question field. {@code left}: questions left today, -1 when not told or without limit. */
	public String line(int left) {
		if (known() && unlimited()) return "Unlimited questions" + (title(role).isEmpty() ? "" : " · " + title(role));
		if (left < 0) return "";
		if (!known()) return left == 0 ? "No questions left today" : left + (left == 1 ? " question" : " questions") + " left today";
		String of = left == 0 ? "No questions left today" : left + " of " + limit + " left today";
		if (!signed) return of + " · sign in under Roles for more";
		Role next = better();
		return next == null ? of + " · " + title(role) : of + " · " + next.title + ": " + count(next);
	}

	/** The line on the Roles page for a role ("30 a day · Legend: 40"), or "" when the service did not say. */
	public String forRole(Role r) {
		if (tiers.isEmpty() || r == null) return "";
		if (!r.earned()) return "AI questions: unlimited";
		String mine = count(r);
		if (mine.isEmpty()) return "";
		for (Role n = r.next(); n != null; n = n.next()) {
			if (!count(n).equals(mine) && !count(n).isEmpty()) return "AI questions a day: " + mine + "  ·  " + n.title + ": " + count(n);
		}
		return "AI questions a day: " + mine;
	}

	/** The words when the day's questions are used up. */
	public String usedUp() {
		if (known() && !signed) return "That was all questions for today. Sign in under Settings > Roles to have more.";
		Role next = better();
		return next == null ? "That was all questions for today - more tomorrow." : "That was all questions for today - as " + next.title + " you have " + count(next) + ".";
	}
}
