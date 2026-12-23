package dev.skyglass.party;

import com.google.gson.JsonObject;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.party.PartyList.Defs;
import dev.skyglass.party.PartyList.Need;
import dev.skyglass.party.PartyList.Party;
import dev.skyglass.social.People;
import dev.skyglass.ui.Ui;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * SBO's party finder, seen from SkyGlass (6.4, asked for): the parties SBO players have listed, and asking a leader for a place - no parties of our own.
 *
 * <p>The list is what SBO's service shows everybody without a key. It is only asked for while the window is open, and nothing about you goes along. A place is
 * asked for the way SBO itself does when a leader is not connected to its service: one whisper that the leader's SBO reads, checks and answers with an invite.
 * Before that SBO is asked for your numbers by your name - as its own mod does -, so no leader is bothered in vain.
 */
public final class PartyBoard {
	private PartyBoard() {
	}

	private static final String API = "https://api.skyblockoverhaul.com/pf/";
	static final long EVERY = 15_000;
	private static final long AFTER_ERROR = 30_000, DEFS_FOR = 30 * 60_000, MINE_FOR = 10 * 60_000, AGAIN = 30_000, WAITS = 5 * 60_000, AT_ONCE = 2 * 60_000;
	/** No answer of this service is anywhere near as long; a longer one is not read to its end. */
	private static final long LONGEST = 4L << 20;

	private static HttpClient http;

	/** What the window shows; all of it belongs to the game's thread. */
	private static Defs defs;
	private static List<Party> parties = List.of();
	private static String error = "", defsError = "";
	private static long defsAt, loadedAt, nextAt;
	private static boolean loading, loadingDefs;

	/** Your own numbers as SBO keeps them, asked for with your name when you ask for a place or for what fits you. */
	private static JsonObject mine;
	private static String mineOf = "";
	private static long mineUntil;
	private static final List<Runnable> WANT_MINE = new ArrayList<>();

	/** A place asked for: whom, as what, when. */
	static final class Ask {
		final String leader;
		long at;
		boolean invited;

		Ask(String leader, long at) {
			this.leader = leader;
			this.at = at;
		}
	}

	private static final Map<String, Ask> ASKED = new HashMap<>();
	private static Ask last;
	private static String note = "", sureOf = "";
	private static boolean noteBad;
	private static long noteAt, sureAt;

	static Defs defs() {
		return defs;
	}

	static List<Party> parties() {
		return parties;
	}

	/** Why there is nothing to show, or "". */
	static String error() {
		return defs == null ? defsError : error;
	}

	static long loadedAt() {
		return loadedAt;
	}

	static JsonObject mine() {
		return mine;
	}

	static String note(long now) {
		return now - noteAt < 60_000 ? note : "";
	}

	static boolean noteBad() {
		return noteBad;
	}

	private static void say(String text, boolean bad) {
		note = text;
		noteBad = bad;
		noteAt = System.currentTimeMillis();
	}

	// ------------------------------------------------------------------------------------------------ the list

	/** The window is open: loads what is due. Asked every frame. */
	static void look(long now) {
		if (defs == null && !loadingDefs && now >= nextAt || defs != null && now - defsAt > DEFS_FOR && !loadingDefs) {
			loadingDefs = true;
			defsAt = now;
			ask("categories", null, (d, why) -> {
				loadingDefs = false;
				defsError = why;
				if (d != null) defs = PartyList.defs(d);
			});
		}
		if (!loading && now >= nextAt) load(now);
	}

	/** The button for it: at most every three seconds. */
	static void again(long now) {
		if (!loading && now - loadedAt > 3000) load(now);
	}

	private static void load(long now) {
		loading = true;
		nextAt = now + EVERY;
		ask("parties", null, (d, why) -> {
			loading = false;
			error = why;
			long at = System.currentTimeMillis();
			if (d == null) {
				nextAt = at + AFTER_ERROR;
				return;
			}
			parties = PartyList.parties(d);
			loadedAt = at;
		});
	}

