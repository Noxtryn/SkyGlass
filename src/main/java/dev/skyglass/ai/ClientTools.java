package dev.skyglass.ai;

import dev.skyglass.SkyGlass;
import dev.skyglass.planner.Stock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * The tools SkyGlass runs for the model (AI 16, 30.11.2026, the owner: "SkyForge Auto Planer machen, SkyAttribute nutzen"): Claude
 * asks, the service hands the call to the mod, the mod answers from what only it knows - SkyForge's planner, SkyAttribute's planner
 * (both through their bridge, "ask:&lt;sentence&gt;") and where the player's items lie. A planner only proposes a change, the player
 * applies it with the button under the answer ({@link #apply}). Since 4.25 the AI also works the mod itself ({@link ModActions}):
 * those changes are made at once, each leaves a line with Undo, and a window opens only by the player's click. Runs on the client
 * thread.
 */
public final class ClientTools {
	private ClientTools() {
	}

	/** A change a planner proposed while answering: which mod, its name, and what would change. */
	public record Proposal(String mod, String name, String text) {
	}

	private static final String[] PLANNERS = {"skyforge", "skyattribute"};
	/** The proposals of the question that is on its way. */
	private static final List<Proposal> proposed = new ArrayList<>();
	/** The kinds of lines the mod's own tools leave: a change already made (Undo), and a window to open. */
	static final String DONE = "mod-done", WINDOW = "mod-window";
	/** What belongs to those lines: how to take a change back, or how to make the window. By identity: two alike lines stay two. */
	private static final Map<Proposal, Runnable> backs = new java.util.IdentityHashMap<>();
	private static final Map<Proposal, java.util.function.Function<net.minecraft.client.gui.screens.Screen, net.minecraft.client.gui.screens.Screen>> windows = new java.util.IdentityHashMap<>();

	static void done(String name, String text, Runnable back) {
		Proposal p = new Proposal(DONE, name, text);
		synchronized (proposed) {
			if (backs.size() > 200) backs.clear();
			backs.put(p, back);
			proposed.add(p);
		}
	}

	static void window(String title, java.util.function.Function<net.minecraft.client.gui.screens.Screen, net.minecraft.client.gui.screens.Screen> make) {
		Proposal p = new Proposal(WINDOW, title, "");
		synchronized (proposed) {
			if (windows.size() > 200) windows.clear();
			proposed.removeIf(x -> x.mod().equals(WINDOW) && x.name().equals(title));
			windows.put(p, make);
			proposed.add(p);
		}
	}

	/** The window of a line, opened over {@code parent}; null when it is gone. */
	public static net.minecraft.client.gui.screens.Screen screen(Proposal p, net.minecraft.client.gui.screens.Screen parent) {
		synchronized (proposed) {
			var make = windows.get(p);
			return make == null ? null : make.apply(parent);
		}
	}

	/** The tools this build can run right now (sent with every question). */
	public static List<String> offered() {
		List<String> out = new ArrayList<>();
		for (String mod : PLANNERS) if (canAsk(AiTools.of(mod))) out.add(mod);
		out.add("my_items");
		out.add(RouteTools.NAME);
		if (ModActions.allowed()) out.addAll(ModActions.NAMES);
		return out;
	}

	private static boolean canAsk(AiTools.Tool t) {
		return t != null && Boolean.TRUE.equals(bridge(t, "ask"));
	}

	private static Object bridge(AiTools.Tool t, String op) {
		try {
			return t.bridge().apply(op);
		} catch (RuntimeException | LinkageError e) {
			SkyGlass.LOGGER.warn("SkyGlass AI: {} did not answer \"{}\"", t.mod(), op.length() > 40 ? op.substring(0, 40) : op, e);
			return null;
		}
	}

	/** A new question: what the planners proposed for the last one is dropped. */
	public static void begin() {
		RouteTools.begin();
		synchronized (proposed) {
			proposed.clear();
		}
		for (String mod : PLANNERS) {
			AiTools.Tool t = AiTools.of(mod);
			if (canAsk(t)) bridge(t, "ask-begin");
		}
	}

	/**
	 * Runs the calls of one round; every call gets a result (the service needs one for each). Called on the client thread: every tool
	 * is started here, in order. A planner may work its answer out on its own thread (SkyAttribute's fusion plans) - the future is
	 * done when all of them are.
	 */
	public static CompletableFuture<List<ChatRequest.Done>> run(List<ChatRequest.Call> calls) {
		List<CompletableFuture<String>> parts = new ArrayList<>();
		for (ChatRequest.Call c : calls) {
			CompletableFuture<String> one;
			try {
				one = switch (c.name()) {
					case "skyforge", "skyattribute" -> planner(c.name(), c.arg("say"));
					case "my_items" -> CompletableFuture.completedFuture(items(c.arg("name")));
					case RouteTools.NAME -> route(c);
					case ModActions.SETTINGS, ModActions.HUD, ModActions.ROUTE, ModActions.OPEN -> CompletableFuture.completedFuture(
							ModActions.allowed() ? ModActions.run(c) : "The player has switched off that SkyGlass AI works the mod (Settings > SkyGlass AI).");
					default -> CompletableFuture.completedFuture("This mod has no tool called " + c.name() + ".");
				};
			} catch (RuntimeException | LinkageError e) {
				SkyGlass.LOGGER.warn("SkyGlass AI: tool {} failed", c.name(), e);
				one = CompletableFuture.completedFuture("The tool failed in the mod (" + e.getClass().getSimpleName() + "). Go on without it.");
			}
			parts.add(one.exceptionally(e -> "The tool failed in the mod. Go on without it."));
		}
		return CompletableFuture.allOf(parts.toArray(new CompletableFuture[0])).thenApply(v -> {
			List<ChatRequest.Done> out = new ArrayList<>();
			for (int i = 0; i < calls.size(); i++) out.add(new ChatRequest.Done(calls.get(i).id(), parts.get(i).join()));
			return out;
		});
	}

	/** What the model sees while a tool runs ("Asking SkyForge"). */
	public static String label(List<ChatRequest.Call> calls) {
		for (ChatRequest.Call c : calls) {
			if (ModActions.is(c.name())) return ModActions.label(c);
			if (c.name().equals(RouteTools.NAME)) return "Checking the waypoint library";
			if (c.name().equals("skyforge")) return "Asking SkyForge";
			if (c.name().equals("skyattribute")) return "Asking SkyAttribute";
		}
		return "Looking through your items";
	}

	private static CompletableFuture<String> route(ChatRequest.Call call) {
		String before = RouteTools.summary();
		return RouteTools.askAsync(call).thenApply(result -> {
			String summary = RouteTools.summary();
			if (!summary.isBlank() && (!summary.equals(before) || result.startsWith("Proposal ready"))) {
				synchronized (proposed) {
					proposed.removeIf(p -> p.mod().equals(RouteTools.NAME));
					proposed.add(new Proposal(RouteTools.NAME, "Waypoints", summary));
				}
			}
			return result;
		});
	}

	private static CompletableFuture<String> planner(String mod, String say) {
		AiTools.Tool t = AiTools.of(mod);
		if (!canAsk(t)) return CompletableFuture.completedFuture("The planner is not in this build of the mod. Answer from the wiki instead.");
		if (say.isBlank()) return CompletableFuture.completedFuture("Say one short English sentence, like \"what is missing\".");
		String name = t.name();
		Object r = bridge(t, "ask:" + (say.length() > 300 ? say.substring(0, 300) : say));
		if (r instanceof CompletableFuture<?> later) return later.thenApply(v -> answer(mod, name, v)); // worked out on the planner's own thread
		return CompletableFuture.completedFuture(answer(mod, name, r));
	}

	/** What a planner said: {"text", "proposed"} (or only a text). A proposal is remembered for the button under the answer. */
	private static String answer(String mod, String name, Object r) {
		if (r instanceof Map<?, ?> m) {
			String text = m.get("text") instanceof String s ? s : "";
			if (m.get("proposed") instanceof String p && !p.isBlank()) {
				synchronized (proposed) {
					proposed.removeIf(x -> x.mod().equals(mod)); // the planner keeps one change per question: its newest text says all of it
					proposed.add(new Proposal(mod, name, p.strip()));
				}
			}
			return text.isBlank() ? name + " gave no answer." : text;
		}
		return r instanceof String s && !s.isBlank() ? s : name + " gave no answer.";
	}

	/** Where an item lies and how many there are, from what SkyGlass has seen (inventory, sacks, the storage pages opened once). */
	static String items(String name) {
		if (name.isBlank()) return "Name the item.";
		String asked = name.strip().toLowerCase(Locale.ROOT);
		if (PROGRESS.contains(asked)) return progress(asked);
		PetFind.Spot spot = PetFind.find(name, "");
		if (spot == null || spot.id() == null || spot.id().isEmpty()) {
			return "SkyGlass has seen no \"" + name + "\" in the inventory, the sacks or the storage pages it knows (Ender Chest and backpacks the player has "
					+ "opened with SkyGlass). It may still lie in a chest on the island or in a storage page that was never opened - say that you cannot see those.";
		}
		String where = Stock.where(spot.id());
		long all = Stock.seen(spot.id());
		return spot.name() + " (" + spot.id() + "): " + (where.isEmpty() ? String.format(Locale.ROOT, "%,d", Math.max(all, spot.count())) + " seen" : where)
				+ ". Counted is what SkyGlass has seen: the inventory now, the sacks as last opened, the Ender Chest and backpack pages as last opened.";
	}

	/** (11.12.2026) What my_items answers with the player's progress instead of one item (the service's tool list stays the same). */
	private static final java.util.Set<String> PROGRESS = java.util.Set.of("progress", "my progress", "collections", "craftable", "can craft", "minions");

	/**
	 * The player's progress as SkyGlass knows it: the next tier of every collection opened once (with what it unlocks), what can be
	 * crafted right now from what SkyGlass has seen, and which minions among it.
	 */
	static String progress(String asked) {
		StringBuilder b = new StringBuilder();
		if (!asked.equals("craftable") && !asked.equals("can craft") && !asked.equals("minions")) {
			String c = dev.skyglass.planner.Collections.summary();
			b.append("Next collection tiers (from the collection menus the player opened):\n")
					.append(c.isEmpty() ? "none known yet - the player has to open a collection's menu once\n" : c);
		}
		List<String> can = new ArrayList<>(), minions = new ArrayList<>();
		for (String id : dev.skyglass.planner.Stock.makeable()) {
			String n = dev.skyglass.planner.ForgeData.name(id);
			(id.contains("_GENERATOR_") ? minions : can).add(n);
		}
		java.util.Collections.sort(can);
		java.util.Collections.sort(minions);
		if (!asked.equals("minions")) b.append("Can craft or forge right now (").append(can.size()).append("): ")
				.append(can.isEmpty() ? "nothing known" : String.join(", ", can.subList(0, Math.min(80, can.size()))) + (can.size() > 80 ? ", ..." : "")).append('\n');
		b.append("Minions that can be crafted or upgraded now: ").append(minions.isEmpty() ? "none" : String.join(", ", minions)).append('\n');
		b.append("Counted from: ").append(dev.skyglass.planner.Stock.sources()).append(". Recipes still locked by a collection are not checked.");
		return b.toString();
	}

	/** The proposals of the question that just got its answer (then forgotten here; the window keeps them with the answer). */
	public static List<Proposal> take() {
		synchronized (proposed) {
			List<Proposal> out = List.copyOf(proposed);
			proposed.clear();
			return out;
		}
	}

	/** Whether the planner still holds this proposal (a newer question or a restart drops it). */
	public static boolean waiting(Proposal p) {
		if (p.mod().equals(WINDOW) || p.mod().equals(DONE)) return false; // nothing a planner holds
		if (p.mod().equals(RouteTools.NAME)) return RouteTools.waiting(p);
		AiTools.Tool t = AiTools.of(p.mod());
		return canAsk(t) && bridge(t, "ask-pending") instanceof String s && s.strip().equals(p.text());
	}

	/** The player pressed the button: the planner makes the change. Returns what it says (one line), or null when nothing waited. */
	public static String apply(Proposal p) {
		if (p.mod().equals(RouteTools.NAME)) return RouteTools.apply(p);
		if (!waiting(p)) return null;
		return bridge(AiTools.of(p.mod()), "ask-apply") instanceof String s && !s.isBlank() ? oneLine(s) : null;
	}

	/** Takes the last applied change back. */
	public static String undo(Proposal p) {
		if (p.mod().equals(DONE)) {
			Runnable back;
			synchronized (proposed) {
				back = backs.remove(p);
			}
			if (back == null) return null;
			back.run();
			return "Taken back: " + p.text();
		}
		if (p.mod().equals(RouteTools.NAME)) return RouteTools.undo(p);
		AiTools.Tool t = AiTools.of(p.mod());
		if (!canAsk(t)) return null;
		return bridge(t, "ask-undo") instanceof String s && !s.isBlank() ? oneLine(s) : null;
	}

	private static String oneLine(String s) {
		String t = s.replaceAll("\\s+", " ").strip();
		return t.length() > 140 ? t.substring(0, 139) + "…" : t;
	}
}
