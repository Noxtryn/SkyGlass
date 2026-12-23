package dev.skyglass.net;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.util.NetUtil;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * SOCKS5 (RFC 1928) with name and password (RFC 1929) at the head of a connection: the game asks for its server, this goes to the proxy, has the
 * proxy connect there, and only then tells the game that it is connected and steps out of the way. Whatever goes wrong fails the game's own
 * connect with a sentence one can act on - it never falls back to a direct connection. Nothing of the login is ever part of a message.
 */
public final class Socks5Handler extends ChannelDuplexHandler {
	public static final String NAME = "skyglass_socks5";
	static final int TIMEOUT_MS = 10_000;

	/** What the player reads when the proxy did not work. */
	public static final class ProxyException extends IOException {
		ProxyException(String message) {
			super(message, null);
		}

		@Override
		public synchronized Throwable fillInStackTrace() {
			return this; // an answer, not a fault in the code
		}
	}

	private enum Step { METHOD, LOGIN, REPLY, DONE }

	private final ProxyEntry proxy;
	private final int timeoutMs;
	private Step step = Step.METHOD;
	private InetSocketAddress target;
	private ChannelPromise promise;
	private ByteBuf in;
	private Future<?> timeout;

	public Socks5Handler(ProxyEntry proxy) {
		this(proxy, TIMEOUT_MS);
	}

	Socks5Handler(ProxyEntry proxy, int timeoutMs) {
		this.proxy = proxy;
		this.timeoutMs = timeoutMs;
	}

	@Override
	public void connect(ChannelHandlerContext ctx, SocketAddress remote, SocketAddress local, ChannelPromise promise) {
		this.promise = promise;
		this.target = (InetSocketAddress) remote;
		timeout = ctx.executor().schedule(() -> fail(ctx, "The proxy does not answer"), timeoutMs, TimeUnit.MILLISECONDS);
		// the proxy's own name is looked up on this (network) thread's resolver call; a wrong one fails like one that is off
		InetSocketAddress at = new InetSocketAddress(proxy.host(), proxy.port());
		if (at.isUnresolved()) {
			fail(ctx, "The proxy's address was not found");
			return;
		}
		ctx.connect(at, local, ctx.newPromise()).addListener((ChannelFuture f) -> {
			if (!f.isSuccess()) fail(ctx, "The proxy cannot be reached");
		});
	}

	@Override
	public void channelActive(ChannelHandlerContext ctx) {
		// the game hears of it when the proxy has reached the server
		in = ctx.alloc().buffer(64);
		ctx.writeAndFlush(proxy.hasLogin() ? Unpooled.wrappedBuffer(new byte[] {5, 2, 0, 2}) : Unpooled.wrappedBuffer(new byte[] {5, 1, 0}));
		ctx.read();
	}

	@Override
	public void channelRead(ChannelHandlerContext ctx, Object msg) {
		if (step == Step.DONE || !(msg instanceof ByteBuf b)) {
			ctx.fireChannelRead(msg);
			return;
		}
		try {
			in.writeBytes(b);
		} finally {
			b.release();
		}
		boolean more = true;
		while (more && step != Step.DONE) {
			more = switch (step) {
				case METHOD -> method(ctx);
				case LOGIN -> login(ctx);
				default -> reply(ctx);
			};
		}
	}

	@Override
	public void channelReadComplete(ChannelHandlerContext ctx) {
		if (step == Step.DONE) ctx.fireChannelReadComplete();
		else ctx.read(); // an answer that came in pieces
	}

	private boolean method(ChannelHandlerContext ctx) {
		if (in.readableBytes() < 2) return false;
		if (in.readByte() != 5) return fail(ctx, "This is no SOCKS5 proxy");
		int chosen = in.readUnsignedByte();
		if (chosen == 0) return ask(ctx);
		if (chosen == 2 && proxy.hasLogin()) {
			byte[] user = proxy.user().getBytes(StandardCharsets.UTF_8), pass = proxy.password().getBytes(StandardCharsets.UTF_8);
			ByteBuf out = ctx.alloc().buffer(3 + user.length + pass.length);
			out.writeByte(1).writeByte(user.length).writeBytes(user).writeByte(pass.length).writeBytes(pass);
			ctx.writeAndFlush(out);
			step = Step.LOGIN;
			return true;
		}
		return fail(ctx, proxy.hasLogin() ? "The proxy does not accept a name and password" : "The proxy asks for a name and password");
	}