	/** Your own numbers, when they are not there or old; then {@code then} runs - also when there are none to be had. */
	static void mine(Runnable then) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		String me = mc.player.getGameProfile().name();
		if (me.equals(mineOf) && System.currentTimeMillis() < mineUntil) {
			then.run();
			return;
		}
		WANT_MINE.add(then);
		if (WANT_MINE.size() > 1) return; // the answer is on its way
		JsonObject who = new JsonObject();
		who.addProperty("name", me);
		ask("player/stats", who.toString(), (d, why) -> {
			mine = d;
			mineOf = me;
			mineUntil = System.currentTimeMillis() + (d == null ? AFTER_ERROR : MINE_FOR);
			List<Runnable> want = List.copyOf(WANT_MINE);
			WANT_MINE.clear();
			for (Runnable r : want) r.run();
		});
	}

	/** You want to see what fits you. */
	static void fits() {
		mine(() -> {
			if (mine == null) say("SBO has no numbers of you right now.", true);
		});
	}

	/** One question to SBO's service, answered on the game's thread: the data, or null and why. */
	private static void ask(String path, String body, BiConsumer<JsonObject, String> then) {
		if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
		HttpRequest.Builder r = HttpRequest.newBuilder(URI.create(API + path)).timeout(Duration.ofSeconds(15)).header("User-Agent", "SkyGlass (Fabric mod)").header("Accept", "application/json");
		if (body == null) r.GET();
		else r.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body));
		http.sendAsync(r.build(), HttpResponse.BodyHandlers.limiting(HttpResponse.BodyHandlers.ofString(), LONGEST)).handle((got, wrong) -> {
			JsonObject d = got == null ? null : PartyList.data(got.body());
			String why = d != null ? "" : got == null ? "SBO's service does not answer." : got.statusCode() == 429 ? "SBO's service wants a break." : "SBO's service said no (" + got.statusCode() + ").";
			if (d == null) SkyGlass.LOGGER.info("SBO party finder, {}: {}", path, wrong == null ? why : wrong.toString());
			Minecraft.getInstance().execute(() -> then.accept(d, why));
			return null;
		});
	}

	// ------------------------------------------------------------------------------------------------ asking for a place

	private static boolean onServer() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && mc.getConnection() != null && BoardReader.onHypixel();
	}

	/** Seconds until this leader can be asked again; 0: now. */
	static int wait(Party p, long now) {
		Ask a = ASKED.get(p.leader().toLowerCase(Locale.ROOT));
		return a == null || now - a.at >= AGAIN ? 0 : (int) ((AGAIN - (now - a.at) + 999) / 1000);
	}

	/** Whether this leader was asked and may still answer. */
	static boolean asked(Party p, long now) {
		Ask a = ASKED.get(p.leader().toLowerCase(Locale.ROOT));
		return a != null && now - a.at < WAITS;
	}

	static boolean invited(Party p) {
		Ask a = ASKED.get(p.leader().toLowerCase(Locale.ROOT));
		return a != null && a.invited;
	}

	/** You want in ({@code role}: as what, or empty). */
	static void join(Party p, String role) {
		long now = System.currentTimeMillis();
		if (!onServer()) {
			say("Join Hypixel first.", true);
			return;
		}
		int left = wait(p, now);
		if (left > 0) {
			say(p.leader() + " was just asked. Again in " + left + " s.", true);
			return;
		}
		if (last != null && now - last.at < 3000) { // Hypixel does not like quick commands
			say("One after the other - again in a moment.", true);
			return;
		}
		if (!People.party().isEmpty() && !(sureOf.equals(p.id()) && now - sureAt < 10_000)) {
			sureOf = p.id();
			sureAt = now;
			say("You are in a party. Leave it first - or click again to ask anyway.", true);
			return;
		}
		say("Looking whether you fit ...", false);
		mine(() -> {
			Map<String, com.google.gson.JsonElement> own = PartyList.mine(mine, p);
			List<Need> no = defs == null || own == null ? List.of() : PartyList.needs(defs, p, own).stream().filter(n -> n.have() < 0).toList();
			if (no.isEmpty()) send(p.leader(), role);
			else say("You do not fit: " + String.join(", ", no.stream().map(n -> n.text() + (n.yours().isEmpty() ? "" : " (you: " + n.yours() + ")")).toList()), true);
		});
	}

	/** The whisper SBO reads. What stands before "join party request" is free: it says honestly who asks. */
	static String words(String leader, String role, UUID id) {
		return "msg " + leader + " [SkyGlass] join party request - id:" + id + (role.matches("[a-z0-9_]{1,32}") ? " role:" + role : "");
	}

	private static void send(String leader, String role) {
		if (!onServer() || !PartyList.NAME.matcher(leader).matches()) return;
		long now = System.currentTimeMillis();
		ASKED.values().removeIf(a -> now - a.at > WAITS);
		ASKED.put(leader.toLowerCase(Locale.ROOT), last = new Ask(leader, now));
		Minecraft.getInstance().getConnection().sendCommand(words(leader, role, UUID.randomUUID()));
		say("Asked " + leader + ". Their SBO looks at your numbers and sends the invite.", false);
	}

	/** You take an invite: into the party. */
	static void accept(Party p) {
		if (onServer()) Minecraft.getInstance().getConnection().sendCommand("p accept " + p.leader());
	}

	// ------------------------------------------------------------------------------------------------ the chat

	/** Hypixel sends the invite as one message of several lines; at the start of a line no player can write it. */
	private static final Pattern INVITE = Pattern.compile("(?m)^(?:\\[[^\\]]{1,12}] )?(\\w{2,16}) has invited you to join their party!");
	private static final Pattern JOINED = Pattern.compile("^You have joined (?:\\[[^\\]]{1,12}] )?(\\w{2,16})(?:'s|') party!");
	private static final Pattern NOT_REACHED = Pattern.compile("^(?:That player is not online!|You can(?:not|'t) message th(?:is|at) player.*|Can't find a player by the name of .*|You are sending commands too fast.*|You are (?:currently )?muted.*)$");
	private static final Pattern TOLD = Pattern.compile("^To (?:\\[[^\\]]{1,12}] )?(\\w{2,16}): \\[SkyGlass] join party request - id:.*$");

	/** Who invites you in this line, or null. */
	static String inviter(String line) {
		Matcher m = INVITE.matcher(line);
		return m.find() ? m.group(1) : null;
	}

	/** Every chat line (combat/Alerts): an invite from a leader you asked, and what became of your whisper. */
	public static void onChat(String t) {
		if (ASKED.isEmpty()) return;
		long now = System.currentTimeMillis();
		String who = t.contains("invited you") ? inviter(t) : null;
		if (who != null) {
			Ask a = ASKED.get(who.toLowerCase(Locale.ROOT));
			if (a == null || now - a.at > WAITS || a.invited) return;
			a.invited = true;
			// #full
			if (GlassConfig.get().partyAccept && now - a.at < AT_ONCE) { // later than that you may be busy with something else
				takeByItself(a.leader);
				return;
			}
			// #end
			say(a.leader + " invited you!", false);
			LuckShow.alert(a.leader + " invited you", "Click the line in the chat to join", Ui.GREEN);
			return;
		}
		Matcher m = JOINED.matcher(t);
		if (m.find()) {
			if (ASKED.containsKey(m.group(1).toLowerCase(Locale.ROOT))) say("You are in the party of " + m.group(1) + ".", false);
			ASKED.clear();
			return;
		}
		if (last != null && now - last.at < 4000 && !last.invited && NOT_REACHED.matcher(t).matches()) {
			say(last.leader + " was not reached: " + t, true);
			ASKED.remove(last.leader.toLowerCase(Locale.ROOT));
		}
	}

	// #full
	/** The invite of a leader you asked yourself is taken at once, as SBO does it for its players. */
	private static void takeByItself(String leader) {
		if (!onServer()) return;
		say(leader + " invited you - joining ...", false);
		Minecraft.getInstance().getConnection().sendCommand("p accept " + leader);
	}
	// #end

	/** Your own whisper in words instead of its number, or null for any other line. */
	public static Component rewrite(String plain) {
		if (!plain.startsWith("To ") || !plain.contains("join party request")) return null;
		Matcher m = TOLD.matcher(plain);
		return !m.matches() ? null : Component.literal("Asked ").withStyle(s -> s.withColor(Ui.SECONDARY & 0xFFFFFF))
				.append(Component.literal(m.group(1)).withStyle(s -> s.withColor(Ui.BLUE)))
				.append(Component.literal(" for a place in the party").withStyle(s -> s.withColor(Ui.SECONDARY & 0xFFFFFF)));
	}
}
