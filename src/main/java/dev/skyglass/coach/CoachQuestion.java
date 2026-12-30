package dev.skyglass.coach;

import dev.skyglass.ai.ChatRequest;

/**
 * The question "Ask AI" puts into the chat's field: what the page is about and the few numbers an answer needs. The player reads it before it
 * goes out; no name is in it, neither yours nor the profile's. Plain code.
 */
final class CoachQuestion {
	private CoachQuestion() {
	}

	static String about(String page, CoachFacts f, CoachData d) {
		int at = page.indexOf(':');
		String kind = at < 0 ? page : page.substring(0, at), what = at < 0 ? "" : page.substring(at + 1);
		String me = me(f);
		String q = switch (kind) {
			case "goal" -> {
				CoachData.Goal g = d.goals.get(what);
				StringBuilder missing = new StringBuilder();
				for (int i = 0; i < g.parts().size(); i++) {
					if (CoachPlan.part(g.parts().get(i), what, i, f).yes()) continue;
					missing.append(missing.isEmpty() ? "" : "; ").append(g.parts().get(i).text());
				}
				yield "How do I get to this goal as an Ironman: " + g.title() + "?" + (missing.isEmpty() ? "" : " Still open: " + missing + ".") + me;
			}
			case "guide" -> "A question about \"" + d.guides.get(what).title() + "\" (Ironman): ";
			case "area" -> "What should I do next in " + Area.named(what).title + " as an Ironman?" + me;
			case "level" -> "What are the easiest SkyBlock XP I can still get as an Ironman?" + me;
			case "gear" -> "Which gear should I get next as an Ironman?" + me;
			default -> "What should I do next in SkyBlock as an Ironman?" + me;
		};
		return q.length() > ChatRequest.MAX_USER ? q.substring(0, ChatRequest.MAX_USER - 1) + "…" : q;
	}

	/** " I have: SkyBlock Level 143, Mining 42 ..." - the numbers that are known. */
	private static String me(CoachFacts f) {
		StringBuilder b = new StringBuilder();
		number(b, f, "level", "SkyBlock Level");
		number(b, f, "hotm", "HotM");
		number(b, f, "hotf", "HotF");
		for (String s : CoachFacts.SKILLS) number(b, f, "skill." + s, CoachKeys.title(s));
		number(b, f, "cata", "Catacombs");
		number(b, f, "ap", "Accessory Power");
		for (String s : CoachFacts.SLAYERS) number(b, f, "slayer." + s, CoachKeys.title(s) + " Slayer");
		return b.isEmpty() ? "" : " I have " + b + ".";
	}

	private static void number(StringBuilder b, CoachFacts f, String key, String name) {
		double n = f.num(key);
		if (Double.isNaN(n) || n < 1) return;
		b.append(b.isEmpty() ? "" : ", ").append(name).append(' ').append(Need.number(Math.floor(n)));
	}
}
