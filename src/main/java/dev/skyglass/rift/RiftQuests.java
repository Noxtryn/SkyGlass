package dev.skyglass.rift;

import dev.skyglass.board.BoardReader;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import dev.skyglass.util.Rx;
import dev.skyglass.world.Soft;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Side tasks of the Rift that are driven by server messages: Gunther's race, the 56 wooden buttons, the Bacte kill zone,
 * the Punchcard Artifact and the Horsezooka. Nothing here clicks, moves or sends anything.
 */
public final class RiftQuests {
	private RiftQuests() {}

	record Spot(String house, Vec3 pos, List<BlockPos> buttons) {}

	static final List<Vec3> RACE = loadRace();
	static final List<Spot> SPOTS = loadButtons();
	static final int BUTTONS = 56, PUNCH_LIMIT = 20;

	private static final Pattern RACE_DONE = Pattern.compile("^RIFT RACING Race finished in (\\d+:\\d+\\.\\d+)!.*");
	private static final Pattern BUTTON = Pattern.compile("^You have hit (\\d+)/56 of the wooden buttons!$");
	private static final Pattern KILL = Pattern.compile("^⚠ Get back in the arena or you will DIE(!+) ⚠$");
	private static final Pattern PUNCH = Pattern.compile("^PUNCHCARD! You punched (?:\\[[^]]+] )?(\\w+) and both regained .*");

	private static boolean racing;
	private static int raceNext;
	private static long raceStart;
	private static final Set<BlockPos> hit = new HashSet<>();
	private static int counted = -1;
	private static boolean allButtons;
	private static long killUntil, killSeen;
	private static final Set<String> punched = new HashSet<>();
	private static boolean punchLimit;
	private static String tool = "";

	// ---------------------------------------------------------------- pure parsing (tested)

	/** -1 nothing, 0 started, 1 finished, 2 cancelled. */
	static int raceEvent(String line) {
		if (line.equals("RIFT RACING Race started! Good luck!")) return 0;
		if (RACE_DONE.matcher(line).matches()) return 1;
		if (line.startsWith("RIFT RACING Race cancelled!")) return 2;
		return -1;
	}

	static int buttonCount(String line) {
		if (line.equals("You've hit all 56 wooden buttons!")) return BUTTONS;
		Matcher m = BUTTON.matcher(line);
		return m.matches() ? Integer.parseInt(m.group(1)) : -1;
	}

	/** Exclamation marks of the kill-zone warning (more marks, less time), 0 if the line is something else. */
	static int killLevel(String line) {
		Matcher m = KILL.matcher(line);
		return m.matches() ? m.group(1).length() : 0;
	}

	static String punchedName(String line) {
		Matcher m = PUNCH.matcher(line);
		return m.matches() ? m.group(1) : "";
	}

	static String clock(long ms) {
		long s = Math.max(0, ms / 1000);
		return s >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
				: String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
	}

	/** Next race point after the player stands at {@code pos}: skips points the player already passed, looking a few ahead. */
	static int advance(List<Vec3> route, int next, Vec3 pos) {
		for (int j = Math.min(route.size() - 1, next + 5); j >= next; j--)
			if (j >= 0 && route.get(j).distanceToSqr(pos) < 2.6 * 2.6) return j + 1;
		return next;
	}

	// ---------------------------------------------------------------- data

	private static List<String> lines(String file) {
		List<String> out = new ArrayList<>();
		try (var input = RiftQuests.class.getResourceAsStream("/assets/skyglass/data/rift/" + file + ".txt")) {
			if (input == null) return out;
			try (var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
				for (String line; (line = reader.readLine()) != null;) if (!line.isBlank()) out.add(line.strip());
			}
		} catch (IOException ignored) {
			out.clear();
		}
		return out;
	}

