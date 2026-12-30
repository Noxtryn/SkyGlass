package dev.skyglass.gui;

import dev.skyglass.core.Turn;
import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

/**
 * The moments of luck, shared by every part of SkyGlass. With "Effects: Minimal" (the default) every moment is one plain line of text with
 * its picture that fades in and out - no particles, rays, rings or stamps; with "Off" there are none. "Full" is the old show: a <b>big show</b> (light rays turning behind, a glow, a shock wave, the item spinning
 * in, the title popping in letter by letter, its value counting up, a rain of sparkles), a <b>stamp</b> that slams in with a frame, and a
 * small <b>pop</b> that floats up from the crosshair with the item and its value. Rare drops use all three by how rare they are.
 */
public final class LuckShow {
	private LuckShow() {
	}

	private static final Random RND = new Random();

	/**
	 * Moments are archived (1.56.7, asked for: there were too many): the shows of luck - big, stamp, quick, line, flash, pop - do nothing
	 * unless Notifications > Moments is switched on (and Effects is not Off). Alerts ({@link #alert}) and answers to your own keys
	 * ({@link #say}) are not moments and do not ask.
	 */
	private static boolean off() {
		return Fx.none() || !GlassConfig.get().moments;
	}

	/** Whether moments are shown at all (not archived, effects not off): where a plain title is the fallback, it is used when not. */
	public static boolean on() {
		return !off();
	}

	private static final class Star {
		float x, y, vx, vy, size;
		int color;
		long born, life;
	}

	private record Pop(String text, int color, ItemStack icon, long start) {
	}

	private static final List<Star> STARS = new ArrayList<>();
	private static final List<Pop> POPS = new ArrayList<>();
	private static String title, sub;
	private static int color;
	private static long at;
	private static ItemStack icon;
	private static double coins;
	private static boolean rings;
	/** The title in bold; the subtitle as a rainbow that flows along it. */
	private static boolean bold, rainbow;
	private static String stamp, stampSub;
	private static int stampColor;
	private static long stampAt;
	private static ItemStack stampIcon;

