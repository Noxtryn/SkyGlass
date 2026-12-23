package dev.skyglass.net;

import java.nio.charset.StandardCharsets;

/** One SOCKS5 proxy as the player entered it. Its text never shows the login, so it cannot end up in a log. */
public record ProxyEntry(String name, String host, int port, String user, String password) {
	public ProxyEntry {
		name = name == null ? "" : name.strip();
		host = host == null ? "" : host.strip();
		user = user == null ? "" : user;
		password = password == null ? "" : password;
	}

	public boolean hasLogin() {
		return !user.isEmpty();
	}

	/** host:port, an IPv6 address in brackets. */
	public String address() {
		return (host.indexOf(':') >= 0 ? "[" + host + "]" : host) + ":" + port;
	}

	public String label() {
		return name.isEmpty() ? address() : name;
	}

	/** What is wrong with it, or "" when it can be used. */
	public String problem() {
		if (host.isEmpty()) return "Enter the proxy as IP:port";
		if (host.length() > 253 || host.chars().anyMatch(c -> c <= ' ' || c == '/' || c == '@')) return "The address is not valid";
		if (port < 1 || port > 65535) return "The port is a number from 1 to 65535";
		if (user.isEmpty() && !password.isEmpty()) return "A password needs a username";
		if (!user.isEmpty() && password.isEmpty()) return "Enter the password, too";
		if (user.getBytes(StandardCharsets.UTF_8).length > 255 || password.getBytes(StandardCharsets.UTF_8).length > 255) return "Name and password: 255 characters at most";
		return "";
	}

	/** "host:port" into {host, port}; "[::1]:1080", too. Without a port the second is "". */
	public static String[] split(String address) {
		String s = address.strip();
		if (s.startsWith("[")) {
			int end = s.indexOf(']');
			if (end > 0) return new String[] {s.substring(1, end), s.startsWith(":", end + 1) ? s.substring(end + 2) : ""};
		}
		int colon = s.indexOf(':');
		if (colon < 0 || s.indexOf(':', colon + 1) >= 0) return new String[] {s, ""};
		return new String[] {s.substring(0, colon), s.substring(colon + 1)};
	}

	public static int port(String s) {
		try {
			return s.length() > 5 ? 0 : Integer.parseInt(s.strip());
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	/** A whole line as proxy sellers give it: ip:port:user:password, user:password@ip:port, both also with socks5:// in front. Null: it is none. */
	public static ProxyEntry parse(String line) {
		String s = line.strip().replaceFirst("(?i)^socks5h?://", "");
		if (s.isEmpty() || s.indexOf('\n') >= 0) return null;
		String user = "", pass = "";
		int at = s.lastIndexOf('@');
		if (at >= 0) {
			String login = s.substring(0, at);
			int c = login.indexOf(':');
			user = c < 0 ? login : login.substring(0, c);
			pass = c < 0 ? "" : login.substring(c + 1);
			s = s.substring(at + 1);
		} else if (!s.startsWith("[")) {
			String[] p = s.split(":", 4); // a password may hold colons
			if (p.length == 4) {
				user = p[2];
				pass = p[3];
				s = p[0] + ":" + p[1];
			}
		}
		String[] hp = split(s);
		ProxyEntry e = new ProxyEntry("", hp[0], port(hp[1]), user, pass);
		return e.port() > 0 && e.port() <= 65535 && !e.host().isEmpty() ? e : null;
	}

	@Override
	public String toString() {
		return "SOCKS5 proxy" + (hasLogin() ? " with login" : "");
	}
}
