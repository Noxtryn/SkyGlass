package dev.skyglass.fishing;

import dev.skyglass.combat.Alerts;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import dev.skyglass.nav.Navigator;
import dev.skyglass.nav.Waypoints;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * Rare catches and your party (1.59.32, asked for).
 * <p>
 * Yours: when SkyGlass shows the title of a rare catch (the Feesh list - the Yeti on Jerry's island like every other one - and the
 * Vanquisher), your party gets one short line with where you stand: {@code --> A YETI has spawned x: -12, y: 77, z: 104 <--}. It is
 * Feesh's own party line with the coordinates inside, so Feesh shows its title for it, and SkyHanni, Skyblocker and SkyGlass's [Go]
 * see the coordinates. A double hook says so ({@code --> DOUBLE HOOK! Two YETIs have spawned ... <--}).
 * <p>
 * Theirs: such a line from someone in your party (Feesh's form, or SkyHanni's "I caught a Yeti!") gives the same title with their name,
 * and its coordinates become the path target - only when no other target is shown and it is less than 400 blocks away.
 * <p>
 * It only sends while you are in a party: the party's own lines tell (joined, left, disbanded, a party chat line). When that is not
 * known yet it sends once, and Hypixel's "You are not in a party." that comes back is hidden. Nothing else is ever sent.
 * <p>
 * 1.59.33 (asked for): a Yeti also calls the party in for the loot share - "Lootshare!" a moment after its line (Feesh's word, so Feesh
 * rings for it). "Lootshare!" from someone in your party shows as a green title.
 */
public final class PartyCatch {
	private PartyCatch() {
	}

	/** "Party > [MVP+] Steve: text" - the sender and what was said. */
	private static final Pattern PARTY_LINE = Pattern.compile("^(?:Party|P) > (?:\\[[^\\]]+\\] )?([A-Za-z0-9_]{1,16})[^:]*: (.+)$");
	private static final Pattern FEESH = Pattern.compile("^--> (?:A|An) (.+?) has spawned(.*)<--$");
	private static final Pattern FEESH_DH = Pattern.compile("^--> DOUBLE HOOK! Two (.+?)s have spawned(.*)<--$");
	private static final Pattern SKYHANNI = Pattern.compile("^(DOUBLE HOOK: )?I caught (?:a|an) (.+?)!$");
	private static final Pattern NOT_IN_PARTY = Pattern.compile("^You are not (?:currently )?in a party\\.?$");
	private static final Pattern JOINED = Pattern.compile("^(?:You have joined .+'s party!|.+ joined the party\\.|Party Members \\(\\d+\\)|Party Leader: .+)$");
	private static final Pattern LEFT = Pattern.compile("^(?:You left the party\\.|The party was disbanded.*|.+ has disbanded the party!|You have been kicked from the party.*)$");

	/** The catches that also call the party in for the loot share, and the line for it (Feesh's, so Feesh rings for it). */
	private static final java.util.Set<String> LOOTSHARE = java.util.Set.of("Yeti");
	private static final String LOOTSHARE_LINE = "Lootshare!";

	/** Whether you are in a party: null while no line has said so yet. */
	private static Boolean inParty;
	private static long sentAt;
	/** When "Lootshare!" goes out (0: nothing waiting) - a moment after the catch line, so Hypixel takes both. */
	private static long lootshareAt;
	/** The path target this class set last (another one is never replaced). */
	private static Navigator.Target partyTarget;

	/** Your rare catch got its title (or its entrance): one line for the party, with where you are. */
	public static void own(String creature, boolean doubleHook) {
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		// #full
		if (!cfg.partyCatchShare || mc.player == null || mc.getConnection() == null || Boolean.FALSE.equals(inParty)) return;
		long now = System.currentTimeMillis();
		if (now - sentAt < 1500) return; // one line per catch, also when two lines come for it
		var p = mc.player.blockPosition();
		String at = "x: " + p.getX() + ", y: " + p.getY() + ", z: " + p.getZ();
		String up = creature.toUpperCase(Locale.ROOT);
		String line = doubleHook ? "--> DOUBLE HOOK! Two " + up + "s have spawned " + at + " <--"
				: "--> " + ("AEIOU".indexOf(up.charAt(0)) >= 0 ? "An " : "A ") + up + " has spawned " + at + " <--";
		sentAt = now;
		mc.getConnection().sendCommand("pc " + line);
		if (LOOTSHARE.contains(creature)) lootshareAt = now + 1500;
		// #end
	}

