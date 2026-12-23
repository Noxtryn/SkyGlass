package dev.skyglass.party;

import java.util.List;
import net.minecraft.client.gui.screens.Screen;

/** The party finder's window for the look test, with made-up parties: nothing is asked for on the net. */
public final class PartyStage {
	private PartyStage() {
	}

	private static void set(Class<?> of, String name, Object value) throws ReflectiveOperationException {
		var f = of.getDeclaredField(name);
		f.setAccessible(true);
		f.set(null, value);
	}

	/** {@code what}: 0 all parties, 1 with your numbers and a card open, 2 one kind and its parts, 3 nothing there yet. */
	public static Screen screen(int what, int w, int h) throws ReflectiveOperationException {
		long now = System.currentTimeMillis(), later = now - PartySample.NOW;
		set(PartyBoard.class, "defs", PartyList.defs(PartyList.data(PartySample.DEFS)));
		set(PartyBoard.class, "defsAt", now);
		set(PartyBoard.class, "nextAt", Long.MAX_VALUE);
		set(PartyBoard.class, "loadedAt", what == 3 ? 0L : now - 4000);
		set(PartyBoard.class, "defsError", "");
		set(PartyBoard.class, "error", what == 3 ? "SBO's service does not answer." : "");
		set(PartyBoard.class, "mine", what == 1 ? PartyList.data(PartySample.ME) : null);
		List<PartyList.Party> all = what == 3 ? List.of() : PartyList.parties(PartyList.data(PartySample.PARTIES)).stream()
				.map(p -> new PartyList.Party(p.id(), p.type(), p.sub(), p.size(), p.count(), p.note(), p.since() + later, p.asks(), p.settings(), p.openRoles(), p.wantsRoles(), p.members())).toList();
		set(PartyBoard.class, "parties", all);
		set(PartyScreen.class, "kind", what == 2 ? "fishing" : "");
		set(PartyScreen.class, "part", "");
		set(PartyScreen.class, "fits", false);
		PartyScreen s = new PartyScreen(null);
		if (what == 1) {
			var open = PartyScreen.class.getDeclaredField("open");
			open.setAccessible(true);
			open.set(s, "a1");
		}
		s.width = w;
		s.height = h;
		return s;
	}

	/** Puts back what the other tests expect. */
	public static void clear() throws ReflectiveOperationException {
		set(PartyBoard.class, "defs", null);
		set(PartyBoard.class, "parties", List.of());
		set(PartyBoard.class, "mine", null);
		set(PartyBoard.class, "error", "");
		set(PartyBoard.class, "nextAt", 0L);
		set(PartyBoard.class, "loadedAt", 0L);
	}
}
