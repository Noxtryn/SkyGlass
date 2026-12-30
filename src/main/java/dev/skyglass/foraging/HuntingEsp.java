package dev.skyglass.foraging;

import dev.skyglass.pace.Beat;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import dev.skyglass.ui.Ui;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Hunting in the Torrhus Canyon and the Critter Safari.
 * <ul>
 * <li><b>Critter ESP</b> - critters show no HP since July 2026, so they are found by what they are: in the Critter Safari every mob that is
 * not a player, an NPC or an armour stand (and every block that is an entity - a critter posing as a block) glows, in the colour of its
 * name tag (the rarity) when the tag has one, SPARKLING ones pink, hiding ones gold, birds blue, bats red, the rest green; with a thick
 * box around it as well (Hunting > ESP line width). The tag also says which critter it is (for the guide, the aim info and the bosses).
 * In the Torrhus Canyon and on Galatea's Moonglade every mob that is no player or NPC glows the same way (1.54.6: critters there show no
 * HP either): Hideonleaf / Hideonsun gold, Blue Jays blue, Birries (tadpoles) cyan, the phantoms from tree gifts purple. Within the ESP
 * range, looked for every 5 ticks; a new world starts clean (mob ids are not carried over), and a mob keeps its glow for a
 * second after a look missed it and a gap in the scoreboard of two seconds changes nothing - nothing flickers.</li>
 * <li><b>Capsule flight</b> - while you hold a Critter Capsule its arc, drawn with this frame's camera: a thick line in cyan with a dark
 * rim, green when it ends in a critter - a sure hit, where the critter will be when the capsule gets there. The target is kept a few
 * frames at the edge, so the green does not blink.</li>
 * <li><b>Aim point</b> - for the critter nearest to where you look: a dot where to aim so the capsule meets it although it walks on (from
 * the capsule's flight and how the critter moved in the last tick), green once the arc hits; over it its name, rarity, catch chance and
 * the try that catches it for sure.</li>
 * <li><b>Moments</b> - a SPARKLING critter (1 in 4,096) coming into view, your own sparkling catch, and the big ones showing up
 * (Macaw, Doomspiral, Wumpa, Gemzie, Gimmiegold).</li>
 * </ul>
 */
public final class HuntingEsp {
	private HuntingEsp() {
	}

	/** A glowing mob: its colour and the tick it was last seen. */
	private record Mark(int color, int seen) {
	}

	private static final Int2ObjectOpenHashMap<Mark> MARKS = new Int2ObjectOpenHashMap<>();
	/** Which critter a mob is, from its name tag (mob id -> critter). */
	private static final Int2ObjectOpenHashMap<SafariData.Critter> SPECIES = new Int2ObjectOpenHashMap<>();
	private static Int2IntOpenHashMap glow = new Int2IntOpenHashMap();
	/** 41: not "just left" at the start - nothing is kept from before. */
	private static int ticks, away = 41;
	private static boolean inSafariNow;
	private static Object lastLevel;
	/** The mobs the capsule's arc can meet, gathered once a tick. */
	private static List<Entity> cand = List.of();
	private static int candTick = -1;
	/** How far inside a mob's hitbox the arc has to pass to count as a sure hit, in blocks. */
	private static final double MARGIN = 0.2, DRAG = 0.99;
	private static final int HIDING = 0xFFAA00, BIRD = 0x55AAFF, BAT = 0xFF5555, CRITTER = 0x55FF55, SPARKLING = 0xFF6EC7, TADPOLE = 0x55FFFF,
			PHANTOM = 0xB45CFF;
	/** The capsule's target (kept a few frames at the edge) and how many frames the arc has missed it. */
	private static Entity target;
	private static int lost;
	/** SPARKLING critters and big ones already announced (one moment each). */
	private static final IntOpenHashSet SPARKLED = new IntOpenHashSet(), ANNOUNCED = new IntOpenHashSet();
	private static final Pattern SPARKLING_CATCH = Pattern.compile("^SPARKLING! (\\w+) caught a SPARKLING (.+?)!$");

	public static void init() {
		Beat.end("foraging.HuntingEsp", HuntingEsp::tick);
		// your own sparkling catch (1 in 4,096): the big moment
		ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
			if (overlay || !GlassConfig.get().huntingEsp) return;
			Matcher m = SPARKLING_CATCH.matcher(msg.getString().strip());
			Minecraft mc = Minecraft.getInstance();
			if (m.matches() && mc.player != null && m.group(1).equals(mc.player.getGameProfile().name()))
				dev.skyglass.gui.LuckShow.big("SPARKLING!", "You caught a sparkling " + m.group(2), SPARKLING, null, 0, true);
		});
	}

	// ------------------------------------------------------------------------------------------------ where

	private static String location() {
		BoardState st = BoardReader.state();
		return st == null || st.location == null ? "" : st.location.toLowerCase(Locale.ROOT);
	}

	private static boolean safari() {
		BoardState st = BoardReader.state();
		return safari(BoardReader.island(), location(), st == null ? List.of() : st.lines);
	}

	/**
	 * In the Critter Safari itself: its island, or its "Captured Mobs" line on the board. Its name in the location line counts only while the island is not known:
	 * in front of it, at the Safari Manager in the Torrhus Canyon, that line says "Critter Safari Entrance" (24.12.2026).
	 */
	static boolean safari(Island is, String place, List<String> board) {
		if (is == Island.SAFARI) return true;
		for (String l : board) if (l.startsWith("Captured Mobs")) return true;
		return is == Island.UNKNOWN && place.contains("safari") && !place.contains("entrance");
	}

	/** In the Critter Safari right now (for the Safari's other helpers). */
	public static boolean inSafari() {
		return safari();
	}

	/** On the hunting grounds outside the Safari: Galatea (Moonglade) or the Torrhus Canyon. */
	static boolean inWild() {
		return torrhus() || galatea();
	}

	private static boolean torrhus() {
		return BoardReader.island() == Island.TORRHUS || location().contains("torrhus");
	}

	/** Galatea's Moonglade (Hideonleaf, Birries, the phantoms from tree gifts, the monsters only axes hurt). */
	private static boolean galatea() {
		if (BoardReader.island() == Island.GALATEA) return true;
		String loc = location();
		return loc.contains("moonglade") || loc.contains("galatea");
	}

	// ------------------------------------------------------------------------------------------------ the ESP

	private static void clear() {
		SPARKLED.clear();
		ANNOUNCED.clear();
		SPECIES.clear();
		inSafariNow = false;
		if (MARKS.isEmpty() && glow.isEmpty()) return;
		MARKS.clear();
		glow = new Int2IntOpenHashMap();
	}

	private static void tick(Minecraft mc) {
		ticks++;
		if (mc.level != lastLevel) { // another world: ids belong to other mobs now, nothing carries over
			lastLevel = mc.level;
			clear();
			away = 41;
		}
		GlassConfig cfg = GlassConfig.get();
		boolean safari = mc.level != null && safari();
		// the marks are needed for the glow, and in the Safari also for the guide and the aim point
		boolean wanted = cfg.huntingEsp || safari && (cfg.safariGuide || cfg.huntingTrajectory && cfg.capsuleLead);
		if (mc.player == null || mc.level == null || !wanted) {
			clear();
			return;
		}
		boolean hunt = !safari && cfg.huntingEsp && (torrhus() || galatea()); // the other hunting grounds (only for the glow)
		if (safari || hunt) away = 0;
		else if (++away > 40) { // really left (not a short gap in the scoreboard)
			clear();
			return;
		} else return;
		inSafariNow = safari;
		if (learnedAt > 0 && System.currentTimeMillis() - learnedAt > 5000) { // a new mob joined the list: kept (not in the tick it was met)
			learnedAt = 0;
			GlassConfig.save();
		}
		if (ticks % 5 != 0) return;
		int range = cfg.espRange;
		double r2 = (double) range * range;
		// Galatea and Torrhus: only the mobs you chose glow (1.56.7) - by the name on their tag, else by what they are
		it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<String> named = hunt ? new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>() : null;
		boolean onGalatea = hunt && galatea();
		// the name tags first: a tag above a mob says which critter it is and gives it its colour (the rarity), or says SPARKLING
		Int2IntOpenHashMap tagged = new Int2IntOpenHashMap();
		tagged.defaultReturnValue(-1);
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof ArmorStand) || !e.hasCustomName() || e.distanceToSqr(mc.player) > r2) continue;
			String plain = dev.skyglass.world.NameCache.plain(e);
			if (plain.isBlank()) continue;
			Entity body = dev.skyglass.combat.MobEsp.under(mc, e);
			if (body == null || body instanceof Player) continue;
			boolean sparkling = plain.contains("SPARKLING");
			tagged.put(body.getId(), sparkling ? SPARKLING : nameColor(e.getCustomName()));
			if (named != null) {
				String mob = mobName(plain);
				if (!mob.isEmpty()) named.put(body.getId(), mob);
			}
			if (!safari) continue;
			SafariData.Critter kind = SafariData.in(plain);
			if (kind != null) SPECIES.put(body.getId(), kind);
			String name = kind != null ? kind.name() : plain.replace("SPARKLING", "").replaceAll("\\s+", " ").strip();
			if (sparkling && SPARKLED.add(body.getId())) // one in 4,096: worth a moment the first time it comes into view
				dev.skyglass.gui.LuckShow.alert("SPARKLING critter!", name + " - it glows pink", SPARKLING);
			else if (kind != null && big(kind) && ANNOUNCED.add(body.getId()))
				dev.skyglass.gui.LuckShow.alert(kind.name().toUpperCase(Locale.ROOT) + "!", SafariData.word(kind.rarity()) + " · " + SafariData.chance(kind.rarity()) + "% a capsule",
						kind.rarity().rgb);
		}
		for (Entity e : mc.level.entitiesForRendering()) {
			if (safari && e instanceof FallingBlockEntity && e.distanceToSqr(mc.player) <= r2) {
				MARKS.put(e.getId(), new Mark(HIDING, ticks)); // a block that is an entity: a critter posing as a block (Duplico)
				continue;
			}
			if (e == mc.player || !(e instanceof LivingEntity le) || !le.isAlive() || e instanceof ArmorStand || e instanceof Player || e instanceof AbstractVillager) continue;
			if (e.distanceToSqr(mc.player) > r2) continue;
			if (named != null) {
				String mob = named.get(e.getId());
				if (!chosen(cfg, mob != null ? mob : typeName(e, onGalatea))) continue;
			}
			int tag = tagged.get(e.getId());
			int c; // every mob of the hunting grounds (critters show no HP any more, so not only the ones with a level tag)
			// 6.12.2026 (the owner: "alle grün ist kacke"): on Galatea every mob glows in the colour it shows most (its texture)
			if (onGalatea) c = dev.skyglass.world.MobColor.of(e, CRITTER);
			else if (tag == SPARKLING) c = SPARKLING;
			else if (e instanceof Shulker) c = HIDING; // Hideonleaf, Hideonsun, Hideonfloor, Hideonwall
			else if (tag > 0) c = tag;
			else if (e instanceof Parrot) c = BIRD; // Blue Jay, the Safari's birds
			else if (e instanceof Bat) c = BAT;
			else if (e instanceof net.minecraft.world.entity.animal.frog.Tadpole) c = TADPOLE; // Birries
			else if (e instanceof net.minecraft.world.entity.monster.Phantom) c = PHANTOM; // what falls from a tree: Phanpyre, Phanflare, Dreadwing
			else c = CRITTER;
			MARKS.put(e.getId(), new Mark(c, ticks));
		}
		// a mark lives a second after it was last seen - unless its mob is gone
		MARKS.int2ObjectEntrySet().removeIf(en -> {
			if (ticks - en.getValue().seen() > 20) return true;
			Entity e = mc.level.getEntity(en.getIntKey());
			return e == null || !e.isAlive() || dev.skyglass.world.EspLive.gone(e);
		});
		SPECIES.keySet().removeIf(id -> !MARKS.containsKey(id));
		Int2IntOpenHashMap next = new Int2IntOpenHashMap();
		for (var en : MARKS.int2ObjectEntrySet()) next.put(en.getIntKey(), en.getValue().color());
		glow = next;
	}

	// ------------------------------------------------------------------------------------------------ which mobs (1.56.7)

	/** Tag text -> mob name (tags change with the mob's health, so there are many; kept small). */
	private static final java.util.HashMap<String, String> NAMES = new java.util.HashMap<>();
	/** When a mob was met for the first time (the config is saved a moment later), or 0. */
	private static long learnedAt;

	/**
	 * The mob's name from its tag: "[Lv1] 🍃10♥ Phanpyre 200/200❤" is "Phanpyre", "Mountain Goat 5M/5M❤" is "Mountain Goat"; "" for a tag
	 * without a name and for a pet's tag ("[Lv100] Golden Dragon": a level but no health).
	 */
	static String mobName(String plain) {
		String cached = NAMES.get(plain);
		if (cached != null) return cached;
		String out = "";
		if (!(plain.startsWith("[Lv") && plain.indexOf('❤') < 0)) {
			StringBuilder b = new StringBuilder();
			for (String tok : plain.split(" ")) {
				boolean word = !tok.isEmpty() && !tok.equals("SPARKLING");
				for (int i = 0; word && i < tok.length(); i++) {
					char ch = tok.charAt(i);
					word = Character.isLetter(ch) || ch == '\'' || ch == '-';
				}
				if (word) {
					if (b.length() > 0) b.append(' ');
					b.append(tok);
				} else if (b.length() > 0) break; // the name is over (its health follows)
			}
			out = b.toString();
		}
		if (NAMES.size() > 400) NAMES.clear();
		NAMES.put(plain, out);
		return out;
	}

	/** A mob without a name on its tag goes by what it is: the hiding shulkers, the tadpoles, the jays; else its Minecraft name. */
	private static String typeName(Entity e, boolean onGalatea) {
		if (e instanceof Shulker) return onGalatea ? "Hideonleaf" : "Hideonsun";
		if (e instanceof net.minecraft.world.entity.animal.frog.Tadpole) return "Birries";
		if (e instanceof Parrot) return "Blue Jay";
		return e.getType().getDescription().getString();
	}

	/** Whether this mob is one you want to glow; one met for the first time joins the list (Foraging & Hunting > Hunting ESP: which mobs). */
	private static boolean chosen(GlassConfig cfg, String mob) {
		Boolean on = cfg.huntMobs.get(mob);
		if (on != null) return on;
		if (cfg.huntMobs.size() >= 200) return cfg.huntMobsNew; // a full list learns nothing more
		cfg.huntMobs.put(mob, cfg.huntMobsNew);
		learnedAt = System.currentTimeMillis();
		return cfg.huntMobsNew;
	}

	/** The ones worth a title when they show up: the legendary ones and the two that need items (Gemzie, Gimmiegold). */
	private static boolean big(SafariData.Critter c) {
		return c.rarity() == dev.skyglass.data.Rarity.LEGENDARY || c.name().equals("Gemzie") || c.name().equals("Gimmiegold");
	}

	/**
	 * The colour of the first named part of a tag that has a real colour (not white or grey like the level), or 0 - from the text's styles,
	 * or from colour codes written into the text.
	 */
	private static int nameColor(Component name) {
		if (name == null) return 0;
		Optional<Integer> c = name.visit((Style style, String text) -> {
			TextColor tc = style.getColor();
			if (tc == null || text.chars().noneMatch(Character::isLetter)) return Optional.empty();
			int rgb = tc.getValue() & 0xFFFFFF;
			return plainColor(rgb) ? Optional.empty() : Optional.of(rgb);
		}, Style.EMPTY);
		return c.orElseGet(() -> legacyColor(name.getString()));
	}

	private static boolean plainColor(int rgb) {
		return rgb == 0xFFFFFF || rgb == 0xAAAAAA || rgb == 0x555555 || rgb == 0x000000;
	}

	/** The first real colour code ("§6") in a text, or 0. */
	private static int legacyColor(String text) {
		for (int i = 0; i + 1 < text.length(); i++) {
			if (text.charAt(i) != '§') continue;
			ChatFormatting f = ChatFormatting.getByCode(text.charAt(i + 1));
			TextColor tc = f == null ? null : TextColor.fromLegacyFormat(f);
			if (tc != null && !plainColor(tc.getValue() & 0xFFFFFF)) return tc.getValue() & 0xFFFFFF;
		}
		return 0;
	}

	public static int glowColor(Entity e) {
		Entity t = target;
		if (t != null && t == e) return 0xFFFFFF;
		if (glow.isEmpty() || !GlassConfig.get().huntingEsp) return -1; // the marks may be kept for the guide only
		return glow.getOrDefault(e.getId(), -1);
	}

	/** Every critter that glows in the Safari now, with which critter it is (null when it has no tag). */
	static void critters(BiConsumer<Entity, SafariData.Critter> out) {
		Minecraft mc = Minecraft.getInstance();
		if (!inSafariNow || mc.level == null) return;
		for (var en : MARKS.int2ObjectEntrySet()) {
			Entity e = mc.level.getEntity(en.getIntKey());
			if (e != null && e.isAlive() && !(e instanceof FallingBlockEntity)) out.accept(e, SPECIES.get(en.getIntKey()));
		}
	}

	// ------------------------------------------------------------------------------------------------ drawing

	private static boolean capsule(Minecraft mc) {
		return SbKey.idOf(mc.player.getMainHandItem()).contains("CRITTER_CAPSULE"); // also the Masterful one
	}

	/** A mob's hitbox where it is drawn this frame (between its last two ticks). */
	private static AABB drawnBox(Entity e, float pt) {
		return e.getBoundingBox().move(Mth.lerp(pt, e.xo, e.getX()) - e.getX(), Mth.lerp(pt, e.yo, e.getY()) - e.getY(), Mth.lerp(pt, e.zo, e.getZ()) - e.getZ());
	}

	/** How a mob moved in the last tick (a teleport counts as standing). */
	private static Vec3 step(Entity e) {
		Vec3 s = e.position().subtract(e.xo, e.yo, e.zo);
		return s.lengthSqr() > 1 ? Vec3.ZERO : s;
	}

	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (mc.player == null || mc.level == null) return;
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		// a thick box around every critter, in its colour (the glow alone is thin)
		if (cfg.huntingEsp && cfg.espBoxes && cfg.critterBoxes && !MARKS.isEmpty()) {
			float w = Math.max(1, Math.min(12, cfg.espLineWidth));
			for (var en : MARKS.int2ObjectEntrySet()) {
				Entity e = mc.level.getEntity(en.getIntKey());
				if (e == null || !e.isAlive() || e == target) continue;
				Gizmos.cuboid(drawnBox(e, pt).inflate(0.06), GizmoStyle.stroke(0xFF000000 | en.getValue().color(), w)).setAlwaysOnTop();
			}
		}
		if (!cfg.huntingTrajectory || !capsule(mc)) {
			target = null;
			return;
		}
		arc(mc, cfg, pt);
	}

	/**
	 * The arc of the capsule, simulated tick by tick like a thrown item (it leaves 0.1 below the eyes): speed, then drag and gravity each
	 * tick, slower in water. Drawn from where the camera is this frame.
	 */
	private static void arc(Minecraft mc, GlassConfig cfg, float pt) {
		Vec3 look = mc.player.getViewVector(pt);
		Vec3 eye = mc.player.getEyePosition(pt);
		Vec3 pos = eye.add(0, -0.1, 0), start = pos;
		double speed = cfg.capsuleSpeed / 100.0, gravity = cfg.capsuleGravity / 1000.0;
		Vec3 vel = look.scale(speed);
		List<Vec3> points = new ArrayList<>();
		Vec3 end = null;
		Entity hit = null;
		if (candTick != ticks) { // the mobs the arc can meet: looked up once a tick, not for every step of every frame
			candTick = ticks;
			List<Entity> c = new ArrayList<>();
			for (Entity e : mc.level.entitiesForRendering())
				if (e != mc.player && e instanceof LivingEntity && e.isAlive() && !(e instanceof ArmorStand) && !(e instanceof Player) && e.distanceToSqr(mc.player) < 96 * 96) c.add(e);
			cand = c;
		}
		for (int i = 0; i < 200; i++) {
			Vec3 nextPos = pos.add(vel);
			// a mob in the way: a sure hit only when the arc goes through the middle of its hitbox - the box shrunk by a margin on every
			// side - where it will be when the capsule gets there (it keeps moving as it moved in the last tick)
			AABB sweep = new AABB(pos, nextPos).inflate(1);
			double hd = Double.MAX_VALUE;
			Entity near = null;
			for (Entity e : cand) {
				if (!e.isAlive()) continue;
				AABB at = drawnBox(e, pt).move(step(e).scale(i + 1));
				if (!at.intersects(sweep)) continue;
				double mx = Math.min(MARGIN, at.getXsize() * 0.3), my = Math.min(MARGIN, at.getYsize() * 0.3), mz = Math.min(MARGIN, at.getZsize() * 0.3);
				var c = at.deflate(mx, my, mz).clip(pos, nextPos);
				if (c.isPresent() && c.get().distanceToSqr(pos) < hd) {
					hd = c.get().distanceToSqr(pos);
					near = e;
				}
			}
			BlockHitResult bh = mc.level.clip(new ClipContext(pos, nextPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
			if (near != null && (bh.getType() == HitResult.Type.MISS || hd < bh.getLocation().distanceToSqr(pos))) {
				hit = near;
				end = pos.add(nextPos.subtract(pos).normalize().scale(Math.sqrt(hd)));
				points.add(end);
				break;
			}
			if (bh.getType() != HitResult.Type.MISS) {
				end = bh.getLocation();
				points.add(end);
				break;
			}
			points.add(nextPos);
			boolean water = mc.level.getFluidState(net.minecraft.core.BlockPos.containing(nextPos)).is(net.minecraft.tags.FluidTags.WATER);
			vel = vel.scale(water ? 0.8 : DRAG).add(0, -gravity, 0);
			pos = nextPos;
		}
		// the target: a new hit counts at once, a lost one is kept for a few frames (no blinking at the edge of a hitbox)
		if (hit != null) {
			target = hit;
			lost = 0;
		} else if (target != null && (++lost > 6 || !target.isAlive() || dev.skyglass.world.EspLive.gone(target))) target = null;
		float w = Math.max(1, Math.min(12, cfg.capsuleLineWidth));
		int col = target != null ? 0xFF6BE68A : 0xFF000000 | Ui.CYAN;
		// the line starts one tick out (the first point): right at the camera a line only covers the crosshair
		for (int i = 1; i < points.size(); i++) Gizmos.line(points.get(i - 1), points.get(i), 0x73000000, w + 3f).setAlwaysOnTop(); // dark rim
		for (int i = 1; i < points.size(); i++) Gizmos.line(points.get(i - 1), points.get(i), col, w).setAlwaysOnTop();
		if (target != null) Gizmos.cuboid(drawnBox(target, pt).inflate(0.06), GizmoStyle.strokeAndFill(0xFF6BE68A, Math.max(3f, cfg.espLineWidth), 0x306BE68A)).setAlwaysOnTop();
		else if (end != null) Gizmos.cuboid(new AABB(end, end).inflate(0.2), GizmoStyle.strokeAndFill(col, Math.max(2f, w * 0.5f), 0x4064D2FF)).setAlwaysOnTop();
		if (cfg.capsuleLead && inSafariNow) aim(mc, look, eye, start, speed, gravity, pt);
	}

	/**
	 * The aim point for the critter nearest to where you look (within 12 degrees, 64 blocks): where the crosshair has to be so the capsule
	 * meets it, and over the critter what it is and how likely a capsule catches it.
	 */
	private static void aim(Minecraft mc, Vec3 look, Vec3 eye, Vec3 start, double speed, double gravity, float pt) {
		Entity best = null;
		double bestCos = Math.cos(Math.toRadians(12));
		for (var en : MARKS.int2ObjectEntrySet()) {
			Entity e = mc.level.getEntity(en.getIntKey());
			if (e == null || !e.isAlive() || e instanceof FallingBlockEntity) continue;
			Vec3 to = drawnBox(e, pt).getCenter().subtract(eye);
			double d = to.length();
			if (d < 1 || d > 64) continue;
			double cos = to.dot(look) / d;
			if (cos > bestCos) {
				bestCos = cos;
				best = e;
			}
		}
		if (best == null) return;
		AABB box = drawnBox(best, pt);
		Vec3 center = box.getCenter();
		Vec3 dir = leadDirection(start, center, step(best), speed, gravity);
		boolean onIt = target == best;
		int dot = onIt ? 0xFF6BE68A : 0xFFFF6EC7;
		if (dir != null && !best.isInWater()) { // in water the capsule slows down: there the arc alone tells
			Vec3 point = eye.add(dir.scale(eye.distanceTo(center)));
			if (point.distanceToSqr(center) > 0.09) Gizmos.line(center, point, 0x99FFFFFF, 2f).setAlwaysOnTop(); // how far ahead
			Gizmos.point(point, 0xFFFFFFFF, 16f).setAlwaysOnTop();
			Gizmos.point(point, dot, 10f).setAlwaysOnTop();
		}
		SafariData.Critter kind = SPECIES.get(best.getId());
		String text = kind == null ? "Critter"
				: kind.name() + " · " + SafariData.word(kind.rarity()) + " · " + SafariData.chance(kind.rarity()) + "%" + (SafariData.pity(kind.rarity()) > 1 ? " · sure on try " + SafariData.pity(kind.rarity()) : "");
		int rgb = kind == null ? 0xFFFFFF : kind.rarity().rgb;
		Gizmos.billboardText(onIt ? text + " · throw!" : text, new Vec3(center.x, box.maxY + 0.6, center.z), TextGizmo.Style.forColorAndCentered(0xFF000000 | rgb).withScale(0.55f)).setAlwaysOnTop();
	}

	/**
	 * The direction to throw so the capsule meets a critter at {@code c} that moves {@code v} per tick. The capsule after k ticks is at
	 * p + u·speed·S(k) - g·T(k) (S: the sum of the drag's powers, T: the sum of the S), the critter at c + v·k: the first k where the
	 * capsule is fast enough to be there, between two ticks smoothed so the point does not jump. Null when it is out of reach.
	 */
	public static Vec3 leadDirection(Vec3 p, Vec3 c, Vec3 v, double speed, double g) {
		double s = 0, t = 0, prevF = Double.NaN;
		Vec3 prevDir = null;
		for (int k = 1; k <= 120; k++) {
			t += s; // T(k) = T(k-1) + S(k-1)
			s = s * DRAG + 1; // S(k) = 1 + d + ... + d^(k-1)
			Vec3 need = c.add(v.scale(k)).subtract(p).add(0, g * t, 0);
			double f = need.length() / s - speed; // the speed it takes to be there at tick k, minus the capsule's
			Vec3 dir = need.normalize();
			if (f <= 0) {
				if (prevDir != null && prevF > 0) {
					double a = prevF / (prevF - f);
					dir = prevDir.scale(1 - a).add(dir.scale(a)).normalize();
				}
				return dir;
			}
			prevF = f;
			prevDir = dir;
		}
		return null;
	}
}
