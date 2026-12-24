package dev.skyglass.ai;

import dev.skyglass.SkyGlass;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The chats of SkyGlass AI (30.11.2026): its own ({@code config/skyglass/chats/}, written here) and those of SkyAttribute and SkyForge
 * (read only, from their folders), the projects, and the one question that may be on its way. Used by the window (AiScreen) and
 * by the Agent Pet. Everything runs on the render thread except the request itself; {@link #poll()} takes its answer in.
 */
public final class AiChats {
	public static final String MOD = "skyglass";

	/** One chat in the list: the chat, where it comes from, and whether SkyGlass may change it. */
	public record Item(ChatLog log, String mod, boolean own) {
		public String modName() {
			return switch (mod) {
				case "skyattribute" -> "SkyAttribute";
				case "skyforge" -> "SkyForge";
				default -> "SkyGlass";
			};
		}
	}

	/** The steps an answer of this game session took, by chat id and time (4.23). */
	private static final java.util.Map<String, Steps> STEPS = new java.util.HashMap<>();

	public record Steps(String summary, List<String> lines) {
	}

	private static ChatStore own;
	private static Projects projects;
	private static List<Item> items;
	private static CompletableFuture<AiCloud.Result> pending;
	private static ChatLog pendingChat;
	private static int revision;
	// AI 16 / 4.25: the lines under the answers of this game session (what a planner proposes, what the AI changed, windows to open),
	// by chat id and time, and what became of each
	private static final java.util.Map<String, List<ClientTools.Proposal>> proposed = new java.util.HashMap<>();
	private static final java.util.Map<ClientTools.Proposal, Integer> proposalState = new java.util.IdentityHashMap<>();
	public static final int WAITING = 0, APPLIED = 1, GONE = 2;

	private AiChats() {
	}

	public static ChatStore store() {
		if (own == null) own = new ChatStore(FabricLoader.getInstance().getConfigDir().resolve("skyglass").resolve("chats"));
		return own;
	}

	public static Projects projects() {
		if (projects == null) projects = new Projects(AiCloud.root().resolve("projects.json"));
		return projects;
	}

	/** Changes with every change of the list or a chat (the window lays out anew). */
	public static int revision() {
		return revision;
	}

	/** Every chat of the three mods, the newest first (read once, again after {@link #reload()}). */
	public static List<Item> all() {
		if (items == null) {
			List<Item> out = new ArrayList<>();
			for (ChatLog c : store().list()) out.add(new Item(c, MOD, true));
			for (AiTools.Tool t : AiTools.all()) {
				Path dir = t.chats();
				if (dir == null) continue;
				for (ChatLog c : new ChatStore(dir).list()) out.add(new Item(c, t.mod(), false));
			}
			out.sort(Comparator.comparingLong((Item i) -> i.log().updated()).reversed());
			// the chat whose answer is on its way stays the one in memory: a copy read from disk would never get the answer
			ChatLog waiting = pendingChat;
			if (waiting != null) out.replaceAll(i -> i.own() && i.log().id().equals(waiting.id()) ? new Item(waiting, i.mod(), true) : i);
			items = out;
		}
		return items;
	}

	/** Read the folders again (the window opens: SkyAttribute or SkyForge may have new chats). */
	public static void reload() {
		items = null;
		revision++;
	}

	/** The chats shown: in the project (or all with ""), whose title or text holds the search words. */
	public static List<Item> shown(String project, String search) {
		String q = search == null ? "" : search.strip().toLowerCase(Locale.ROOT);
		List<Item> out = new ArrayList<>();
		for (Item i : all()) {
			if (!project.isEmpty() && !project.equals(projects().of(i.log()))) continue;
			if (!q.isEmpty() && !matches(i.log(), q)) continue;
			out.add(i);
		}
		return out;
	}

	private static boolean matches(ChatLog c, String q) {
		if (c.title().toLowerCase(Locale.ROOT).contains(q)) return true;
		for (ChatLog.Message m : c.messages()) if (m.text().toLowerCase(Locale.ROOT).contains(q)) return true;
		return false;
	}

	/** A new, empty chat of SkyGlass (saved with its first question). */
	public static ChatLog start() {
		return ChatLog.start(MOD, System.currentTimeMillis());
	}

	public static boolean busy() {
		return pending != null;
	}

	/** The chat whose answer is on its way, or null. */
	public static ChatLog waitingFor() {
		return pendingChat;
	}

	/** Asks in {@code chat} (a SkyGlass chat): the question is saved at once, the answer comes with {@link #poll()}. */
	public static boolean ask(ChatLog chat, String text, AiImages.Attached picture) {
		if (pending != null || text == null || text.isBlank()) return false;
		List<ChatRequest.Turn> turns = ChatRequest.history(chat.messages(), text);
		chat.add(new ChatLog.Message("user", text.strip(), System.currentTimeMillis(), null, null, picture == null ? null : List.of(picture.name()), null));
		save(chat);
		pendingChat = chat;
		// a planner holds only what it proposed last: its older buttons go (the AI's own changes keep their Undo)
		proposed.replaceAll((key, lines) -> lines.stream().filter(p -> p.mod().equals(ClientTools.DONE) || p.mod().equals(ClientTools.WINDOW)).toList());
		boolean know = dev.skyglass.config.GlassConfig.get().aiContext;
		String context = know ? AiCloud.context() : "Mod: SkyGlass " + SkyGlass.version() + ".";
		pending = AiCloud.ask(turns, picture == null ? null : picture.base64(), context, know);
		startedAt = System.currentTimeMillis();
		return true;
	}

	private static long startedAt;

	/** When the running question was asked (ms). */
	static long startedAt() {
		return startedAt;
	}

	/** The player's "Stop" under a running question. */
	public static void stop() {
		if (pending != null) AiCloud.stop();
	}

	/** What the answer {@code m} of {@code chat} took, or null (only answers of this game session know it). */
	public static Steps steps(ChatLog chat, ChatLog.Message m) {
		return chat == null ? null : STEPS.get(chat.id() + "@" + m.at());
	}

	private static void keepSteps(ChatLog chat, long at, AiLive.View view, long end) {
		if (view.steps().isEmpty()) return;
		if (STEPS.size() > 200) STEPS.clear();
		STEPS.put(chat.id() + "@" + at, new Steps(AiLive.summary(view.steps(), end), AiLive.lines(view.steps(), end)));
	}

	/** Takes an arrived answer into its chat (render thread). True when something changed. */
	public static boolean poll() {
		if (pending == null || !pending.isDone()) return false;
		AiCloud.Result r = pending.getNow(new AiCloud.Result(null, "Something went wrong - try again."));
		ChatLog c = pendingChat;
		pending = null;
		pendingChat = null;
		long now = System.currentTimeMillis();
		if (r.answer() != null) {
			String text = r.answer().text() + (r.answer().cut() ? " …" : "");
			c.add(new ChatLog.Message("assistant", text, now, "cloud", null, null, r.answer().sources(), r.answer().used(), r.answer().by().line()));
			keepLines(c, now, ClientTools.take());
			keepSteps(c, now, AiCloud.live().view(), now);
		} else if (AiCloud.stopped() && !AiCloud.live().view().text().isBlank()) { // stopped while it was writing: what is there stays
			c.add(new ChatLog.Message("assistant", AiCloud.live().view().text().strip() + " … (stopped)", now, "cloud", null, null, List.of()));
			keepSteps(c, now, AiCloud.live().view(), now);
			keepLines(c, now, ClientTools.take());
		} else {
			c.add(new ChatLog.Message("assistant", r.error(), now, "error", null, null, null));
			keepLines(c, now, ClientTools.take()); // what was changed before the failure keeps its Undo
		}
		save(c);
		AiNotify.arrived(c, r.answer() == null && AiCloud.stopped());
		return true;
	}

	private static void keepLines(ChatLog chat, long at, List<ClientTools.Proposal> lines) {
		if (lines.isEmpty()) return;
		if (proposed.size() > 200) {
			proposed.clear();
			proposalState.clear();
		}
		for (ClientTools.Proposal p : lines) if (p.mod().equals(ClientTools.DONE)) proposalState.put(p, APPLIED);
		proposed.put(chat.id() + "@" + at, lines);
	}

	/** The lines under this answer (only answers of this game session have any). */
	public static List<ClientTools.Proposal> proposals(ChatLog chat, ChatLog.Message m) {
		return chat == null ? List.of() : proposed.getOrDefault(chat.id() + "@" + m.at(), List.of());
	}

	/** {@link #WAITING} for the player's click, {@link #APPLIED}, or {@link #GONE} (undone, or the planner dropped it). */
	public static int state(ClientTools.Proposal p) {
		return proposalState.getOrDefault(p, WAITING);
	}

	/** The player's click on a proposal: applies it, or takes an applied one back. Returns what the planner says, or null. */
	public static String click(ClientTools.Proposal p) {
		int st = state(p);
		if (st == GONE || p.mod().equals(ClientTools.WINDOW)) return null; // a window is opened by the screen itself
		String said = st == WAITING ? ClientTools.apply(p) : ClientTools.undo(p);
		proposalState.put(p, said == null ? GONE : st == WAITING ? APPLIED : GONE);
		revision++;
		return said;
	}

	public static void save(ChatLog c) {
		try {
			store().save(c);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("SkyGlass AI: chat not saved", e);
		}
		reload();
	}

	public static void delete(Item i) {
		if (!i.own()) return;
		try {
			store().delete(i.log());
			projects().forget(i.log());
			projects().save();
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("SkyGlass AI: chat not deleted", e);
		}
		reload();
	}

	public static void saveProjects() {
		try {
			projects().save();
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("SkyGlass AI: projects not saved", e);
		}
		revision++;
	}

	/** The folder of a chat's pictures. */
	public static Path images(Item i) {
		if (i.own()) return store().images();
		AiTools.Tool t = AiTools.of(i.mod());
		Path d = t == null ? null : t.chats();
		return d == null ? store().images() : d.resolve("img");
	}
}
