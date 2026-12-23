package dev.skyglass.net;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The SOCKS5 proxy against a small real one on this computer: real sockets, made-up logins. */
class ProxyTest {
	private static final EventLoopGroup NET = new MultiThreadIoEventLoopGroup(1, NioIoHandler.newFactory());

	@AfterAll
	static void stop() {
		NET.shutdownGracefully(0, 1, TimeUnit.SECONDS);
	}

	@AfterEach
	void none() {
		Proxies.read(null);
	}

	/** A SOCKS5 server for one connection. After the handshake it is the game's server itself and sends every byte back. */
	private static final class Server implements AutoCloseable {
		final ServerSocket socket;
		final CompletableFuture<String> asked = new CompletableFuture<>();
		final AtomicInteger connections = new AtomicInteger();
		String user, password;
		int code, delay;
		boolean pieces, silent, hangUp, noSocks, greets;
		int bound = 1;

		Server() throws IOException {
			socket = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
		}

		Server start() {
			Thread t = new Thread(() -> {
				try {
					while (true) serve(socket.accept());
				} catch (IOException e) {
					// closed: the test is over
				}
			});
			t.setDaemon(true);
			t.start();
			return this;
		}

		ProxyEntry entry(String user, String password) {
			return new ProxyEntry("", "127.0.0.1", socket.getLocalPort(), user, password);
		}

		private void send(OutputStream out, int... bytes) throws IOException {
			byte[] b = new byte[bytes.length];
			for (int i = 0; i < b.length; i++) b[i] = (byte) bytes[i];
			if (!pieces) {
				out.write(b);
				return;
			}
			for (byte one : b) {
				out.write(one);
				out.flush();
				try {
					Thread.sleep(3);
				} catch (InterruptedException e) {
					return;
				}
			}
		}

		private void serve(Socket s) throws IOException {
			connections.incrementAndGet();
			try (s) {
				s.setTcpNoDelay(true);
				DataInputStream in = new DataInputStream(s.getInputStream());
				OutputStream out = s.getOutputStream();
				if (noSocks) {
					in.readByte();
					out.write("HTTP/1.1 400 Bad Request\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
					return;
				}
				assertEquals(5, in.readByte());
				byte[] methods = in.readNBytes(in.readUnsignedByte());
				if (hangUp) return;
				if (silent) {
					in.read();
					return;
				}
				boolean canLogin = false;
				for (byte m : methods) canLogin |= m == 2;
				if (user != null && !canLogin) {
					send(out, 5, 0xFF);
					return;
				}
				send(out, 5, user == null ? 0 : 2);
				if (user != null) {
					in.readByte();
					String u = new String(in.readNBytes(in.readUnsignedByte()), StandardCharsets.UTF_8), p = new String(in.readNBytes(in.readUnsignedByte()), StandardCharsets.UTF_8);
					boolean ok = u.equals(user) && p.equals(password);
					send(out, 1, ok ? 0 : 1);
					if (!ok) return;
				}
				in.readNBytes(3);
				int type = in.readByte();
				String host = switch (type) {
					case 1 -> InetAddress.getByAddress(in.readNBytes(4)).getHostAddress();
					case 4 -> InetAddress.getByAddress(in.readNBytes(16)).getHostAddress();
					default -> new String(in.readNBytes(in.readUnsignedByte()), StandardCharsets.US_ASCII);
				};
				asked.complete(type + " " + host + " " + in.readUnsignedShort());
				if (code != 0) {
					send(out, 5, code, 0, 1, 0, 0, 0, 0, 0, 0);
					return;
				}
				int[] head = {5, 0, 0, bound};
				int[] tail = bound == 1 ? new int[6] : bound == 4 ? new int[18] : new int[] {3, 'a', 'b', 'c', 0, 0};
				int[] all = new int[head.length + tail.length + (greets ? 2 : 0)];
				System.arraycopy(head, 0, all, 0, head.length);
				System.arraycopy(tail, 0, all, head.length, tail.length);
				if (greets) {
					all[all.length - 2] = 'H';
					all[all.length - 1] = 'i';
				}
				send(out, all);
				int b;
				while ((b = in.read()) >= 0) out.write(b);
			}
		}

		@Override
		public void close() throws IOException {
			socket.close();
		}
	}

	private static InetSocketAddress named(String host, int port) throws IOException {
		return new InetSocketAddress(InetAddress.getByAddress(host, new byte[] {(byte) 192, 0, 2, 1}), port);
	}

