package dev.skyglass.social;

import dev.skyglass.config.GlassConfig;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public final class People {
	public static final int PARTY = 6015231;
	public static final int MARKED = 16743129;
	private static final Pattern NAME = Pattern.compile("(?:\\[[^\\]]+] )?([A-Za-z0-9_]{1,16})");
	private static final String WHO = "(?:\\[[^\\]]+] )?([A-Za-z0-9_]{1,16})";
	private static final Pattern YOU_JOINED = Pattern.compile("^You have joined (?:\\[[^\\]]+] )?([A-Za-z0-9_]{1,16})(?:'s|') party!$");
	private static final Pattern WITH = Pattern.compile("^You'll be partying with: (.+)$");
	private static final Pattern JOINED = Pattern.compile(
		"^(?:Party Finder > )?(?:\\[[^\\]]+] )?([A-Za-z0-9_]{1,16}) joined the (?:party\\.|dungeon group! .*|group! .*)$"
	);
	private static final Pattern GONE = Pattern.compile(
		"^(?:Kicked )?(?:\\[[^\\]]+] )?([A-Za-z0-9_]{1,16}) (?:has left the party\\.|has been removed from the party\\.|because they were offline\\.|was removed from your party because they disconnected\\.)$"
	);
	private static final Pattern TRANSFER = Pattern.compile(
		"^The party was transferred to (?:\\[[^\\]]+] )?([A-Za-z0-9_]{1,16}) (?:by (?:\\[[^\\]]+] )?([A-Za-z0-9_]{1,16})|because (?:\\[[^\\]]+] )?([A-Za-z0-9_]{1,16}) left)$"
	);
	private static final Pattern LIST = Pattern.compile("^Party (?:Leader|Moderators|Members): (.+)$");
	private static final Pattern SAID = Pattern.compile("^(?:Party|P) > (?:\\[[^\\]]+] )?([A-Za-z0-9_]{1,16})[^:]*: .+$");
	private static final Pattern OVER = Pattern.compile(
		"^(?:You left the party\\.|The party was disbanded.*|.+ has disbanded the party!|You have been kicked from the party.*|You are not (?:currently )?in a party\\.?)$"
	);
	private static final People.Party PARTY_NOW = new People.Party();

	private People() {
	}

	public static void onChat(String plain) {
		Minecraft mc = Minecraft.getInstance();
		PARTY_NOW.line(plain, mc.player == null ? "" : mc.player.getGameProfile().name());
	}

	public static Set<String> party() {
		return Collections.unmodifiableSet(PARTY_NOW.members);
	}

	public static String giveBack() {
		Minecraft mc = Minecraft.getInstance();
		String to = PARTY_NOW.gaveLead;
		if (to != null && mc.getConnection() != null) {
			mc.getConnection().sendCommand("p transfer " + to);
			return "Giving the party back to " + to + ".";
		} else {
			return "Nobody in this party gave you the lead.";
		}
	}

	public static String mark(String name) {
		if (!name.matches("[A-Za-z0-9_]{1,16}")) {
			return "That is no player name.";
		} else {
			Set<String> all = GlassConfig.get().markedPlayers;
			boolean gone = all.removeIf(n -> n.equalsIgnoreCase(name));
			if (!gone) {
				all.add(name);
			}

			GlassConfig.save();
			return gone ? name + " is no longer marked." : name + " is marked.";
		}
	}

	public static String marks() {
		Set<String> all = GlassConfig.get().markedPlayers;
		return all.isEmpty() ? "No marked players. /sg mark <name> marks one." : "Marked: " + String.join(", ", all);
	}

	private static boolean marked(String name) {
		for (String n : GlassConfig.get().markedPlayers) {
			if (n.equalsIgnoreCase(name)) {
				return true;
			}
		}

		return false;
	}

	public static int glowColor(Entity e) {
		if (!(e instanceof Player p)) {
			return -1;
		} else {
			GlassConfig c = GlassConfig.get();
			boolean marks = c.markedGlow && !c.markedPlayers.isEmpty();
			boolean party = c.partyGlow && !PARTY_NOW.members.isEmpty();
			if ((marks || party) && p != Minecraft.getInstance().player) {
				String name = p.getGameProfile().name();
				if (marks && marked(name)) {
					return 16743129;
				} else {
					return party && PARTY_NOW.members.contains(name.toLowerCase(Locale.ROOT)) ? 6015231 : -1;
				}
			} else {
				return -1;
			}
		}
	}

	static int wordAt(String text, String name, int from) {
		for (int i = from; i + name.length() <= text.length(); i++) {
			if (text.regionMatches(true, i, name, 0, name.length())) {
				boolean left = i == 0 || !part(text.charAt(i - 1));
				boolean right = i + name.length() == text.length() || !part(text.charAt(i + name.length()));
				if (left && right) {
					return i;
				}
			}
		}

		return -1;
	}

	private static boolean part(char c) {
		return c == '_' || c >= '0' && c <= '9' || c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z';
	}

	public static Component chat(String plain, Component line) {
		GlassConfig c = GlassConfig.get();
		if (c.markedChat && !c.markedPlayers.isEmpty()) {
			Component out = null;

			for (String name : c.markedPlayers) {
				if (wordAt(plain, name, 0) >= 0) {
					out = colour(out == null ? line : out, name);
				}
			}

			return out;
		} else {
			return null;
		}
	}

	private static Component colour(Component line, String name) {
		MutableComponent out = Component.empty();
		line.visit((style, text) -> {
			int from = 0;

			for (int i = text.indexOf(167) >= 0 ? -1 : wordAt(text, name, 0); i >= 0; i = wordAt(text, name, from)) {
				if (i > from) {
					out.append(Component.literal(text.substring(from, i)).withStyle(style));
				}

				out.append(Component.literal(text.substring(i, i + name.length())).withStyle(style.withColor(16743129).withBold(true)));
				from = i + name.length();
			}

			if (from < text.length()) {
				out.append(Component.literal(text.substring(from)).withStyle(style));
			}

			return Optional.empty();
		}, Style.EMPTY);
		return out;
	}

	static final class Party {
		final Set<String> members = new LinkedHashSet<>();
		String gaveLead;

		void line(String t, String me) {
			if (t.contains("arty") || t.startsWith("P > ") || t.startsWith("Kicked ") || t.contains("group!")) {
				if (People.OVER.matcher(t).matches()) {
					this.clear();
				} else {
					Matcher m;
					if ((m = People.YOU_JOINED.matcher(t)).matches()) {
						this.clear();
						this.add(m.group(1));
					} else if ((m = People.WITH.matcher(t)).matches()) {
						this.all(m.group(1));
					} else if (t.startsWith("Party Members (")) {
						this.members.clear();
					} else if ((m = People.LIST.matcher(t)).matches()) {
						this.all(m.group(1));
					} else if ((m = People.TRANSFER.matcher(t)).matches()) {
						this.add(m.group(1));
						if (m.group(2) != null) {
							this.gaveLead = m.group(1).equalsIgnoreCase(me) ? m.group(2) : null;
						} else {
							this.members.remove(m.group(3).toLowerCase(Locale.ROOT));
							this.gaveLead = null;
						}
					} else if ((m = People.GONE.matcher(t)).matches()) {
						this.members.remove(m.group(1).toLowerCase(Locale.ROOT));
						if (m.group(1).equalsIgnoreCase(this.gaveLead)) {
							this.gaveLead = null;
						}
					} else if ((m = People.JOINED.matcher(t)).matches() || (m = People.SAID.matcher(t)).matches()) {
						this.add(m.group(1));
					}
				}
			}
		}

		private void clear() {
			this.members.clear();
			this.gaveLead = null;
		}

		private void add(String name) {
			this.members.add(name.toLowerCase(Locale.ROOT));
		}

		private void all(String names) {
			for (String part : names.split("[●,]")) {
				Matcher m = People.NAME.matcher(part.strip());
				if (m.matches()) {
					this.add(m.group(1));
				}
			}
		}
	}
}
