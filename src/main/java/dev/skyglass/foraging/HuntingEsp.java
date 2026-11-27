package dev.skyglass.foraging;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import dev.skyglass.ui.Ui;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Hunting in the Torrhus Canyon and the Critter Safari (reworked in 1.54.1).
 * <ul>
 * <li><b>Critter ESP</b> - since July 2026 critters show no HP any more, so they are no longer found by a "❤" in their name tag: in the
 * Critter Safari every mob that is not a player, an NPC or an armour stand is a critter and glows - in the colour of its name tag (the
 * rarity) when the tag has one, SPARKLING ones pink, hiding ones (shulkers, and blocks that are entities) gold, birds blue, bats red, the rest green. In the Torrhus
 * Canyon the hunting mobs (a level tag) glow. Within the ESP range. Looked for every 5 ticks; a mob keeps its glow for a second after a
 * look missed it, and a short gap in the scoreboard (2 s) changes nothing - so nothing flickers.</li>
 * <li><b>Capsule flight</b> - while you hold a Critter Capsule its arc is drawn with this frame's camera (no lag, no jitter): a thick
 * line (Hunting > Line width) in cyan with a dark rim, so it reads on snow and in caves; green when it ends in a critter. A sure hit:
 * the arc goes well inside the hitbox where the critter will be when the capsule gets there (from how it moved the last tick). The
 * target is kept for a few frames at the edge, so the green does not blink.</li>
 * </ul>
 */
public final class HuntingEsp {
	private HuntingEsp() {
	}

	/** A glowing mob: its colour and the tick it was last seen. */
	private record Mark(int color, int seen) {
	}

	private static final Int2ObjectOpenHashMap<Mark> MARKS = new Int2ObjectOpenHashMap<>();
	private static Int2IntOpenHashMap glow = new Int2IntOpenHashMap();
	private static int ticks, away;
	/** How far inside a mob's hitbox the arc has to pass to count as a sure hit, in blocks. */
	private static final double MARGIN = 0.2;
	private static final int HIDING = 0xFFAA00, BIRD = 0x55AAFF, BAT = 0xFF5555, CRITTER = 0x55FF55, SPARKLING = 0xFF6EC7;
	/** The capsule's target (kept a few frames at the edge) and how many frames the arc has missed it. */
	private static Entity target;
	private static int lost;

	/** SPARKLING critters already announced (one moment per critter). */
	private static final it.unimi.dsi.fastutil.ints.IntOpenHashSet SPARKLED = new it.unimi.dsi.fastutil.ints.IntOpenHashSet();
	private static final java.util.regex.Pattern SPARKLING_CATCH = java.util.regex.Pattern.compile("^SPARKLING! (\\w+) caught a SPARKLING (.+?)!$");

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(HuntingEsp::tick);
		// your own sparkling catch (1 in 4,096): the big moment
		net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
			if (overlay || !GlassConfig.get().huntingEsp) return;
			java.util.regex.Matcher m = SPARKLING_CATCH.matcher(msg.getString().strip());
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

	/** In the Critter Safari: its island, its name in the location line, or its "Captured Mobs" line on the board. */
	private static boolean safari() {
		if (BoardReader.island() == Island.SAFARI) return true;
		String loc = location();
		if (loc.contains("safari")) return true;
		BoardState st = BoardReader.state();
		if (st != null) for (String l : st.lines) if (l.startsWith("Captured Mobs")) return true;
		return false;
	}

	/** In the Critter Safari right now (for the Safari's other helpers). */
	static boolean inSafari() {
		return safari();
	}

	private static boolean torrhus() {
		return BoardReader.island() == Island.TORRHUS || location().contains("torrhus");
	}

	// ------------------------------------------------------------------------------------------------ the ESP

	private static void clear() {
		SPARKLED.clear();
		if (MARKS.isEmpty() && glow.isEmpty()) return;
		MARKS.clear();
		glow = new Int2IntOpenHashMap();
	}