	/** Connects as the game does and says "ping!" as soon as it is told that it is connected; the answer is what came back. */
	private static String talk(ProxyEntry p, InetSocketAddress to, int timeoutMs, int want) throws Exception {
		CompletableFuture<String> heard = new CompletableFuture<>();
		AtomicInteger active = new AtomicInteger();
		StringBuilder text = new StringBuilder();
		var game = new ChannelInitializer<SocketChannel>() {
			@Override
			protected void initChannel(SocketChannel ch) {
				ch.pipeline().addLast(new SimpleChannelInboundHandler<ByteBuf>() {
					@Override
					public void channelActive(ChannelHandlerContext ctx) {
						active.incrementAndGet();
						ctx.writeAndFlush(Unpooled.copiedBuffer("ping!", StandardCharsets.US_ASCII));
					}

					@Override
					protected void channelRead0(ChannelHandlerContext ctx, ByteBuf msg) {
						text.append(msg.toString(StandardCharsets.US_ASCII));
						if (text.length() >= want) heard.complete(text.toString());
					}
				});
			}
		};
		ChannelFuture f = new Bootstrap().group(NET).channel(NioSocketChannel.class).handler(Proxies.wrap(game, p, timeoutMs)).connect(to);
		try {
			assertTrue(f.await(5, TimeUnit.SECONDS), "no answer at all");
			if (!f.isSuccess()) {
				assertEquals(0, active.get(), "the game must not hear of a connection that failed");
				assertInstanceOf(Socks5Handler.ProxyException.class, f.cause());
				return "! " + f.cause().getMessage();
			}
			String s = heard.get(5, TimeUnit.SECONDS);
			assertEquals(1, active.get());
			assertNull(f.channel().pipeline().get(Socks5Handler.NAME), "the proxy steps out of the way");
			return s;
		} finally {
			f.channel().close();
		}
	}

	@Test
	void throughAProxyWithoutLogin() throws Exception {
		try (Server s = new Server().start()) {
			assertEquals("ping!", talk(s.entry("", ""), named("play.example.net", 25565), 2000, 5));
			assertEquals("3 play.example.net 25565", s.asked.get(1, TimeUnit.SECONDS), "the proxy gets the name, not an address");
		}
	}

	@Test
	void withLogin() throws Exception {
		try (Server s = new Server()) {
			s.user = "tester";
			s.password = "pä:ss wörd";
			s.start();
			assertEquals("ping!", talk(s.entry("tester", "pä:ss wörd"), named("play.example.net", 25570), 2000, 5));
			assertEquals("! The proxy's name or password is wrong", talk(s.entry("tester", "other"), named("play.example.net", 1), 2000, 5));
			assertEquals("! The proxy asks for a name and password", talk(s.entry("", ""), named("play.example.net", 1), 2000, 5));
		}
	}

	/** A login that the proxy does not want is no reason to fail. */
	@Test
	void loginNotNeeded() throws Exception {
		try (Server s = new Server().start()) {
			assertEquals("ping!", talk(s.entry("tester", "secret"), named("play.example.net", 25565), 2000, 5));
		}
	}

	@Test
	void addressesInNumbers() throws Exception {
		try (Server s = new Server().start()) {
			assertEquals("ping!", talk(s.entry("", ""), new InetSocketAddress(InetAddress.getByName("203.0.113.7"), 25565), 2000, 5));
			assertEquals("1 203.0.113.7 25565", s.asked.get(1, TimeUnit.SECONDS));
		}
		try (Server s = new Server()) {
			s.bound = 4;
			s.start();
			assertEquals("ping!", talk(s.entry("", ""), new InetSocketAddress(InetAddress.getByName("2001:db8::7"), 25565), 2000, 5));
			assertEquals("4 2001:db8:0:0:0:0:0:7 25565", s.asked.get(1, TimeUnit.SECONDS));
		}
	}

	/** Byte by byte, a name as the bound address, and the server's first words in the same packet as the proxy's last ones. */
	@Test
	void inPiecesAndAllAtOnce() throws Exception {
		try (Server s = new Server()) {
			s.pieces = true;
			s.bound = 3;
			s.user = "a";
			s.password = "b";
			s.start();
			assertEquals("ping!", talk(s.entry("a", "b"), named("play.example.net", 25565), 2000, 5));
		}
		try (Server s = new Server()) {
			s.greets = true;
			s.start();
			assertEquals("Hiping!", talk(s.entry("", ""), named("play.example.net", 25565), 2000, 7));
		}
	}

	@Test
	void whatGoesWrong() throws Exception {
		for (int code = 1; code <= 8; code++) {
			try (Server s = new Server()) {
				s.code = code;
				s.start();
				assertEquals("! " + Socks5Handler.reason(code), talk(s.entry("", ""), named("play.example.net", 25565), 2000, 5));
			}
		}
		try (Server s = new Server()) {
			s.silent = true;
			s.start();
			assertEquals("! The proxy does not answer", talk(s.entry("", ""), named("play.example.net", 25565), 200, 5));
		}
		try (Server s = new Server()) {
			s.hangUp = true;
			s.start();
			assertEquals("! The proxy closed the connection", talk(s.entry("", ""), named("play.example.net", 25565), 2000, 5));
		}
		try (Server s = new Server()) {
			s.noSocks = true;
			s.start();
			assertEquals("! This is no SOCKS5 proxy", talk(s.entry("", ""), named("play.example.net", 25565), 2000, 5));
		}
		ProxyEntry off;
		try (Server s = new Server()) {
			off = s.entry("", "");
		}
		assertEquals("! The proxy cannot be reached", talk(off, named("play.example.net", 25565), 2000, 5));
	}

