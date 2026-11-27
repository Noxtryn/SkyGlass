package dev.skyglass.gui;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/**
 * The status bars above the hotbar, in three layers: the hotbar at the bottom, the experience bar on top of it (same width), and above
 * that health (left half) and mana (right half) with a small gap in the middle. All are glass tracks with a light fill that really
 * shows the progress, and a small outlined number on top. Vanilla's hearts / armour / food and its experience bar are hidden while this is on.
 * Health and mana come from SkyBlock's action bar ("1,500/1,500❤  120/500✎ Mana"); without it health falls back to vanilla's value.
 */
public final class HudBars {
	private HudBars() {
	}

	/** "+3.5 Mining (37.58%)" or "+6.0 Combat (1,234.5/5,000)": the skill XP line that SkyBlock puts into the middle of the action bar. */
	private static final Pattern SKILL = Pattern.compile("\\+\\s*([\\d,]+(?:\\.\\d+)?)\\s+([A-Za-z][A-Za-z' ]*?)\\s*\\(([^)]*)\\)");
	/** A number, or current / maximum. */
	private static final Pattern NUM = Pattern.compile("(\\d[\\d,]*(?:\\.\\d+)?)(?:\\s*/\\s*(\\d[\\d,]*(?:\\.\\d+)?))?");

	private static long hp = -1;
	private static long hpMax = -1;
	private static long hpAt;
	private static long mana = -1;
	private static long manaMax = -1;
	private static long manaAt;
	private static long def = -1;
	private static long defAt;
	private static long vit = -1;
	private static long vitMax = -1;
	private static long vitAt;
	private static String skillName = "";
	private static String skillGain = "";
	private static float skillFrac;
	private static long skillAt;
	private static long skillStart;
	private static long skillFrameAt;
	private static float skillGlide = -1f;
	/** The skill bar stays this long after the last XP gain. */
	private static final long SKILL_SHOW_MS = 5000;

	/** Shown fractions (they glide towards the real ones): health, mana, experience, defense, vitality. */
	private static final float[] shown = {-1f, -1f, -1f, -1f, -1f};
	private static long lastFrame;

	private static final int HP_K = 1;
	private static final int DEF_K = 2;
	private static final int MANA_K = 3;
	private static final int VIT_K = 4;

	private static double dbl(String s) {
		return Double.parseDouble(s.replace(",", ""));
	}

	/** The action bar as the server sent it: the plain text plus the colour of every character, so the parts can be told apart without knowing their symbols. */
	public static void onActionBar(Component message) {
		try {
			StringBuilder sb = new StringBuilder();
			List<Integer> cols = new ArrayList<>();
			message.visit((style, text) -> {
				int base = style.getColor() == null ? -1 : style.getColor().getValue();
				int rgb = base;
				for (int k = 0; k < text.length(); k++) {
					char ch = text.charAt(k);
					if (ch == '\u00A7' && k + 1 < text.length()) { // a legacy colour code inside the text: it sets the colour and is never part of a number
						char code = Character.toLowerCase(text.charAt(++k));
						int lc = legacyColor(code);
						if (lc >= 0) rgb = lc;
						else if (code == 'r') rgb = base;
						continue;
					}
					sb.append(ch);
					cols.add(rgb);
				}
				return Optional.empty();
			}, Style.EMPTY);
			int[] c = new int[cols.size()];
			for (int k = 0; k < c.length; k++) c[k] = cols.get(k);
			parse(sb.toString(), c);
		} catch (RuntimeException ignored) {
			// a strange line must never break the HUD
		}
	}