	/** The big show (three seconds). {@code coins} > 0 counts up under the subtitle; {@code rings}: two rings turn around the title. */
	public static void big(String t, String s, int rgb, ItemStack item, double value, boolean withRings) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("LuckShow.big", t, s, off());
		if (off()) return;
		if (!Fx.full()) {
			line(t, s, rgb, item, value, true, false);
			sound(SoundEvents.PLAYER_LEVELUP, 1.2f, 0.5f);
			return;
		}
		start(t, s, rgb, item, value, withRings, false, false);
	}

	/**
	 * The item you slay for dropped (1.57.16, the owner's wish): the full show - bold, rings, rainbow - whatever Moments is set to; the
	 * goal's own switch decides. Only Effects: Off keeps it away. Once in hundreds of bosses, so it may cost its three seconds.
	 */
	public static void goal(String t, String s, int rgb, ItemStack item) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("LuckShow.goal", t, s, Fx.none());
		if (Fx.none()) return;
		start(t, s, rgb, item, 0, true, true, true);
	}

	/**
	 * A pet at its top level: the pet's name big and bold in the colour of its rarity, with its head spinning in above it, and "is now level
	 * 100" under it in a rainbow that flows along the letters; the sparkles rain in every colour.
	 */
	public static void pet(String petName, int rarityRgb, ItemStack head, int level) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("LuckShow.pet", petName, "level " + level, off());
		if (off()) return;
		if (!Fx.full()) {
			line(petName, "is now level " + level, rarityRgb, head, 0, true, true);
			sound(SoundEvents.PLAYER_LEVELUP, 1.2f, 0.5f);
			return;
		}
		start(petName, "is now level " + level, rarityRgb, head, 0, true, true, true);
	}

	/** A SkyBlock level up: the new level in the colour of its bracket; a new bracket (every 40 levels) says so. */
	public static void skyblockLevel(int level) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("LuckShow.skyblockLevel", "LEVEL " + level, null, off());
		int c = levelColor(level);
		boolean newColor = level % 40 == 0;
		if (off()) return;
		if (!Fx.full()) {
			line("LEVEL " + level, newColor ? "SkyBlock Level - new level colour!" : "SkyBlock Level up", c, new ItemStack(net.minecraft.world.item.Items.NETHER_STAR), 0, true, newColor);
			sound(SoundEvents.PLAYER_LEVELUP, 1.2f, 0.5f);
			return;
		}
		start("LEVEL " + level, newColor ? "SkyBlock Level - new level colour!" : "SkyBlock Level up", c, new ItemStack(net.minecraft.world.item.Items.NETHER_STAR), 0, true, true,
				newColor);
	}

	/** The colour SkyBlock writes a level in (a new one every 40 levels). */
	public static int levelColor(int level) {
		int[] c = {0xAAAAAA, 0xFFFFFF, 0xFFFF55, 0x55FF55, 0x00AA00, 0x55FFFF, 0x00AAAA, 0x5555FF, 0xFF55FF, 0xAA00AA, 0xFFAA00, 0xFF5555, 0xAA0000};
		return c[Math.max(0, Math.min(c.length - 1, level / 40))];
	}

	/** The colour of the rainbow at a point of it (0..1, wraps). */
	public static int rainbow(float hue) {
		float h = hue - (float) Math.floor(hue);
		return net.minecraft.util.Mth.hsvToRgb(h, 0.78f, 1f) & 0xFFFFFF;
	}

	/** Where the rainbow stands now (0..1): once round in 1.6 seconds. Taken from the clock modulo, so it keeps its precision. */
	private static float flow(long now) {
		return (now % 1600L) / 1600f;
	}

	/** A short big show (under two seconds) with rings, for a moment that wants you to act (a mineshaft portal). */
	public static void quick(String t, String s, int rgb) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("LuckShow.quick", t, s, off());
		if (off()) return;
		if (!Fx.full()) {
			line(t, s, rgb, null, 0, false, false);
			sound(SoundEvents.PLAYER_LEVELUP, 1.4f, 0.45f);
			return;
		}
		start(t, s, rgb, null, 0, true, false, false, true);
	}

	private static void brief() {
		life = 1700;
		// fewer sparkles, and they fall faster
		long now = System.currentTimeMillis();
		int kept = 0;
		for (java.util.Iterator<Star> it = STARS.iterator(); it.hasNext();) {
			Star b = it.next();
			if (b.born < at - 1) continue; // an older show's
			if (kept++ >= 40) {
				it.remove();
				continue;
			}
			b.born = now + RND.nextInt(350);
			b.life = 900 + RND.nextInt(400);
			b.vy *= 1.6f;
		}
	}

	private static long life = 2300;

	/** SkyGlass 7: a show asks for its turn like every title (core/Turn); {@code large}: once in hundreds, so it waits as long as it has to. */
	private static void ask(Turn.Rank rank, String t, String s, int rgb, ItemStack item, long ms, boolean large, Runnable begin, Runnable end) {
		Turn.Call c = new Turn.Call(t, s, rgb, rank, ms, begin, end);
		c.icon = item;
		c.patient = large;
		Titles.TURN.ask(c, System.currentTimeMillis());
	}

	private static void start(String t, String s, int rgb, ItemStack item, double value, boolean withRings, boolean isBold, boolean isRainbow) {
		start(t, s, rgb, item, value, withRings, isBold, isRainbow, false);
	}

	private static void start(String t, String s, int rgb, ItemStack item, double value, boolean withRings, boolean isBold, boolean isRainbow, boolean brief) {
		ask(Turn.Rank.NEWS, t, s, rgb, item, brief ? 1700 : isRainbow ? 3200 : 2300, true, () -> {
			begin(t, s, rgb, item, value, withRings, isBold, isRainbow);
			if (brief) brief();
		}, () -> title = null);
	}

	private static void begin(String t, String s, int rgb, ItemStack item, double value, boolean withRings, boolean isBold, boolean isRainbow) {
		life = isRainbow ? 3200 : 2300; // shorter: the moment, not a film
		bold = isBold;
		rainbow = isRainbow;
		title = t;
		sub = s == null ? "" : s;
		color = rgb & 0xFFFFFF;
		at = System.currentTimeMillis();
		icon = item;
		coins = value;
		rings = withRings;
		Minecraft mc = Minecraft.getInstance();
		int w = mc.getWindow().getGuiScaledWidth();
		for (int i = 0; i < 45; i++) {
			Star b = new Star();
			b.x = RND.nextFloat() * w;
			b.y = -10 - RND.nextFloat() * 120;
			b.vx = (RND.nextFloat() - 0.5f) * 0.4f;
			b.vy = 1.0f + RND.nextFloat() * 1.8f;
			b.size = 5 + RND.nextFloat() * 8;
			b.color = RND.nextInt(3) == 0 ? 0xFFFFFF : isRainbow ? rainbow(RND.nextFloat()) : color;
			b.born = at + RND.nextInt(500);
			b.life = 1100 + RND.nextInt(600);
			STARS.add(b);
		}
		sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 0.9f);
		sound(SoundEvents.PLAYER_LEVELUP, 1.2f, 0.6f);
	}

	/** A stamp that slams in above the crosshair. */
	public static void stamp(String text, String s, int rgb, ItemStack item) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("LuckShow.stamp", text, s, off());
		if (off()) return;
		if (!Fx.full()) {
			line(text, s, rgb, item, 0, false, false);
			sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 0.6f);
			return;
		}
		ask(Turn.Rank.NEWS, text, s, rgb, item, 1300, false, () -> {
			stamp = text;
			stampSub = s == null ? "" : s;
			stampColor = rgb & 0xFFFFFF;
			stampAt = System.currentTimeMillis();
			stampIcon = item;
			sound(SoundEvents.ANVIL_LAND, 1.6f, 0.35f);
			sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 0.8f);
		}, () -> stamp = null);
	}

	private static String flash, flashSub;
	private static int flashColor;
	private static long flashAt;

	/**
	 * A short bold line above the crosshair, no card: it pops in a little larger, stands for a second and fades. For what happens (a boss
	 * there, a boss slain, a miniboss) rather than for luck.
	 */
	public static void flash(String text, String s, int rgb) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("LuckShow.flash", text, s, off());
		if (off()) return;
		alert(Turn.Rank.EVENT, text, s, rgb);
	}

	/**
	 * The same short bold line for something you have to act on (a boss is there, a cap is reached): not a moment - it shows whatever
	 * Moments is set to; the feature's own switch decides.
	 */
	public static void alert(String text, String s, int rgb) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("LuckShow.alert", text, s, Fx.none());
		alert(Turn.Rank.ACT, text, s, rgb);
	}

	private static void alert(Turn.Rank rank, String text, String s, int rgb) {
		if (Fx.none()) {
			// 28.12.2026: with the effects off - also when only the FPS brake took them away - a mineshaft or a mini-boss said nothing at all
			if (rank == Turn.Rank.ACT) Titles.act(text, s, rgb);
			return;
		}
		ask(rank, text, s, rgb, null, FLASH_MS, false, () -> {
			flash = text;
			flashSub = s == null ? "" : s;
			flashColor = rgb & 0xFFFFFF;
			flashAt = System.currentTimeMillis();
		}, () -> flash = null);
	}

	/** A small line that floats up from the crosshair (several stack). */
	public static void pop(String text, int rgb, ItemStack item) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("LuckShow.pop", text, null, off());
		if (off()) return;
		POPS.add(new Pop(text, rgb & 0xFFFFFF, item, System.currentTimeMillis()));
		if (POPS.size() > (Fx.full() ? 6 : 3)) POPS.remove(0);
		if (Fx.full()) sound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.4f, 0.5f);
	}

	/**
	 * The same small line as the answer to something you did yourself (a key, a button, a command: "Copied", "Fullbright on"): not a
	 * moment - it always shows, without a sound.
	 */
	public static void say(String text, int rgb) {
		say(text, rgb, null);
	}

	public static void say(String text, int rgb, ItemStack item) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("LuckShow.say", text, null, false);
		POPS.add(new Pop(text, rgb & 0xFFFFFF, item, System.currentTimeMillis()));
		if (POPS.size() > 3) POPS.remove(0);
	}

	// ------------------------------------------------------------------------------- the minimal line --

	/** One moment as a line: a bold title with its picture, a line under it. Big ones are larger and are let stand a second before a newer one. */
	private record Line(String title, String sub, int color, ItemStack icon, double coins, boolean big, boolean rainbow) {
		long life() {
			return big ? 2000 : 1500;
		}
	}

	private static Line cur;
	private static long curAt;
	private static final long FLASH_MS = 1150;

	/** The plain way to show a moment (what every show becomes with "Effects: Minimal"). */
	public static void line(String t, String s, int rgb, ItemStack item, double value, boolean isBig, boolean isRainbow) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("LuckShow.line", t, s, off());
		if (off()) return;
		Line l = new Line(t, s == null ? "" : s, rgb & 0xFFFFFF, item, value, isBig, isRainbow);
		ask(Turn.Rank.NEWS, t, s, rgb, item, l.life(), false, () -> {
			cur = l;
			curAt = System.currentTimeMillis();
		}, () -> cur = null);
	}

	private static void renderLine(GuiGraphicsExtractor g, Font font, long now, int w, int h) {
		if (cur == null) return;
		long el = now - curAt;
		if (el >= cur.life()) {
			cur = null;
			return;
		}
		long life = cur.life();
		float a = el < 120 ? el / 120f : el > life - 300 ? (life - el) / 300f : 1f;
		// light motion: it pops in a little and slides up into place
		float pop = el < 180 ? 0.8f + 0.2f * backOut(el / 180f) : 1f;
		float slide = el < 240 ? 8f * (1 - (float) Math.pow(1 - el / 240f, 3)) - 8f : 0f;
		float sc = (cur.big() ? 2.0f : 1.5f) * pop;
		net.minecraft.network.chat.Component t = net.minecraft.network.chat.Component.literal(cur.title()).withStyle(net.minecraft.ChatFormatting.BOLD);
		float tw = font.width(t) * sc;
		float icon = cur.icon() != null ? 16 * sc * 0.72f : 0;
		float gap = icon > 0 ? 4 : 0;
		float x0 = w / 2f - (icon + gap + tw) / 2f;
		float y = h * 0.30f - slide;
		if (cur.icon() != null && a > 0.35f) {
			g.pose().pushMatrix();
			g.pose().translate(x0, y - icon / 2f);
			g.pose().scale(sc * 0.72f, sc * 0.72f);
			g.item(cur.icon(), 0, 0);
			g.pose().popMatrix();
		}
		g.pose().pushMatrix();
		g.pose().translate(x0 + icon + gap, y - 4 * sc);
		g.pose().scale(sc, sc);
		g.text(font, t, 0, 0, Glass.mulAlpha(0xFF000000 | cur.color(), a), true);
		g.pose().popMatrix();
		float sy = y + 5 * sc + 7;
		String sub = cur.sub();
		String coinsText = cur.coins() >= 1 ? "+" + dev.skyglass.data.Prices.fmt(cur.coins()) + " coins" : "";
		if (cur.rainbow() && !sub.isEmpty()) { // the rainbow flows along the letters (a colour change, nothing more)
			float rs = 1.25f;
			float base = flow(now);
			net.minecraft.network.chat.Component whole = net.minecraft.network.chat.Component.literal(sub).withStyle(net.minecraft.ChatFormatting.BOLD);
			float sx = w / 2f - font.width(whole) * rs / 2f;
			int n = Math.max(1, sub.length());
			net.minecraft.network.chat.MutableComponent all = net.minecraft.network.chat.Component.empty();
			for (int i = 0; i < sub.length(); i++) {
				int c = rainbow(base - i / (float) n * 0.85f);
				all.append(net.minecraft.network.chat.Component.literal(String.valueOf(sub.charAt(i))).withStyle(st -> st.withBold(true).withColor(c)));
			}
			g.pose().pushMatrix();
			g.pose().translate(sx, sy - 4 * rs);
			g.pose().scale(rs, rs);
			g.text(font, all, 0, 0, Glass.mulAlpha(0xFFFFFFFF, a), true); // one text, a colour per letter
			g.pose().popMatrix();
			return;
		}
		int sw = font.width(sub), gapW = sub.isEmpty() || coinsText.isEmpty() ? 0 : 8, cw = font.width(coinsText);
		float sx = w / 2f - (sw + gapW + cw) / 2f;
		if (!sub.isEmpty()) g.text(font, sub, Math.round(sx), Math.round(sy - 4), Glass.mulAlpha(0xFFE8EEF6, a), true);
		if (!coinsText.isEmpty()) g.text(font, coinsText, Math.round(sx + sw + gapW), Math.round(sy - 4), Glass.mulAlpha(0xFFFFC93A, a), true);
	}

	/**
	 * A drop by how rare it is: "RARE" pops, "VERY RARE" stamps, "CRAZY RARE", "INSANE" and the RNGesus drops get the big show.
	 * {@code value} is what it is worth (0: unknown).
	 */
	public static void drop(String kind, String item, ItemStack picture, double value) {
		String k = kind.toUpperCase(java.util.Locale.ROOT);
		String v = value >= 1 ? "  " + dev.skyglass.data.Prices.fmt(value) : "";
		if (k.contains("RNGESUS") || k.contains("INSANE") || k.contains("CRAZY")) {
			int c = k.contains("RNGESUS") ? 0xFF55FF : k.contains("INSANE") ? 0xFF4D4D : 0xFF7AD9;
			big(k.replace(" DROP", "") + " DROP", item, c, picture, value, true);
		} else if (k.contains("VERY")) {
			stamp("VERY RARE", item + v, 0xC060FF, picture);
		} else {
			pop("+ " + item + v, k.contains("PET") ? 0xFF7AD9 : 0x6CB8FF, picture);
		}
	}

	private static void sound(net.minecraft.sounds.SoundEvent s, float pitch, float vol) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && GlassConfig.get().luckSounds) dev.skyglass.sound.Tones.play(s, vol, pitch);
	}

	private static float backOut(float t) {
		float c1 = 1.70158f, c3 = c1 + 1;
		return 1 + c3 * (float) Math.pow(t - 1, 3) + c1 * (float) Math.pow(t - 1, 2);
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		Font font = mc.font;
		long now = System.currentTimeMillis();
		int w = g.guiWidth(), h = g.guiHeight();
		renderBig(g, font, now, w, h);
		renderLine(g, font, now, w, h);
		renderStamp(g, font, now, w / 2f, h / 2f);
		renderFlash(g, font, now, w / 2f, h / 2f);
		renderPops(g, font, now, w / 2f, h / 2f);
		for (int i = STARS.size() - 1; i >= 0; i--) {
			Star b = STARS.get(i);
			if (now < b.born) continue;
			float age = (now - b.born) / (float) b.life;
			if (age >= 1f) {
				STARS.remove(i);
				continue;
			}
			float steps = (now - b.born) / 16f;
			float a = (float) Math.sin(Math.min(1f, age) * Math.PI);
			Fx.sprite(g, Fx.STAR, b.x + b.vx * steps, b.y + b.vy * steps, b.size * (0.6f + 0.4f * a), b.color, a);
		}
	}

	private static void renderBig(GuiGraphicsExtractor g, Font font, long now, int w, int h) {
		if (title == null) return;
		long el = now - at;
		if (el > life) {
			title = null;
			return;
		}
		float fade = el > life - 450 ? (life - el) / 450f : 1f;
		float cx = w / 2f, cy = h * 0.34f;
		int rays = 10;
		float spinA = el / 1000f * 18f;
		float rayLen = Math.min(w, h) * 0.55f * Math.min(1f, el / 350f);
		for (int i = 0; i < rays; i++) {
			g.pose().pushMatrix();
			g.pose().translate(cx, cy);
			g.pose().rotate((float) Math.toRadians(spinA + i * 360f / rays));
			int a = (int) (0x26 * fade);
			g.fillGradient(-3, 0, 3, Math.round(rayLen), (a << 24) | color, color);
			g.pose().popMatrix();
		}
		Fx.sprite(g, Fx.GLOW, cx, cy, 220, color, 0.45f * fade);
		if (rings) { // two rings turning around the picture above the title - never across the text
			float ry = icon != null ? cy - 40 : cy - 34;
			float r1 = (icon != null ? 27 : 16) + 2 * (float) Math.sin(el / 200.0);
			Fx.arc(g, cx, ry, r1, 2.6f, el / 4f, 250, Glass.mulAlpha(0xFF000000 | color, fade));
			Fx.arc(g, cx, ry, r1 - 6, 1.8f, -el / 3f, 200, Glass.mulAlpha(0xFFFFFFFF, fade * 0.8f));
		}
		float q = el / 600f;
		if (q < 1) Fx.sprite(g, Fx.RING, cx, cy, 30 + q * Math.max(w, h) * 1.3f, color, 0.8f * (1 - q));
		// the item spins in above the title
		if (icon != null) {
			float t = Math.min(1f, el / 500f);
			float s = 2.6f * Math.max(0f, backOut(t));
			Fx.sprite(g, Fx.GLOW, cx, cy - 40, 70, color, 0.6f * fade);
			g.pose().pushMatrix();
			g.pose().translate(cx, cy - 40 + (float) Math.sin(el / 260.0) * 2f);
			g.pose().rotate((float) Math.toRadians((1 - t) * 360));
			g.pose().scale(s, s);
			g.item(icon, -8, -8);
			g.pose().popMatrix();
		}
		float scale = bold ? 3.0f : 3.2f;
		float total = width(font, title) * scale;
		float x0 = cx - total / 2f, acc = 0;
		for (int i = 0; i < title.length(); i++) {
			String ch = String.valueOf(title.charAt(i));
			float cw = width(font, ch) * scale;
			float t = (el - i * 26) / 180f;
			if (t > 0) {
				float s = t >= 1 ? 1f : Math.max(0f, backOut(Math.min(1f, t)));
				g.pose().pushMatrix();
				g.pose().translate(x0 + acc + cw / 2f, cy);
				g.pose().scale(scale * s, scale * s);
				int c = Glass.lerp(0xFFFFFF, color, Math.min(1f, Math.max(0f, t - 0.2f)));
				int argb = Glass.mulAlpha(0xFF000000 | c, Math.min(1f, t * 2f) * fade);
				if (bold) {
					net.minecraft.network.chat.Component bc = net.minecraft.network.chat.Component.literal(ch).withStyle(net.minecraft.ChatFormatting.BOLD);
					g.text(font, bc, -width(font, ch) / 2, -4, argb, true);
				} else {
					g.text(font, ch, -font.width(ch) / 2, -4, argb, true);
				}
				g.pose().popMatrix();
			}
			acc += cw;
		}
		float st = (el - title.length() * 26 - 80) / 240f;
		if (st > 0 && rainbow) {
			// the subtitle as a rainbow that flows along the letters, each letter riding a gentle wave
			// bold and big, the whole rainbow along the text, flowing; each letter rides a gentle wave
			float sc = 2.0f;
			net.minecraft.network.chat.Component whole = net.minecraft.network.chat.Component.literal(sub).withStyle(net.minecraft.ChatFormatting.BOLD);
			float sw = font.width(whole) * sc, sx = cx - sw / 2f, sacc = 0;
			float in = Math.min(1f, st);
			float base = flow(now);
			int n = Math.max(1, sub.length());
			Fx.sprite(g, Fx.GLOW, cx, cy + 30, Math.max(120, sw * 1.2f), rainbow(base), 0.22f * in * fade);
			for (int i = 0; i < sub.length(); i++) {
				net.minecraft.network.chat.Component ch = net.minecraft.network.chat.Component.literal(String.valueOf(sub.charAt(i))).withStyle(net.minecraft.ChatFormatting.BOLD);
				float cw = font.width(ch) * sc;
				float hue = base - i / (float) n;
				float wave = (float) Math.sin(now / 170.0 - i * 0.55) * 1.8f;
				g.pose().pushMatrix();
				g.pose().translate(sx + sacc, cy + 30 + wave + (1 - in) * 8);
				g.pose().scale(sc, sc);
				g.text(font, ch, 0, -4, Glass.mulAlpha(0xFF000000 | rainbow(hue), in * fade), true);
				g.pose().popMatrix();
				sacc += cw;
			}
		} else if (st > 0) {
			Fx.textCentered(g, font, sub, cx, cy + 22, 1.1f, Glass.mulAlpha(0xFFFFFFFF, Math.min(1f, st) * fade));
			if (coins >= 1) {
				float k = Math.min(1f, Math.max(0f, (el - 450) / 900f));
				double shown = coins * (1 - Math.pow(1 - k, 3));
				Fx.textCentered(g, font, "+" + dev.skyglass.data.Prices.fmt(shown) + " coins", cx, cy + 36, 1.3f, Glass.mulAlpha(0xFFFFC93A, Math.min(1f, st) * fade));
			}
		}
	}

	private static void renderFlash(GuiGraphicsExtractor g, Font font, long now, float cx, float cy) {
		if (flash == null) return;
		long el = now - flashAt;
		boolean full = Fx.full();
		long life = full ? FLASH_MS : 1000;
		if (el > life) {
			flash = null;
			return;
		}
		float in = Math.min(1f, el / 110f);
		float a = el > life - 300 ? (life - el) / 300f : Math.min(1f, el / 60f);
		float sc = (full ? 2.0f : 1.6f) + 0.4f * (1 - backOut(in)) * (in < 1 ? 1 : 0); // it lands with a small pop
		float y = cy - 50;
		if (full) Fx.sprite(g, Fx.GLOW, cx, y, 150, flashColor, 0.22f * a);
		net.minecraft.network.chat.Component t = net.minecraft.network.chat.Component.literal(flash).withStyle(net.minecraft.ChatFormatting.BOLD);
		g.pose().pushMatrix();
		g.pose().translate(cx, y);
		g.pose().scale(sc, sc);
		g.text(font, t, -font.width(t) / 2, -4, Glass.mulAlpha(0xFF000000 | flashColor, a), true);
		g.pose().popMatrix();
		if (!flashSub.isEmpty()) Fx.textCentered(g, font, flashSub, cx, y + 15, 1f, Glass.mulAlpha(0xFFFFFFFF, a * 0.9f));
	}

	private static int width(Font font, String s) {
		return bold ? font.width(net.minecraft.network.chat.Component.literal(s).withStyle(net.minecraft.ChatFormatting.BOLD)) : font.width(s);
	}

	private static void renderStamp(GuiGraphicsExtractor g, Font font, long now, float cx, float cy) {
		if (stamp == null) return;
		long el = now - stampAt;
		if (el > 1300) {
			stamp = null;
			return;
		}
		float t = Math.min(1f, el / 180f);
		float s = 2.6f - 1.0f * backOut(t);
		float a = el > 1000 ? (1300 - el) / 300f : 1f;
		float y = cy - 52;
		if (el < 450) Fx.sprite(g, Fx.RING, cx, y, 30 + el / 450f * 120, stampColor, 0.6f * (1 - el / 450f));
		Fx.sprite(g, Fx.GLOW, cx, y, 140, stampColor, 0.45f * a);
		g.pose().pushMatrix();
		g.pose().translate(cx, y);
		g.pose().rotate((float) Math.toRadians(-6));
		g.pose().scale(s * 1.4f, s * 1.4f);
		int sw = font.width(stamp), iw = stampIcon != null ? 12 : 0;
		if (stampIcon != null) {
			g.pose().pushMatrix();
			g.pose().translate(-sw / 2f - iw / 2f - 1, -5);
			g.pose().scale(0.62f, 0.62f);
			g.item(stampIcon, 0, 0);
			g.pose().popMatrix();
		}
		g.text(font, stamp, -sw / 2 + iw / 2, -4, Glass.mulAlpha(0xFF000000 | stampColor, a), true);
		g.pose().popMatrix();
		Fx.textCentered(g, font, stampSub, cx, y + 22, 1f, Glass.mulAlpha(0xFFFFFFFF, a));
	}

	private static void renderPops(GuiGraphicsExtractor g, Font font, long now, float cx, float cy) {
		for (int i = POPS.size() - 1; i >= 0; i--) {
			Pop p = POPS.get(i);
			boolean full = Fx.full();
			float age = (now - p.start()) / (full ? 1600f : 1300f);
			if (age >= 1f) {
				POPS.remove(i);
				continue;
			}
			int slot = POPS.size() - 1 - i; // newest lowest
			float e = 1 - (float) Math.pow(1 - Math.min(1f, age * 2f), 3);
			float y = cy + 30 + slot * 13 - 12 * e;
			float a = age > 0.75f ? (1 - age) / 0.25f : Math.min(1f, age * 6f);
			float sc = age < 0.08f ? backOut(age / 0.08f) : 1f;
			int tw = font.width(p.text()) + (p.icon() != null ? 12 : 0);
			g.pose().pushMatrix();
			g.pose().translate(cx - tw / 2f, y);
			g.pose().scale(sc, sc);
			int tx = 0;
			if (p.icon() != null) {
				g.pose().pushMatrix();
				g.pose().translate(-1, -6);
				g.pose().scale(0.75f, 0.75f);
				g.item(p.icon(), 0, 0);
				g.pose().popMatrix();
				tx = 12;
			}
			g.text(font, p.text(), tx, -4, Glass.mulAlpha(0xFF000000 | p.color(), a), true);
			g.pose().popMatrix();
		}
	}
}
