package dev.skyglass.seal;

import dev.skyglass.pace.Beat;
import com.google.gson.Gson;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.dungeon.BossFights;
import dev.skyglass.events.SbEvents;
import dev.skyglass.gui.StatsHud;
import dev.skyglass.gui.Titles;
import dev.skyglass.nav.FairySouls;
import dev.skyglass.planner.PlannerStore;
import dev.skyglass.ui.Hues;
import dev.skyglass.util.Mc;
import dev.skyglass.util.Rx;
import dev.skyglass.util.Saver;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Giant;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The beach balls of the Year of the Seal (27.12.2026, asked for): finds the ball you threw - or a giant one somebody threw near you - follows it through the server's own
 * ticks ({@link BallTrack}) and says where it comes down, when, and whether something is in its way. {@link BeachView} draws that; in the cheat edition BallWalk leads
 * your steps there. Nothing is sent, and what is learned about the ball stays in config/skyglass/beach.json.
 */
public final class BeachBall {
	private BeachBall() {
	}

	/** The balls' heads, as Hypixel's texture server names them (SkyHanni-REPO and NotEnoughUpdates-REPO, both MIT). */
	private static final Set<String> SMALL = Set.of("2adf9d71367cd6e505fb48caaa5acdcdff2a09f66c488daf04d045ee0bf528e1"),
			LARGE = Set.of("299ea120bd83d0c81a3c4627f5bce1b12fb03bcb57779c63dcc77e3f4ae8a793", "84bc6840f00d8ae486dad6e47e942c9d47e7a30c54947821eba7b8b16cc0f857");
	private static final WeakHashMap<Object, Integer> KINDS = new WeakHashMap<>();
	private static final int FAR = 40;

	/** What is in the way of the ball or of you. */
	enum Way {
		FREE(""), WALL("Wall"), CEILING("Ceiling"), EDGE("No ground");

		final String word;

		Way(String word) {
			this.word = word;
		}
	}

	/** One ball in the air. */
	static final class Game {
		boolean giant;
		/** You threw it (or it counts for you in the action bar); else a giant ball of somebody else. */
		final boolean mine;
		final long at = System.currentTimeMillis();
		final int from = ticks;
		Entity body;
		/** The place the server named last for what moves the ball, and whether it names them that way at all. */
		Vec3 told;
		boolean tells;
		/** The ball's middle, seen from the place of the thing that carries it. */
		Vec3 middle = Vec3.ZERO;
		BallTrack track;
		/** The bounces as the action bar has them, or -1. */
		int shown = -1;
		/** Who hit a giant ball: only their numbers in this world. */
		final IntOpenHashSet heads = new IntOpenHashSet();
		BallFlight.Landing down;
		/** Where to stand, on the floor. */
		Vec3 spot;
		Way way = Way.FREE;
		boolean enoughSaid;
		/** The last tick that said something about the game, and the last one with the ball itself in the world. */
		int seenAt = ticks, bodyAt = ticks;

		Game(boolean giant, boolean mine) {
			this.giant = giant;
			this.mine = mine;
		}

		int bounces() {
			return shown >= 0 ? shown : track == null ? 0 : track.bounces();
		}

		/** Whether the ball is still up: it is there (or only just gone), and has not been due for long. A game may end without a word of it. */
		boolean up() {
			return ticks - bodyAt < 10 && (down == null || down.tick() > now() - 15);
		}

		/** How close to the spot is right. */
		double zone() {
			return giant ? 0.8 : 0.35;
		}

		/** How far you are from the spot, or -1 while there is none. */
		double off(Vec3 feet) {
			return spot == null ? -1 : Math.hypot(spot.x - feet.x, spot.z - feet.z);
		}
	}

	/** How the last game ended, for the card. */
	record Result(BeachText.End end, long at, boolean best) {
	}

	private static ClientLevel level;
	private static Game game;
	private static Result result;
	private static BallMemory memory;
	/** The ticks of the client, those of the server as far as they were counted, and when the last of them came. */
	private static int ticks, tick;
	private static long stepAt;

	public static void init() {
		Beat.end("seal.BeachBall", BeachBall::tick);
	}

