package dev.skyglass.hud;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

/**
 * (11.12.2026, ordered by the owner) The player's Discord status while they play SkyBlock: two lines each player chooses (the island, the
 * place on it, the purse, a text of their own or nothing), the time since they joined, and a button to SkyGlass. Spoken to the Discord app
 * on this computer through its local pipe (Discord's "RPC" over IPC, no library, nothing over the internet from here). Needs a Discord
 * application's id: SkyGlass's own once the owner has made it ({@link #APP_ID}), or one a player sets with /sg discord app &lt;id&gt; for a
 * status that is all theirs. Off by default; Windows' pipe and, on Linux and macOS, Discord's socket file.
 */
public final class DiscordStatus {
	private DiscordStatus() {
	}

	/** SkyGlass's Discord application (Discord Developer Portal); empty until the owner has made it - then a player's own id is needed. */
	static final String APP_ID = "";

	public static final String[] LINES = {"Island", "Place", "Purse", "Own text", "Nothing"};

	private static RandomAccessFile pipe;
	private static String connectedFor = "";
	private static long joinedAt, nextTry, nextSend;
	private static String lastSent = "";
	private static volatile boolean busy;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(DiscordStatus::tick);
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> close());
	}

	/** The id in use: the player's own, else SkyGlass's ("" = none, the status stays off). */
	public static String appId() {
		String own = GlassConfig.get().discordAppId == null ? "" : GlassConfig.get().discordAppId.strip();
		return own.isEmpty() ? APP_ID : own;
	}

	private static void tick(Minecraft mc) {
		GlassConfig cfg = GlassConfig.get();
		boolean onSkyBlock = mc.player != null && BoardReader.state() != null;
		String id = appId();
		if (!cfg.discordStatus || id.isEmpty() || !onSkyBlock) {
			if (pipe != null) clear();
			if (!onSkyBlock) joinedAt = 0;
			return;
		}
		if (joinedAt == 0) joinedAt = System.currentTimeMillis();
		long now = System.currentTimeMillis();
		if (busy || now < nextSend) return;
		nextSend = now + 15_000; // looked at every 15 s: Discord takes at most five changes in twenty seconds
		JsonObject activity = activity(cfg);
		String text = activity.toString();
		if (text.equals(lastSent) && pipe != null) return; // nothing new
		if (pipe == null && now < nextTry) return;
		busy = true;
		Thread t = new Thread(() -> {
			try {
				if (pipe == null || !id.equals(connectedFor)) connect(id);
				if (pipe != null) {
					send(1, frame(activity));
					lastSent = text;
				}
			} catch (Exception e) {
				drop();
			} finally {
				busy = false;
			}
		}, "SkyGlass Discord status");
		t.setDaemon(true);
		t.start();
	}

	/** What the status says now, from the board. */
	static JsonObject activity(GlassConfig cfg) {
		JsonObject a = new JsonObject();
		String details = line(cfg.discordTop, cfg), state = line(cfg.discordBottom, cfg);
		if (!details.isEmpty()) a.addProperty("details", clip(details));
		if (!state.isEmpty()) a.addProperty("state", clip(state));
		JsonObject times = new JsonObject();
		times.addProperty("start", joinedAt / 1000);
		a.add("timestamps", times);
		JsonObject assets = new JsonObject();
		assets.addProperty("large_image", "skyglass");
		assets.addProperty("large_text", "SkyGlass " + SkyGlass.version());
		a.add("assets", assets);
		if (cfg.discordButton) {
			JsonArray buttons = new JsonArray();
			JsonObject b = new JsonObject();
			b.addProperty("label", "Get SkyGlass");
			b.addProperty("url", "https://noxtryn.github.io/SkyGlass/");
			buttons.add(b);
			a.add("buttons", buttons);
		}
		return a;
	}

	private static String line(int choice, GlassConfig cfg) {
		BoardState st = BoardReader.state();
		Island isl = BoardReader.island();
		return switch (choice) {
			case 0 -> isl == Island.UNKNOWN ? "Playing SkyBlock" : "In " + isl.display;
			case 1 -> st == null || st.location.isBlank() ? "" : st.location.strip();
			case 2 -> {
				BoardState.Entry purse = st == null ? null : st.stats.get(BoardState.Stat.PURSE);
				yield purse == null ? "" : "Purse: " + purse.value();
			}
			case 3 -> cfg.discordText == null ? "" : cfg.discordText.strip();
			default -> "";
		};
	}

	private static String clip(String s) {
		return s.length() > 120 ? s.substring(0, 119) + "…" : s;
	}

	private static JsonObject frame(JsonObject activity) {
		JsonObject args = new JsonObject();
		args.addProperty("pid", ProcessHandle.current().pid());
		if (activity != null) args.add("activity", activity);
		JsonObject o = new JsonObject();
		o.addProperty("cmd", "SET_ACTIVITY");
		o.add("args", args);
		o.addProperty("nonce", UUID.randomUUID().toString());
		return o;
	}

	private static void connect(String id) throws Exception {
		drop();
		nextTry = System.currentTimeMillis() + 30_000; // Discord closed: try again in half a minute
		for (int i = 0; i < 10; i++) {
			String path = pipePath(i);
			if (path == null) return;
			try {
				pipe = new RandomAccessFile(path, "rw");
				break;
			} catch (Exception ignored) {
				// not this one
			}
		}
		if (pipe == null) return;
		JsonObject hello = new JsonObject();
		hello.addProperty("v", 1);
		hello.addProperty("client_id", id);
		send(0, hello);
		connectedFor = id;
	}

	/** Windows: the named pipe; elsewhere Discord's socket file is not a plain file Java can open - the status stays off there. */
	private static String pipePath(int i) {
		return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win") ? "\\\\.\\pipe\\discord-ipc-" + i : null;
	}

	/** One message: its kind and length (little endian), then the JSON; Discord's answer is read and dropped. */
	private static synchronized void send(int op, JsonObject body) throws Exception {
		if (pipe == null) return;
		byte[] json = body.toString().getBytes(StandardCharsets.UTF_8);
		ByteBuffer b = ByteBuffer.allocate(8 + json.length).order(ByteOrder.LITTLE_ENDIAN);
		b.putInt(op).putInt(json.length).put(json);
		pipe.write(b.array());
		byte[] head = new byte[8];
		pipe.readFully(head);
		int len = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN).getInt(4);
		if (len > 0 && len < 1 << 20) pipe.readFully(new byte[len]);
		int answer = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN).getInt(0);
		if (answer == 2) throw new IllegalStateException("Discord closed the connection"); // e.g. an unknown application id
	}

	private static void clear() {
		if (busy) return;
		busy = true;
		Thread t = new Thread(() -> {
			try {
				send(1, frame(null));
			} catch (Exception ignored) {
			} finally {
				drop();
				busy = false;
			}
		}, "SkyGlass Discord status");
		t.setDaemon(true);
		t.start();
	}

	private static synchronized void drop() {
		if (pipe != null) {
			try {
				pipe.close();
			} catch (Exception ignored) {
			}
		}
		pipe = null;
		connectedFor = "";
		lastSent = "";
	}

	private static void close() {
		drop();
	}

	/** /sg discord ...: "app <id>" (the player's own application, "app" alone: SkyGlass's), "text <words>" (their own line). */
	public static String command(String what, String rest) {
		GlassConfig cfg = GlassConfig.get();
		switch (what) {
			case "app" -> {
				String id = rest.strip();
				if (!id.isEmpty() && !id.matches("\\d{17,20}")) return "That is no Discord application id (17 to 20 digits).";
				cfg.discordAppId = id;
				GlassConfig.save();
				nextTry = 0;
				return id.isEmpty() ? (APP_ID.isEmpty() ? "Own application removed - SkyGlass's comes with an update." : "Back to SkyGlass's application.")
						: "Discord status uses your application now.";
			}
			case "text" -> {
				cfg.discordText = rest.length() > 120 ? rest.substring(0, 120) : rest;
				GlassConfig.save();
				nextSend = 0;
				return "Your own line: " + (cfg.discordText.isBlank() ? "(empty)" : cfg.discordText);
			}
			default -> {
				return "Use /sg discord app <id> or /sg discord text <words>.";
			}
		}
	}
}