	/** Every tick: the "Lootshare!" that waits for its moment. */
	public static void tick() {
		// #full
		if (lootshareAt == 0 || System.currentTimeMillis() < lootshareAt) return;
		lootshareAt = 0;
		Minecraft mc = Minecraft.getInstance();
		if (!GlassConfig.get().partyCatchShare || mc.player == null || mc.getConnection() == null || Boolean.FALSE.equals(inParty)) return;
		sentAt = System.currentTimeMillis();
		mc.getConnection().sendCommand("pc " + LOOTSHARE_LINE);
		// #end
	}

	/** Every chat line (plain): what it says about the party, and a party member's rare catch. */
	public static void onChat(String t) {
		if (NOT_IN_PARTY.matcher(t).matches() || LEFT.matcher(t).matches()) {
			inParty = false;
			return;
		}
		if (JOINED.matcher(t).matches()) {
			inParty = true;
			return;
		}
		if (!t.startsWith("Party > ") && !t.startsWith("P > ")) return; // "P >": Hypixel's short channel names
		inParty = true;
		Matcher m = PARTY_LINE.matcher(t);
		if (m.matches()) theirs(m.group(1), m.group(2).trim());
	}

	/** Hypixel's "You are not in a party." right after a line SkyGlass sent: hidden (the party state is set from it anyway). */
	public static boolean hideReply(String plain) {
		return System.currentTimeMillis() - sentAt < 3000 && NOT_IN_PARTY.matcher(plain).matches();
	}

	private static void theirs(String sender, String said) {
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		if (!cfg.partyCatchShow || mc.player == null || sender.equalsIgnoreCase(mc.player.getGameProfile().name())) return;
		if (said.equalsIgnoreCase(LOOTSHARE_LINE)) { // come over: the loot share
			if (dev.skyglass.gui.Fx.none()) Titles.act("LOOTSHARE!", "PARTY  ·  " + sender, 0x55FF55);
			else Titles.act("LOOTSHARE!", "PARTY  ·  " + sender, 0x55FF55);
			dev.skyglass.sound.Tones.play(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 1.5f);
			return;
		}
		String name;
		boolean dh;
		Matcher m;
		if ((m = FEESH_DH.matcher(said)).matches()) {
			name = m.group(1);
			dh = true;
		} else if ((m = FEESH.matcher(said)).matches()) {
			name = m.group(1);
			dh = false;
		} else if ((m = SKYHANNI.matcher(said)).matches()) {
			name = m.group(2);
			dh = m.group(1) != null;
		} else return;
		if (name.equalsIgnoreCase("The Sea Emperor")) name = "The Loch Emperor"; // SkyHanni's older name for it
		String rarity = name.equalsIgnoreCase("Vanquisher") ? "EPIC" : Alerts.rareCatchRarity(name);
		if (rarity == null) return; // not one of the rare ones
		int rgb = Alerts.rarityColor(rarity);
		int[] c = Waypoints.coordsIn(said);
		String sub = (dh ? "DOUBLE HOOK" : "PARTY") + "  ·  " + sender;
		if (c != null) {
			Vec3 at = new Vec3(c[0] + 0.5, c[1], c[2] + 0.5);
			double d = mc.player.position().distanceTo(at);
			sub += "  ·  " + Math.round(d) + " m";
			Navigator.Target now = Navigator.target();
			if (d < 400 && (now == null || now == partyTarget)) {
				partyTarget = new Navigator.Target(name.toUpperCase(Locale.ROOT) + " · " + sender, at, rgb, 3.0, false);
				Navigator.go(partyTarget);
			}
		}
		if (dev.skyglass.gui.Fx.none()) Titles.act(name.toUpperCase(Locale.ROOT), sub, rgb);
		else Titles.act(name.toUpperCase(Locale.ROOT), sub, rgb);
		dev.skyglass.sound.Tones.play(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 1.2f);
	}
}
