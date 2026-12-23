package dev.skyglass.combat;

import dev.skyglass.board.BoardParser;
import dev.skyglass.config.GlassConfig;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

/**
 * Health bars over mobs (5.2, phase 5 of {@code docs/PHASES-5X.md}): every mob whose name tag shows its health ("[Lv15] Zombie
 * 100/100❤") gets a thin bar under its name - green, yellow below half, red below a quarter. Only mobs in sight: the bar is a flat
 * picture in the world that walls hide, like the name itself. With "numbers off" the "100/100❤" leaves the name.
 * <p>
 * The name tags near you are read four times a second (each name once, until the server sends a new one); every frame only draws the
 * bars of those, at most {@link #MAX} of the nearest.
 */
public final class MobBars {
	private MobBars() {
	}

	/** "100/100❤", "12.5M/50M❤", "2,000/2,000❤" - what a mob has and can have. */
	private static final Pattern HP = Pattern.compile("(\\d[\\d,.]*[kKmMbB]?)/(\\d[\\d,.]*[kKmMbB]?)❤");
	static final int MAX = 40;
	private static final double WIDTH = 0.9, HEIGHT = 0.07;
	/** From the top of a name tag's text to the bar's top: the text (0.225 blocks) and a small gap. */
	static final double NAME_DROP = 0.25;

	/** {have, max} from a name, or null when it shows no health this way. */
	static double[] hp(String plain) {
		Matcher m = HP.matcher(plain);
		if (!m.find()) return null;
		double have = BoardParser.number(m.group(1)), max = BoardParser.number(m.group(2));
		if (Double.isNaN(have) || Double.isNaN(max) || max <= 0) return null;
		return new double[] {have, max};
	}

	/** The bar's colour: green, yellow below a half, red below a quarter. */
	static int color(float frac) {
		return frac > 0.5f ? 0x55E06B : frac > 0.25f ? 0xFFD24A : 0xFF5A4E;
	}

	/** Where "100/100❤" stands in a name, with the space in front of it: {from, to}, or null. */
	static int[] range(String text) {
		Matcher m = HP.matcher(text);
		if (!m.find()) return null;
		int from = m.start();
		while (from > 0 && text.charAt(from - 1) == ' ') from--;
		return new int[] {from, m.end()};
	}

	/**
	 * {@link #range} in a text that may still hold colour codes ("§a100§f/§a100§c❤", as some names come): found in the text without
	 * them, given back as places in the text with them.
	 */
	static int[] rawRange(String raw) {
		StringBuilder clean = new StringBuilder(raw.length());
		int[] pos = new int[raw.length()];
		for (int i = 0; i < raw.length(); i++) {
			if (raw.charAt(i) == '§' && i + 1 < raw.length()) {
				i++;
				continue;
			}
			pos[clean.length()] = i;
			clean.append(raw.charAt(i));
		}
		int[] r = range(clean.toString());
		return r == null ? null : new int[] {pos[r[0]], pos[r[1] - 1] + 1};
	}

	// ------------------------------------------------------------------------------------------------ reading

	private record Bar(Entity stand, float frac) {
	}

