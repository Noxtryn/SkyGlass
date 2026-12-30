package dev.skyglass.roles;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.ai.AiCloud;
import dev.skyglass.config.GlassConfig;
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
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;

/**
 * The people who use SkyGlass, from the service (3.4, docs/PARTY-ROLES-PLAN.md R1): who has which role and which look of the name.
 * <ul>
 * <li><b>Signing in</b> is a proof with the account's own chat key: Mojang signed that key for the account, SkyGlass signs a line
 * with it, and the service checks both signatures - then it knows the account is real. Nothing of the session is sent. A token
 * stands for the account for a week.</li>
 * <li><b>The beat</b>, every five minutes while you play: the time played with the mod, your name's look, your Diana numbers, what you
 * wear - what your role and your profile are made of.</li>
 * <li><b>The roster</b>, every five minutes: everyone's role and look in one small list - nothing about who is near you is asked.</li>
 * </ul>
 * All of it with one switch (Settings > Roles > "Show me to other SkyGlass users"); off: nothing is sent and the row is taken away.
 * Nothing here runs on the render thread but the reading of what was fetched.
 */
public final class RolesCloud {
	private RolesCloud() {
	}

	/** Someone on the roster: the account, the name, the role and the look of the name (already cut to what the role may do). */
	public record Entry(UUID id, String name, Role role, NameStyle style) {
	}

	/** One user as the owner's list shows it ({@code visits}: how often they came, 0 when the service does not count it yet). */
	public record Listed(String uuid, String name, Role role, String given, long first, long seen, long play, int visits, String mod) {
	}

	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
	private static final Gson GSON = new Gson();
	private static final long BEAT_MS = 5 * 60_000, ROSTER_MS = 5 * 60_000;

	private static final class LocalStyles {
		static final AccountNameStyles STORE = new AccountNameStyles(GlassConfig.dir().resolve("chroma"));
	}

	private static volatile Map<UUID, Entry> byId = Map.of();
	private static volatile Map<String, Entry> byName = Map.of();
	/** Counts up whenever the roster or your own look changed: what was built from it is built anew. */
	private static volatile int version;
	private static volatile String token;
	private static volatile boolean owner, busy, roleKnown;
	private static volatile Role myRole = Role.NEW;
	private static volatile long first, play, loginAt, beatAt, rosterAt, retryMs = 30_000;
	private static volatile int visits;
	private static volatile List<String> achievements = List.of();
	private static long played, tickAt;
	private static boolean wasOn;
	private static int ticks = dev.skyglass.pace.Beat.phase();

	public static boolean on() {
		return GlassConfig.get().rolesOnline && AiCloud.available() && dev.skyglass.Edition.online();
	}

	public static int version() {
		return version;
	}

	public static boolean signedIn() {
		return token != null;
	}

	/** The sign-in for a request to the SkyGlass service (SkyGlass AI counts your role's questions with it), or null. */
	public static String bearer() {
		return GlassConfig.get().rolesOnline ? token : null;
	}

	public static boolean owner() {
		return owner;
	}

	public static Role myRole() {
		return myRole;
	}

	/** When you first signed in and how long you played with the mod (as the service counts it), in ms. */
	public static long first() {
		return first;
	}

	public static long play() {
		return play + played;
	}

	/** How often you came back to it, as the service counts it (0: it does not say). */
	public static int visits() {
		return visits;
	}

	public static List<String> achievements() {
		return achievements;
	}

	public static Entry of(UUID id) {
		return id == null ? null : byId.get(id);
	}

	public static Entry ofName(String name) {
		return name == null || byName.isEmpty() ? null : byName.get(name.toLowerCase(Locale.ROOT));
	}

	public static boolean any() {
		return !byId.isEmpty();
	}

	private static UUID account() {
		User user = Minecraft.getInstance().getUser();
		return user == null ? null : user.getProfileId();
	}

	static NameStyle nameStyle() {
		return LocalStyles.STORE.style(account());
	}

	/** Your look changed in the settings: save it for your account and send it with the next beat. */
	static void styleChanged(NameStyle style) {
		LocalStyles.STORE.edit(account(), style);
		beatAt = Math.min(beatAt, System.currentTimeMillis() - BEAT_MS + 3000);
		self();
		version++;
	}