	private static BlockPos block(String xyz) {
		String[] p = xyz.strip().split(" ");
		if (p.length != 3) throw new IllegalArgumentException(xyz);
		return new BlockPos(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]));
	}

	private static List<Vec3> loadRace() {
		try {
			return lines("RiftRace").stream().map(l -> Vec3.atBottomCenterOf(block(l)).add(0, .05, 0)).toList();
		} catch (IllegalArgumentException bad) {
			return List.of();
		}
	}

	private static List<Spot> loadButtons() {
		List<Spot> out = new ArrayList<>();
		try {
			for (String l : lines("RiftWoodenButtons")) {
				String[] part = l.split("\\|");
				if (part.length != 3) return List.of();
				out.add(new Spot(part[0], Vec3.atBottomCenterOf(block(part[1])).add(0, .05, 0),
						Arrays.stream(part[2].split(";")).map(RiftQuests::block).toList()));
			}
		} catch (IllegalArgumentException bad) {
			return List.of();
		}
		return List.copyOf(out);
	}

	// ---------------------------------------------------------------- state

	public static void reset() {
		racing = false;
		raceNext = 0;
		killUntil = killSeen = 0;
		punched.clear();
		punchLimit = false;
		tool = "";
	}

	private static String area() {
		var st = BoardReader.state();
		return st == null ? "" : st.location.toLowerCase(Locale.ROOT);
	}

	private static boolean buttonsActive() {
		return GlassConfig.get().riftButtons && !allButtons && !SPOTS.isEmpty() && area().contains("dreadfarm");
	}

	public static boolean racing() { return racing && GlassConfig.get().riftRace && !RACE.isEmpty(); }

	public static void chat(String text) {
		String line = Rx.noCodes(text).strip();
		var cfg = GlassConfig.get();
		long now = System.currentTimeMillis();
		if (!RiftRun.here()) return;
		switch (raceEvent(line)) {
			case 0 -> { racing = true; raceNext = 0; raceStart = now; dev.skyglass.race.Ghost.begin("rift", "Rift race", now); }
			case 1 -> {
				if (racing && cfg.riftRace) Titles.showInstant("RACE FINISHED", line.replaceAll(".*finished in ([^!]+)!.*", "$1"), 0xFFD45C);
				racing = false;
				dev.skyglass.race.Ghost.end("rift", now);
			}
			case 2 -> { racing = false; dev.skyglass.race.Ghost.drop("rift"); }
			default -> {}
		}
		int buttons = buttonCount(line);
		if (buttons >= 0) buttonHit(buttons);
		int level = killLevel(line);
		if (level > 0) {
			killSeen = now;
			killUntil = now + 250L * Math.max(1, 12 - level);
			var mc = Minecraft.getInstance();
			if (cfg.riftKillZone && mc.player != null)
				dev.skyglass.sound.Tones.play(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, .6f);
		}
		String name = punchedName(line);
		if (!name.isEmpty()) punched.add(name.toLowerCase(Locale.ROOT));
		if (line.startsWith("UH OH! You reached the limit of 20 players")) punchLimit = true;
	}

	private static void buttonHit(int count) {
		counted = count;
		if (count >= BUTTONS) {
			allButtons = true;
			SPOTS.forEach(s -> hit.addAll(s.buttons()));
			if (GlassConfig.get().riftButtons) {
				Titles.showInstant("ALL 56 BUTTONS", "Buttons Enigma Soul unlocked", 0xFFC45C);
				if (Soft.on() && !Soft.sightOnly()) dev.skyglass.nav.EnigmaSouls.find("Buttons");
			}
			return;
		}
		var mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		BlockPos pick = null;
		if (mc.hitResult instanceof BlockHitResult h && h.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
				&& isButton(h.getBlockPos()) && !hit.contains(h.getBlockPos())) pick = h.getBlockPos();
		if (pick == null) {
			// Blowgun or a click at an angle: the newly pressed button is still powered for a second.
			double best = 24 * 24;
			for (Spot s : SPOTS) for (BlockPos b : s.buttons()) {
				if (hit.contains(b)) continue;
				var state = mc.level.getBlockState(b);
				if (!(state.getBlock() instanceof ButtonBlock) || !state.getValue(ButtonBlock.POWERED)) continue;
				double d = mc.player.position().distanceToSqr(Vec3.atCenterOf(b));
				if (d < best) { best = d; pick = b; }
			}
		}
		if (pick != null) hit.add(pick.immutable());
	}

	private static boolean isButton(BlockPos p) {
		for (Spot s : SPOTS) if (s.buttons().contains(p)) return true;
		return false;
	}

	private static int left(Spot s) {
		int n = 0;
		for (BlockPos b : s.buttons()) if (!hit.contains(b)) n++;
		return n;
	}

	private static Spot nearestSpot(Vec3 me) {
		Spot best = null;
		double d = 96 * 96;
		for (Spot s : SPOTS) {
			if (left(s) == 0) continue;
			double x = s.pos().distanceToSqr(me);
			if (x < d) { d = x; best = s; }
		}
		return best;
	}

	/** Every client tick inside the Rift. */
	public static void tick(Minecraft mc, long now) {
		var cfg = GlassConfig.get();
		if (racing) {
			if (now - raceStart > 10 * 60_000L) racing = false;
			else raceNext = advance(RACE, raceNext, mc.player.position());
			if (raceNext >= RACE.size()) racing = false;
		}
		if (cfg.riftKillZone && now < killUntil && now - killSeen < 1500)
			Titles.hold("GET BACK IN THE ARENA", String.format(Locale.ROOT, "%.2fs left", (killUntil - now) / 1000.0), 0xFF5A5A);
	}

	/** Five-tick update from {@link RiftMarks#tick}: path targets, block glow and particles. */
	static void update(Minecraft mc, String held, Map<String, List<Vec3>> targets, Map<BlockPos, Integer> blocks, long now) {
		tool = held == null ? "" : held;
		Vec3 me = mc.player.position();
		if (racing()) {
			targets.put("race", List.of(RACE.get(raceNext)));
			Vec3 from = raceNext == 0 ? me : RACE.get(raceNext - 1);
			RiftLight.trail(from, RACE.get(raceNext), 0xFFD45C, true, now);
		}
		if (buttonsActive()) {
			List<Vec3> spots = new ArrayList<>();
			for (Spot s : SPOTS) {
				if (left(s) == 0) continue;
				spots.add(s.pos());
				if (s.pos().distanceToSqr(me) > 32 * 32) continue;
				for (BlockPos b : s.buttons())
					if (!hit.contains(b) && mc.level.getBlockState(b).getBlock() instanceof ButtonBlock) blocks.put(b, 0xFFC45C);
			}
			if (!spots.isEmpty()) targets.put("buttons", spots);
		}
	}

	/** Every frame, from {@link RiftMarks#emit}. */
	// #full
	static void emit(Minecraft mc, long now) {
		var cfg = GlassConfig.get();
		Vec3 me = mc.player.position();
		if (racing()) {
			int limit = Math.clamp(cfg.riftPreview, 2, 8);
			for (int i = raceNext; i < Math.min(RACE.size(), raceNext + limit); i++) {
				Vec3 at = RACE.get(i);
				boolean first = i == raceNext;
				int rgb = first ? 0xFFD45C : 0xFF9F5C;
				if (i > raceNext) RiftLight.ribbon(RACE.get(i - 1), at, i == raceNext + 1 ? 0xFFC15C : rgb, true);
				RiftLight.halo(at, first ? .62 : .42, rgb, first);
				if (first) RiftMarks.label(at.add(0, .55, 0), "Race " + (i + 1) + "/" + RACE.size() + " · "
						+ Math.round(at.distanceTo(me)) + "m · " + clock(now - raceStart), rgb);
			}
		}
		if (buttonsActive()) {
			Spot s = nearestSpot(me);
			if (s != null) {
				double d = s.pos().distanceTo(me);
				boolean close = d <= 2.5;
				RiftLight.halo(s.pos(), close ? .45 : .7, close ? 0x66F4B1 : 0xFFC45C, !close);
				String text = close ? s.house() + " · hit " + left(s) + " glowing" : "Hit buttons here · " + left(s) + " left · " + Math.round(d) + "m";
				RiftMarks.label(s.pos().add(0, 1.1, 0), text, close ? 0x66F4B1 : 0xFFC45C);
			}
		}
	}

	// #end
	// ---------------------------------------------------------------- glow and hiding

	/** Players you have not punched yet, once a Punchcard message showed that the artifact is active this visit. */
	public static boolean unpunched(net.minecraft.world.entity.player.Player p) {
		var mc = Minecraft.getInstance();
		return GlassConfig.get().riftPunchcard && !punched.isEmpty() && !punchLimit && p != mc.player
				&& p.getUUID().version() == 4 && !punched.contains(p.getGameProfile().name().toLowerCase(Locale.ROOT));
	}

	/** Horses of the Horsezooka hide while you hold it, so they do not block your view. */
	public static boolean hides(Entity e) {
		return tool.equals("HORSEZOOKA") && GlassConfig.get().riftHorsezooka && RiftRun.here()
				&& net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath().equals("horse");
	}

	// ---------------------------------------------------------------- board

	public static String race() {
		if (!racing()) return "";
		return raceNext + "/" + RACE.size() + " · " + clock(System.currentTimeMillis() - raceStart);
	}

	public static String buttons() {
		if (!buttonsActive()) return "";
		int known = Math.max(counted, hit.size());
		return (known < 0 ? "?" : known) + "/" + BUTTONS;
	}

	public static String punchcard() {
		if (!GlassConfig.get().riftPunchcard || punched.isEmpty()) return "";
		return punchLimit ? "limit reached" : punched.size() + "/" + PUNCH_LIMIT;
	}

	public static String ubik() {
		// the reminder itself is ReadyAgain's (Settings → World): this only shows its countdown inside the Rift
		var cfg = GlassConfig.get();
		Long ready = cfg.readyAgain.get("ubik");
		return !cfg.ubikReady || ready == null ? "" : clock(ready - System.currentTimeMillis());
	}
}