	/** Per name tag: its name as last read, and the share of health it showed (-1: none). */
	private static final Int2ObjectOpenHashMap<Object[]> READ = new Int2ObjectOpenHashMap<>();
	private static List<Bar> bars = List.of();
	private static int tick;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (++tick % 5 != 0) return;
			try {
				scan(mc);
			} catch (RuntimeException e) {
				dev.skyglass.debug.DebugLog.error("combat.MobBars", e);
				bars = List.of();
			}
		});
	}

	private static void scan(Minecraft mc) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.mobHealthBars || mc.player == null || mc.level == null) {
			bars = List.of();
			READ.clear();
			return;
		}
		dev.skyglass.board.BoardState st = dev.skyglass.board.BoardReader.state();
		if (st == null || !st.skyblock) {
			bars = List.of();
			return;
		}
		double r = Math.max(4, cfg.mobHealthRange), r2 = r * r;
		List<Bar> out = new ArrayList<>();
		List<Double> dist = new ArrayList<>();
		if (READ.size() > 4096) READ.clear();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof ArmorStand stand) || !stand.isCustomNameVisible()) continue;
			double d = stand.distanceToSqr(mc.player);
			if (d > r2) continue;
			Component name = stand.getCustomName();
			if (name == null) continue;
			Object[] seen = READ.get(stand.getId());
			if (seen == null || seen[0] != name) {
				double[] hp = hp(dev.skyglass.world.NameCache.plain(stand));
				seen = new Object[] {name, hp == null ? -1f : (float) Math.max(0, Math.min(1, hp[0] / hp[1]))};
				READ.put(stand.getId(), seen);
			}
			float f = (Float) seen[1];
			if (f < 0) continue;
			// the nearest MAX ones
			int at = 0;
			while (at < dist.size() && dist.get(at) <= d) at++;
			if (at >= MAX) continue;
			dist.add(at, d);
			out.add(at, new Bar(stand, f));
			if (out.size() > MAX) {
				out.remove(MAX);
				dist.remove(MAX);
			}
		}
		bars = out;
	}

	// ------------------------------------------------------------------------------------------------ drawing

	/** Per frame, with the other world pictures: each bar under its name, turned to the camera. */
	public static void emit() {
		List<Bar> list = bars;
		if (list.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		org.joml.Vector3fc left = mc.gameRenderer.mainCamera().leftVector(), up = mc.gameRenderer.mainCamera().upVector(),
				fwd = mc.gameRenderer.mainCamera().forwardVector();
		Vec3 l = new Vec3(left.x(), left.y(), left.z()), u = new Vec3(up.x(), up.y(), up.z()), toward = new Vec3(-fwd.x(), -fwd.y(), -fwd.z());
		for (Bar b : list) {
			Entity s = b.stand();
			if (s.isRemoved()) continue;
			// right under the name (11.12.2026: it sat on the name and hid its middle): the name's text hangs from half a block over the
			// tag's own top, nine pixels at 0.025 - 0.225 blocks down; the bar starts a little below that
			Vec3 c = s.getPosition(pt).add(0, s.getBbHeight() + 0.5 - NAME_DROP, 0);
			Vec3 edge = c.add(l.scale(WIDTH / 2)); // the screen's left end
			quad(edge, l.scale(-WIDTH), u.scale(HEIGHT), 0xFF15171C);
			if (b.frac() > 0.005f) {
				double in = 0.012;
				Vec3 start = edge.add(l.scale(-in)).add(u.scale(-in)).add(toward.scale(0.01));
				quad(start, l.scale(-(WIDTH - 2 * in) * b.frac()), u.scale(HEIGHT - 2 * in), 0xFF000000 | color(b.frac()));
			}
		}
	}

	/** A flat box from {@code a} along {@code across} and {@code down} (the minus of {@code up}), seen from both sides. */
	private static void quad(Vec3 a, Vec3 across, Vec3 up, int argb) {
		Vec3 b = a.add(across), c = b.subtract(up), d = a.subtract(up);
		GizmoStyle style = GizmoStyle.fill(argb);
		Gizmos.rect(a, b, c, d, style);
		Gizmos.rect(d, c, b, a, style);
	}

	// ------------------------------------------------------------------------------------------------ the numbers out of the name

	private static final Map<Component, Component> STRIPPED = new WeakHashMap<>();

	/** A mob's name without "100/100❤" (its colours kept), when the bars are on and the numbers are to go; else the name as it is. */
	public static Component name(Entity e, Component tag) {
		GlassConfig cfg = GlassConfig.get();
		if (tag == null || !cfg.mobHealthBars || !cfg.mobHealthHideNumbers || !(e instanceof ArmorStand)) return tag;
		Component c = STRIPPED.get(tag);
		if (c == null) {
			c = strip(tag);
			STRIPPED.put(tag, c);
		}
		return c;
	}

	/** The name with the health taken out, piece by piece so every other piece keeps its colour. */
	static Component strip(Component tag) {
		int[] cut = rawRange(dev.skyglass.util.Glyphs.old(tag.getString()));
		if (cut == null) return tag;
		MutableComponent out = Component.empty();
		int[] at = {0};
		tag.visit((style, text) -> {
			int from = at[0], to = from + text.length();
			at[0] = to;
			StringBuilder keep = new StringBuilder();
			for (int i = from; i < to; i++) if (i < cut[0] || i >= cut[1]) keep.append(text.charAt(i - from));
			if (!keep.isEmpty()) out.append(Component.literal(keep.toString()).withStyle(style));
			return Optional.empty();
		}, Style.EMPTY);
		return out;
	}
}
