package dev.skyglass.net;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.skyglass.SkyGlass;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelInitializer;
import io.netty.util.NetUtil;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.network.EventLoopGroupHolder;

/**
 * The player's SOCKS5 proxies and which one is in use (22.12.2026, asked for): connections to Minecraft servers - joining and the server list's
 * pings - go through it. Sign-in, skins, prices and SkyGlass's own service do not. A server on this computer or in the home network is always
 * reached directly. While a proxy is on, a server's name is looked up by the proxy, not here; and when the proxy fails, so does the connection.
 * <p>
 * The proxies stand in a file of their own ({@code config/skyglass/proxy.json}), readable for this user only where the system can do that: not in
 * the config, so they are in no profile, no export, no debug log and nothing the AI can read.
 */
public final class Proxies {
	private Proxies() {
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	/** Stands for "the proxy knows": an address of the range that is nobody's (RFC 5737). Without a proxy it leads nowhere. */
	private static final byte[] NOWHERE = {(byte) 192, 0, 2, 1};
	private static final int MOST = 20;

	private static final List<ProxyEntry> ALL = new ArrayList<>();
	private static int chosen = -1;
	private static boolean loaded;
	/** The proxy in use, null: none. Read by the network's threads. */
	private static volatile ProxyEntry active;

	/** Whether this edition has proxies at all. */
	public static boolean here() {
		return true;
	}

	public static ProxyEntry active() {
		load();
		return active;
	}

	public static boolean on() {
		return active() != null;
	}

	public static synchronized List<ProxyEntry> all() {
		load();
		return List.copyOf(ALL);
	}

	public static synchronized int chosen() {
		load();
		return chosen;
	}

	/** Switches the chosen proxy on or off. */
	public static synchronized void set(int index, boolean on) {
		load();
		chosen = index >= 0 && index < ALL.size() ? index : -1;
		active = on && chosen >= 0 && ALL.get(chosen).problem().isEmpty() ? ALL.get(chosen) : null;
		save();
	}

	/** Puts a proxy in place of the one at {@code index}, or at the end (-1). Returns where it is, -1 when there are too many. */
	public static synchronized int put(int index, ProxyEntry e) {
		load();
		boolean on = active != null;
		if (index >= 0 && index < ALL.size()) ALL.set(index, e);
		else if (ALL.size() >= MOST) return -1;
		else {
			ALL.add(e);
			index = ALL.size() - 1;
		}
		if (index == chosen && on) active = e;
		save();
		return index;
	}

	public static synchronized void remove(int index) {
		load();
		if (index < 0 || index >= ALL.size()) return;
		ALL.remove(index);
		if (index == chosen) {
			chosen = -1;
			active = null;
		} else if (index < chosen) chosen--;
		save();
	}

	// ------------------------------------------------------------------------------------------------ the file

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("skyglass").resolve("proxy.json");
	}

	private static synchronized void load() {
		if (loaded) return;
		loaded = true;
		Path f = file();
		if (!Files.isRegularFile(f)) return;
		try {
			read(GSON.fromJson(Files.readString(f), JsonObject.class));
		} catch (IOException | RuntimeException e) {
			SkyGlass.LOGGER.warn("The proxies could not be read ({})", e.getClass().getSimpleName()); // never the text: it would hold the login
		}
	}

	static synchronized void read(JsonObject json) {
		loaded = true;
		ALL.clear();
		chosen = -1;
		active = null;
		if (json == null) return;
		for (JsonElement el : json.getAsJsonArray("proxies")) {
			JsonObject o = el.getAsJsonObject();
			if (ALL.size() < MOST) ALL.add(new ProxyEntry(text(o, "name"), text(o, "host"), o.get("port").getAsInt(), text(o, "user"), text(o, "password")));
		}
		int i = json.has("chosen") ? json.get("chosen").getAsInt() : -1;
		if (i < 0 || i >= ALL.size()) return;
		chosen = i;
		if (json.has("on") && json.get("on").getAsBoolean() && ALL.get(i).problem().isEmpty()) active = ALL.get(i);
	}

	private static String text(JsonObject o, String key) {
		return o.has(key) ? o.get(key).getAsString() : "";
	}

