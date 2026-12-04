package dev.skyglass.combat;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

/**
 * SkyGlass's own damage numbers. Hypixel's damage tags (the small numbers that pop out of a mob you hit) are not drawn; instead each hit
 * becomes a number in the bold font that pops out of the mob, rises and fades: white for a normal hit (or the element's colour), a
 * gold-to-red gradient with a glow and two sparks for a critical hit ("✧"), bigger with a ring for a hit of a million or more. Numbers can
 * be shortened (1.23M).
 */
public final class DamageNumbers {
	private DamageNumbers() {
	}

	private static final Pattern DAMAGE = Pattern.compile("^([✧✯⚔+❁❂]*)([\\d,]+(?:\\.\\d+)?)([kKmMbB]?)([✧✯⚔❤♞☄✷❁❂ﬗ☬]*)$");
	private static final int[] CRIT = {0xFFFFFF, 0xFFF04A, 0xFFB52E, 0xFF6A2E, 0xFF3B3B};
	private static final Random RND = new Random();

	/** A hit to show; its text is made once, not every frame. */
	private record Hit(Vec3 at, double value, boolean crit, int color, long born, float jitter, String text) {
	}

	private static final int MAX_SHOWN = 20; // the newest twenty: in a big fight more are only noise (and frames)

	private static final List<Hit> HITS = new ArrayList<>();
	private static final IntOpenHashSet SEEN = new IntOpenHashSet();
	private static Object level;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(DamageNumbers::tick);
	}

	private static boolean on() {
		return GlassConfig.get().damageNumbers;
	}

	/** Whether this armour stand is one of Hypixel's damage tags (an invisible stand whose name is a number, not the fishing countdown). */
	public static boolean isDamageTag(Entity e) {
		if (!(e instanceof ArmorStand st) || !st.isInvisible() || !st.hasCustomName()) return false;
		// asked for every name tag every frame: the pattern is tried once per name, the answer kept with it (1 yes, 2 no)
		byte known = dev.skyglass.world.NameCache.flag(st);
		if (known == 0) {
			Matcher m = DAMAGE.matcher(dev.skyglass.world.NameCache.plain(st));
			// "1.5" with nothing after it is a countdown (the fishing bobber), never damage: damage is whole, or shortened with k / M / B
			boolean dmg = m.matches() && !(m.group(2).contains(".") && m.group(3).isEmpty());
			// the timer over a bobber - yours or anyone's - is a bare number too ("19"): a tag by a fishing hook is never damage. Looked
			// at once per name with the rest (1.56.24), not every frame
			Minecraft mc = Minecraft.getInstance();
			if (dmg && mc.level != null && !mc.level.getEntitiesOfClass(net.minecraft.world.entity.projectile.FishingHook.class, st.getBoundingBox().inflate(2.5, 4, 2.5)).isEmpty()) dmg = false;
			known = dmg ? (byte) 1 : (byte) 2;
			dev.skyglass.world.NameCache.flag(st, known);
		}
		return known == 1;
	}

	private static void tick(Minecraft mc) {
		if (mc.level != level) {
			level = mc.level;
			SEEN.clear();
			HITS.clear();
		}
		if (!on() || mc.player == null || mc.level == null) return;
		long now = System.currentTimeMillis();
		for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(28), x -> x instanceof ArmorStand && x.hasCustomName())) {
			if (SEEN.contains(e.getId()) || e.tickCount > 20 || !isDamageTag(e)) continue;
			SEEN.add(e.getId());
			Component name = e.getCustomName();
			String plain = dev.skyglass.util.Rx.noCodes(name.getString()).strip();
			Matcher m = DAMAGE.matcher(plain);
			if (!m.matches()) continue;
			double v;
			try {
				v = Double.parseDouble(m.group(2).replace(",", ""));
			} catch (NumberFormatException ex) {
				continue;
			}
			v *= switch (m.group(3).toLowerCase(Locale.ROOT)) {
				case "k" -> 1e3;
				case "m" -> 1e6;
				case "b" -> 1e9;
				default -> 1;
			};
			boolean crit = plain.indexOf('✧') >= 0;
			int[] col = {0xFFFFFF};
			name.visit((Style s, String part) -> {
				if (col[0] == 0xFFFFFF && s.getColor() != null && part.chars().anyMatch(Character::isDigit)) col[0] = s.getColor().getValue();
				return java.util.Optional.empty();
			}, Style.EMPTY);
			int c = col[0] == 0xAAAAAA || col[0] == 0x555555 ? 0xFFFFFF : col[0]; // Hypixel's grey normal hits: white
			HITS.add(new Hit(e.position().add(0, 0.6, 0), v, crit, c, now, (RND.nextFloat() - 0.5f) * 16f, format(v)));
			if (HITS.size() > MAX_SHOWN) HITS.remove(0);
		}
		if (SEEN.size() > 4000) SEEN.clear();
	}

	/** Where a point of the world is on the screen (gui units) and how far it is, or null when it is behind you. */
	private static float[] project(Minecraft mc, Vec3 p, int w, int h) {
		Camera cam = mc.gameRenderer.mainCamera();
		Vec3 c = cam.position();
		org.joml.Vector3fc fw = cam.forwardVector();
		Vec3 f = new Vec3(fw.x(), fw.y(), fw.z()).normalize();
		Vec3 right = f.cross(new Vec3(0, 1, 0));
		if (right.lengthSqr() < 1e-6) right = new Vec3(1, 0, 0);
		right = right.normalize();
		Vec3 up = right.cross(f).normalize();
		Vec3 rel = p.subtract(c);
		double z = rel.dot(f);
		if (z < 0.1) return null;
		double fovDeg = cam.getFov();
		if (fovDeg < 5 || fovDeg > 170) fovDeg = mc.options.fov().get();
		double t = Math.tan(Math.toRadians(fovDeg) / 2);
		double aspect = w / (double) h;
		double nx = rel.dot(right) / (z * t * aspect), ny = rel.dot(up) / (z * t);
		return new float[] {(float) ((nx * 0.5 + 0.5) * w), (float) ((1 - (ny * 0.5 + 0.5)) * h), (float) z};
	}

	private static String format(double v) {
		if (!GlassConfig.get().damageShort) return String.format(Locale.ROOT, "%,d", Math.round(v));
		if (v >= 1e9) return String.format(Locale.ROOT, "%.2fB", v / 1e9);
		if (v >= 1e6) return String.format(Locale.ROOT, "%.2fM", v / 1e6);
		if (v >= 1e4) return String.format(Locale.ROOT, "%.1fk", v / 1e3);
		return String.format(Locale.ROOT, "%,d", Math.round(v));
	}

	private static float backOut(float t) {
		float c1 = 2.2f, c3 = c1 + 1;
		return 1 + c3 * (float) Math.pow(t - 1, 3) + c1 * (float) Math.pow(t - 1, 2);
	}

	public static void render(GuiGraphicsExtractor g) {
		if (!on() || HITS.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.screen() != null) return;
		Font font = mc.font;
		long now = System.currentTimeMillis();
		int w = g.guiWidth(), h = g.guiHeight();
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("hud.DamageNumbers.render");
		for (int i = HITS.size() - 1; i >= 0; i--) {
			Hit hit = HITS.get(i);
			long el = now - hit.born();
			long life = hit.crit() ? 1050 : 800; // a little shorter: fewer on screen at once
			if (el > life) {
				HITS.remove(i);
				continue;
			}
			float[] s = project(mc, hit.at(), w, h);
			if (s == null) continue;
			float t = el / (float) life;
			// farther away: smaller, never tiny
			float dist = Math.max(1f, s[2]);
			float base = Math.max(0.7f, Math.min(1.6f, 6f / dist + 0.55f));
			boolean big = hit.value() >= 1e6;
			float size = base * (hit.crit() ? 1.45f : 1.05f) * (big ? 1.25f : 1f);
			float pop = el < 220 && Fx.light() ? backOut(el / 220f) : 1f;
			float a = t > 0.6f ? 1f - (t - 0.6f) / 0.4f : 1f;
			float x = s[0] + hit.jitter() * base, y = s[1] - 26f * base * (1 - (float) Math.pow(1 - t, 2));
			String text = hit.text();
			if (hit.crit()) {
				Fx.sprite(g, Fx.GLOW, x, y, 46 * size, 0xFFB52E, 0.45f * a);
				if (el < 380 && Fx.full()) { // two sparks when it lands
					float q = el / 380f;
					Fx.sprite(g, Fx.STAR, x - font.width(text) * size * 0.55f - 6 * q, y - 6 * q, 9 * size * (1 - q), 0xFFF04A, 1 - q);
					Fx.sprite(g, Fx.STAR, x + font.width(text) * size * 0.55f + 6 * q, y + 3 * q, 7 * size * (1 - q), 0xFFFFFF, 1 - q);
				}
			}
			if (big && el < 500) Fx.sprite(g, Fx.RING, x, y, 20 + el / 500f * 90, hit.crit() ? 0xFF6A2E : hit.color(), 0.7f * (1 - el / 500f));
			g.pose().pushMatrix();
			g.pose().translate(x, y);
			g.pose().scale(size * pop, size * pop);
			int tw = font.width(Component.literal(text).withStyle(Style.EMPTY.withBold(true)));
			int cx = -tw / 2;
			if (hit.crit()) {
				// each letter one step further along gold, orange, red - one text with a colour per letter
				net.minecraft.network.chat.MutableComponent all = Component.empty();
				for (int k = 0; k < text.length(); k++) {
					all.append(Component.literal(String.valueOf(text.charAt(k))).withStyle(Style.EMPTY.withBold(true).withColor(CRIT[Math.min(CRIT.length - 1, k * CRIT.length / Math.max(1, text.length()))])));
				}
				g.text(font, all, cx, -4, Glass.mulAlpha(0xFFFFFFFF, a), true);
			} else {
				Component cc = Component.literal(text).withStyle(Style.EMPTY.withBold(true).withColor(hit.color()));
				g.text(font, cc, cx, -4, Glass.mulAlpha(0xFFFFFFFF, a), true);
			}
			g.pose().popMatrix();
		}
	}
}