	private static void tick(Minecraft mc) {
		ticks++;
		if (mc.player == null || mc.level == null || !GlassConfig.get().huntingEsp) {
			clear();
			return;
		}
		boolean safari = safari();
		if (safari || torrhus()) away = 0;
		else if (++away > 40) { // really left (not a short gap in the scoreboard)
			clear();
			return;
		} else return;
		if (ticks % 5 != 0) return;
		int range = GlassConfig.get().espRange;
		double r2 = (double) range * range;
		// the name tags first: a tag above a mob names it and gives it its colour (the rarity), or says SPARKLING
		Int2IntOpenHashMap tagged = new Int2IntOpenHashMap();
		tagged.defaultReturnValue(-1);
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof ArmorStand) || !e.hasCustomName() || e.distanceToSqr(mc.player) > r2) continue;
			String plain = dev.skyglass.world.NameCache.plain(e);
			if (plain.isBlank()) continue;
			boolean hunting = plain.contains("❤") || plain.startsWith("[Lv");
			if (!safari && !hunting) continue; // in the Torrhus Canyon only the hunting mobs
			Entity body = dev.skyglass.combat.MobEsp.under(mc, e);
			if (body == null || body instanceof Player) continue;
			boolean sparkling = plain.contains("SPARKLING");
			tagged.put(body.getId(), sparkling ? SPARKLING : safari ? nameColor(e.getCustomName()) : 0); // the canyon's mobs stay green
			if (sparkling && SPARKLED.add(body.getId())) // one in 4,096: worth a moment the first time it comes into view
				dev.skyglass.gui.LuckShow.quick("SPARKLING critter!", plain.replace("SPARKLING", "").replaceAll("\\s+", " ").strip() + " - it glows pink", SPARKLING);
		}
		for (Entity e : mc.level.entitiesForRendering()) {
			if (safari && e instanceof net.minecraft.world.entity.item.FallingBlockEntity && e.distanceToSqr(mc.player) <= r2) {
				MARKS.put(e.getId(), new Mark(HIDING, ticks)); // a block that is an entity: a critter posing as a block (Duplico)
				continue;
			}
			if (e == mc.player || !(e instanceof LivingEntity le) || !le.isAlive() || e instanceof ArmorStand || e instanceof Player || e instanceof AbstractVillager) continue;
			if (e.distanceToSqr(mc.player) > r2) continue;
			int tag = tagged.get(e.getId());
			int c;
			if (tag == SPARKLING) c = SPARKLING;
			else if (e instanceof Shulker) c = HIDING;
			else if (tag > 0) c = tag;
			else if (e instanceof Parrot) c = BIRD;
			else if (e instanceof Bat) c = BAT;
			else if (safari || tag == 0) c = CRITTER; // every mob in the Safari; in the canyon the ones with a level tag
			else continue;
			MARKS.put(e.getId(), new Mark(c, ticks));
		}
		// a mark lives a second after it was last seen - unless its mob is gone
		MARKS.int2ObjectEntrySet().removeIf(en -> {
			if (ticks - en.getValue().seen() > 20) return true;
			Entity e = mc.level.getEntity(en.getIntKey());
			return e == null || !e.isAlive() || dev.skyglass.world.EspLive.gone(e);
		});
		Int2IntOpenHashMap next = new Int2IntOpenHashMap();
		for (var en : MARKS.int2ObjectEntrySet()) next.put(en.getIntKey(), en.getValue().color());
		glow = next;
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
		return glow.isEmpty() ? -1 : glow.getOrDefault(e.getId(), -1);
	}

	// ------------------------------------------------------------------------------------------------ the capsule's flight

	private static boolean capsule(Minecraft mc) {
		return SbKey.idOf(mc.player.getMainHandItem()).contains("CRITTER_CAPSULE"); // also the Masterful one
	}

	/** A mob's hitbox where it is drawn this frame (between its last two ticks). */
	private static AABB drawnBox(Entity e, float pt) {
		return e.getBoundingBox().move(Mth.lerp(pt, e.xo, e.getX()) - e.getX(), Mth.lerp(pt, e.yo, e.getY()) - e.getY(), Mth.lerp(pt, e.zo, e.getZ()) - e.getZ());
	}

	/**
	 * The arc of the capsule, simulated tick by tick like a thrown item (it leaves 0.1 below the eyes): speed, then drag and gravity each
	 * tick, slower in water. Drawn from where the camera is this frame.
	 */
	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.huntingTrajectory || mc.player == null || mc.level == null || !capsule(mc)) {
			target = null;
			return;
		}
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 look = mc.player.getViewVector(pt);
		Vec3 pos = mc.player.getEyePosition(pt).add(0, -0.1, 0);
		Vec3 vel = look.scale(cfg.capsuleSpeed / 100.0);
		double gravity = cfg.capsuleGravity / 1000.0;
		List<Vec3> points = new ArrayList<>();
		Vec3 end = null;
		Entity hit = null;
		for (int i = 0; i < 200; i++) {
			Vec3 nextPos = pos.add(vel);
			// a mob in the way: a sure hit only when the arc goes through the middle of its hitbox - the box shrunk by a margin on every
			// side - where it will be when the capsule gets there (it keeps moving as it moved in the last tick)
			AABB sweep = new AABB(pos, nextPos).inflate(3);
			double hd = Double.MAX_VALUE;
			Entity near = null;
			for (Entity e : mc.level.getEntities(mc.player, sweep, x -> x instanceof LivingEntity && x.isAlive() && !(x instanceof ArmorStand) && !(x instanceof Player))) {
				Vec3 step = e.position().subtract(e.xo, e.yo, e.zo);
				if (step.lengthSqr() > 1) step = Vec3.ZERO; // a teleport, not a walk
				AABB at = drawnBox(e, pt).move(step.scale(i + 1));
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
			vel = vel.scale(water ? 0.8 : 0.99).add(0, -gravity, 0);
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
		if (target != null) Gizmos.cuboid(drawnBox(target, pt).inflate(0.05), GizmoStyle.strokeAndFill(0xFF6BE68A, Math.max(2.5f, w * 0.6f), 0x306BE68A)).setAlwaysOnTop();
		else if (end != null) Gizmos.cuboid(new AABB(end, end).inflate(0.2), GizmoStyle.strokeAndFill(col, Math.max(2f, w * 0.5f), 0x4064D2FF)).setAlwaysOnTop();
	}
}