	private static int legacyColor(char code) {
		int i = "0123456789abcdef".indexOf(code);
		if (i < 0) return -1;
		int[] c = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};
		return c[i];
	}

	/** Without colours (tests): the parts are told apart by their words, symbols and order. */
	public static void onActionBar(String plain) {
		try {
			parse(plain.replaceAll("\u00A7.", ""), null);
		} catch (RuntimeException ignored) {
			// a strange line must never break the HUD
		}
	}

	/** The text that follows a number: up to the next number or the next gap of two spaces (its symbol or label, e.g. "❤" or "✎ Mana"). */
	private static String tail(String t, int from) {
		StringBuilder sb = new StringBuilder();
		for (int k = from; k < t.length() && sb.length() < 16; k++) {
			char ch = t.charAt(k);
			if (Character.isDigit(ch) || ch == '+') break;
			if (ch == ' ' && k + 1 < t.length() && t.charAt(k + 1) == ' ') break;
			sb.append(ch);
		}
		return sb.toString().toLowerCase(Locale.ROOT);
	}

	/** What a number is: by its label or symbol where there is one, else by its colour (aqua mana, green defense, red health / vitality). 0 = unknown, -1 = red (health or vitality by order), -2 = no information. */
	private static int kindOf(String around, int rgb, boolean pair) {
		if (around.contains("overflow") || around.contains("\u02AC") || around.contains("\u0291")) return 0; // overflow mana (a single aqua number) is not the mana
		if (around.contains("mana") || around.contains("✎")) return MANA_K;
		if (around.contains("defense") || around.contains("❈")) return DEF_K;
		if (around.contains("vitality")) return VIT_K;
		if (around.contains("health") || around.contains("hp") || around.contains("❤") || around.contains("♥") || around.contains("♡")) return HP_K;
		if (rgb < 0) return -2;
		int r = (rgb >> 16) & 255;
		int g = (rgb >> 8) & 255;
		int b = rgb & 255;
		if (g >= 0xB0 && b >= 0xB0 && r <= 0xA0) return pair ? MANA_K : 0; // the mana is always "current/max"; a lone aqua number is something else
		if (g >= 0xB0 && r <= 0xA0 && b <= 0xA0) return pair ? 0 : DEF_K; // a green current/max (drill fuel, ...) is not the defense
		if (r >= 0xB0 && b <= 0xA0) return pair ? -1 : 0;
		return 0;
	}

	/** Reads health, mana, defense, vitality and the skill XP line out of an action bar line; whatever is not in it keeps its last value. */
	private static void parse(String plain, int[] cols) {
		long now = System.currentTimeMillis();
		StringBuilder work = new StringBuilder(plain);
		Matcher sk = SKILL.matcher(plain);
		if (sk.find()) {
			skillGain = sk.group(1);
			skillName = sk.group(2).strip();
			String prog = sk.group(3);
			Matcher pm = NUM.matcher(prog);
			float f = 0f;
			if (pm.find()) {
				if (prog.contains("%")) f = (float) (dbl(pm.group(1)) / 100.0);
				else if (pm.group(2) != null && dbl(pm.group(2)) > 0) f = (float) (dbl(pm.group(1)) / dbl(pm.group(2)));
			}
			skillFrac = Math.max(0f, Math.min(1f, f));
			if (now - skillAt > SKILL_SHOW_MS) { // a new streak: it fades in once, then stays while the xp keeps coming
				skillStart = now;
				skillGlide = -1f;
			}
			skillAt = now;
			for (int k = sk.start(); k < sk.end(); k++) work.setCharAt(k, ' '); // its "(12,345/50,000)" is not health
		}
		String t = work.toString();
		Matcher m = NUM.matcher(t);
		int pairs = 0;
		boolean hpTaken = false;
		while (m.find()) {
			boolean pair = m.group(2) != null;
			double a = dbl(m.group(1));
			double b = pair ? dbl(m.group(2)) : -1;
			String around = tail(t, m.end());
			if (m.start() > 0 && !Character.isWhitespace(t.charAt(m.start() - 1)) && !Character.isLetterOrDigit(t.charAt(m.start() - 1))) {
				around = t.substring(m.start() - 1, m.start()).toLowerCase(Locale.ROOT) + around; // a symbol in front: "❤ 1,500/1,500"
			}
			int rgb = cols != null && m.start() < cols.length ? cols[m.start()] : -1;
			int kind = kindOf(around, rgb, pair);
			if (kind == -1) kind = hpTaken ? VIT_K : HP_K;
			if (kind == -2) kind = !pair ? DEF_K : pairs == 0 ? HP_K : pairs == 1 ? MANA_K : VIT_K;
			if (pair) pairs++;
			switch (kind) {
				case HP_K -> {
					hp = Math.round(a);
					if (pair) hpMax = Math.round(b);
					hpAt = now;
					hpTaken = true;
				}
				case MANA_K -> {
					mana = Math.round(a);
					if (pair) manaMax = Math.round(b);
					manaAt = now;
				}
				case DEF_K -> {
					def = Math.round(a);
					defAt = now;
				}
				case VIT_K -> {
					vit = Math.round(a);
					vitMax = pair ? Math.round(b) : vitMax > 0 ? vitMax : Math.round(a);
					vitAt = now;
				}
				default -> {
				}
			}
		}
	}

	/** SkyBlock's own action bar is hidden while the glass bars are on (its numbers are on the bars; the skill XP line has its own bar). */
	public static boolean hidesActionBar() {
		return GlassConfig.get().hudHideActionBar && active();
	}

	/** Whether the glass bars replace vanilla's: on, and (by default) only while on a SkyBlock board. */
	public static boolean active() {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.hudBars) return false;
		if (!cfg.hudBarsOnlySkyblock) return true;
		BoardState st = BoardReader.state();
		return st != null && (st.skyblock || BoardReader.isDemo());
	}

	private static String fmt(long v) {
		return String.format(Locale.ROOT, "%,d", v);
	}

	/** Height of the inventory panel and the clear gap between it and what is below it. */
	public static final int INV_H = 62;
	public static final int INV_GAP = 22; // the skill XP bar shows in this gap

	/** Everything above the hotbar: the status bars (when on) and, clearly above them, the inventory panel. */
	public static void renderAll(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.gameMode == null || p.isSpectator()) return;
		GlassConfig cfg = GlassConfig.get();
		int top = g.guiHeight() - 22;
		boolean on = active();
		if (on) {
			boolean xp = mc.gameMode.hasExperience();
			int barsTop = (xp ? g.guiHeight() - 22 - 3 - 8 - 6 : g.guiHeight() - 22 - 3) - 10 - 6;
			dev.skyglass.hud.HudLayout.begin(g, "bars", g.guiWidth() / 2f - 91, barsTop, 182, g.guiHeight() - 25 - barsTop);
			try {
				top = Math.min(top, bars(g, mc, p));
			} finally {
				dev.skyglass.hud.HudLayout.end(g);
			}
		}
		if (on && cfg.hudSideBars) sideBars(g, mc, p);
		if (on && cfg.hudSkillBar) skillBar(g, mc, top);
		if (cfg.hudInventory && onSkyblock() && !(mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>)) inventory(g, mc, p, top - INV_GAP - INV_H);
	}

	/** The inventory panel belongs to SkyBlock, like the other cards. */
	private static boolean onSkyblock() {
		dev.skyglass.board.BoardState st = dev.skyglass.board.BoardReader.state();
		return st != null && st.skyblock;
	}

	/** True when the inventory panel is on: the selected item's name then sits above it. */
	public static boolean inventoryShown() {
		return GlassConfig.get().hudInventory;
	}

	/** The 27 slots of the main inventory (the hotbar is the bar below), as a glass panel laid out like the hotbar: same width, 20 px pitch. */
	private static void inventory(GuiGraphicsExtractor g, Minecraft mc, LocalPlayer p, int y) {
		int x = g.guiWidth() / 2 - 91;
		dev.skyglass.hud.HudLayout.begin(g, "inventory", x, y, 182, INV_H);
		try {
			slots(g, mc, p, x, y);
		} finally {
			dev.skyglass.hud.HudLayout.end(g);
		}
	}

	private static void slots(GuiGraphicsExtractor g, Minecraft mc, LocalPlayer p, int x, int y) {
		// the panel, the 27 wells and the rarity tiles as one element; the items after it
		Glass.begin();
		try {
			GlassKit.pane(g, x, y, 182, INV_H, Math.max(4, Math.min(GlassConfig.get().cornerRadius, 8)));
			for (int row = 0; row < 3; row++) {
				for (int col = 0; col < 9; col++) {
					int sx = x + 2 + col * 20;
					int sy = y + 2 + row * 20;
					GlassKit.tile(g, sx, sy, 18, 18, 3);
					net.minecraft.world.item.ItemStack s = p.getInventory().getItem(9 + row * 9 + col);
					if (!s.isEmpty()) dev.skyglass.data.Rarity.paint(g, s, sx, sy, 18, 18);
				}
			}
		} finally {
			Glass.end(g);
		}
		Font font = mc.font;
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				net.minecraft.world.item.ItemStack s = p.getInventory().getItem(9 + row * 9 + col);
				if (s.isEmpty()) continue;
				int sx = x + 2 + col * 20;
				int sy = y + 2 + row * 20;
				g.item(s, sx + 1, sy + 1);
				g.itemDecorations(font, s, sx + 1, sy + 1);
			}
		}
	}

	/** Draws the bars; returns the y of the top edge of the topmost one. */
	private static int bars(GuiGraphicsExtractor g, Minecraft mc, LocalPlayer p) {
		int topEdge = g.guiHeight() - 22;
		boolean hurt = mc.gameMode.canHurtPlayer();
		boolean xp = mc.gameMode.hasExperience();
		if (!hurt && !xp) return topEdge;
		GlassConfig cfg = GlassConfig.get();
		Font font = mc.font;
		long now = System.currentTimeMillis();
		float dt = lastFrame == 0 ? 0.016f : Math.min(0.1f, (now - lastFrame) / 1000f);
		lastFrame = now;

		final int w = 182;
		final int gap = 3;
		final int xpH = 8;
		final int barH = 10;
		int x0 = g.guiWidth() / 2 - 91;
		int xpY = g.guiHeight() - 22 - gap - xpH;
		// the numbers sit on the top edge of their bar (half above it), so the row above the XP bar gets a little more room
		int barsY = (xp ? xpY - 6 : g.guiHeight() - 22 - gap) - barH;
		topEdge = xp ? xpY : topEdge;

		if (xp) {
			float f = Math.max(0f, Math.min(1f, p.experienceProgress));
			float s = glide(2, f, dt);
			GlassKit.bar(g, x0, xpY, w, xpH, s, 0x7CE08A);
			if (cfg.hudBarText) outlined(g, font, Integer.toString(p.experienceLevel), x0 + w / 2, xpY, 0x7CE08A);
		}
		if (!hurt) return topEdge;
		topEdge = barsY;

		// health: from the action bar while it is fresh, else vanilla's own numbers
		String hpText;
		float hpFrac;
		boolean demo = BoardReader.isDemo();
		if (hp >= 0 && hpMax > 0 && now - hpAt < 20_000) {
			hpFrac = hp / (float) hpMax;
			hpText = fmt(hp);
		} else if (demo) {
			hpFrac = 0.62f + 0.38f * (float) Math.sin(now / 2600.0);
			hpText = fmt(Math.round(hpFrac * 1500));
		} else {
			float max = Math.max(1f, p.getMaxHealth());
			hpFrac = p.getHealth() / max;
			hpText = Integer.toString(Math.round(p.getHealth()));
		}
		String manaText = null;
		float manaFrac = 0f;
		if (mana >= 0 && manaMax > 0 && now - manaAt < 20_000) {
			manaFrac = mana / (float) manaMax;
			manaText = fmt(mana);
		} else if (demo) {
			manaFrac = 0.55f + 0.45f * (float) Math.sin(now / 1900.0 + 1.0);
			manaText = fmt(Math.round(manaFrac * 500));
		}
		hpFrac = Math.max(0f, Math.min(1f, hpFrac));
		manaFrac = Math.max(0f, Math.min(1f, manaFrac));

		int half = 4; // the middle margin
		int hw = manaText == null ? w : (w - half) / 2;
		float hs = glide(0, hpFrac, dt);
		GlassKit.bar(g, x0, barsY, hw, barH, hs, 0xFF6B6B);
		if (cfg.hudBarText) outlined(g, font, hpText, x0 + hw / 2, barsY, 0xFF6B6B);
		if (manaText != null) {
			int mw = w - hw - half;
			int mx = x0 + hw + half;
			float ms = glide(1, manaFrac, dt);
			GlassKit.bar(g, mx, barsY, mw, barH, ms, 0x6BC8FF);
			if (cfg.hudBarText) outlined(g, font, manaText, mx + mw / 2, barsY, 0x6BC8FF);
		}
		return topEdge;
	}

	/** Defense on the left and vitality on the right of the hotbar: small upright glass bars without numbers (defense as the damage it takes off, vitality as current / maximum). */
	private static void sideBars(GuiGraphicsExtractor g, Minecraft mc, LocalPlayer p) {
		long now = System.currentTimeMillis();
		float dt = lastFrame == 0 ? 0.016f : Math.min(0.1f, (now - lastFrame) / 1000f);
		boolean demo = BoardReader.isDemo();
		int x0 = g.guiWidth() / 2 - 91;
		int y = g.guiHeight() - 22;
		boolean off = !p.getOffhandItem().isEmpty();
		boolean leftHanded = p.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT;
		int leftX = x0 - 10 - (off && !leftHanded ? 29 : 0);
		int rightX = x0 + 182 + 5 + (off && leftHanded ? 29 : 0);
		float d = -1f;
		if (def >= 0 && now - defAt < 90_000) d = def / (def + 100f); // the damage reduction of that much defense
		else if (demo) d = 0.62f + 0.2f * (float) Math.sin(now / 3100.0);
		if (d >= 0f) GlassKit.vbar(g, leftX, y, 5, 22, glide(3, Math.max(0f, Math.min(1f, d)), dt), 0x7FE6C0);
		float v = -1f;
		if (vit >= 0 && now - vitAt < 90_000) v = vitMax > 0 ? vit / (float) vitMax : 1f;
		else if (demo) v = 0.7f + 0.3f * (float) Math.sin(now / 2300.0 + 2.0);
		if (v >= 0f) GlassKit.vbar(g, rightX, y, 5, 22, glide(4, Math.max(0f, Math.min(1f, v)), dt), 0xE0455F);
	}

	/** The skill XP gain: a slim glass bar in its own style, centred above health and mana (narrower than they are), fading in and out. */
	private static void skillBar(GuiGraphicsExtractor g, Minecraft mc, int top) {
		long now = System.currentTimeMillis();
		long age = now - skillAt;
		long since = now - skillStart;
		boolean demo = BoardReader.isDemo();
		String name = skillName;
		String gain = skillGain;
		float frac = skillFrac;
		if (skillAt == 0 || age > SKILL_SHOW_MS) {
			skillGlide = -1f;
			if (!demo) return;
			name = "Mining"; // demo boards show the bar all the time
			gain = "3.5";
			frac = 0.5f + 0.4f * (float) Math.sin(now / 2700.0);
			age = 0;
			since = 10_000;
		}
		// fade in once when the xp starts, stay solid while it keeps coming, fade out only after 5 s without xp
		float alpha = Math.max(0f, Math.min(1f, Math.min(since / 220f, (SKILL_SHOW_MS - age) / 450f)));
		if (alpha <= 0.01f) return;
		float dtS = Math.min(0.1f, (now - skillFrameAt) / 1000f);
		skillFrameAt = now;
		if (skillGlide < 0f) skillGlide = frac;
		else skillGlide += (frac - skillGlide) * Math.min(1f, dtS * 7f);
		frac = skillGlide;
		GlassConfig cfg = GlassConfig.get();
		Font font = mc.font;
		int rgb = skillColor(name);
		int w = 112;
		int h = 11;
		int x = g.guiWidth() / 2 - w / 2;
		int y = top - 7 - h;
		int r = h / 2;
		Glass.shadow(g, x, y, w, h, r, 2, Math.round(34 * alpha));
		Glass.round(g, x, y, w, h, r, Glass.mulAlpha(Glass.argb(0xD0, Glass.lerp(dev.skyglass.gui.Theme.tint(), rgb, 0.16f)), alpha), Glass.mulAlpha(Glass.argb(0xE0, Glass.lerp(dev.skyglass.gui.Theme.tint(), 0x000000, 0.35f)), alpha));
		int fw = Math.round((w - 2) * Math.max(0f, Math.min(1f, frac)));
		if (fw > 0) {
			fw = Math.max(fw, 5);
			Glass.round(g, x + 1, y + 1, fw, h - 2, r - 1, Glass.mulAlpha(Glass.argb(0xB8, Glass.lighten(rgb, 0.25f)), alpha), Glass.mulAlpha(Glass.argb(0xB8, rgb), alpha));
			Glass.round(g, x + 2, y + 2, Math.max(2, fw - 2), 3, 1, Glass.mulAlpha(0x55FFFFFF, alpha), Glass.mulAlpha(0x08FFFFFF, alpha));
		}
		Glass.outline(g, x, y, w, h, r, Glass.mulAlpha(Glass.argb(0xB0, Glass.lerp(0xFFFFFF, rgb, 0.5f)), alpha));
		float sc = 0.78f;
		String left = name + " +" + gain;
		String right = String.format(Locale.ROOT, "%.1f%%", frac * 100f);
		float ty = y + (h - 9 * sc) / 2f + 0.3f;
		int txt = Glass.mulAlpha(0xFFEEF2F8, alpha);
		Glass.textScaled(g, font, left, x + 7, ty, sc, txt);
		Glass.textScaled(g, font, right, x + w - 7 - font.width(right) * sc, ty, sc, txt);
	}

	private static int skillColor(String name) {
		return switch (name.toLowerCase(Locale.ROOT)) {
			case "combat" -> 0xFF7A7A;
			case "mining" -> 0xFFB347;
			case "farming" -> 0xA8E063;
			case "foraging" -> 0x4CC38A;
			case "fishing" -> 0x4FC3F7;
			case "enchanting" -> 0xC77DFF;
			case "alchemy" -> 0xFF7EB6;
			case "taming" -> 0xFFD54F;
			case "carpentry" -> 0xD7A86E;
			case "runecrafting" -> 0xB39DDB;
			case "social" -> 0x80DEEA;
			default -> 0x4DD0E1;
		};
	}

	/** Moves the shown value of a bar towards the real one (a full jump at the first frame). */
	private static float glide(int i, float target, float dt) {
		if (shown[i] < 0f) shown[i] = target;
		else shown[i] += (target - shown[i]) * Math.min(1f, dt * 9f);
		if (Math.abs(shown[i] - target) < 0.002f) shown[i] = target;
		return shown[i];
	}

	/**
	 * The number of a bar (just the current value): a small dark glass capsule on the top edge of the bar (half above it, half over it) with plain light-grey text and a
	 * thin rim in the bar's colour. A capsule reads on every background, unlike text with an outline.
	 */
	private static void outlined(GuiGraphicsExtractor g, Font font, String s, int cx, int cy, int rgb) {
		float sc = 0.85f;
		int h = 11;
		int w = Math.round(font.width(s) * sc) + 9;
		int x = cx - w / 2;
		int y = cy - h / 2;
		Glass.shadow(g, x, y, w, h, 4, 2, 0x38);
		Glass.round(g, x, y, w, h, 4, Glass.argb(0xD6, 0x1A2333), Glass.argb(0xE6, 0x0A0F18));
		Glass.outline(g, x, y, w, h, 4, Glass.argb(0xA0, rgb));
		Glass.textScaled(g, font, s, x + (w - font.width(s) * sc) / 2f, y + (h - 9 * sc) / 2f + 0.3f, sc, 0xFFDDE2EA);
	}
}
