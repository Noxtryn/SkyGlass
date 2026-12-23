package dev.skyglass.net;

/** Made-up proxies for the pictures (addresses of the range that is nobody's); nothing is written to a file. */
public final class ProxyShow {
	private ProxyShow() {
	}

	public static void some() {
		Proxies.read(com.google.gson.JsonParser.parseString("{\"chosen\":0,\"on\":true,\"proxies\":["
				+ "{\"name\":\"Frankfurt\",\"host\":\"192.0.2.14\",\"port\":1080,\"user\":\"example\",\"password\":\"example-only\"},"
				+ "{\"name\":\"\",\"host\":\"198.51.100.7\",\"port\":9050,\"user\":\"\",\"password\":\"\"}]}").getAsJsonObject());
	}
}
