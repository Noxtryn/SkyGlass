package dev.skyglass.dungeon;

import com.google.gson.Gson;
import dev.skyglass.SkyGlass;
import dev.skyglass.combat.MobEsp;
import dev.skyglass.combat.SlayerHelper;
import dev.skyglass.combat.WandRadius;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.dungeon.BossFights.Sign;
import dev.skyglass.dungeon.LividFight.Trait;
import dev.skyglass.gui.StatsHud;
import dev.skyglass.gui.Titles;
import dev.skyglass.settings.OtherMods;
import dev.skyglass.util.Mc;
import dev.skyglass.util.Rx;
import dev.skyglass.util.Saver;
import dev.skyglass.world.BlockScan;
import dev.skyglass.world.EspLive;
import dev.skyglass.world.NameCache;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Livid of Floor 5 and Master Mode 5 (26.12.2026, asked for). Which of the nine he is, other mods read from the ceiling, too ({@link LividFight}) - so that title
 * stays away while one of them shows him. What SkyGlass adds:
 * <ul>
 * <li>Who he is <b>before</b> the ceiling shows it: the one his eight shadows do not copy. A guess, and called one, until the ceiling says the same.
 * <li>Where he will stand, once your runs have shown a rule ({@link LividMemory}).
 * <li>HOLD, when he blinds everyone in Master Mode: he is about to be another one.
 * <li>WRONG, when your hit - with a bow: your arrow when it gets there - would meet a shadow, also one that another mod does not draw; and what to do about it.
 * <li>STOP, when a shadow is nearly dead: dying heals the others.
 * <li>Master Mode: the spot from which a hit sends him into the portal you came through.
 * </ul>
 * It only shows. What is seen through walls or of things that are not drawn is in {@link LividEsp}.
 */
public final class Livid {
	private Livid() {
	}

	private static final int REACH = 24, RED = 0xFF5C5C, WARM = 0xFFB454, GO = 0x6BE68A, SPOT = 0x7FD6FF;
	/** So long he only talks, in ticks: his shadows come after about 330. */
	private static final int TALKS = 300;
	private static final Pattern HEALTH = Rx.p("([\\d.,]+)([kMB]?)\\s*❤");
	private static final Map<Block, Optional<DyeColor>> DYES = new IdentityHashMap<>();

	/** One of the nine in the world. */
	static final class Body {
		final Entity entity;
		Trait who;
		/** Where the server has it now and had it first, and how it moves in a tick. */
		Vec3 at, first, step = Vec3.ZERO;
		/** Its health as the tag over it says, below 0 while none was read. */
		double health = -1;
		private int named;

		Body(Entity entity) {
			this.entity = entity;
			at = first = where(entity);
		}

		private void moved() {
			Vec3 now = where(entity), d = now.subtract(at);
			at = now;
			step = d.lengthSqr() > 4 ? Vec3.ZERO : step.scale(0.6).add(d.scale(0.4)); // so far in one tick: sent there
		}

		LividAim.Body aim() {
			return new LividAim.Body(who, entity.getBoundingBox().move(at.subtract(entity.position())), step);
		}
	}

	private static LividFight fight;
	private static LividMemory memory;
	private static boolean master, shown, judged, placed;
	private static CompletableFuture<Boolean> others;
	private static double from, most;
	private static Vec3 last, arrival, portal, middle;
	private static int ticks = dev.skyglass.pace.Beat.phase();
	private static Sign wrong, low;
	private static Map<String, Vec3> guesses;
	private static final Map<Entity, Body> BODIES = new LinkedHashMap<>();
	/** He himself while he talks: not one of his shadows. */
	private static final Set<Integer> TALKER = new HashSet<>();

	static boolean fighting() {
		return fight != null;
	}

	static void leave() {
		if (fight != null) LividLog.end();
		fight = null;
		last = arrival = portal = middle = null;
		wrong = low = null;
		guesses = null;
		BODIES.clear();
		TALKER.clear();
	}

	static void line(Minecraft mc, String text, double at) {
		if (fight == null && text.startsWith(LividFight.BOSS)) {
			fight = new LividFight();
			master = BossFights.master();
			shown = judged = placed = false;
			most = 0;
			from = at - LividFight.spoken(text);
			portal = arrival != null ? arrival : mc.player.position();
			others = CompletableFuture.supplyAsync(() -> OtherMods.listed("Livid Solver"));
			LividLog.begin(at, master);
		} else if (fight != null && text.startsWith("[BOSS] ") && text.contains(" Livid: Impossible!")) leave(); // beaten
		if (fight != null && text.startsWith("[BOSS] ") && text.contains("Livid: ")) LividLog.say(at, "line " + text);
	}

