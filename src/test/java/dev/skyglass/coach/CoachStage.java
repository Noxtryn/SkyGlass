package dev.skyglass.coach;

import dev.skyglass.events.SbEvents;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;

/** The coach's window for the look test, with made-up players ({@link CoachPeople}): nothing is read from the game and nothing is written. */
public final class CoachStage {
	private CoachStage() {
	}

	/**
	 * {@code page} as the window names it ("home", "goal:hyperion", "find:drill"), behind an @ how far it is scrolled;
	 * {@code who}: 0 middle, 1 late, 2 endgame, 3 nothing known yet.
	 */
	public static Screen screen(String page, int who, int w, int h) {
		CoachStore.memory();
		CoachFacts f = who == 0 ? CoachPeople.mid() : who == 1 ? CoachPeople.late() : who == 2 ? CoachPeople.endgame() : CoachPeople.unknown();
		f.events.clear(); // what the calendar says at this moment, as in the game
		long now = System.currentTimeMillis();
		for (SbEvents.Event e : SbEvents.ALL) {
			List<SbEvents.Slot> next = e.rule().next(now, 1);
			if (!next.isEmpty() && next.get(0).running(now)) f.events.add(e.name());
		}
		if (who < 3) {
			CoachStore.Profile p = CoachStore.profile(f.profile);
			p.goals.addAll(who == 0 ? List.of("hotm-7", "aotv") : List.of("terminator", "ap-1000"));
			p.ticks.put("kat", 1L);
			p.ticks.put("chocolate", 1L);
			p.day = CoachReader.day();
			p.daily.addAll(List.of("fetchur", "kat"));
		}
		CoachScreen s = new CoachScreen(null, f);
		s.width = w;
		s.height = h;
		int at = page.indexOf('@');
		if (at > 0) {
			float down = Float.parseFloat(page.substring(at + 1));
			page = page.substring(0, at);
			s.places.put(page, new float[] {down, down});
		}
		if (page.startsWith("find:")) s.search(page.substring(5));
		else if (page.equals("home")) s.turn(page);
		else s.open(page);
		return s;
	}

	/** Every picture the coach's files name and nobody has: there must be none. */
	public static List<String> missing() {
		CoachData d = CoachData.get();
		List<String> ids = new ArrayList<>(), out = new ArrayList<>();
		for (CoachData.Goal g : d.goals.values()) ids.add(g.icon());
		for (CoachData.Line l : d.gear) for (CoachData.Tier t : l.tiers()) ids.add(t.id());
		for (String id : ids) if (CoachBlocks.picture(id) == null) out.add(id);
		return out;
	}
}
