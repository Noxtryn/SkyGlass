package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Small helpers of the Dwarven Mines and the Deep Caverns (1.56.0) - all of it only shown:
 * <ul>
 * <li><b>Fetchur</b>: his riddle of the day in plain words ("20 Yellow Stained Glass") as a title, with how many you have, and over his
 * head while you are near. The twelve riddles are the community wiki's.</li>
 * <li><b>Puzzler</b>: his arrows turned into the block to mine - start on the glowstone he stands on, one block per arrow - boxed until
 * he says it is solved.</li>
 * <li><b>Deep Caverns</b>: the Lift Operator of the layer you are on, labelled through walls; {@code /sg lift} shows the way.</li>
 * </ul>
 */
public final class DwarvenHelpers {
	private DwarvenHelpers() {
	}

	/** One of Fetchur's riddles: the words, the item, its SkyBlock id for your stock (null: several items fit) and how many. */
	record Fetch(String hint, String item, String id, int amount) {
	}

	static final Fetch[] FETCH = {
			new Fetch("yellow and see through", "Yellow Stained Glass", null, 20),
			new Fetch("circular and sometimes moves", "Compass", "COMPASS", 1),
			new Fetch("expensive minerals", "Mithril", "MITHRIL_ORE", 20),
			new Fetch("useful during celebrations", "Firework Rocket", null, 1),
			new Fetch("hot and gives energy", "Cheap, Decent or Black Coffee", null, 1),
			new Fetch("tall and can be opened", "Iron or Wooden Door", null, 1),
			new Fetch("brown and fluffy", "Rabbit's Foot", "RABBIT_FOOT", 3),
			new Fetch("explosive but more than usual", "Superboom TNT", "SUPERBOOM_TNT", 1),
			new Fetch("wearable and grows", "Pumpkin", "PUMPKIN", 1),
			new Fetch("shiny and makes sparks", "Flint and Steel", "FLINT_AND_STEEL", 1),
			new Fetch("green and some dudes trade stuff for it", "Emerald", "EMERALD", 50),
			new Fetch("red and soft", "Red Wool", null, 50)};

	private static final Pattern FETCHUR = Pattern.compile("^\\[NPC\\] Fetchur: (?:its|theyre|it's|they're) (.+)$");
	private static final Vec3 FETCHUR_AT = new Vec3(84.5, 224, -117.5);
	private static final Vec3 FETCHUR_LABEL_AT = FETCHUR_AT.add(0, 2.9, 0);
	private static Fetch today;
	private static String todayLabel = "";
	/** The lift's two label lines per layer (made once). */
	private static final String[] LIFT_LINE = new String[6];
	private static final Vec3[] LIFT_AT = new Vec3[6];

	/** The glowstone the Puzzler stands on: the start of his arrows. */
	private static final BlockPos PUZZLE_START = new BlockPos(181, 195, 135);
	private static BlockPos puzzleAnswer;
	private static long puzzleAt;