	static void tick(Minecraft mc) {
		Vec3 me = mc.player.position();
		if (last != null && me.distanceToSqr(last) > 30 * 30) arrival = me; // you were just sent somewhere: into his arena, if he speaks next
		last = me;
		if (fight == null) return;
		ticks++;
		double now = ServerClock.now();
		bodies(mc, now);
		if (!fight.begun()) {
			if (ticks % 5 == 0 && now - from < TALKS) begin(mc);
			return;
		}
		StatsHud.measure(mc); // your ping, also without the card at the top
		blinded(mc, now);
		if (fight.call(shadows())) called(mc, now);
		boolean there = shadows().size() >= 5;
		if ((there || ticks % 4 == 0) && fight.look(p -> dye(mc.level.getBlockState(p)), there, now)) known(mc, now);
		if (fight.stayed(now)) {
			LividMemory.judge(memory().change, false);
			save();
		}
		stands(now);
		GlassConfig c = GlassConfig.get();
		wrong = c.lividWrong ? shadowInTheWay(mc) : null;
		if (!c.lividStop) low = null;
		else if (ticks % 4 == 0) low = nearlyDead();
		LividLog.tick(mc, now, BODIES.values(), ticks);
	}

	/** He talks in the middle of the arena: what is dyed over his head is remembered. */
	private static void begin(Minecraft mc) {
		Entity him = null;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof ArmorStand && e.hasCustomName() && NameCache.plain(e).contains("Livid") || e instanceof Player p && p != mc.player && name(p).contains("Livid")) {
				him = e;
				break;
			}
		}
		if (him == null) return;
		middle = him.position();
		Map<BlockPos, DyeColor> seen = new HashMap<>();
		BlockScan.around(mc.level, him.blockPosition(), 18, -8, 70, s -> dye(s) != null, (p, s) -> seen.put(p, dye(s)), 6000);
		fight.begin(seen);
	}

	// ------------------------------------------------------------------------------------------------ who he is

	/** The one to go for: what the ceiling shows, until then the one nobody copies (when that call may be shown). */
	static Trait who() {
		return fight == null ? null : fight.real() != null ? fight.real() : shown ? fight.called() : null;
	}

	/** His body, or null while it is not there. */
	static Body him() {
		Trait w = who();
		if (w != null) for (Body b : BODIES.values()) if (b.who == w && (fight.real() != null || !TALKER.contains(b.entity.getId()))) return b;
		return null;
	}

	static Collection<Body> all() {
		return BODIES.values();
	}

	/** Whether he is about to change - what you see now does not count any more. */
	static boolean changing() {
		return fight != null && fight.changing(ServerClock.now());
	}

	private static Set<Trait> shadows() {
		Set<Trait> s = EnumSet.noneOf(Trait.class);
		for (Body b : BODIES.values()) if (!TALKER.contains(b.entity.getId())) s.add(b.who);
		return s;
	}

	/** Eight shadows, and one of the nine has none. */
	private static void called(Minecraft mc, double now) {
		Trait t = fight.called();
		LividLog.say(now, "called " + t);
		guess(t);
		shown = GlassConfig.get().lividEarly && LividMemory.trusted(memory().early);
		if (shown) title(mc, t.colour + " ?", "Nobody copies " + t.name + " Livid", t, 1.8f);
	}

	/** The ceiling has spoken. */
	private static void known(Minecraft mc, double now) {
		Trait t = fight.real(), early = fight.called();
		LividLog.say(now, "ceiling " + t);
		boolean first = !judged, right = t == early;
		if (first) {
			judged = true;
			guess(t);
			if (early != null) {
				LividMemory.judge(memory().early, right);
				save();
			}
		} else if (fight.announced()) {
			LividMemory.judge(memory().change, true);
			save();
		}
		if (first && shown && !right) title(mc, t.colour, "Not " + early.name + " - " + t.name + " Livid is the real one", t, 1.4f); // SkyGlass has said something else
		else if (first && shown) ping(mc, 1.4f); // it stands there already: only that it is true
		else if (GlassConfig.get().lividTitle && !others.getNow(false)) title(mc, t.colour, t.name + " Livid is the real one", t, 1.4f);
	}

	private static void title(Minecraft mc, String big, String small, Trait t, float pitch) {
		Titles.act(big, small, t.rgb);
		ping(mc, pitch);
	}

	private static void ping(Minecraft mc, float pitch) {
		if (GlassConfig.get().luckSounds) mc.player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 1f, pitch);
	}

	private static void blinded(Minecraft mc, double now) {
		MobEffectInstance e = mc.player.getEffect(MobEffects.BLINDNESS);
		int left = e == null ? 0 : e.getDuration();
		if (!fight.freshlyBlind(left)) return;
		LividLog.say(now, "blind " + e.getAmplifier() + " " + left);
		if (master && fight.blinded(e.getAmplifier(), left, now) && hold()) ping(mc, 0.7f); // on Floor 5 he stays who he is
	}

	private static boolean hold() {
		return master && GlassConfig.get().lividHold && LividMemory.trusted(memory().change);
	}

	// ------------------------------------------------------------------------------------------------ where they are

	private static String name(Player p) {
		return Rx.noCodes(p.getName().getString());
	}

	/** Who stands where: by the bodies' own names, else by the tags over them - which also know their health. */
	private static void bodies(Minecraft mc, double now) {
		if (ticks % 2 == 0) for (Player p : mc.level.players()) {
			Trait t = p == mc.player ? null : Trait.in(name(p));
			if (t != null) seen(p, t, now);
		}
		if (ticks % 4 == 0) for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof ArmorStand) || !e.hasCustomName()) continue;
			String s = NameCache.plain(e);
			if (!s.contains("Livid")) continue;
			Entity body = MobEsp.under(mc, e);
			if (body == null) continue;
			Trait t = Trait.in(s);
			Body b = BODIES.get(body);
			if (b == null || Trait.in(body instanceof Player p ? name(p) : "") == null) {
				if (t == null) t = Trait.coloured(e.getCustomName());
				if (t == null) continue;
				b = seen(body, t, now);
			}
			Matcher m = HEALTH.matcher(s);
			if (m.find()) most = Math.max(most, b.health = SlayerHelper.value(m.group(1), m.group(2)));
		}
		BODIES.values().removeIf(b -> EspLive.gone(b.entity) || ticks - b.named > 12);
		for (Body b : BODIES.values()) b.moved();
	}

	private static Body seen(Entity e, Trait t, double now) {
		Body b = BODIES.computeIfAbsent(e, Body::new);
		b.who = t;
		b.named = ticks;
		if (now - from < TALKS) TALKER.add(e.getId()); // his shadows come later
		return b;
	}

	private static Vec3 where(Entity e) {
		Vec3 t = Mc.target(e);
		return t == null || t.distanceToSqr(e.position()) > 16 * 16 ? e.position() : t;
	}

	/** What each rule says about his first place, and which of them may be shown. */
	private static void guess(Trait t) {
		List<Vec3> ring = new ArrayList<>();
		for (Body b : BODIES.values()) if (b.who != t && !TALKER.contains(b.entity.getId())) ring.add(b.first);
		guesses = memory().guesses(t, middle, ring);
	}

	/** Where he will stand: from the moment it is known who he is until he is there. Null while no rule has proved itself. */
	static Vec3 spot() {
		return who() == null || guesses == null || placed || him() != null ? null : memory().trusted(guesses);
	}

	/** He is there: each rule is measured. */
	private static void stands(double now) {
		Trait t = fight.real();
		if (placed || t == null || guesses == null) return;
		Body b = him();
		if (b == null) return;
		placed = true;
		Vec3 at = TALKER.contains(b.entity.getId()) ? b.at : b.first; // should it be the one who talked: not where he did that
		LividLog.say(now, "stands " + at + " rules " + guesses);
		memory().stood(guesses, t, at);
		save();
	}

	// ------------------------------------------------------------------------------------------------ your hit

	static boolean bow(Minecraft mc) {
		return mc.player.getMainHandItem().getItem() instanceof BowItem;
	}

	/** Ticks from where the server had them to your click arriving there. */
	static double delay(Minecraft mc) {
		return Math.min(10, StatsHud.pingMs(mc) / 50.0);
	}

	static List<LividAim.Body> aims() {
		List<LividAim.Body> l = new ArrayList<>(BODIES.size());
		for (Body b : BODIES.values()) l.add(b.aim());
		return l;
	}

	private static Sign shadowInTheWay(Minecraft mc) {
		Trait real = who();
		if (real == null || BODIES.isEmpty()) return null;
		Vec3 eye = mc.player.getEyePosition(), look = mc.player.getViewVector(1f);
		List<LividAim.Body> all = aims();
		double delay = delay(mc);
		LividAim.Body hit = bow(mc) ? LividAim.arrow(eye.add(0, -0.1, 0), look, all, delay, (a, b) -> free(mc, a, b)) : LividAim.first(eye, eye.add(look.scale(REACH)), all, 0, 0.1);
		if (hit == null || hit.who() == real || !bow(mc) && !free(mc, eye, hit.box().inflate(0.1).clip(eye, eye.add(look.scale(REACH))).orElse(eye))) return null;
		LividAim.Way way = null;
		for (LividAim.Body b : all) if (b.who() == real) way = LividAim.way(eye, mc.player.getYRot(), b, all, delay);
		if (way == null) return new Sign("WRONG", "A shadow is in the way", -1, RED);
		String side = way.arrow().equals(LividAim.LEFT) ? "left" : "right";
		return new Sign(LividAim.with("WRONG", way.arrow()), way.step() ? "Step " + side : "He is on your " + side, -1, RED);
	}

	private static boolean free(Minecraft mc, Vec3 a, Vec3 b) {
		return mc.level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player)).getType() == HitResult.Type.MISS;
	}

	/** A shadow that is nearly dead while he is not: when it falls it is back with full health, and those around it are healed. */
	private static Sign nearlyDead() {
		Body him = him();
		if (him == null || him.health < 0 || most <= 0) return null;
		for (Body b : BODIES.values()) if (b.who != him.who && b.health > 0 && b.health < most * 0.12 && b.health < him.health) return new Sign("STOP", b.who.name + " is nearly dead", -1, WARM);
		return null;
	}

	static Sign sign() {
		if (fight == null) return null;
		if (changing() && hold()) return new Sign("HOLD", "He is changing", -1, WARM);
		Sign s = null;
		// #full
		s = LividEsp.sign();
		// #end
		return s != null ? s : low != null ? low : wrong;
	}

	static void emit(Minecraft mc) {
		if (fight == null || !master || portal == null || fight.real() == null || !GlassConfig.get().lividPush) return;
		Body b = him();
		Vec3 spot = b == null ? null : behind(b.at, portal);
		if (spot == null) return;
		boolean there = BossFights.flat(mc.player.position(), spot) < 1.2;
		int c = 0xFF000000 | (there ? GO : SPOT);
		WandRadius.ring(spot.add(0, 0.1, 0), 0.7, c);
		Gizmos.line(b.at.add(0, 0.1, 0), new Vec3(portal.x, b.at.y + 0.1, portal.z), 0x90000000 | c & 0xFFFFFF, 2f);
	}

	/** Where to stand so that a hit drives him to the portal: on the far side of him, an arm's length away. Null when he is in it, or too far off. */
	static Vec3 behind(Vec3 him, Vec3 portal) {
		double x = him.x - portal.x, z = him.z - portal.z, d = Math.hypot(x, z);
		return d < 2 || d > 45 ? null : new Vec3(him.x + x / d * 2.5, him.y, him.z + z / d * 2.5);
	}

	private static DyeColor dye(BlockState s) {
		return DYES.computeIfAbsent(s.getBlock(), b -> Optional.ofNullable(LividFight.dye(BuiltInRegistries.BLOCK.getKey(b).getPath()))).orElse(null);
	}

	// ------------------------------------------------------------------------------------------------ what was learned

	private static Path file() {
		return GlassConfig.dir().resolve("livid.json");
	}

	private static LividMemory memory() {
		if (memory != null) return memory;
		try {
			if (Files.exists(file())) memory = new Gson().fromJson(Files.readString(file()), LividMemory.class);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("livid.json could not be read: {}", e.toString());
		}
		return memory = (memory == null ? new LividMemory() : memory).tidy();
	}

	private static void save() {
		Saver.write(file(), new Gson().toJson(memory));
	}
}