	/** You, as the others will see you: put into the roster right away (your own look does not wait for the service). */
	private static void self() {
		Minecraft mc = Minecraft.getInstance();
		User u = mc.getUser();
		if (u == null || u.getProfileId() == null || token == null) return;
		NameStyle style = LocalStyles.STORE.style(u.getProfileId()).allowed(myRole);
		Entry me = new Entry(u.getProfileId(), u.getName(), myRole, style);
		Map<UUID, Entry> ids = new HashMap<>(byId);
		Map<String, Entry> names = new HashMap<>(byName);
		ids.put(me.id(), me);
		names.put(me.name().toLowerCase(Locale.ROOT), me);
		byId = ids;
		byName = names;
	}

	/** Once a tick (the client thread): counts the time played and starts what is due. */
	public static void tick(Minecraft mc) {
		DisplayName.update(mc);
		long now = System.currentTimeMillis();
		if (mc.player != null && tickAt > 0) played += Math.min(2000, now - tickAt);
		tickAt = mc.player != null ? now : 0;
		if (++ticks % 20 != 0) return;
		handOver();
		boolean on = on();
		if (!on) {
			if (wasOn && token != null) leave();
			wasOn = false;
			if (!byId.isEmpty()) {
				byId = Map.of();
				byName = Map.of();
				version++;
			}
			return;
		}
		wasOn = true;
		if (busy) return;
		if (token == null) {
			// 5.8.1: the sign-in of the last game comes back first; else signed in already in the title screen (it needs the account only)
			if (Saved.restore()) return;
			if (now - loginAt > retryMs) login(mc, now);
			return;
		}
		if (mc.player == null) return;
		if (now - beatAt > BEAT_MS) beat(mc, now);
		else if (now - rosterAt > ROSTER_MS) roster(now);
	}

	/** The sign-in SkyAttribute and SkyForge last got ("" = none). */
	private static String handedOver = "";

	/**
	 * 5.2 (5.12.2026): the sign-in goes to SkyAttribute and SkyForge too (bridge "token:"), when it changes - their questions then count
	 * as a signed-in player's, and the service's budget for guests does not stop them. An older tool without "token:" ignores it.
	 */
	private static void handOver() {
		String now = bearer() == null ? "" : bearer();
		if (now.equals(handedOver)) return;
		handedOver = now;
		for (dev.skyglass.ai.AiTools.Tool t : dev.skyglass.ai.AiTools.all()) {
			try {
				t.bridge().apply("token:" + now);
			} catch (RuntimeException | LinkageError e) {
				SkyGlass.LOGGER.info("SkyGlass roles: {} did not take the sign-in ({})", t.mod(), e.toString());
			}
		}
	}

