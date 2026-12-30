package dev.skyglass.garden;

import dev.skyglass.pace.Beat;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardTracker;
import dev.skyglass.board.Island;
import dev.skyglass.board.Rates;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import dev.skyglass.util.Rx;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;

/**
 * When to change your loadout while you farm (6.12.2026, asked for). Pests come when their cooldown is over, and gear that shortens it
 * counts the moment you wear it - so one farms in the farming loadout, changes to the pest loadout shortly before the end, and back once
 * the pests are there. SkyGlass says when: a title as soon as the tab list's "Cooldown" is down to the time you chose, and one when the
 * pests have spawned. You change it yourself.
 * <p>
 * Which loadout you wear is the game's word: "You equipped Mining!" (from the owner's logs) and the Loadouts menu, whose worn loadout is
 * the one without "Left-click to equip!" (recorded). The two loadouts are picked in Settings > Farming; without them the titles say "pest
 * gear" and "farming gear".
 */
public final class Loadouts {
	private Loadouts() {
	}

	static final int NOTHING = 0, PEST = 1, FARM = 2;
	private static final Pattern EQUIPPED = Pattern.compile("^You equipped (.{1,40})!$");
	private static final Pattern NUMBERED = Pattern.compile("^Loadout \\d{1,2}$");
	/** The menu's twelve places for loadouts (the same block on every page; recorded). */
	public static final int[] SLOTS = {14, 15, 16, 23, 24, 25, 32, 33, 34, 41, 42, 43};
	/** The last lines of a loadout in the menu: the one you wear has only the second. */
	public static final String EQUIP = "Left-click to equip", EDIT = "Right-click to edit";
	/** How long after the pests came the way back is worth saying, how often a title comes again and how often at most. */
	private static final long BACK_MS = 60_000, AGAIN_MS = 15_000;
	private static final int TIMES = 3;

	private static int ticks, said, times;
	private static long saidAt;
	/** SkyGlass asked for the pest loadout since the last pests: without a known loadout the way back is said then too. */
	private static boolean asked;
	/**
	 * When you changed your loadout after the title (0: not, or back again). While the pest loadout was never chosen that is how SkyGlass
	 * knows that you wear it: the first change after "SWITCH" is the one to it, the next one the way back.
	 */
	private static long changedAt;

	// ------------------------------------------------------------------------------------------------ the game's words (tested)

	/** "You equipped Mining!" - "Mining"; null for any other line. */
	static String equipped(String plain) {
		Matcher m = EQUIPPED.matcher(plain);
		return m.matches() ? m.group(1) : null;
	}

	/** Whether a name is one of your loadouts: in the list of the menu, or still called by its number; anything while no list is known. */
	static boolean loadout(String name, List<String> known) {
		return known.isEmpty() || known.contains(name) || NUMBERED.matcher(name).matches();
	}

	/** Whether a loadout with this text is the one you wear: a filled one that cannot be equipped. */
	public static boolean wornOne(List<String> lore) {
		return lore.size() > 8 && has(lore, EDIT) && !has(lore, EQUIP);
	}

	private static boolean has(List<String> lore, String start) {
		for (String l : lore) if (l.strip().startsWith(start)) return true;
		return false;
	}

	/** The tab list's pest cooldown in seconds: "4m 12s", 0 for "READY"; -1 for anything else ("MAX PESTS"). */
	static int cooldown(String s) {
		return s != null && s.strip().equalsIgnoreCase("READY") ? 0 : GardenAlerts.seconds(s);
	}

	/**
	 * What to say now. {@code cooldown} as {@link #cooldown} reads it, {@code at}: the seconds left at which to change, {@code farming}: you
	 * break blocks right now, {@code sinceSpawn}: ms since the last pests (-1: none), {@code worn}: the loadout you wear ("" - not known),
	 * {@code pest}: the pest loadout's name ("" - not chosen), {@code asked}: the pest loadout was asked for since the last pests,
	 * {@code changed}: and you changed your loadout then (what counts while the names are not known).
	 */
	static int due(int cooldown, int at, boolean farming, long sinceSpawn, String worn, String pest, boolean asked, boolean changed) {
		boolean known = !pest.isEmpty() && !worn.isEmpty(), pestOn = known ? worn.equalsIgnoreCase(pest) : changed;
		if (sinceSpawn >= 0 && sinceSpawn < BACK_MS) return pestOn || !known && asked ? FARM : NOTHING;
		return farming && cooldown >= 0 && cooldown <= at && !pestOn ? PEST : NOTHING;
	}

	/**
	 * Whether the title for the pest loadout comes this moment or came one ago: it says the cooldown too, so the plain "PEST COOLDOWN" keeps
	 * quiet then. {@code since}: ms since it was said last.
	 */
	static boolean speaks(int due, int said, int times, long since) {
		return due == PEST && (said != PEST || since < 3000 || times < TIMES && since > AGAIN_MS - 2000);
	}

	// ------------------------------------------------------------------------------------------------ in the game

	/** Your loadouts as their menu showed them, page after page (for the settings). */
	public static List<String> names() {
		List<String> out = new ArrayList<>();
		for (List<String> page : BoardTracker.garden().loadouts.values()) for (String n : page) if (!out.contains(n)) out.add(n);
		return out;
	}

	/** For the settings: "Not set", your loadouts, and the chosen one when it is none of them (another profile's). */
	public static String[] choices(String chosen) {
		List<String> out = new ArrayList<>();
		out.add("Not set");
		out.addAll(names());
		if (chosen != null && !chosen.isEmpty() && !out.contains(chosen)) out.add(chosen);
		return out.toArray(new String[0]);
	}

