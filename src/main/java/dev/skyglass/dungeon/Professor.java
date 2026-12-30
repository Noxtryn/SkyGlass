package dev.skyglass.dungeon;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.skyglass.SkyGlass;
import dev.skyglass.combat.WandRadius;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import dev.skyglass.dungeon.BossFights.Sign;
import dev.skyglass.dungeon.ProfessorFight.Attack;
import dev.skyglass.dungeon.ProfessorFight.Kind;
import dev.skyglass.dungeon.ProfessorFight.Timer;
import dev.skyglass.gui.StatsHud;
import dev.skyglass.gui.Titles;
import dev.skyglass.util.Mc;
import dev.skyglass.util.Saver;
import dev.skyglass.world.EspLive;
import dev.skyglass.world.NameCache;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The Professor of Floor 3 and Master Mode 3 (26.12.2026, asked for).
 * <ul>
 * <li><b>Fire Freeze timer:</b> counts down to the moment to cast, so that he is frozen as soon as he stands ({@link ProfessorFight} has the numbers): three beats,
 * then a clear note and "NOW". It counts the server's ticks, takes your ping off, and measures in every run when he really lands. On the floor a circle shows from
 * where the staff reaches him. After the cast the same timer says when it freezes and how long that lasts.
 * <li><b>The rest of the fight:</b> how many Guardians are down and when the first one is back, a title before each of their attacks, when the giant can be hit.
 * </ul>
 * It only shows; you cast yourself. The staff's timer needs the staff in your hotbar - who does not cast is not told to.
 */
public final class Professor {
	private Professor() {
	}

	private static final int ICE = 0x7FD6FF, GO = 0x6BE68A, HURT = 0xFF6B6B, WARM = 0xFFB454, GIANT = 0xB678FF;
	private static final String STAFF = "FIRE_FREEZE_STAFF";

	private static ProfessorFight fight;
	private static ProfessorFight.Landing landing;
	private static boolean master, staff, judged;
	private static double lands = ProfessorFight.LANDING;
	private static Entity tag;
	private static Vec3 under, castFrom;
	private static int beat, ticks = dev.skyglass.pace.Beat.phase();
	/** Per mode when he landed in the last runs, in ticks after his line; null until read. */
	private static Map<String, List<Double>> runs;

	static void init() {
		UseItemCallback.EVENT.register((player, level, hand) -> {
			Minecraft mc = Minecraft.getInstance();
			if (fight != null && level.isClientSide() && player == mc.player && isStaff(player.getItemInHand(hand))) {
				double now = ServerClock.now();
				fight.cast(now);
				if (fight.casting()) {
					castFrom = player.position();
					judged = false;
				}
			}
			return InteractionResult.PASS;
		});
	}

	/** Whether his fight is on. */
	static boolean fighting() {
		return fight != null;
	}

	static void leave() {
		fight = null;
		landing = null;
		tag = null;
		under = castFrom = null;
	}