	static Game game() {
		return game;
	}

	static Result result() {
		return result;
	}

	/** The server's tick with its part that has passed, in the count of the flights. */
	static double now() {
		return tick + Math.clamp((System.nanoTime() - stepAt) / 50e6, 0, 1.5);
	}

	private static boolean wanted() {
		GlassConfig c = GlassConfig.get();
		return c.sealBall || c.sealCard || c.sealWalk;
	}

	// ------------------------------------------------------------------------------------------------------- what the game says

	/** A chat line. */
	public static void onChat(String t) {
		int start = BeachText.start(t);
		if (start > 0) {
			begin(new Game(start == 2, true));
			return;
		}
		BeachText.End e = BeachText.end(t);
		if (e != null) {
			finish(e);
			return;
		}
		int caught = BeachText.caught(t);
		if (caught > 0 && GlassConfig.get().sealTitles)
			Titles.showInstant(caught == 2 ? "GIANT BEACH BALL" : "BEACH BALL", caught == 2 ? "More players, more treats" : "Throw it where nothing is above you", caught == 2 ? 0xFFAA00 : BeachView.SEA);
	}

	/** The action bar: "Bounces: 12" between health and mana. */
	public static void onActionBar(String t) {
		int n = t.contains("Bounces") ? BeachText.bounces(Rx.noCodes(t)) : -1;
		if (n < 0) return;
		if (game == null) {
			if (result != null && System.currentTimeMillis() - result.at < 3000) return; // the last one of a game that is over
			begin(new Game(false, true));
		}
		Game g = game;
		if (g == null) return;
		if (n != g.shown) BallLog.say(tick, "bar " + n);
		g.shown = n;
		g.seenAt = ticks;
		if (n >= BeachText.ENOUGH && !g.giant && !g.enoughSaid) {
			g.enoughSaid = true;
			if (GlassConfig.get().sealTitles) Titles.show("40 BOUNCES", "All 20 treats - it may fall now", Hues.GOOD);
		}
	}

	private static void begin(Game g) {
		if (!wanted()) return;
		game = g;
		result = null;
		MOVED.clear();
		BallLog.begin(tick, g.giant ? "giant" : "ball");
	}

	private static void finish(BeachText.End e) {
		Game g = game;
		game = null;
		BallMemory m = memory();
		boolean best = !e.giant() && e.bounces() > m.best;
		if (best) m.best = e.bounces();
		int year = SealYear.year(System.currentTimeMillis());
		if (m.year != year) {
			m.year = year;
			m.balls = m.treats = 0;
		}
		m.balls++;
		m.treats += Math.max(0, e.treats());
		save();
		result = new Result(e, System.currentTimeMillis(), best && m.balls > 1);
		if (g != null) {
			BallLog.say(tick, "end " + e.bounces() + " bounces, " + e.treats() + " treats");
			BallLog.end();
		}
	}

	/** The ball is gone and nothing was said about it (you warped away, somebody else's was over). */
	private static void drop() {
		game = null;
		save();
		BallLog.end();
	}

	// ------------------------------------------------------------------------------------------------------- following it

	/** A tick of the server, in order with the packets that move things (mixin/PingPacketMixin). */
	public static void pinged() {
		if (game != null && BossFights.ticksCounted()) step(Minecraft.getInstance());
	}

	private static void tick(Minecraft mc) {
		ticks++;
		if (mc.level != level) {
			level = mc.level;
			if (game != null) drop();
			result = null;
		}
		if (mc.level == null || mc.player == null) return;
		if (ticks % 200 == 0) lastCall(System.currentTimeMillis());
		if (game == null) {
			if (ticks % 10 == 0) others(mc);
			return;
		}
		Game g = game;
		if (g.body == null || g.body.isRemoved()) {
			g.body = null;
			Entity e = find(mc, g);
			if (e != null) take(mc, g, e);
		}
		if (g.body != null) g.seenAt = g.bodyAt = ticks;
		else if (ticks - g.seenAt > (g.mine ? 200 : 20)) {
			drop();
			return;
		}
		StatsHud.measure(mc); // your ping: the server saw you where you were a moment ago
		if (!BossFights.ticksCounted()) step(mc);
	}