	/** The loadout you wear, "" while SkyGlass does not know it. */
	public static String worn() {
		String w = BoardTracker.garden().wearing;
		return w == null ? "" : w;
	}

	/**
	 * The Loadouts menu is open: the names of the page's loadouts and the one you wear. {@code page}: from 1. {@code names} and {@code lore}
	 * by slot (null: an empty one).
	 */
	public static void onMenu(int page, String[] names, List<List<String>> lore) {
		List<String> found = new ArrayList<>();
		String worn = null;
		for (int slot : SLOTS) {
			if (slot >= names.length || names[slot] == null || lore.get(slot) == null) continue;
			if (!has(lore.get(slot), EDIT)) continue;
			String name = names[slot].strip();
			found.add(name);
			if (wornOne(lore.get(slot))) worn = name;
		}
		if (found.isEmpty()) return;
		GardenState st = BoardTracker.garden();
		boolean changed = !found.equals(st.loadouts.put(page, found));
		if (worn != null && !worn.equals(st.wearing)) {
			st.wearing = worn;
			changed = true;
		}
		if (changed) BoardTracker.gardenChanged();
	}

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay) return;
			try {
				String text = message.getString();
				if (!text.contains("You equipped ")) return;
				String name = equipped(Rx.noCodes(text).strip());
				if (name == null || !loadout(name, names())) return;
				changedAt = changedAt > 0 || !asked ? 0 : System.currentTimeMillis();
				GardenState st = BoardTracker.garden();
				if (name.equals(st.wearing)) return;
				st.wearing = name;
				BoardTracker.gardenChanged();
			} catch (RuntimeException e) {
				dev.skyglass.combat.Alerts.chatError(e); // never out of the chat packet's handler
			}
		});
		Beat.end("garden.Loadouts", Loadouts::tick);
	}

	private static int dueNow(GlassConfig cfg, long now) {
		long spawn = GardenAlerts.lastSpawnAt();
		if (changedAt > 0 && changedAt < spawn && now - spawn > BACK_MS) changedAt = 0; // the pests came a while ago and you never said you are back
		return due(cooldownNow(), cfg.loadoutSwitchAt, FarmingHud.farming(8000), spawn > 0 ? now - spawn : -1, worn(), cfg.pestLoadout, asked, changedAt > 0);
	}

	/** Asked by the title for the end of the pest cooldown: whether the loadout's own title says it already. */
	static boolean speaksNow(GlassConfig cfg) {
		long now = System.currentTimeMillis();
		return cfg.loadoutRemind && speaks(dueNow(cfg, now), said, times, now - saidAt);
	}

	private static void tick(Minecraft mc) {
		if (++ticks % 10 != 0) return;
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.loadoutRemind || mc.player == null || BoardReader.island() != Island.GARDEN) {
			said = NOTHING;
			return;
		}
		try {
			long now = System.currentTimeMillis(), spawn = GardenAlerts.lastSpawnAt();
			int due = dueNow(cfg, now);
			if (due != said) {
				said = due;
				times = 0;
				saidAt = 0;
			}
			if (due == NOTHING) {
				if (spawn > 0 && now - spawn < BACK_MS) asked = false; // you are back (or never left)
				return;
			}
			if (times >= TIMES || now - saidAt < AGAIN_MS || Titles.busy()) return; // a title that stands (where the pests are) is not wiped out
			times++;
			saidAt = now;
			asked = due == PEST;
			show(mc, cfg, due);
		} catch (RuntimeException e) {
			dev.skyglass.debug.DebugLog.error("garden.Loadouts", e);
		}
	}

	/** The pest cooldown the tab list shows, in seconds (-1: none). */
	static int cooldownNow() {
		TabInfo tab = BoardReader.tab();
		return tab == null ? -1 : cooldown(tab.pairs("pests").get("Cooldown"));
	}

	private static void show(Minecraft mc, GlassConfig cfg, int due) {
		Integer k = cfg.keybinds.get("loadout");
		String key = k == null || k < 0 ? "" : "  ·  key " + dev.skyglass.util.Mc.keyName(k); // the key that opens the Loadouts menu
		if (due == PEST) {
			int cd = cooldownNow();
			String when = cd <= 0 ? "cooldown is over" : "cooldown " + Rates.duration(cd * 1000L);
			Titles.act("SWITCH", "to " + (cfg.pestLoadout.isEmpty() ? "your pest gear" : cfg.pestLoadout) + "  ·  " + when + key, 0xC77DFF); // one word: a longer title reaches over the milestone card
		} else Titles.act("SWITCH", "back to " + (cfg.farmLoadout.isEmpty() ? "your farming gear" : cfg.farmLoadout) + "  ·  the pests are here" + key, 0x6BE68A);
		if (cfg.luckSounds && mc.player != null) dev.skyglass.sound.Tones.play(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.6f, due == PEST ? 1.4f : 1.0f);
	}

	/** What the pest card says about the loadout: the name you should wear now ("" - nothing to change). */
	static String wanted() {
		GlassConfig cfg = GlassConfig.get();
		return said == PEST ? cfg.pestLoadout.isEmpty() ? "Pest gear" : cfg.pestLoadout : said == FARM ? cfg.farmLoadout.isEmpty() ? "Farming gear" : cfg.farmLoadout : "";
	}
}
