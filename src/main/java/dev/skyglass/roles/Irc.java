package dev.skyglass.roles;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.skyglass.config.GlassConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * The chat between SkyGlass users (3.8, asked for: "ein IRC Chat ... und eine Meldung, wenn jemand online kommt, mit Rolle"): what
 * someone writes with {@code /sgc <text>} reaches everyone who uses SkyGlass, on any server, with the diamond of their role and their
 * name in its look; and a line tells when a SkyGlass user comes online.
 * <p>
 * It goes through the SkyGlass service: the mod asks every four seconds for what is new (only while you are signed in - Settings >
 * Roles). The service keeps the lines for a day. These are other players' words and their arrival, shown in the chat where chat
 * belongs; SkyGlass itself still writes no lines of its own there.
 */
public final class Irc {
	private Irc() {
	}

	private static final long EVERY_MS = 4000;
	private static long after, polledAt;
	private static boolean busy;
	private static int ticks;

	/** Once a tick (the client thread). */
	public static void tick(Minecraft mc) {
		if (++ticks % 20 != 0) return;
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.ircChat && !cfg.ircOnline || !RolesCloud.signedIn() || mc.player == null || busy) return;
		long now = System.currentTimeMillis();
		if (now - polledAt < EVERY_MS) return;
		polledAt = now;
		busy = true;
		JsonObject body = RolesCloud.base();
		body.addProperty("after", after);
		RolesCloud.ask("/v1/users/chat/poll", body).thenAccept(a -> mc.execute(() -> {
			busy = false;
			if (a.json() != null) got(mc, a.json());
		}));
	}

	private static void got(Minecraft mc, JsonObject o) {
		try {
			boolean first = after == 0;
			if (o.has("last")) after = Math.max(after, o.get("last").getAsLong());
			if (first || !o.has("events")) return;
			String me = mc.getUser().getProfileId().toString().replace("-", "");
			GlassConfig cfg = GlassConfig.get();
			for (JsonElement el : o.getAsJsonArray("events")) {
				JsonObject e = el.getAsJsonObject();
				String uuid = e.get("u").getAsString(), name = e.get("n").getAsString(), kind = e.get("k").getAsString();
				if (uuid.equals(me)) continue; // your own line stands there already; your own arrival is no news to you
				if (!name.matches("\\w{2,16}")) continue;
				Role role = Role.of(e.get("r").getAsString());
				RolesCloud.Entry who = RolesCloud.ofName(name);
				if (who == null) who = new RolesCloud.Entry(null, name, role == null ? Role.NEW : role, new NameStyle());
				if (kind.equals("msg") && cfg.ircChat) show(mc, said(who, NameStyle.clean(e.get("t").getAsString(), 200)));
				else if (kind.equals("on") && cfg.ircOnline) show(mc, online(who));
			}
		} catch (RuntimeException ignored) {
			// an answer that cannot be read tells nothing
		}
	}

	private static MutableComponent head() {
		return Component.literal("SG ").withStyle(ChatFormatting.DARK_GRAY);
	}

	/** "SG ◆ Name: text" - the diamond and the name as everywhere, the words plain. */
	static Component said(RolesCloud.Entry who, String text) {
		return head().append(Badges.styled(who, who.name(), System.currentTimeMillis())).append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
				.append(Component.literal(text).withStyle(ChatFormatting.WHITE));
	}

	/** "SG ◆ Name is online · Elite". */
	static Component online(RolesCloud.Entry who) {
		return head().append(Badges.styled(who, who.name(), System.currentTimeMillis())).append(Component.literal(" is online").withStyle(ChatFormatting.GRAY))
				.append(Component.literal("  ·  " + who.role().title).withStyle(s -> s.withColor(who.role().colorAt(0.5f, 0))));
	}

	private static void show(Minecraft mc, Component line) {
		Badges.own = true; // it has its diamond: the chat's own badge step leaves it alone
		try {
			mc.gui.hud.getChat().addClientSystemMessage(line);
		} finally {
			Badges.own = false;
		}
	}

	/** /sgc text: says it to everyone who uses SkyGlass. The answer is for the one who typed it ("" when it went out). */
	public static String send(String text) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.ircChat) return "The SkyGlass chat is switched off (Settings > Roles).";
		if (!RolesCloud.on()) return "Roles are switched off (Settings > Roles) - the SkyGlass chat needs them.";
		if (!RolesCloud.signedIn()) return "Not signed in yet" + (RolesCloud.problem().isEmpty() ? " - try again in a moment." : ": " + RolesCloud.problem());
		String clean = NameStyle.clean(text, 200);
		if (clean.isEmpty()) return "Nothing to say.";
		JsonObject body = RolesCloud.base();
		body.addProperty("text", clean);
		RolesCloud.Entry me = RolesCloud.ofName(mc.getUser().getName());
		if (me == null) me = new RolesCloud.Entry(mc.getUser().getProfileId(), mc.getUser().getName(), RolesCloud.myRole(), new NameStyle());
		final RolesCloud.Entry self = me;
		RolesCloud.ask("/v1/users/chat/send", body).thenAccept(a -> mc.execute(() -> {
			if (a.error() == null) show(mc, said(self, clean)); // it went out: it stands in your chat too
			else dev.skyglass.gui.LuckShow.say(a.error().contains("429") ? "Too fast - wait a second." : "Not sent: " + a.error(), 0xFF9F0A);
		}));
		return "";
	}
}