	/** The Lift Operator's stop on each layer of the Deep Caverns (x 45.5, z 15.5), top to bottom. */
	private static final String[] LAYERS = {"Gunpowder Mines", "Lapis Quarry", "Pigmen's Den", "Slimehill", "Diamond Reserve", "Obsidian Sanctuary"};
	private static final int[] LAYER_Y = {150, 121, 101, 66, 38, 13};

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
			if (overlay) return;
			String t = dev.skyglass.util.Rx.noCodes(msg.getString()).strip();
			if (t.startsWith("[NPC] Fetchur: ")) fetchur(t);
			else if (t.startsWith("[NPC] Puzzler: ")) puzzler(t.substring("[NPC] Puzzler: ".length()));
		});
	}

	// ------------------------------------------------------------------------------------------------ Fetchur

	private static void fetchur(String t) {
		Matcher m = FETCHUR.matcher(t);
		if (!m.find()) return;
		String hint = m.group(1).toLowerCase(Locale.ROOT);
		for (Fetch f : FETCH) {
			if (!hint.contains(f.hint())) continue;
			today = f;
			todayLabel = "Fetchur wants " + f.amount() + " " + f.item();
			if (!GlassConfig.get().fetchurHelper) return;
			long have = f.id() == null ? 0 : dev.skyglass.planner.Stock.seen(f.id());
			Titles.show("FETCHUR", f.amount() + " " + f.item() + (have > 0 ? " · you have " + have : ""), 0xFFD76B);
			return;
		}
	}

	// ------------------------------------------------------------------------------------------------ Puzzler

	/** Only arrows (the replies "Nice!", "Wrong block", "Come back tomorrow" have words between them). */
	private static void puzzler(String rest) {
		if (rest.matches(".*[A-Za-z].*")) {
			if (rest.contains("Nice!") || rest.toLowerCase(Locale.ROOT).contains("tomorrow")) puzzleAnswer = null; // solved (or done today)
			return;
		}
		if (!GlassConfig.get().puzzlerSolver) return;
		int x = PUZZLE_START.getX(), z = PUZZLE_START.getZ(), n = 0;
		for (char c : rest.toCharArray()) {
			switch (c) { // facing the room's entrance from the glowstone: forward, back, left, right
				case '▲' -> z++;
				case '▼' -> z--;
				case '◀' -> x++;
				case '▶' -> x--;
				default -> {
					continue;
				}
			}
			n++;
		}
		if (n == 0) return;
		puzzleAnswer = new BlockPos(x, PUZZLE_START.getY(), z);
		puzzleAt = System.currentTimeMillis();
		dev.skyglass.gui.LuckShow.say("Puzzler: mine the boxed block", 0xFF6BD8);
	}

	// ------------------------------------------------------------------------------------------------ Deep Caverns

	/** The layer you are on (the stop nearest to your height), or -1 outside the Deep Caverns. */
	private static int layer(Minecraft mc) {
		if (mc.player == null || BoardReader.island() != Island.DEEP_CAVERNS) return -1;
		double y = mc.player.getY();
		int best = 0;
		for (int i = 1; i < LAYER_Y.length; i++) if (Math.abs(LAYER_Y[i] - y) < Math.abs(LAYER_Y[best] - y)) best = i;
		return best;
	}

	/** {@code /sg lift}: the way to this layer's Lift Operator; what to say back. */
	public static String routeToLift() {
		Minecraft mc = Minecraft.getInstance();
		int l = layer(mc);
		if (l < 0) return "Only in the Deep Caverns.";
		dev.skyglass.nav.Navigator.go(new dev.skyglass.nav.Navigator.Target("Lift Operator (" + LAYERS[l] + ")", new Vec3(45.5, LAYER_Y[l], 15.5), 0xFFD76B, 3, false));
		return "Showing the way to the Lift Operator of the " + LAYERS[l] + ".";
	}

	// ------------------------------------------------------------------------------------------------ drawing

	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		GlassConfig cfg = GlassConfig.get();
		Vec3 me = mc.player.position();
		Island is = BoardReader.island();
		if (is == Island.DWARVEN) {
			if (cfg.fetchurHelper && today != null && me.distanceToSqr(FETCHUR_AT) < 64 * 64)
				Gizmos.billboardText(todayLabel, FETCHUR_LABEL_AT,
						TextGizmo.Style.forColorAndCentered(0xFFFFD76B).withScale(0.5f)).setAlwaysOnTop();
			if (cfg.puzzlerSolver && puzzleAnswer != null && System.currentTimeMillis() - puzzleAt < 10 * 60_000L) {
				Gizmos.cuboid(new AABB(puzzleAnswer).inflate(0.02), GizmoStyle.strokeAndFill(0xFFFF6BD8, 4f, 0x50FF6BD8)).setAlwaysOnTop();
				Gizmos.billboardText("Mine this", Vec3.atCenterOf(puzzleAnswer).add(0, 1.2, 0), TextGizmo.Style.forColorAndCentered(0xFFFF6BD8).withScale(0.5f)).setAlwaysOnTop();
			}
		} else if (is == Island.HOLLOWS) {
			NucleusHelper.emitPlaces(me); // where the found crystals go
		} else if (is == Island.DEEP_CAVERNS && cfg.deepLift) {
			int l = layer(mc);
			if (l >= 0) {
				if (LIFT_AT[l] == null) {
					LIFT_AT[l] = new Vec3(45.5, LAYER_Y[l] + 2.6, 15.5);
					LIFT_LINE[l] = LAYERS[l] + " · " + (l + 1 < LAYERS.length ? "next down: " + LAYERS[l + 1] : "the Dwarven Mines: Rhys' quest");
				}
				Vec3 at = LIFT_AT[l];
				if (at.distanceToSqr(me) < 120 * 120) {
					Gizmos.billboardText("Lift Operator", at, TextGizmo.Style.forColorAndCentered(0xFFFFD76B).withScale(0.55f)).setAlwaysOnTop();
					Gizmos.billboardText(LIFT_LINE[l], at.add(0, -0.4, 0), TextGizmo.Style.forColorAndCentered(0xFFC8C8C8).withScale(0.38f)).setAlwaysOnTop();
				}
			}
		}
	}
}