	static void line(Minecraft mc, String text, double at) {
		if (fight == null) {
			if (!text.startsWith(ProfessorFight.BOSS)) return;
			master = BossFights.master();
			fight = new ProfessorFight(master);
			lands = ProfessorFight.middle(runs().getOrDefault(mode(), List.of()));
		}
		boolean before = fight.since(at) >= 0;
		fight.line(text, at);
		if (!before && fight.since(at) >= 0) { // his Guardians are beaten: from here it counts
			landing = new ProfessorFight.Landing();
			beat = 4;
			castFrom = null;
			staff = hasStaff(mc);
		}
		Attack a = Attack.of(text);
		if (a == null || !GlassConfig.get().professorTimers) return;
		Titles.act(a.title, a.todo, a.rgb);
		if (GlassConfig.get().luckSounds) mc.player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 1f, 0.8f);
	}

	static void tick(Minecraft mc) {
		if (fight == null) return;
		GlassConfig c = GlassConfig.get();
		if (c.freezeTimer) StatsHud.measure(mc); // your ping, also without the card at the top
		double now = ServerClock.now(), since = fight.since(now);
		if (++ticks % 4 == 0) look(mc);
		if (since >= 0 && since < 420) {
			if (ticks % 10 == 0) staff = hasStaff(mc);
			if (tag != null) {
				Vec3 at = where(tag);
				if (ticks % 4 == 0 || under == null) under = BossFights.floor(mc.level, at, 24);
				double l = landing == null ? Double.NaN : landing.feed(since, at.y);
				if (l == l) learn(l);
			}
			if (fight.casting() && !judged && now >= fight.freezeAt(ping(mc))) {
				judged = true;
				if (since < lands - 3 || castFrom != null && under != null && BossFights.flat(castFrom, under) > ProfessorFight.CIRCLE + 0.5) fight.missed();
			}
		}
		beat(mc, now);
	}

	/** The name tags of the fight: his own, and what stands over his Guardians. */
	private static void look(Minecraft mc) {
		if (EspLive.gone(tag)) tag = null;
		List<String> signs = new ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof ArmorStand) || !e.hasCustomName()) continue;
			String s = NameCache.plain(e);
			if (tag == null && s.contains("The Professor") && s.indexOf(':') < 0) tag = e;
			else if (s.length() < 40 && s.indexOf('s') > 0) signs.add(s);
		}
		fight.tags(signs);
	}

	/** Where the server says it is: without the three ticks the game takes to glide there. */
	private static Vec3 where(Entity e) {
		Vec3 t = Mc.target(e);
		return t == null || t.distanceToSqr(e.position()) > 16 * 16 ? e.position() : t;
	}

	private static double ping(Minecraft mc) {
		return StatsHud.pingMs(mc) / 50.0;
	}

	private static double earlier() {
		return GlassConfig.get().freezeLead / 50.0;
	}

	/** The beats at three, two and one second, and the moment itself. Asked every tick and every frame, so none comes a tick late. */
	private static void beat(Minecraft mc, double now) {
		GlassConfig c = GlassConfig.get();
		if (!c.freezeTimer || !staff || beat <= 0 || fight.casting()) return;
		double in = fight.castIn(now, lands, ping(mc), earlier());
		if (!(in <= 60)) return;
		int step = Math.max(0, (int) Math.ceil(in / 20));
		if (step >= beat) return;
		beat = step;
		if (step > 0) {
			if (c.freezeSound) mc.player.playSound(SoundEvents.NOTE_BLOCK_HAT.value(), 1f, 1f + 0.2f * (3 - step));
			return;
		}
		if (in < -20) return; // the line came far too late to be of use
		Titles.act("NOW", "Fire Freeze", GO);
		if (c.freezeSound) mc.player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 1f, 1.6f);
	}

	static Sign sign(Minecraft mc) {
		if (fight == null) return null;
		GlassConfig c = GlassConfig.get();
		double now = ServerClock.now();
		beat(mc, now);
		Timer t = fight.timer(now, lands, ping(mc), earlier(), c.freezeTimer && (staff || fight.casting()), c.professorTimers);
		return t == null ? null : sign(t);
	}

	static Sign sign(Timer t) {
		String exact = String.format(Locale.ROOT, "%.1f", t.left()), whole = (int) t.left() + "s";
		double part = t.of() <= 0 ? -1 : Math.min(1, t.left() / t.of());
		return switch (t.kind()) {
			case CAST -> t.left() > 0 ? new Sign(exact, t.label(), part, ICE) : new Sign("NOW", t.label(), 0, GO);
			case CHARGING, FROZEN -> new Sign(exact, t.label(), part, ICE);
			case MISSED -> new Sign("MISSED", "He was not in the circle", -1, HURT);
			case GIANT -> new Sign(exact, t.label(), part, GIANT);
			case DOWN -> new Sign(whole, t.label(), part, WARM);
			case ATTACK -> new Sign(whole, t.label(), part, HURT);
		};
	}

	/** Before the cast the circle is around where he lands - inside it your staff reaches him; after the cast it is the staff's own. */
	static void emit(Minecraft mc) {
		GlassConfig c = GlassConfig.get();
		if (fight == null || !c.freezeTimer || !c.freezeRing) return;
		double since = fight.since(ServerClock.now());
		if (!(since >= 0) || since > 260) return;
		if (fight.casting()) {
			if (castFrom != null && !judged) WandRadius.ring(castFrom.add(0, 0.1, 0), ProfessorFight.CIRCLE, 0xFF000000 | ICE);
		} else if (staff && under != null) {
			boolean in = BossFights.flat(mc.player.position(), under) <= ProfessorFight.CIRCLE;
			WandRadius.ring(under.add(0, 0.1, 0), ProfessorFight.CIRCLE, 0xFF000000 | (in ? GO : ICE));
		}
	}

	private static boolean isStaff(ItemStack s) {
		return !s.isEmpty() && STAFF.equals(SbKey.idOf(s));
	}

	private static boolean hasStaff(Minecraft mc) {
		for (int i = 0; i < 9; i++) if (isStaff(mc.player.getInventory().getItem(i))) return true;
		return isStaff(mc.player.getOffhandItem());
	}

	// ------------------------------------------------------------------------------------------------ when he lands

	private static String mode() {
		return master ? "M3" : "F3";
	}

	private static Path file() {
		return GlassConfig.dir().resolve("professor.json");
	}

	private static Map<String, List<Double>> runs() {
		if (runs != null) return runs;
		runs = new HashMap<>();
		try {
			if (Files.exists(file())) {
				Map<String, List<Double>> read = new Gson().fromJson(Files.readString(file()), new TypeToken<Map<String, List<Double>>>() {
				}.getType());
				if (read != null) read.forEach((k, v) -> {
					if (v != null) runs.put(k, new ArrayList<>(v.stream().filter(x -> x != null && x >= 160 && x <= 200).toList()));
				});
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("professor.json could not be read: {}", e.toString());
		}
		return runs;
	}

	/** He landed: the next run counts with it (the middle of the last five). */
	private static void learn(double tick) {
		List<Double> l = runs().computeIfAbsent(mode(), k -> new ArrayList<>());
		l.add(Math.round(tick * 10) / 10.0);
		while (l.size() > 5) l.remove(0);
		Saver.write(file(), new Gson().toJson(runs));
	}
}