	static JsonObject write() {
		JsonObject json = new JsonObject();
		JsonArray list = new JsonArray();
		for (ProxyEntry p : ALL) {
			JsonObject o = new JsonObject();
			o.addProperty("name", p.name());
			o.addProperty("host", p.host());
			o.addProperty("port", p.port());
			o.addProperty("user", p.user());
			o.addProperty("password", p.password());
			list.add(o);
		}
		json.add("proxies", list);
		json.addProperty("chosen", chosen);
		json.addProperty("on", active != null);
		return json;
	}

	private static void save() {
		try {
			store(file(), GSON.toJson(write()));
		} catch (IOException e) {
			SkyGlass.LOGGER.warn("The proxies could not be saved ({})", e.getClass().getSimpleName());
		}
	}

	/** Written beside the old file and put in its place, for this user only from the first byte on. */
	static void store(Path to, String text) throws IOException {
		Files.createDirectories(to.getParent());
		Path tmp = to.resolveSibling(to.getFileName() + ".tmp");
		Files.deleteIfExists(tmp);
		if (Files.getFileStore(to.getParent()).supportsFileAttributeView("posix")) Files.createFile(tmp, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
		Files.writeString(tmp, text, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
		try {
			Files.move(tmp, to, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (java.nio.file.AtomicMoveNotSupportedException e) {
			Files.move(tmp, to, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	// ------------------------------------------------------------------------------------------------ the way through it

	/** A server on this computer or in the home network: never through a proxy. */
	static boolean near(InetAddress a) {
		byte[] b = a.getAddress();
		return a.isLoopbackAddress() || a.isAnyLocalAddress() || a.isLinkLocalAddress() || a.isSiteLocalAddress() || b.length == 16 && (b[0] & 0xFE) == 0xFC;
	}

	/**
	 * A server's address while a proxy is on (mixin/ServerNameResolverMixin): its name with an address that leads nowhere, for the proxy to look up.
	 * Null: look it up as usual - no proxy, an address in numbers, or a name of this computer.
	 */
	public static InetSocketAddress unasked(String host, int port) {
		if (active() == null || host.equalsIgnoreCase("localhost") || host.toLowerCase(java.util.Locale.ROOT).endsWith(".local")) return null;
		if (NetUtil.createByteArrayFromIpAddressString(host.startsWith("[") && host.endsWith("]") ? host.substring(1, host.length() - 1) : host) != null) return null;
		try {
			return new InetSocketAddress(InetAddress.getByAddress(host, NOWHERE), port);
		} catch (UnknownHostException e) {
			return null;
		}
	}

	/** The game's way to a server (mixin/ProxyConnectMixin): with the proxy in front of everything while one is on. */
	public static ChannelHandler wrap(ChannelHandler game, InetAddress server) {
		ProxyEntry p = active();
		return p == null || server == null || near(server) ? game : wrap(game, p, Socks5Handler.TIMEOUT_MS);
	}

	static ChannelHandler wrap(ChannelHandler game, ProxyEntry p, int timeoutMs) {
		return new ChannelInitializer<Channel>() {
			@Override
			protected void initChannel(Channel ch) {
				ch.pipeline().addLast(game);
				ch.pipeline().addFirst(Socks5Handler.NAME, new Socks5Handler(p, timeoutMs));
			}
		};
	}

	/** Tries a proxy: how many milliseconds until it had reached Hypixel; fails with the sentence to show. */
	public static CompletableFuture<Long> test(ProxyEntry p) {
		EventLoopGroupHolder net = EventLoopGroupHolder.remote(false);
		return test(p, new Bootstrap().group(net.eventLoopGroup()).channel(net.channelCls()), "mc.hypixel.net", 25565);
	}

	static CompletableFuture<Long> test(ProxyEntry p, Bootstrap boot, String host, int port) {
		CompletableFuture<Long> answer = new CompletableFuture<>();
		long from = System.nanoTime();
		try {
			InetSocketAddress to = new InetSocketAddress(InetAddress.getByAddress(host, NOWHERE), port);
			boot.handler(new Socks5Handler(p)).connect(to).addListener((ChannelFuture f) -> {
				if (f.isSuccess()) answer.complete((System.nanoTime() - from) / 1_000_000L);
				else answer.completeExceptionally(f.cause());
				f.channel().close();
			});
		} catch (UnknownHostException | RuntimeException e) {
			answer.completeExceptionally(e);
		}
		return answer;
	}
}