	private static HttpRequest post(String path, JsonObject body) {
		return HttpRequest.newBuilder(URI.create(AiCloud.url() + path)).timeout(Duration.ofSeconds(15))
				.header("Content-Type", "application/json").header("User-Agent", "SkyGlass/" + SkyGlass.version() + " (Fabric mod)")
				.POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(body))).build();
	}

	static JsonObject base() {
		JsonObject o = new JsonObject();
		o.addProperty("v", 1);
		if (token != null) o.addProperty("token", token);
		return o;
	}

	/** Why the last sign-in did not work, in words for the window ("" - it did, or none was tried yet). */
	private static volatile String problem = "";

	public static String problem() {
		return problem;
	}

	/** The line that is signed (the service builds the same one). */
	static String loginLine(String uuid, String name, long ts) {
		return "skyglass-login|" + uuid + "|" + name + "|" + ts;
	}

	/** What a sign-in needs of the account's key: the private half to sign with, and the public half as Mojang signed it. */
	private record Proof(String uuid, java.security.PrivateKey privateKey, java.security.PublicKey key, byte[] keySignature, java.time.Instant expiresAt) {
		static Proof of(net.minecraft.world.entity.player.ProfileKeyPair pair) {
			var d = pair.publicKey().data();
			return new Proof("", pair.privateKey(), d.key(), d.keySignature(), d.expiresAt());
		}
	}

	/** The key SkyGlass asked Mojang for itself - kept in memory only, until it runs out. */
	private static volatile Proof own;

	/**
	 * The account's key when the game has none - a mod such as No Chat Reports switches the game's own off. SkyGlass then asks Mojang
	 * for it over the game's own line (the session goes to Mojang only, as always). The key signs the sign-in and nothing else: no
	 * chat is signed with it, and it is never written to a file. Not on the client thread. null: Mojang gave none.
	 */
	private static Proof ownKey(Minecraft mc, String uuid) {
		Proof have = own;
		if (have != null && have.uuid().equals(uuid) && have.expiresAt().isAfter(java.time.Instant.now().plusSeconds(600))) return have;
		try {
			var r = ((dev.skyglass.mixin.MinecraftKeysAccessor) mc).skyglass$userApiService().getKeyPair();
			if (r == null || r.keyPair() == null || r.publicKeySignature() == null) return null;
			java.nio.ByteBuffer sig = r.publicKeySignature().duplicate();
			byte[] signature = new byte[sig.remaining()];
			sig.get(signature);
			if (signature.length == 0) return null;
			Proof p = new Proof(uuid, net.minecraft.util.Crypt.stringToPemRsaPrivateKey(r.keyPair().privateKey()),
					net.minecraft.util.Crypt.stringToRsaPublicKey(r.keyPair().publicKey()), signature, java.time.Instant.parse(r.expiresAt()));
			own = p;
			return p;
		} catch (Exception | LinkageError e) {
			SkyGlass.LOGGER.info("SkyGlass roles: no key from Mojang ({})", e.toString());
			return null;
		}
	}

	/**
	 * Signs in with the account's own chat key: Mojang signed that key for this account, SkyGlass signs a line with it, and the
	 * service checks both signatures. (3.4 asked Mojang instead, the way a server does - but Mojang does not answer the service's
	 * host at all, so nobody was ever signed in.) Nothing of the session is sent: the public key, Mojang's signature on it, and ours.
	 */
	private static void login(Minecraft mc, long now) {
		User user = mc.getUser();
		if (user == null || user.getProfileId() == null) return;
		loginAt = now;
		busy = true;
		problem = "";
		String name = user.getName(), uuid = user.getProfileId().toString().replace("-", "");
		mc.getProfileKeyPairManager().prepareKeyPair().whenCompleteAsync((pair, err) -> {
			try {
				Proof data = err == null && pair != null && pair.isPresent() ? Proof.of(pair.get()) : ownKey(mc, uuid);
				if (data == null) {
					problem = "No player key from Mojang (an offline account, or Mojang did not answer).";
					throw new IllegalStateException("no key pair");
				}
				long ts = System.currentTimeMillis();
				java.security.Signature signer = java.security.Signature.getInstance("SHA256withRSA");
				signer.initSign(data.privateKey());
				signer.update(loginLine(uuid, name, ts).getBytes(java.nio.charset.StandardCharsets.UTF_8));
				java.util.Base64.Encoder b64 = java.util.Base64.getEncoder();
				JsonObject body = base();
				body.addProperty("uuid", uuid);
				body.addProperty("name", name);
				body.addProperty("ts", ts);
				body.addProperty("expires", data.expiresAt().toEpochMilli());
				body.addProperty("key", b64.encodeToString(data.key().getEncoded()));
				body.addProperty("keySig", b64.encodeToString(data.keySignature()));
				body.addProperty("sig", b64.encodeToString(signer.sign()));
				body.addProperty("mod", SkyGlass.version());
				HttpResponse<String> r = HTTP.send(post("/v1/users/login", body), HttpResponse.BodyHandlers.ofString());
				if (r.statusCode() != 200) {
					problem = why(r.statusCode(), r.body());
					throw new IllegalStateException("status " + r.statusCode());
				}
				JsonObject o = JsonParser.parseString(r.body()).getAsJsonObject();
				token = o.get("token").getAsString();
				problem = "";
				me(o, user.getProfileId(), null);
				Saved.save(user.getProfileId(), token);
				retryMs = 30_000;
				beatAt = System.currentTimeMillis() - BEAT_MS + 5000; // the first beat soon: your look and numbers
				rosterAt = 0;
			} catch (Exception e) {
				if (problem.isEmpty()) problem = "The SkyGlass service could not be reached.";
				retryMs = Math.min(5 * 60_000, retryMs * 2); // later, but within minutes (5.8.1: was half an hour)
				SkyGlass.LOGGER.info("SkyGlass roles: sign-in failed ({}): {}", e.getMessage(), problem);
			} finally {
				busy = false;
			}
		}, java.util.concurrent.ForkJoinPool.commonPool());
	}

	/** The service's no, in words. */
	private static String why(int status, String body) {
		String why = "";
		try {
			JsonObject o = JsonParser.parseString(body).getAsJsonObject();
			if (o.has("why")) why = o.get("why").getAsString();
		} catch (RuntimeException ignored) {
			// no reason given
		}
		return switch (why) {
			case "clock" -> "Your computer's clock is off by more than ten minutes - set it and try again.";
			case "expired" -> "Your player key has run out - restart the game.";
			case "key" -> "The service does not know Mojang's key that signed yours (it needs an update).";
			case "sig" -> "The signature did not match.";
			default -> status == 404 ? "The SkyGlass service does not know roles yet (it needs an update)." : "The service answered " + status + ".";
		};
	}

	/** Try to sign in again now (the window's button). */
	public static void retry() {
		loginAt = 0;
		retryMs = 30_000;
	}

	/** What the service says about you. */
	private static void me(JsonObject o, UUID id, AccountNameStyles.Saved sentStyle) {
		JsonObject me = o.getAsJsonObject("me");
		if (me == null || id == null || !id.toString().replace("-", "").equalsIgnoreCase(me.get("uuid").getAsString())) return;
		owner = o.has("owner") && o.get("owner").getAsBoolean();
		Role r = Role.of(me.get("role").getAsString());
		Role before = myRole;
		if (r != null) myRole = r;
		first = me.get("first").getAsLong();
		play = me.get("play").getAsLong();
		visits = number(me, "visits");
		if (o.get("steps") instanceof JsonArray steps) Role.tell(needs(steps));
		List<String> ach = new ArrayList<>();
		if (me.has("ach")) for (JsonElement a : me.getAsJsonArray("ach")) ach.add(a.getAsString());
		achievements = List.copyOf(ach);
		NameStyle cloudStyle = me.has("style") && me.get("style").isJsonObject() ? GSON.fromJson(me.get("style"), NameStyle.class) : null;
		Minecraft.getInstance().execute(() -> {
			if (!id.equals(account())) return;
			LocalStyles.STORE.acknowledge(id, sentStyle);
			LocalStyles.STORE.restore(id, cloudStyle);
			self();
			version++;
			// a step up while you play (not the first answer of a session, which only tells what you are)
			if (roleKnown && before.earned() && myRole.earned() && myRole.ordinal() > before.ordinal())
				dev.skyglass.gui.LuckShow.alert("ROLE: " + myRole.title.toUpperCase(Locale.ROOT), "/sg roles", myRole.color());
			roleKnown = true;
			GlassConfig cfg = GlassConfig.get();
			if (!cfg.rolesNoticed) { // once: what this is and where it is switched off
				cfg.rolesNoticed = true;
				GlassConfig.save();
				dev.skyglass.gui.LuckShow.alert("SKYGLASS ROLES", "Others with SkyGlass see your role  ·  Settings > Roles", myRole.color());
			}
		});
	}

	/** The roles' numbers as the service says them: [{id, days, hours, visits?}]. */
	static Map<Role, Role.Needs> needs(JsonArray steps) {
		Map<Role, Role.Needs> out = new java.util.EnumMap<>(Role.class);
		for (JsonElement el : steps) {
			if (!(el instanceof JsonObject o) || !o.has("id")) continue;
			Role r = Role.of(o.get("id").getAsString());
			if (r != null && r.earned()) out.put(r, new Role.Needs(number(o, "days"), number(o, "hours"), number(o, "visits")));
		}
		return out;
	}

	private static int number(JsonObject o, String key) {
		return o.get(key) instanceof com.google.gson.JsonPrimitive p && p.isNumber() ? Math.max(0, p.getAsInt()) : 0;
	}

	private static void beat(Minecraft mc, long now) {
		beatAt = now;
		busy = true;
		JsonObject body = base();
		long add = played;
		played = 0;
		body.addProperty("play", add);
		body.addProperty("mod", SkyGlass.version());
		GlassConfig cfg = GlassConfig.get();
		UUID id = account();
		AccountNameStyles.Saved saved = LocalStyles.STORE.saved(id);
		AccountNameStyles.Saved sentStyle = saved != null && saved.pending() ? saved : null;
		if (sentStyle != null) {
			NameStyle s = sentStyle.style().allowed(myRole);
			body.add("style", s.isDefault() ? com.google.gson.JsonNull.INSTANCE : GSON.toJsonTree(s));
		}
		if (cfg.rolesProfile) {
			body.add("diana", dev.skyglass.events.Diana.cloudNumbers());
			JsonArray gear = new JsonArray();
			for (String g : gear(mc)) gear.add(g);
			body.add("gear", gear);
		} else {
			body.add("diana", com.google.gson.JsonNull.INSTANCE);
			body.add("gear", new JsonArray());
		}
		JsonArray ach = new JsonArray();
		for (String a : Achievements.reached(play + add)) ach.add(a);
		body.add("ach", ach);
		HTTP.sendAsync(post("/v1/users/beat", body), HttpResponse.BodyHandlers.ofString()).handle((r, e) -> {
			try {
				if (e != null || r == null) Minecraft.getInstance().execute(() -> played += add); // it did not arrive: counted again next time
				else if (r.statusCode() == 401) signedOut(); // the week is over: sign in again
				else if (r.statusCode() == 200) me(JsonParser.parseString(r.body()).getAsJsonObject(), id, sentStyle);
			} catch (Exception ignored) {
				// an answer that cannot be read changes nothing
			} finally {
				busy = false;
			}
			return null;
		});
	}

	/** What you wear and hold, as plain names (for your profile). */
	private static List<String> gear(Minecraft mc) {
		List<String> out = new ArrayList<>();
		if (mc.player == null) return out;
		for (net.minecraft.world.entity.EquipmentSlot s : new net.minecraft.world.entity.EquipmentSlot[] {net.minecraft.world.entity.EquipmentSlot.HEAD,
				net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET,
				net.minecraft.world.entity.EquipmentSlot.MAINHAND}) {
			net.minecraft.world.item.ItemStack it = mc.player.getItemBySlot(s);
			if (it.isEmpty()) continue;
			String n = dev.skyglass.util.Rx.noCodes(it.getHoverName().getString()).strip();
			if (!n.isEmpty()) out.add(n.length() > 60 ? n.substring(0, 60) : n);
		}
		return out;
	}

	private static void roster(long now) {
		rosterAt = now;
		busy = true;
		HttpRequest req = HttpRequest.newBuilder(URI.create(AiCloud.url() + "/v1/users/roster")).timeout(Duration.ofSeconds(15))
				.header("User-Agent", "SkyGlass/" + SkyGlass.version() + " (Fabric mod)").GET().build();
		HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString()).handle((r, e) -> {
			try {
				if (e == null && r != null && r.statusCode() == 200) {
					Map<UUID, Entry> ids = new HashMap<>();
					Map<String, Entry> names = new HashMap<>();
					for (JsonElement el : JsonParser.parseString(r.body()).getAsJsonObject().getAsJsonArray("users")) {
						Entry en = entry(el.getAsJsonObject());
						if (en == null) continue;
						ids.put(en.id(), en);
						names.put(en.name().toLowerCase(Locale.ROOT), en);
					}
					byId = ids;
					byName = names;
					Minecraft.getInstance().execute(() -> {
						self();
						version++;
					});
				}
			} catch (Exception ignored) {
				// the old roster stays
			} finally {
				busy = false;
			}
			return null;
		});
	}

	/** A roster line: {u, n, r, s?}. The look is cut to what the role may do here too - the service is not trusted with it. */
	static Entry entry(JsonObject o) {
		try {
			String u = o.get("u").getAsString();
			if (u.length() != 32) return null;
			UUID id = new UUID(Long.parseUnsignedLong(u.substring(0, 16), 16), Long.parseUnsignedLong(u.substring(16), 16));
			Role role = Role.of(o.get("r").getAsString());
			String name = o.get("n").getAsString();
			if (role == null || !name.matches("\\w{2,16}")) return null;
			NameStyle style = o.has("s") && o.get("s").isJsonObject() ? GSON.fromJson(o.get("s"), NameStyle.class) : new NameStyle();
			if (style.colors == null) style.colors = new ArrayList<>();
			if (style.text == null) style.text = "";
			if (style.prefix == null) style.prefix = "";
			if (style.suffix == null) style.suffix = "";
			return new Entry(id, name, role, style.allowed(role));
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** The service no longer knows the sign-in: forget it and sign in again soon. */
	private static void signedOut() {
		token = null;
		Saved.forget();
		loginAt = 0;
		retryMs = 30_000;
	}

	/**
	 * 5.8.1 (the owner: "always signed in"): the sign-in of the last game, kept in config/skyglass/roles-signin.json for the account and
	 * the service it is for. The token stands for the account for a week only and opens nothing but the SkyGlass service (no Minecraft
	 * session, no key). Not older than six days; a service that no longer knows it answers 401 and SkyGlass signs in anew.
	 */
	private static final class Saved {
		private static final long MAX_AGE_MS = 6L * 24 * 60 * 60_000;
		private static boolean tried;

		private static java.nio.file.Path file() {
			return GlassConfig.dir().resolve("roles-signin.json");
		}

		/** Once a game: takes the saved sign-in back when it is this account's and this service's. true: signed in again. */
		static boolean restore() {
			if (tried) return false;
			tried = true;
			UUID id = account();
			if (id == null) {
				tried = false; // the account is not there yet: next time
				return false;
			}
			try {
				java.nio.file.Path f = file();
				if (!java.nio.file.Files.isRegularFile(f)) return false;
				JsonObject o = JsonParser.parseString(java.nio.file.Files.readString(f)).getAsJsonObject();
				String t = o.has("token") ? o.get("token").getAsString() : "";
				long at = o.has("at") ? o.get("at").getAsLong() : 0;
				if (t.isEmpty() || !id.toString().equals(o.get("account").getAsString()) || !AiCloud.url().equals(o.get("url").getAsString())
						|| System.currentTimeMillis() - at > MAX_AGE_MS || System.currentTimeMillis() < at) {
					forget();
					return false;
				}
				Role r = o.has("role") ? Role.of(o.get("role").getAsString()) : null;
				if (r != null) myRole = r;
				token = t;
				problem = "";
				beatAt = System.currentTimeMillis() - BEAT_MS + 5000; // the first beat soon: it also proves the sign-in still holds
				rosterAt = 0;
				self();
				version++;
				return true;
			} catch (Exception e) {
				SkyGlass.LOGGER.info("SkyGlass roles: saved sign-in unreadable ({})", e.toString());
				forget();
				return false;
			}
		}

		static void save(UUID id, String t) {
			if (id == null || t == null) return;
			JsonObject o = new JsonObject();
			o.addProperty("account", id.toString());
			o.addProperty("url", AiCloud.url());
			o.addProperty("token", t);
			o.addProperty("at", System.currentTimeMillis());
			o.addProperty("role", myRole.name());
			try {
				java.nio.file.Path f = file(), tmp = f.resolveSibling("roles-signin.json.tmp");
				java.nio.file.Files.writeString(tmp, GSON.toJson(o));
				try {
					java.nio.file.Files.setPosixFilePermissions(tmp, java.nio.file.attribute.PosixFilePermissions.fromString("rw-------"));
				} catch (UnsupportedOperationException | java.io.IOException ignored) {
					// Windows: the user's own folder
				}
				java.nio.file.Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
			} catch (Exception e) {
				SkyGlass.LOGGER.info("SkyGlass roles: sign-in not saved ({})", e.toString());
			}
		}

		static void forget() {
			try {
				java.nio.file.Files.deleteIfExists(file());
			} catch (Exception ignored) {
				// gone or locked: the next sign-in writes it anew
			}
		}
	}

	private static void leave() {
		String t = token;
		token = null;
		Saved.forget();
		owner = false;
		JsonObject body = new JsonObject();
		body.addProperty("v", 1);
		body.addProperty("token", t);
		HTTP.sendAsync(post("/v1/users/leave", body), HttpResponse.BodyHandlers.discarding());
	}

	// ------------------------------------------------------------------------------------------------ asked for by a window

	/** What a request for a window brought: the answer, or why there is none. */
	public record Answer(JsonObject json, String error) {
	}

	static CompletableFuture<Answer> ask(String path, JsonObject body) {
		if (!on()) return CompletableFuture.completedFuture(new Answer(null, "Roles are switched off (Settings > Roles)."));
		if (token == null) return CompletableFuture.completedFuture(new Answer(null, "Not signed in yet - try again in a moment."));
		return HTTP.sendAsync(post(path, body), HttpResponse.BodyHandlers.ofString()).handle((r, e) -> {
			if (e != null || r == null) return new Answer(null, "The service did not answer.");
			try {
				if (r.statusCode() == 200) return new Answer(JsonParser.parseString(r.body()).getAsJsonObject(), null);
				if (r.statusCode() == 401) {
					signedOut();
					return new Answer(null, "Signed out - try again in a moment.");
				}
				return new Answer(null, r.statusCode() == 404 ? "Not found." : "The service answered " + r.statusCode() + ".");
			} catch (RuntimeException ex) {
				return new Answer(null, "The answer could not be read.");
			}
		});
	}

	/** Look up the Minecraft identity before asking SkyGlass for that UUID's profile. */
	public static CompletableFuture<Answer> profile(String name) {
		if (!name.matches("[A-Za-z0-9_]{2,16}")) return CompletableFuture.completedFuture(new Answer(null, "Enter a valid Minecraft name."));
		if (!AiCloud.available()) return CompletableFuture.completedFuture(new Answer(null, "SkyGlass Cloud is unavailable in this build."));
		JsonObject body = on() ? base() : new JsonObject();
		body.addProperty("v", 1);
		return profileIdentity(name).thenCompose(identity -> {
			if (identity.error() != null) return CompletableFuture.completedFuture(identity);
			body.add("uuid", identity.json().get("id"));
			body.add("name", identity.json().get("name"));
			return HTTP.sendAsync(post("/v1/users/diana-profile", body), HttpResponse.BodyHandlers.ofString()).handle((r, e) -> {
				if (e != null || r == null) return new Answer(null, "SkyGlass Cloud did not answer.");
				if (r.statusCode() == 401 || r.statusCode() == 404) return new Answer(null, "SkyGlass Cloud needs the Diana profile update.");
				if (r.statusCode() == 429) return new Answer(null, "Too many profile requests. Try again shortly.");
				if (r.statusCode() != 200) return new Answer(null, "SkyGlass Cloud answered " + r.statusCode() + ".");
				try {
					return new Answer(JsonParser.parseString(r.body()).getAsJsonObject(), null);
				} catch (RuntimeException ex) {
					return new Answer(null, "The profile response could not be read.");
				}
			});
		});
	}

	private static CompletableFuture<Answer> profileIdentity(String name) {
		User own = Minecraft.getInstance().getUser();
		if (own != null && own.getProfileId() != null && own.getName().equalsIgnoreCase(name)) {
			JsonObject identity = new JsonObject();
			identity.addProperty("id", own.getProfileId().toString().replace("-", ""));
			identity.addProperty("name", own.getName());
			return CompletableFuture.completedFuture(new Answer(identity, null));
		}
		HttpRequest lookup = HttpRequest.newBuilder(URI.create("https://api.mojang.com/users/profiles/minecraft/" + name))
				.timeout(Duration.ofSeconds(6)).header("Accept", "application/json").GET().build();
		return HTTP.sendAsync(lookup, HttpResponse.BodyHandlers.ofString()).handle((r, e) -> {
			if (r != null && (r.statusCode() == 404 || r.statusCode() == 204)) return new Answer(null, "No Minecraft account named " + name + ".");
			if (e == null && r != null && r.statusCode() == 200) {
				try {
					JsonObject identity = JsonParser.parseString(r.body()).getAsJsonObject();
					if (identity.get("id").getAsString().matches("[0-9a-f]{32}") && identity.get("name").getAsString().equalsIgnoreCase(name)) {
						return new Answer(identity, null);
					}
				} catch (RuntimeException ignored) {
					// An incomplete response has no usable account identity.
				}
			}
			return new Answer(null, "Minecraft's account service is temporarily unavailable.");
		});
	}

	/** Everyone, for the owner. */
	public static CompletableFuture<Answer> adminList() {
		return ask("/v1/users/admin/list", base());
	}

	/** The owner gives a role ("" - back to the earned one). */
	public static CompletableFuture<Answer> adminRole(String uuid, String role) {
		JsonObject b = base();
		b.addProperty("uuid", uuid);
		b.addProperty("role", role);
		rosterAt = 0;
		return ask("/v1/users/admin/role", b);
	}

	public static List<Listed> listed(JsonObject json) {
		List<Listed> out = new ArrayList<>();
		if (json == null || !json.has("users")) return out;
		for (JsonElement el : json.getAsJsonArray("users")) {
			try {
				JsonObject o = el.getAsJsonObject();
				Role r = Role.of(o.get("role").getAsString());
				out.add(new Listed(o.get("uuid").getAsString(), o.get("name").getAsString(), r == null ? Role.NEW : r, o.get("given").getAsString(), o.get("first").getAsLong(),
						o.get("seen").getAsLong(), o.get("play").getAsLong(), number(o, "visits"), o.get("mod").getAsString()));
			} catch (RuntimeException ignored) {
				// a line that cannot be read is left out
			}
		}
		return out;
	}
}