	@Test
	void theTestButton() throws Exception {
		try (Server s = new Server().start()) {
			long ms = Proxies.test(s.entry("", ""), new Bootstrap().group(NET).channel(NioSocketChannel.class), "mc.hypixel.net", 25565).get(5, TimeUnit.SECONDS);
			assertTrue(ms >= 0 && ms < 5000);
			assertEquals("3 mc.hypixel.net 25565", s.asked.get(1, TimeUnit.SECONDS));
		}
	}

	/** Which connections take the proxy: not the ones at home, and none while it is off. A name is not looked up from here. */
	@Test
	void whoTakesIt() throws Exception {
		var game = new ChannelInitializer<SocketChannel>() {
			@Override
			protected void initChannel(SocketChannel ch) {
			}
		};
		InetAddress far = InetAddress.getByName("203.0.113.7");
		Proxies.read(null);
		assertSame(game, Proxies.wrap(game, far));
		assertNull(Proxies.unasked("mc.hypixel.net", 25565));
		Proxies.read(JsonParser.parseString("{\"proxies\":[{\"name\":\"\",\"host\":\"203.0.113.9\",\"port\":1080,\"user\":\"\",\"password\":\"\"}],\"chosen\":0,\"on\":true}").getAsJsonObject());
		assertNotSame(game, Proxies.wrap(game, far));
		for (String near : new String[] {"127.0.0.1", "192.168.178.20", "10.1.2.3", "172.16.0.9", "169.254.1.1", "::1", "fd00::5", "fe80::1"}) assertSame(game, Proxies.wrap(game, InetAddress.getByName(near)), near);
		InetSocketAddress u = Proxies.unasked("mc.hypixel.net", 25565);
		assertEquals("mc.hypixel.net", u.getHostString());
		assertEquals("192.0.2.1", u.getAddress().getHostAddress(), "leads nowhere if anything went around the proxy");
		assertNotSame(game, Proxies.wrap(game, u.getAddress()));
		assertNull(Proxies.unasked("localhost", 25565));
		assertNull(Proxies.unasked("203.0.113.7", 25565));
		assertNull(Proxies.unasked("[2001:db8::7]", 25565));
	}

	@Test
	void lines() {
		for (String s : new String[] {"203.0.113.9:1080:me:pa:ss", "me:pa:ss@203.0.113.9:1080", "socks5://me:pa:ss@203.0.113.9:1080", " SOCKS5H://me:pa:ss@203.0.113.9:1080\n"})
			assertEquals(new ProxyEntry("", "203.0.113.9", 1080, "me", "pa:ss"), ProxyEntry.parse(s), s);
		assertEquals(new ProxyEntry("", "proxy.example", 9050, "", ""), ProxyEntry.parse("proxy.example:9050"));
		assertEquals(new ProxyEntry("", "2001:db8::9", 1080, "", ""), ProxyEntry.parse("[2001:db8::9]:1080"));
		assertEquals("[2001:db8::9]:1080", ProxyEntry.parse("[2001:db8::9]:1080").address());
		for (String s : new String[] {"", "hello", "1.2.3.4", "1.2.3.4:", "1.2.3.4:99999", ":1080", "a:b\nc:1"}) assertNull(ProxyEntry.parse(s), s);
	}

	@Test
	void problems() {
		assertEquals("", new ProxyEntry("", "203.0.113.9", 1080, "", "").problem());
		assertNotEquals("", new ProxyEntry("", "", 1080, "", "").problem());
		assertNotEquals("", new ProxyEntry("", "a b", 1080, "", "").problem());
		assertNotEquals("", new ProxyEntry("", "a", 0, "", "").problem());
		assertNotEquals("", new ProxyEntry("", "a", 1080, "u", "").problem());
		assertNotEquals("", new ProxyEntry("", "a", 1080, "", "p").problem());
		assertNotEquals("", new ProxyEntry("", "a", 1080, "u", "ü".repeat(200)).problem());
	}

	/** Kept as it was, for this user only, and its text says nothing of the login. */
	@Test
	void theFile(@TempDir Path dir) throws Exception {
		String json = "{\"proxies\":[{\"name\":\"Home\",\"host\":\"203.0.113.9\",\"port\":1080,\"user\":\"me\",\"password\":\"hush\"}],\"chosen\":0,\"on\":true}";
		Proxies.read(JsonParser.parseString(json).getAsJsonObject());
		assertEquals(JsonParser.parseString(json), Proxies.write());
		assertFalse(Proxies.all().toString().contains("hush") || Proxies.all().toString().contains("me") || Proxies.all().toString().contains("203."));
		Path f = dir.resolve("skyglass/proxy.json");
		Proxies.store(f, "one, and longer");
		Proxies.store(f, "two");
		assertEquals("two", Files.readString(f));
		if (Files.getFileStore(dir).supportsFileAttributeView("posix")) assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(f)));
		assertFalse(Files.exists(dir.resolve("skyglass/proxy.json.tmp")));
	}
}