	private boolean login(ChannelHandlerContext ctx) {
		if (in.readableBytes() < 2) return false;
		in.readByte();
		if (in.readByte() != 0) return fail(ctx, "The proxy's name or password is wrong");
		return ask(ctx);
	}

	/** Asks for the server: by its name, so that the proxy looks it up - or by its address where that is all there is. */
	private boolean ask(ChannelHandlerContext ctx) {
		ByteBuf out = ctx.alloc().buffer(32);
		out.writeByte(5).writeByte(1).writeByte(0);
		String host = target.getHostString();
		byte[] ip = NetUtil.createByteArrayFromIpAddressString(host);
		if (ip == null && host.getBytes(StandardCharsets.UTF_8).length > 255) {
			out.release();
			return fail(ctx, "The server's address is too long");
		}
		if (ip == null) {
			byte[] name = java.net.IDN.toASCII(host, java.net.IDN.ALLOW_UNASSIGNED).getBytes(StandardCharsets.US_ASCII);
			out.writeByte(3).writeByte(name.length).writeBytes(name);
		} else out.writeByte(ip.length == 4 ? 1 : 4).writeBytes(ip);
		out.writeShort(target.getPort());
		ctx.writeAndFlush(out);
		step = Step.REPLY;
		return true;
	}

	private boolean reply(ChannelHandlerContext ctx) {
		int at = in.readerIndex();
		if (in.readableBytes() < 5) return false;
		if (in.getByte(at) != 5) return fail(ctx, "The proxy gave an answer that is not SOCKS5");
		int code = in.getUnsignedByte(at + 1);
		if (code != 0) return fail(ctx, reason(code));
		int length = switch (in.getUnsignedByte(at + 3)) {
			case 1 -> 4;
			case 3 -> 1 + in.getUnsignedByte(at + 4);
			case 4 -> 16;
			default -> -1;
		};
		if (length < 0) return fail(ctx, "The proxy gave an answer that is not SOCKS5");
		if (in.readableBytes() < 4 + length + 2) return false;
		in.skipBytes(4 + length + 2);
		step = Step.DONE;
		stop();
		ByteBuf rest = in.isReadable() ? in.readRetainedSlice(in.readableBytes()) : null; // what the server already said
		free();
		promise.trySuccess();
		ctx.fireChannelActive();
		if (rest != null) ctx.fireChannelRead(rest);
		ctx.pipeline().remove(this);
		return false;
	}

	static String reason(int code) {
		return switch (code) {
			case 2 -> "The proxy does not allow this server";
			case 3 -> "The proxy has no network";
			case 4 -> "The proxy cannot find or reach this server";
			case 5 -> "The server refused the proxy's connection";
			case 6 -> "The server did not answer the proxy in time";
			case 7, 8 -> "The proxy does not support this kind of connection";
			default -> "The proxy could not connect to the server";
		};
	}

	@Override
	public void channelInactive(ChannelHandlerContext ctx) {
		if (step == Step.DONE) ctx.fireChannelInactive();
		else fail(ctx, "The proxy closed the connection");
	}

	@Override
	public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
		if (step == Step.DONE) ctx.fireExceptionCaught(cause);
		else fail(ctx, "The connection to the proxy broke off");
	}

	@Override
	public void handlerRemoved(ChannelHandlerContext ctx) {
		stop();
		free();
	}

	private boolean fail(ChannelHandlerContext ctx, String why) {
		if (step == Step.DONE) return false;
		step = Step.DONE;
		stop();
		free();
		if (promise != null) promise.tryFailure(new ProxyException(why));
		ctx.close();
		return false;
	}

	private void stop() {
		if (timeout != null) timeout.cancel(false);
		timeout = null;
	}

	private void free() {
		if (in != null) in.release();
		in = null;
	}
}
