package dev.skyglass.fishing;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;

/**
 * The bite: a bell when a fish bites ("!!!" over your bobber) and - when switched on - a ring around the crosshair: a quiet spinner while
 * you wait with Hypixel's number under it, a yellow arc that closes while the number runs down to the bite, and on the bite a bright
 * pulsing ring.
 * <p>
 * Cleaned up in 1.56.24: the tag over your bobber is looked for twenty times a second in the client tick, not every frame; with other
 * players fishing next to you only a tag that came up after YOUR cast counts, and once found it is that one tag (by its id) until it
 * is gone; the number is shown exactly as Hypixel sends it and stays through a short lag.
 */
public final class BiteRing {
	private BiteRing() {
	}

	/** Hypixel's countdown to the bite: always with one decimal ("1.2", "0.5"). Bare numbers ("19", "100") are damage or something else. */
	private static final Pattern TIMER = Pattern.compile("\\d{1,2}\\.\\d");
	private static final Fx.Smooth FILL = new Fx.Smooth();

	// read in the tick
	private static Entity lastHook;
	private static int ownTag = -1;
	private static float value = -1, countdownMax = -1;
	private static String text = "";
	private static long seenAt, biteAt;
	/** -1 the number runs down (a fish comes), 1 it runs up (seconds you wait), 0 not known yet. */
	private static int counting;
	private static boolean bite;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(BiteRing::tick);
	}

	private static void tick(Minecraft mc) {
		GlassConfig cfg = GlassConfig.get();
		Entity hook = mc.player == null || mc.level == null ? null : mc.player.fishing;
		if (hook == null || !cfg.fishingBiteRing && !cfg.fishingBiteSound && !cfg.fishingAlerts && !dev.skyglass.Addons.watchesBite()) {
			lastHook = null;
			reset();
			return;
		}
		if (hook != lastHook) { // a new cast: nothing of the last one carries over
			lastHook = hook;
			reset();
		}
		Entity tag = ownTag < 0 ? null : mc.level.getEntity(ownTag);
		if (tag != null && (tag.isRemoved() || !tag.hasCustomName())) tag = null;
		if (tag == null) tag = find(mc, hook);
		ownTag = tag == null ? -1 : tag.getId();
		long now = System.currentTimeMillis();
		String t = tag == null ? "" : dev.skyglass.world.NameCache.plain(tag).strip();
		if (t.equals("!!!")) {
			if (!bite) {
				biteAt = now;
				if (cfg.fishingBiteSound) mc.player.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(), 1f, 1.6f);
			}
			bite = true;
			if (cfg.fishingAlerts && cfg.fishingBiteTitle) dev.skyglass.gui.Titles.hold("!!!", "", 0xFF5555); // as long as the bite lasts
			return;
		}
		bite = false;
		if (TIMER.matcher(t).matches()) {
			float v = Float.parseFloat(t);
			if (value >= 0 && v != value) counting = v < value ? -1 : 1;
			value = v;
			text = t;
			seenAt = now;
		}
		// the countdown as a title: only Hypixel's own number over your own bobber, held through a short lag
		if (cfg.fishingAlerts && cfg.fishingBiteTitle && seenAt > 0 && now - seenAt < 1500) dev.skyglass.gui.Titles.hold(text, "", 0xFFE64D);
	}

	/** When the bite of this cast came ("!!!" over your own bobber), or 0 while there is none (1.56.33). */
	/** Hypixel's countdown over your own bobber is running right now (a fish is on its way; 1.57.6). */
	public static boolean countdown() {
		return seenAt > 0 && System.currentTimeMillis() - seenAt < 1500;
	}

	public static long biteAt() {
		return bite ? biteAt : 0;
	}

	/** The tag right above your bobber that came up after your cast (older ones belong to other players' bobbers next to yours). */
	private static Entity find(Minecraft mc, Entity hook) {
		Entity best = null;
		double bestD = 0.8 * 0.8;
		for (Entity e : mc.level.getEntities(hook, hook.getBoundingBox().inflate(1.2, 2.5, 1.2), x -> x instanceof ArmorStand && x.hasCustomName())) {
			double dx = e.getX() - hook.getX(), dz = e.getZ() - hook.getZ(), dy = e.getY() - hook.getY(), d = dx * dx + dz * dz;
			if (d > bestD || dy < -0.6 || dy > 2.5 || e.tickCount > hook.tickCount + 2) continue;
			String t = dev.skyglass.world.NameCache.plain(e).strip();
			if (!t.equals("!!!") && !TIMER.matcher(t).matches()) continue;
			best = e;
			bestD = d;
		}
		return best;
	}

	private static void reset() {
		ownTag = -1;
		value = countdownMax = -1;
		text = "";
		seenAt = biteAt = 0;
		counting = 0;
		bite = false;
	}

	/** Per frame: only drawing what the tick read. */
	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (!GlassConfig.get().fishingBiteRing || lastHook == null || mc.player == null || mc.gui.screen() != null) return;
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("hud.BiteRing.render");
		long now = System.currentTimeMillis();
		float cx = g.guiWidth() / 2f, cy = g.guiHeight() / 2f, r = 34f;
		if (bite) {
			float t = (now - biteAt) / 1000f;
			float pulse = 0.5f + 0.5f * (float) Math.sin(t * Math.PI * 6);
			Fx.sprite(g, Fx.GLOW, cx, cy, r * 3.2f, 0xFFE14A, 0.35f + 0.25f * pulse);
			Fx.arc(g, cx, cy, r + pulse * 2f, 3f, 0, 360, 0xFFFFE14A);
			Fx.arc(g, cx, cy, r + 4 + pulse * 2f, 1f, 0, 360, 0x80FFFFFF);
			float wave = (t % 0.6f) / 0.6f;
			Fx.sprite(g, Fx.RING, cx, cy, r * 2.3f + wave * 90f, 0xFFE14A, 0.7f * (1 - wave));
			return;
		}
		boolean fresh = seenAt > 0 && now - seenAt < 1500; // a short lag: the last number stays
		if (fresh && counting < 0) { // a fish comes: the ring fills as the number runs down
			if (value > countdownMax) countdownMax = value;
			float fill = FILL.to(1f - value / Math.max(0.1f, countdownMax), 10f);
			Fx.arc(g, cx, cy, r, 2f, 0, 360, 0x30FFFFFF);
			Fx.arc(g, cx, cy, r, 2.5f, 0, fill * 360f, 0xFFFFE14A);
			Fx.textCentered(g, mc.font, text, cx, cy + r + 8, 1f, 0xFFFFE14A);
			return;
		}
		countdownMax = -1;
		float spin = (now % 2400L) / 2400f * 360f; // waiting: a quiet spinner in the accent colour
		Fx.arc(g, cx, cy, r, 1.5f, 0, 360, 0x18FFFFFF);
		Fx.arc(g, cx, cy, r, 2f, spin, 70f, 0x90000000 | (GlassConfig.get().accent & 0xFFFFFF));
		if (fresh) Fx.textCentered(g, mc.font, text, cx, cy + r + 8, 0.9f, 0xB0FFFFFF);
	}
}