	private static long called;

	/** An hour and ten minutes before Lukas leaves, once each: you still have something of the event. */
	private static void lastCall(long now) {
		SbEvents.Slot s = SealYear.slot(now);
		long left = s.end() - now;
		if (!s.running(now) || left > 3_600_000 || !GlassConfig.get().sealTitles) return;
		BoardState st = BoardReader.state();
		if (st == null || !st.skyblock) return;
		long call = s.end() + (left > 600_000 ? 1 : 2);
		if (call == called) return;
		called = call;
		long balls = PlannerStore.have(BeachText.BALL) + PlannerStore.have(BeachText.GIANT), treats = PlannerStore.have(BeachText.TREAT);
		if (balls + treats > 0) Titles.show("Lukas leaves in " + BeachView.time(left), "You still have " + (balls > 0 ? balls + (balls == 1 ? " beach ball" : " beach balls") : treats + " Fishy Treats"), BeachView.SEA);
	}

	/** Somebody else's giant ball near you: one bounce off your head is a treat. */
	private static void others(Minecraft mc) {
		if (!GlassConfig.get().sealBall || !SealYear.on(System.currentTimeMillis())) return;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e.distanceToSqr(mc.player) > 32 * 32 || kind(e) != 2) continue;
			begin(new Game(true, false));
			if (game != null) take(mc, game, e);
			return;
		}
	}

	private static void take(Minecraft mc, Game g, Entity e) {
		int kind = kind(e);
		if (kind > 0) g.giant = kind == 2;
		g.body = e;
		g.told = null;
		g.tells = false;
		g.middle = middle(mc, g, e);
		String body = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath() + (e instanceof ArmorStand s && s.isSmall() ? "_small" : "");
		if (g.track == null) g.track = new BallTrack(memory(), memory().touch((g.giant ? "giant_" : "") + body, g.giant ? 2.6 : 2.1));
		BallLog.say(tick, "body " + body + " kind " + kind + " age " + e.tickCount + " middle " + BallLog.at(g.middle) + (kind == 0 ? " skin " + skins(e) : ""));
	}

	private static void step(Minecraft mc) {
		Game g = game;
		LocalPlayer p = mc.player;
		if (g == null || p == null || mc.level == null) return;
		tick++;
		stepAt = System.nanoTime();
		if (g.track == null || g.body == null || g.body.isRemoved()) return;
		Vec3 me = p.position(), at = place(g).add(g.middle);
		g.track.exact = BossFights.ticksCounted();
		g.track.me(tick, me);
		boolean hit = g.track.add(tick, at, late(mc));
		BallLog.step(tick, at, me, p.getYRot());
		if (hit) bounced(mc, g, at);
		aim(mc, g, me);
	}

	/** How many ticks ago the server's picture of you was made: what you do now counts that much later. */
	static int late(Minecraft mc) {
		return Math.round(StatsHud.pingMs(mc) / 50f);
	}

	private static void bounced(Minecraft mc, Game g, Vec3 at) {
		BallLog.say(tick, "bounce " + g.track.bounces() + " off " + String.format(java.util.Locale.ROOT, "%.2f", g.off(mc.player.position())));
		if (!g.giant) return;
		Player under = null;
		double least = 2;
		for (Player o : mc.level.players()) {
			double d = Math.hypot(o.getX() - at.x, o.getZ() - at.z);
			if (d < least && Math.abs(o.getY() - at.y) < 6) {
				least = d;
				under = o;
			}
		}
		if (under != null) g.heads.add(under.getId());
	}

	/** Where it comes down, on the floor that is really there, and what is in the way. */
	private static void aim(Minecraft mc, Game g, Vec3 me) {
		BallFlight.Landing l = g.track.down(me.y);
		if (l == null) {
			g.down = null; // thrown up again just now: the spot stays the one it came down on
			return;
		}
		Vec3 s = g.track.spot(l);
		double floor = floor(mc.level, s.x, me.y, s.z);
		if (!Double.isNaN(floor) && Math.abs(floor - me.y) > 0.3 && floor - me.y < 1.3) {
			BallFlight.Landing other = g.track.down(floor);
			if (other != null) {
				l = other;
				s = g.track.spot(l);
			}
		}
		g.down = l;
		g.spot = new Vec3(s.x, Double.isNaN(floor) || floor - me.y >= 1.3 ? me.y : floor, s.z);
		if (ticks % 3 == 0 || g.way == Way.FREE && g.track.flight().size() == BallFlight.ENOUGH)
			g.way = Double.isNaN(floor) ? Way.EDGE : floor - me.y >= 1.3 ? Way.WALL : way(mc, g.track.flight(), tick, l.tick());
	}

	/** The first thing the ball would run into on its way down to you. */
	private static Way way(Minecraft mc, BallFlight f, double from, double to) {
		Vec3 a = f.where(from);
		for (double k = from + 1; k <= to; k++) {
			Vec3 b = f.where(k);
			BlockHitResult h = mc.level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
			if (h.getType() == HitResult.Type.BLOCK && !h.isInside()) return h.getDirection() == Direction.DOWN ? Way.CEILING : h.getDirection() == Direction.UP ? Way.FREE : Way.WALL;
			a = b;
		}
		return Way.FREE;
	}

	/** The top of the ground at a place, looked for from a block over your feet to four under them; NaN where there is none. */
	static double floor(ClientLevel level, double x, double feet, double z) {
		BlockPos.MutableBlockPos b = new BlockPos.MutableBlockPos();
		for (int y = Mth.floor(feet + 1.01); y >= Mth.floor(feet) - 4; y--) {
			b.set(Mth.floor(x), y, Mth.floor(z));
			VoxelShape s = level.getBlockState(b).getCollisionShape(level, b);
			if (!s.isEmpty()) return y + s.max(Direction.Axis.Y);
		}
		return Double.NaN;
	}

	/** Where your steps go to: the spot, how many ticks are left until the server has to see you there, and how close is close enough at least. */
	record Goal(double x, double y, double z, int ticks, double near) {
	}

	/** Null while there is nothing to walk to. */
	static Goal goal(Minecraft mc) {
		Game g = game;
		if (g == null || g.way == Way.EDGE || mc.player == null || !g.up()) return null;
		if (g.down == null) { // thrown up just now: stay with it until it is known where it comes down
			Vec3 me = mc.player.position(), at = g.track == null ? ticks - g.from < 10 ? me : null : g.track.under(now());
			return at == null || !g.mine && g.spot == null ? null : new Goal(at.x, me.y, at.z, 10, 0.3);
		}
		return new Goal(g.spot.x, g.spot.y, g.spot.z, (int) Math.floor(g.down.tick() - now()) - late(mc), g.giant ? 0.25 : 0);
	}

	// ------------------------------------------------------------------------------------------------------- finding it

	/** 1 a beach ball, 2 a giant one, 0 something else. */
	private static int kind(Entity e) {
		if (e instanceof Display.ItemDisplay d) return kind(d.getItemStack());
		if (!(e instanceof LivingEntity l) || e instanceof Player) return 0;
		int k = kind(l.getItemBySlot(EquipmentSlot.HEAD));
		if (k == 0) k = kind(l.getMainHandItem());
		return k != 0 ? k : kind(l.getOffhandItem());
	}

	private static int kind(ItemStack s) {
		if (s.isEmpty()) return 0;
		ResolvableProfile p = s.get(DataComponents.PROFILE);
		return p == null ? 0 : KINDS.computeIfAbsent(p, k -> {
			String skin = FairySouls.texture(s);
			return SMALL.contains(skin) ? 1 : LARGE.contains(skin) ? 2 : 0;
		});
	}

	/**
	 * The same for the ball that is followed, to the last digit: the game keeps the place the server named last. What it glides to is a hair beside that, and moves with
	 * whatever the thing does by itself. A server that only teleports it does not name places that way - then the glide's goal has to do.
	 */
	private static Vec3 place(Game g) {
		Entity root = g.body.getRootVehicle();
		Vec3 told = root.getPositionCodec().getBase();
		if (g.told != null && !told.equals(g.told)) g.tells = true;
		g.told = told;
		return !g.tells ? place(g.body) : root == g.body ? told : told.add(g.body.position().subtract(root.position()));
	}

	/** Where the server has it: the thing it rides on moves, it comes along. */
	private static Vec3 place(Entity e) {
		Entity root = e.getRootVehicle();
		Vec3 at = Mc.target(root);
		if (at == null) at = root.position();
		return root == e ? at : at.add(e.position().subtract(root.position()));
	}

	/** The middle of the ball, seen from the place of its body: the game draws a head there. */
	private static Vec3 middle(Minecraft mc, Game g, Entity e) {
		if (e instanceof ArmorStand s) return new Vec3(0, s.isSmall() ? 0.98 : 1.74, 0);
		if (e instanceof Display) return Vec3.ZERO;
		if (!(e instanceof Giant)) return new Vec3(0, e.getEyeHeight(), 0);
		// a giant holds it out in front of itself. Thrown just now it is over you, whichever way the giant stands
		Vec3 at = place(e), me = mc.player.position();
		double far = Math.hypot(me.x - at.x, me.z - at.z), a = Math.toRadians(e.getYRot() + 130);
		if (g.mine && ticks - g.from < 8 && far > 1.5 && far < 7) return new Vec3(me.x - at.x, 7, me.z - at.z);
		return new Vec3(3.7 * Math.cos(a), 7, 3.7 * Math.sin(a));
	}

	/** Things that carry a head and came up with this game: how low and how high they have been. For a ball whose head is another one than SkyGlass knows. */
	private static final Int2ObjectOpenHashMap<double[]> MOVED = new Int2ObjectOpenHashMap<>();

	private static Entity find(Minecraft mc, Game g) {
		Entity best = null;
		double least = Double.MAX_VALUE;
		int age = ticks - g.from;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e == mc.player || e instanceof Player || e.distanceToSqr(mc.player) > FAR * FAR) continue;
			int kind = kind(e);
			if (kind == 0 ? age > 100 || e.tickCount > age + 5 || !moves(mc, e) : g.mine && g.shown < 0 && (kind == 2) != g.giant) continue;
			Vec3 at = place(e);
			// the nearest one; one that was there before you threw yours is somebody else's
			double d = Math.hypot(at.x - mc.player.getX(), at.z - mc.player.getZ()) + (e.tickCount > age + 20 ? 10 : 0) + (kind == 0 ? 20 : 0);
			if (d < least) {
				least = d;
				best = e;
			}
		}
		return best;
	}

	private static boolean moves(Minecraft mc, Entity e) {
		Vec3 at = place(e);
		if (skins(e).isEmpty() || Math.hypot(at.x - mc.player.getX(), at.z - mc.player.getZ()) > 6) return false;
		double[] m = MOVED.computeIfAbsent(e.getId(), k -> new double[] {at.y, at.y});
		m[0] = Math.min(m[0], at.y);
		m[1] = Math.max(m[1], at.y);
		return m[1] - m[0] > 1.2;
	}

	/** The heads something carries, by the names of their pictures. */
	private static String skins(Entity e) {
		if (e instanceof Display.ItemDisplay d) return skin(d.getItemStack());
		return e instanceof LivingEntity l ? skin(l.getItemBySlot(EquipmentSlot.HEAD)) + skin(l.getMainHandItem()) + skin(l.getOffhandItem()) : "";
	}

	private static String skin(ItemStack s) {
		return s.isEmpty() || s.get(DataComponents.PROFILE) == null ? "" : FairySouls.texture(s) + " ";
	}

	// ------------------------------------------------------------------------------------------------------- what is learned

	private static final Gson GSON = new Gson();

	private static Path file() {
		return GlassConfig.dir().resolve("beach.json");
	}

	static BallMemory memory() {
		if (memory != null) return memory;
		try {
			if (Files.exists(file())) memory = GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), BallMemory.class);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("beach.json could not be read: {}", e.toString());
		}
		return memory = (memory == null ? new BallMemory() : memory).tidy();
	}

	private static void save() {
		if (memory != null) Saver.write(file(), GSON.toJson(memory));
	}
}
