package dev.skyglass.board;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.gui.Titles;
import dev.skyglass.util.Rx;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

public final class OtherEffects {
	static final String SMOLDERING = "Smoldering Polarization";
	private static final Pattern PESTS = Pattern.compile("^YUM! .*Pests will now spawn (\\d)x less .* for the next (\\d+)m!$");
	private static final Map<String, OtherEffects.Gain> LINES = Map.of(
		"You ate a Re-heated Gummy Polar Bear!",
		new OtherEffects.Gain("Smoldering Polarization", 60, true),
		"BUFF! You have gained Mushed Glowy Tonic I!",
		new OtherEffects.Gain("Mushed Glowy Tonic", 60, false),
		"BUFF! You splashed yourself with Wisp's Ice-Flavored Water I!",
		new OtherEffects.Gain("Wisp's Ice-Flavored Water", 5, false),
		"BUFF! You have gained Douce Pluie de Stinky Cheese I!",
		new OtherEffects.Gain("Douce Pluie de Stinky Cheese", 60, false),
		"BUFF! You have gained Harvest Harbinger V!",
		new OtherEffects.Gain("Harvest Harbinger", 25, false),
		"You consumed a Great Spook Potion!",
		new OtherEffects.Gain("Great Spook", 1440, false)
	);
	private static final String CLEARED = "You cleared all of your active effects!";
	private static final int LEAD_S = 60;
	private static int ticks;
	private static int unsaved;
	private static boolean smoldering;
	private static Object world;
	private static long tickAt;
	private static final Set<String> warned = new HashSet<>();
	private static final Pattern TIMED = Pattern.compile("^(.+?)(?: [IVX]+)?\\s*[:(–-]\\s*((?:\\d{1,6}\\s*[dhms]\\s*)+|\\d{1,3}(?::\\d{2}){1,2})\\)?$");

	private OtherEffects() {
	}

	static OtherEffects.Gain gain(String plain) {
		OtherEffects.Gain g = LINES.get(plain);
		if (g == null && plain.startsWith("YUM! ")) {
			Matcher m = PESTS.matcher(plain);
			return m.matches() ? new OtherEffects.Gain("Pest Repellent", Integer.parseInt(m.group(2)), false) : null;
		} else {
			return g;
		}
	}

	static List<String> second(Map<String, Integer> left) {
		return advance(left, 1);
	}

	static List<String> advance(Map<String, Integer> left, int elapsed) {
		List<String> soon = new ArrayList<>();
		Iterator<Entry<String, Integer>> it = left.entrySet().iterator();

		while (it.hasNext()) {
			Entry<String, Integer> e = it.next();
			int previous = e.getValue();
			int s = previous - elapsed;
			if (s <= 0) {
				it.remove();
			} else {
				e.setValue(s);
				if (previous > 60 && s <= 60) {
					soon.add(e.getKey());
				}
			}
		}

		return soon;
	}

	public static void onChat(String t) {
		Map<String, Integer> left = GlassConfig.get().effectSeconds;
		if (t.equals("You cleared all of your active effects!")) {
			left.clear();
			warned.clear();
			GlassConfig.save();
		} else {
			OtherEffects.Gain g = gain(t);
			if (g != null) {
				left.put(g.name(), g.minutes() * 60 + (g.adds() ? left.getOrDefault(g.name(), 0) : 0));
				warned.remove(g.name());
				GlassConfig.save();
			}
		}
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(OtherEffects::tick);
	}

	private static void tick(Minecraft mc) {
		if (++ticks % 20 == 0) {
			BoardState st = mc.player == null ? null : BoardReader.state();
			if (st != null && st.skyblock && !BoardReader.isDemo()) {
				GlassConfig c = GlassConfig.get();
				long now = System.currentTimeMillis();
				int elapsed = world == mc.level && tickAt > 0L ? (int)Math.min(5L, Math.max(0L, (now - tickAt) / 1000L)) : 0;
				if (world != mc.level || tickAt == 0L || elapsed > 0) {
					tickAt = now;
				}

				world = mc.level;
				boolean hadEffects = !c.effectSeconds.isEmpty();
				advance(c.effectSeconds, elapsed);
				syncTab(c.effectSeconds);
				if (hadEffects || !c.effectSeconds.isEmpty()) {
					warned.retainAll(c.effectSeconds.keySet());

					for (Entry<String, Integer> effect : c.effectSeconds.entrySet()) {
						if (effect.getValue() <= 60 && c.otherEffectAlert && warned.add(effect.getKey())) {
							LuckShow.alert(effect.getKey(), effect.getValue() + "s left", 16757844);
						}
					}

					if (++unsaved >= 120 || c.effectSeconds.isEmpty()) {
						unsaved = 0;
						GlassConfig.save();
					}
				}

				boolean here = BoardReader.island() == Island.CRIMSON && (st.location.contains("Smoldering Tomb") || st.location.contains("The Wasteland"));
				if (here && !smoldering && c.gummyAlert && !c.effectSeconds.containsKey("Smoldering Polarization") && !inTab()) {
					Titles.show("NO GUMMY BEAR", "Eat a Re-heated Gummy Polar Bear", 16747084);
				}

				smoldering = here;
			} else {
				world = null;
				tickAt = 0L;
				smoldering = false;
			}
		}
	}

	static Map<String, Integer> timedEffects(List<String> lines) {
		Map<String, Integer> observed = new HashMap<>();

		for (String raw : lines) {
			Matcher m = TIMED.matcher(Rx.noCodes(raw).strip());
			if (m.matches()) {
				String name = m.group(1).strip();
				if (name.equals("Pest Repellent") || !LINES.values().stream().noneMatch(g -> g.name().equals(name))) {
					long seconds = Effects.seconds(m.group(2));
					if (seconds > 0L && seconds <= 604800L) {
						observed.put(name, (int)seconds);
					}
				}
			}
		}

		return observed;
	}

	private static void syncTab(Map<String, Integer> left) {
		TabInfo tab = BoardReader.tab();
		if (tab != null) {
			for (Entry<String, Integer> sample : timedEffects(tab.lines("active effects")).entrySet()) {
				Integer previous = left.get(sample.getKey());
				if (previous == null || Math.abs(previous - sample.getValue()) > 5) {
					left.put(sample.getKey(), sample.getValue());
					if (sample.getValue() > 65) {
						warned.remove(sample.getKey());
					}
				}
			}
		}
	}

	private static boolean inTab() {
		TabInfo tab = BoardReader.tab();
		if (tab == null) {
			return false;
		} else {
			for (String l : tab.lines("active effects")) {
				if (l.contains("Smoldering Polarization")) {
					return true;
				}
			}

			return false;
		}
	}

	record Gain(String name, int minutes, boolean adds) {
	}
}
