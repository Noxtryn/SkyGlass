package dev.skyglass.pace;

import dev.skyglass.SkyGlass;
import dev.skyglass.debug.DebugLog;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

/**
 * The one beat of SkyGlass (27.12.2026): everything it does per tick runs from here, in the order it was registered. Before, 130 classes hung on
 * Fabric's event one by one: nobody could say what they cost, and one that threw took the game with it. Now each is measured ({@link Cost}) and
 * runs on its own: a part that fails {@value #TRIES} times in a row rests for half a minute and then tries again.
 */
public final class Beat {
	private Beat() {
	}

	static final int TRIES = 3, REST = 600;

	static final class Task {
		final String name;
		final Consumer<Minecraft> run;
		final Cost.Part cost;
		int failures, rest;

		Task(String name, Consumer<Minecraft> run) {
			this.name = name;
			this.run = run;
			cost = Cost.part(Cost.Kind.TICK, name);
		}

		void run(Minecraft mc) {
			if (rest > 0) {
				rest--;
				return;
			}
			long t = Cost.clock.getAsLong();
			try {
				run.accept(mc);
				failures = 0;
			} catch (RuntimeException | LinkageError e) {
				if (++failures == 1) SkyGlass.LOGGER.warn("\"{}\" failed in a tick", name, e);
				DebugLog.error("pace.Beat:" + name, e);
				if (failures >= TRIES) {
					failures = 0;
					rest = REST;
				}
			} finally {
				cost.add(Cost.clock.getAsLong() - t);
			}
		}
	}

	private static List<Task> start, end;
	private static int phase;

	/** At the end of every tick. */
	public static void end(String name, Consumer<Minecraft> run) {
		if (end == null) {
			List<Task> list = end = new ArrayList<>();
			ClientTickEvents.END_CLIENT_TICK.register(mc -> {
				Cost.turn();
				run(list, mc);
			});
		}
		end.add(new Task(name, run));
	}

	/** At the start of every tick. */
	public static void start(String name, Consumer<Minecraft> run) {
		if (start == null) {
			List<Task> list = start = new ArrayList<>();
			ClientTickEvents.START_CLIENT_TICK.register(mc -> run(list, mc));
		}
		start.add(new Task(name, run));
	}

	/** What is registered from here on runs after what others have hung on Fabric's event until now: called around the extra parts, so their place stays. */
	public static void split() {
		start = null;
		end = null;
	}

	/** Where a class's own tick counter starts: every class somewhere else, so what looks around twice a second does not all do it in the same tick. */
	public static int phase() {
		return phase++;
	}

	static void run(List<Task> list, Minecraft mc) {
		for (int i = 0; i < list.size(); i++) list.get(i).run(mc);
	}
}
