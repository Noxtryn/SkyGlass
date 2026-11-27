package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Mining that feels lucky. Every pristine proc bursts into sparkles of its gemstone's colour at the crosshair with a "+2 Flawed Ruby" that
 * floats up, and a combo counter that climbs (with a chime that climbs too). The big moments get a show: a Glacite Mineshaft portal or a
 * Golden / Diamond Goblin brings light rays, the name popping in letter by letter and a rain of sparkles; a Suspicious Scrap, a key saved
 * by Resourceful, a Mayhem buff or a King Talisman slam in as a stamp. Mining events (2x Powder, Goblin Raid ...) slide in as a banner, a
 * finished commission rains confetti, a powder chest throws its loot out in a fan of icons, and a pickaxe ability that is ready again
 * flashes a ring around the crosshair. Golden and Diamond Goblins glow.
 */
public final class MiningFx {
	private MiningFx() {
	}

	private static final Pattern PRISTINE = Pattern.compile("^PRISTINE! You found \\S*\\s*Flawed (\\w+) Gemstone x(\\d+)!?$");
	private static final Pattern EVENT = Pattern.compile("^(2X POWDER|GOBLIN RAID|BETTER TOGETHER|GONE WITH THE WIND|MITHRIL GOURMAND|RAFFLE) (STARTED|ENDED)!$");
	private static final Pattern MAYHEM = Pattern.compile("^MAYHEM! (.+)$");
	private static final Pattern LOOT = Pattern.compile("^(?:\\S\\s)?(.+?)(?: x([\\d,]+))?$");
	private static final Random RND = new Random();

	private static final class Bit {
		float x, y, vx, vy, size, rot, spin, grav;
		int color;
		long born, life;
		Identifier tex; // null: a confetti piece
	}

	/** A floating text: it flies from (x, y) by (dx, dy); centred ones are the lines of a loot list. */
	private record Pop(String text, int color, long start, float x, float y, ItemStack icon, float dx, float dy, boolean centred) {
	}

	private static final List<Bit> BITS = new ArrayList<>();
	private static final List<Pop> POPS = new ArrayList<>();
	private static int combo, pristines;
	private static long comboAt, confettiAt;

	// the pristine combo: each proc pops up as the icon of its gem somewhere between the middle and the edge of the screen, then flies into
	// the card next to the hotbar, which counts the combo, the gems of each kind and what they are worth
	private static final long COMBO_MS = 8000, FLY_HOLD = 650, FLY_GO = 420;

	private record Fly(String gem, int n, int color, ItemStack icon, float x, float y, long start, int combo) {
	}

	private static final List<Fly> FLIES = new ArrayList<>();
	/** The gems of this combo by kind, in the order they came: how many arrived in the card. */
	private static final java.util.LinkedHashMap<String, int[]> GEMS = new java.util.LinkedHashMap<>();
	private static int comboGems, comboId;
	private static double comboCoins, lastAngle = Double.NaN;
	private static long bumpAt, cardSince, streakAt;
	private static int bumpColor;
	private static String bumpGem;
	private static final Fx.Smooth CARD_W = new Fx.Smooth();
	private static final Fx.Smooth COINS = new Fx.Smooth();
	// banner, ability ring
	private static String banner, bannerSub;
	private static int bannerColor;
	private static long bannerAt, ringAt;
	// powder chest loot
	private static long chestAt;
	private static final List<String[]> CHEST = new ArrayList<>();
	private static Int2IntOpenHashMap glow = new Int2IntOpenHashMap();
	private static int ticks;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(MiningFx::tick);
	}

	/** The mining effects are moments: archived with them (Notifications > Moments). */
	private static boolean on() {
		return GlassConfig.get().miningFx && dev.skyglass.gui.LuckShow.on();
	}

	static int gemColor(String gem) {
		int pack = GemColors.ofGem(gem); // the colour of its glass in the texture pack
		if (pack >= 0) return pack;
		return switch (gem.toLowerCase(Locale.ROOT)) {
			case "ruby" -> 0xFF4D5E;
			case "amethyst" -> 0xC060FF;
			case "jade" -> 0x55F07A;
			case "sapphire" -> 0x4FA8FF;
			case "amber" -> 0xFFA62E;
			case "topaz" -> 0xFFE45C;
			case "jasper" -> 0xFF5ACD;
			case "opal" -> 0xF2F7FF;
			case "aquamarine" -> 0x45E6E6;
			case "citrine" -> 0xE8C547;
			case "onyx" -> 0x9AA0AA;
			case "peridot" -> 0x9ED44A;
			default -> 0xFF7AD9;
		};
	}

	// --------------------------------------------------------------------------------------------- input --

	public static void onChat(String t) {
		// a mineshaft portal is something to act on, not a moment: it shows with the entrance outline's switch, archived or not
		if (GlassConfig.get().shaftPortal && t.equals("WOW! You found a Glacite Mineshaft portal!")) {
			dev.skyglass.gui.LuckShow.alert("MINESHAFT", "a Glacite Mineshaft portal!", 0x55E6FF);
			return;
		}
		if (!on()) return;
		GlassConfig cfg = GlassConfig.get();
		long now = System.currentTimeMillis();
		Matcher p = PRISTINE.matcher(t);
		if (p.matches()) {
			if (cfg.miningPristineFx) pristine(p.group(1), Integer.parseInt(p.group(2)));
			return;
		}
		if (cfg.miningLuckFx) {
			if (t.equals("A Golden Goblin has spawned!")) {
				luck("GOLDEN GOBLIN", "has spawned near you", 0xFFC93A, false);
				return;
			}
			if (t.equals("A Diamond Goblin has spawned!")) {
				luck("DIAMOND GOBLIN", "has spawned near you", 0x6FF2FF, false);
				return;
			}
			if (t.equals("EXCAVATOR! You found a Suspicious Scrap!")) stamp("SCRAP!", "Suspicious Scrap", 0x6F8CFF);
			else if (t.startsWith("LUCKY! Your Resourceful perk saved your key")) stamp("LUCKY!", "your key was saved", 0xFFC93A);
			else if (t.equals("You have received a King Talisman!")) stamp("KING TALISMAN", "the King likes you", 0xFFC93A);
			else {
				Matcher m = MAYHEM.matcher(t);
				if (m.matches()) stamp("MAYHEM!", m.group(1), 0xFF6A3C);
			}
		}
		Matcher e = EVENT.matcher(t);
		if (e.matches() && cfg.miningEventBanner) {
			int c = switch (e.group(1)) {
				case "2X POWDER" -> 0x55E6FF;
				case "GOBLIN RAID" -> 0xFF5555;
				case "BETTER TOGETHER" -> 0xFF7AD9;
				case "GONE WITH THE WIND" -> 0x5F8CFF;
				case "MITHRIL GOURMAND" -> 0x4FE3C1;
				default -> 0xFFC93A;
			};
			banner = e.group(1);
			bannerSub = e.group(2).equals("STARTED") ? "Mining event started" : "Mining event ended";
			bannerColor = c;
			bannerAt = now;
			ding(SoundEvents.NOTE_BLOCK_CHIME, e.group(2).equals("STARTED") ? 1.4f : 0.9f, 0.7f);
		}
		// a powder chest: its rewards follow the heading, one per line, until the closing bar
		if (t.contains("CHEST LOCKPICKED")) {
			chestAt = now;
			CHEST.clear();
			return;
		}
		if (chestAt > 0 && now - chestAt < 1500) {
			if (t.startsWith("▬") || t.isEmpty()) {
				if (!CHEST.isEmpty()) fireChest();
				chestAt = 0;
				return;
			}
			if (t.equals("REWARDS") || t.contains("LOCKPICKED")) return;
			Matcher l = LOOT.matcher(t);
			if (l.matches()) CHEST.add(new String[] {l.group(1).strip(), l.group(2) == null ? "1" : l.group(2)});
		}
	}

	/** From the READY title: a pickaxe ability can be used again. */
	public static void abilityReady() {
		if (on() && GlassConfig.get().miningAbilityRing && Fx.full()) ringAt = System.currentTimeMillis();
	}

	/** From the DONE title: a commission is complete. */
	public static void commissionDone() {
		if (!on() || !GlassConfig.get().miningConfetti || !Fx.full()) return;
		long now = System.currentTimeMillis();
		if (now - confettiAt < 90_000) return; // at most once in a minute and a half: several commissions often finish close together
		confettiAt = now;
		Minecraft mc = Minecraft.getInstance();
		int w = mc.getWindow().getGuiScaledWidth();
		int[] cols = {0xFF7AD9, 0x6BE68A, 0xFFC93A, 0x55E6FF, 0xC060FF, 0xFFFFFF};
		for (int i = 0; i < 28; i++) {
			Bit b = new Bit();
			b.x = RND.nextFloat() * w;
			b.y = -10 - RND.nextFloat() * 60;
			b.vx = (RND.nextFloat() - 0.5f) * 1.2f;
			b.vy = 1.2f + RND.nextFloat() * 1.6f;
			b.size = 3 + RND.nextFloat() * 3;
			b.rot = RND.nextFloat() * 360;
			b.spin = (RND.nextFloat() - 0.5f) * 12;
			b.color = cols[RND.nextInt(cols.length)];
			b.born = now + RND.nextInt(300);
			b.life = 1500 + RND.nextInt(600);
			b.tex = null;
			BITS.add(b);
		}
		ding(SoundEvents.PLAYER_LEVELUP, 1.3f, 0.5f);
	}

	// ----------------------------------------------------------------------------------------- effects --

	private static void pristine(String gem, int n) {
		long now = System.currentTimeMillis();
		if (now - comboAt >= COMBO_MS) { // a new combo: the card starts empty
			combo = 0;
			comboId++;
			GEMS.clear();
			comboGems = 0;
			comboCoins = 0;
			cardSince = now;
			COINS.to(0, 1000f);
		}
		combo++;
		comboAt = now;
		pristines++;
		int c = gemColor(gem);
		if (!Fx.full()) { // minimal: no icon popping up and flying - the card just counts it
			arrive(gem, n, c, now);
			ding(SoundEvents.AMETHYST_BLOCK_CHIME, Math.min(2f, 0.9f + combo * 0.06f), 0.3f);
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		float w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
		// a random spot: not in the middle, not at the edge - in between, and away from where the last one was
		double a = 0;
		for (int i = 0; i < 12; i++) {
			a = RND.nextDouble() * Math.PI * 2;
			if (Double.isNaN(lastAngle) || Math.abs(Math.IEEEremainder(a - lastAngle, Math.PI * 2)) > Math.toRadians(65)) break;
		}
		lastAngle = a;
		float r = 0.40f + RND.nextFloat() * 0.32f;
		float x = w / 2f + (float) Math.cos(a) * r * (w / 2f - 24);
		float y = h / 2f + (float) Math.sin(a) * r * (h / 2f - 30);
		y = Math.max(28, Math.min(h - 64, y));
		int count = 8 + Math.min(10, combo);
		for (int i = 0; i < count; i++) { // a burst of sparkles of the gem's colour where it pops up
			Bit b = new Bit();
			double d = RND.nextDouble() * Math.PI * 2;
			float sp = 1.0f + RND.nextFloat() * 2.0f;
			b.x = x;
			b.y = y;
			b.vx = (float) Math.cos(d) * sp;
			b.vy = (float) Math.sin(d) * sp - 0.5f;
			b.grav = 0.05f;
			b.size = 5 + RND.nextFloat() * 6;
			b.color = RND.nextInt(4) == 0 ? 0xFFFFFF : c;
			b.born = now;
			b.life = 450 + RND.nextInt(350);
			b.tex = Fx.STAR;
			BITS.add(b);
		}
		GEMS.computeIfAbsent(gem, k -> new int[1]);
		FLIES.add(new Fly(gem, n, c, dev.skyglass.data.Icons.of(flawedId(gem)), x, y, now, comboId));
		ding(SoundEvents.AMETHYST_BLOCK_CHIME, Math.min(2f, 0.9f + combo * 0.06f), 0.45f);
	}

	/** A proc counted on the card. */
	private static void arrive(String gem, int n, int color, long now) {
		GEMS.computeIfAbsent(gem, k -> new int[1])[0] += n;
		comboGems += n;
		comboCoins += gemValue(gem) * n;
		bumpAt = Fx.light() ? now : 0; // the card's little bump: light motion
		bumpColor = color;
		bumpGem = gem;
	}

	private static String flawedId(String gem) {
		return "FLAWED_" + gem.toUpperCase(Locale.ROOT) + "_GEM";
	}

	/** What one flawed gem of a kind is worth: Bazaar sell, else NPC. */
	private static double gemValue(String gem) {
		double[] bz = Prices.bazaar(flawedId(gem));
		if (bz != null && bz[1] > 0) return bz[1];
		Double npc = Prices.npc(flawedId(gem));
		return npc == null ? 0 : npc;
	}

	/** The heat of a combo: pink, orange from 8, red from 15. */
	private static int heat(int n) {
		return n >= 15 ? 0xFF4D5E : n >= 8 ? 0xFFA62E : 0xFF7AD9;
	}

	/** The left edge of the card: right of the hotbar, past the attack indicator or the offhand slot when one of them is there. */
	private static float cardX(Minecraft mc, int w) {
		float x = w / 2f + 91 + 12; // clear of the hotbar and the bars beside it
		if (mc.player != null) {
			if (mc.player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT) {
				if (mc.options.attackIndicator().get() == net.minecraft.client.AttackIndicatorStatus.HOTBAR) x += 24;
			} else if (!mc.player.getOffhandItem().isEmpty()) {
				x += 30;
			}
		}
		return x;
	}

	private static final int CARD_H = 25, HEAD_W = 46, SLOT_W = 20;

	/** Where the icon of a gem kind sits in the card (its middle). */
	private static float[] slotOf(Minecraft mc, int w, int h, String gem) {
		int i = 0;
		for (String k : GEMS.keySet()) {
			if (k.equals(gem)) break;
			i++;
		}
		return new float[] {cardX(mc, w) + HEAD_W + i * SLOT_W + 9, h - CARD_H - 1 + 11};
	}

	private static void luck(String title, String sub, int color, boolean isPortal) {
		dev.skyglass.gui.LuckShow.big(title, sub, color, null, 0, isPortal);
	}

	private static void stamp(String s, String sub, int color) {
		dev.skyglass.gui.LuckShow.stamp(s, sub, color, null);
	}

	private static void fireChest() {
		if (!Fx.full()) return; // the loot fan is a full-effects moment
		if (!GlassConfig.get().miningChestFan) return;
		Minecraft mc = Minecraft.getInstance();
		float cx = mc.getWindow().getGuiScaledWidth() / 2f, cy = mc.getWindow().getGuiScaledHeight() / 2f;
		long now = System.currentTimeMillis();
		int n = Math.min(8, CHEST.size());
		for (int i = 0; i < n; i++) {
			String[] r = CHEST.get(i);
			String name = r[0];
			int col = name.contains("Gemstone Powder") ? 0xFF7AD9 : name.contains("Mithril Powder") ? 0x6BE68A : name.contains("Glacite Powder") ? 0x9FE7FF
					: name.contains("Gemstone") ? gemColor(name.replaceAll(".*(Rough|Flawed|Fine|Flawless) (\\w+) Gemstone.*", "$2")) : 0xFFE08A;
			String id = dev.skyglass.garden.Visitors.idOf(name);
			ItemStack icon = id == null ? null : Prices.icon(id);
			if (icon == null && name.contains("Powder")) icon = new ItemStack(name.contains("Gemstone") ? Items.AMETHYST_SHARD : name.contains("Glacite") ? Items.PACKED_ICE : Items.PRISMARINE_CRYSTALS);
			// out of the crosshair in a swoosh, each to its own line of a list above it
			float side = i % 2 == 0 ? -1f : 1f;
			POPS.add(new Pop("+" + r[1] + " " + name, col, now + i * 90L, cx + side * 30, cy - 4, icon, -side * 30, -44 - (n - 1 - i) * 13, true));
		}
		ding(SoundEvents.CHEST_OPEN, 1.2f, 0.6f);
		ding(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.4f, 0.5f);
	}

	private static void ding(net.minecraft.sounds.SoundEvent s, float pitch, float vol) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && GlassConfig.get().miningFxSounds) mc.player.playSound(s, vol, pitch);
	}

	private static void ding(net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> s, float pitch, float vol) {
		ding(s.value(), pitch, vol);
	}

	// -------------------------------------------------------------------------------------------- world --

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null || !GlassConfig.get().miningFx || !GlassConfig.get().goblinGlow) { // an outline, not a moment
			glow = new Int2IntOpenHashMap();
			return;
		}
		if (++ticks % 10 != 0) return;
		Island is = BoardReader.island();
		if (is == null || !is.mining()) {
			glow = new Int2IntOpenHashMap();
			return;
		}
		Int2IntOpenHashMap next = new Int2IntOpenHashMap();
		for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(60), x -> x instanceof ArmorStand && x.hasCustomName())) {
			String tag = dev.skyglass.world.NameCache.plain(e);
			int c = tag.contains("Golden Goblin") ? 0xFFC93A : tag.contains("Diamond Goblin") ? 0x6FF2FF : -1;
			if (c < 0) continue;
			Entity body = dev.skyglass.combat.MobEsp.under(mc, e);
			if (body != null) next.put(body.getId(), c);
		}
		glow = next;
	}

	public static int glowColor(Entity e) {
		return glow.isEmpty() ? -1 : glow.getOrDefault(e.getId(), -1);
	}

	// --------------------------------------------------------------------------------------------- draw --

	private static float backOut(float t) {
		float c1 = 1.70158f, c3 = c1 + 1;
		return 1 + c3 * (float) Math.pow(t - 1, 3) + c1 * (float) Math.pow(t - 1, 2);
	}

	public static void render(GuiGraphicsExtractor g) {
		if (!on()) return;
		Minecraft mc = Minecraft.getInstance();
		Font font = mc.font;
		long now = System.currentTimeMillis();
		int w = g.guiWidth(), h = g.guiHeight();
		float cx = w / 2f, cy = h / 2f;
		// the ability ring: a bright ring that widens and fades around the crosshair
		long re = now - ringAt;
		if (ringAt > 0 && re < 900) {
			float q = re / 900f;
			int accent = GlassConfig.get().accent & 0xFFFFFF;
			Fx.sprite(g, Fx.RING, cx, cy, 40 + q * 140, 0x6CB8FF, 0.9f * (1 - q));
			Fx.sprite(g, Fx.RING, cx, cy, 30 + q * 70, accent, 0.7f * (1 - q));
			Fx.sprite(g, Fx.GLOW, cx, cy, 60, 0x6CB8FF, 0.5f * (1 - q));
		}
		renderBanner(g, font, now, w);
		// particles: sparkles (stars) and confetti
		for (int i = BITS.size() - 1; i >= 0; i--) {
			Bit b = BITS.get(i);
			if (now < b.born) continue;
			float age = (now - b.born) / (float) b.life;
			if (age >= 1f) {
				BITS.remove(i);
				continue;
			}
			float steps = (now - b.born) / 16f;
			float px = b.x + b.vx * steps + (b.tex == null ? (float) Math.sin(steps * 0.12 + b.rot) * 6f : 0);
			float py = b.y + b.vy * steps + b.grav * steps * steps;
			if (b.tex == null) {
				float a = age > 0.75f ? (1 - age) / 0.25f : 1f;
				g.pose().pushMatrix();
				g.pose().translate(px, py);
				g.pose().rotate((float) Math.toRadians(b.rot + b.spin * steps));
				float sq = (float) Math.abs(Math.cos(steps * 0.15 + b.rot)); // the piece turns over as it falls
				g.pose().scale(1f, Math.max(0.15f, sq));
				int s2 = Math.round(b.size);
				g.fill(-s2, -s2 / 2, s2, s2 / 2 + 1, Glass.mulAlpha(0xFF000000 | b.color, a));
				g.pose().popMatrix();
			} else {
				float a = (float) Math.sin(Math.min(1f, age) * Math.PI);
				Fx.sprite(g, b.tex, px, py, b.size * (0.6f + 0.4f * a), b.color, a);
			}
		}
		// the floating texts (pristine) and the loot fan (powder chest)
		for (int i = POPS.size() - 1; i >= 0; i--) {
			Pop p = POPS.get(i);
			if (now < p.start()) continue;
			float age = (now - p.start()) / 1700f;
			if (age >= 1f) {
				POPS.remove(i);
				continue;
			}
			float e = 1 - (float) Math.pow(1 - Math.min(1f, age * 1.6f), 3);
			float x = p.x() + p.dx() * e;
			float y = p.y() + p.dy() * e;
			float a = age > 0.75f ? (1 - age) / 0.25f : 1f;
			float sc = age < 0.12f ? backOut(age / 0.12f) : 1f;
			int tw = font.width(p.text()) + (p.icon() != null ? 12 : 0);
			if (p.centred()) {
				// a glass strip behind each line of the loot list
				Glass.round(g, Math.round(x - tw / 2f - 5), Math.round(y - 7), tw + 10, 13, 5, Glass.mulAlpha(0xB01A1F29, a), Glass.mulAlpha(0xB00C0F15, a));
			}
			g.pose().pushMatrix();
			g.pose().translate(p.centred() ? x - tw / 2f : x, y);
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
		renderFlies(g, mc, font, now, w, h);
		if (GlassConfig.get().pristineCard) renderCard(g, mc, font, now, w, h);
	}

	/** The pristine procs: the icon pops up, waits a moment, then flies in an arc into its slot of the card. */
	private static void renderFlies(GuiGraphicsExtractor g, Minecraft mc, Font font, long now, int w, int h) {
		boolean card = GlassConfig.get().pristineCard;
		for (int i = FLIES.size() - 1; i >= 0; i--) {
			Fly f = FLIES.get(i);
			long el = now - f.start();
			if (el >= FLY_HOLD + FLY_GO) { // arrived: the card counts it
				FLIES.remove(i);
				if (f.combo() == comboId) {
					arrive(f.gem(), f.n(), f.color(), now);
					if (card) {
						float[] at = slotOf(mc, w, h, f.gem());
						Fx.sprite(g, Fx.RING, at[0], at[1], 28, f.color(), 0.8f);
					}
					if (combo % 10 == 0 && combo > 0 && now - streakAt > 1000) { // every tenth in a row: the card rings out
						streakAt = now;
						ding(SoundEvents.PLAYER_LEVELUP, 1.6f, 0.35f);
					}
				}
				continue;
			}
			float x = f.x(), y = f.y(), sc, alpha = 1f;
			if (el < 130) {
				sc = 1.5f * backOut(el / 130f);
			} else if (el < FLY_HOLD || !card) {
				sc = 1.5f;
				y += (float) Math.sin(el / 140.0) * 1.5f;
				if (!card && el >= FLY_HOLD) { // no card: it rises a little and fades where it is
					float t = (el - FLY_HOLD) / (float) FLY_GO;
					alpha = 1 - t;
					y -= t * 14;
				}
			} else {
				float t = (el - FLY_HOLD) / (float) FLY_GO;
				float e = t * t * t; // slow at first, then fast into the card
				float[] to = slotOf(mc, w, h, f.gem());
				float mx = (x + to[0]) / 2f, my = Math.min(y, to[1]) - 50; // over an arc
				float bx = (1 - e) * (1 - e) * x + 2 * (1 - e) * e * mx + e * e * to[0];
				float by = (1 - e) * (1 - e) * y + 2 * (1 - e) * e * my + e * e * to[1];
				x = bx;
				y = by;
				sc = 1.5f - 0.6f * e;
				if (RND.nextInt(2) == 0) { // a short trail of sparkles behind it
					Bit b = new Bit();
					b.x = x;
					b.y = y;
					b.size = 3 + RND.nextFloat() * 3;
					b.color = f.color();
					b.born = now;
					b.life = 260;
					b.tex = Fx.STAR;
					BITS.add(b);
				}
			}
			Fx.sprite(g, Fx.GLOW, x, y, 34 * sc, f.color(), 0.5f * alpha);
			if (f.icon() != null) {
				g.pose().pushMatrix();
				g.pose().translate(x, y);
				g.pose().scale(sc, sc);
				g.item(f.icon(), -8, -8);
				if (f.n() > 1) { // the number like on a stack in the inventory
					g.pose().translate(0, 0);
					String cnt = String.valueOf(f.n());
					g.text(font, cnt, 8 - font.width(cnt), 1, Glass.mulAlpha(0xFFFFFFFF, alpha), true);
				}
				g.pose().popMatrix();
			} else {
				Fx.sprite(g, Fx.STAR, x, y, 18 * sc, f.color(), alpha);
			}
		}
	}

	/**
	 * The card next to the hotbar while a pristine combo runs: the combo (in its heat colour), the gems that came by kind with their icons
	 * and numbers, how many in all and what they are worth, and a bar that runs down until the combo breaks.
	 */
	private static void renderCard(GuiGraphicsExtractor g, Minecraft mc, Font font, long now, int w, int h) {
		long since = now - comboAt;
		boolean flying = false;
		for (Fly f : FLIES) if (f.combo() == comboId) flying = true;
		if (combo == 0 || since > COMBO_MS && !flying) return;
		float fade = since > COMBO_MS - 500 && !flying ? Math.max(0f, (COMBO_MS - since) / 500f) : 1f;
		float in = 1 - (float) Math.pow(1 - Math.min(1f, (now - cardSince) / 240f), 3);
		float a = fade * in;
		int hc = heat(combo);
		String total = "+" + comboGems;
		String coins = Prices.fmt(COINS.to((float) comboCoins, 6f));
		int right = Math.max(Math.round(font.width(total) * 1.1f), comboCoins >= 1 ? Math.round(font.width(coins) * 0.75f) : 0) + 10;
		float target = HEAD_W + GEMS.size() * SLOT_W + right;
		int cw = Math.round(CARD_W.to(target, 12f));
		int x = Math.round(cardX(mc, w) - (1 - in) * 14), y = h - CARD_H - 1;
		float bump = Math.max(0f, 1f - (now - bumpAt) / 260f);
		Fx.sprite(g, Fx.GLOW, x + cw / 2f, y + CARD_H / 2f, cw * 1.3f, hc, (0.18f + 0.25f * bump) * a);
		Glass.round(g, x, y, cw, CARD_H, 7, Glass.mulAlpha(0xD81A1F29, a), Glass.mulAlpha(0xD80C0F15, a));
		Glass.outline(g, x, y, cw, CARD_H, 7, Glass.mulAlpha(0x90000000 | hc, a));
		// the combo
		Fx.textCentered(g, font, "PRISTINE", x + HEAD_W / 2f, y + 6, 0.55f, Glass.mulAlpha(0xFFC9D3E3, a));
		float cs = 1.35f + 0.25f * bump;
		Fx.textCentered(g, font, "\u00d7" + combo, x + HEAD_W / 2f, y + 15.5f, cs, Glass.mulAlpha(0xFF000000 | hc, a));
		// the gems by kind
		int i = 0;
		for (java.util.Map.Entry<String, int[]> e : GEMS.entrySet()) {
			float sx = x + HEAD_W + i * SLOT_W + 9, sy = y + 11;
			boolean hit = bump > 0 && e.getKey().equals(bumpGem);
			if (hit) Fx.sprite(g, Fx.GLOW, sx, sy, 26, bumpColor, 0.6f * bump * a);
			ItemStack icon = dev.skyglass.data.Icons.of(flawedId(e.getKey()));
			float s = 0.85f + (hit ? 0.2f * bump : 0f);
			g.pose().pushMatrix();
			g.pose().translate(sx, sy);
			g.pose().scale(s, s);
			if (icon != null) g.item(icon, -8, -8);
			else Fx.sprite(g, Fx.STAR, 0, 0, 14, gemColor(e.getKey()), a);
			g.pose().popMatrix();
			String n = String.valueOf(e.getValue()[0]);
			if (e.getValue()[0] > 0) Fx.textCentered(g, font, n, sx + 5, sy + 8, 0.7f, Glass.mulAlpha(hit ? 0xFFFFFFFF : 0xFFE4EAF4, a));
			i++;
		}
		// how many in all, and what they are worth
		float rx = x + HEAD_W + GEMS.size() * SLOT_W + (right - 4) / 2f;
		if (comboCoins >= 1) {
			Fx.textCentered(g, font, total, rx, y + 8, 1f, Glass.mulAlpha(0xFFFFFFFF, a));
			Fx.textCentered(g, font, coins, rx, y + 17, 0.75f, Glass.mulAlpha(0xFFFFC93A, a));
		} else { // no prices known: only how many
			Fx.textCentered(g, font, total, rx, y + 12, 1.1f, Glass.mulAlpha(0xFFFFFFFF, a));
		}
		// the bar that runs down until the combo breaks
		float left = flying ? 1f : Math.max(0f, 1f - since / (float) COMBO_MS);
		int bw = Math.round((cw - 12) * left);
		if (bw > 0) g.fill(x + 6, y + CARD_H - 3, x + 6 + bw, y + CARD_H - 2, Glass.mulAlpha(0xFF000000 | hc, a));
	}

	private static void renderBanner(GuiGraphicsExtractor g, Font font, long now, int w) {
		if (banner == null) return;
		long el = now - bannerAt;
		if (el > 4200) {
			banner = null;
			return;
		}
		float in = 1 - (float) Math.pow(1 - Math.min(1f, el / 400f), 3);
		float out = el > 3800 ? (el - 3800) / 400f : 0f;
		int bw = Math.max(170, Math.round(font.width(banner) * 1.6f) + 40), bh = 34;
		int x = (w - bw) / 2;
		int y = Math.round(-bh + (bh + 22) * in - out * (bh + 22));
		float a = 1 - out;
		Fx.sprite(g, Fx.GLOW, x + bw / 2f, y + bh / 2f, bw * 1.2f, bannerColor, 0.35f * a);
		Glass.round(g, x, y, bw, bh, 10, Glass.mulAlpha(0xE01A1F29, a), Glass.mulAlpha(0xE00C0F15, a));
		Glass.outline(g, x, y, bw, bh, 10, Glass.mulAlpha(0xFF000000 | bannerColor, a));
		// a shine that runs across once
		float sx = x + (el % 4200) / 900f * (bw + 60) - 30;
		if (sx < x + bw) g.fillGradient(Math.round(Math.max(x + 4, sx)), y + 3, Math.round(Math.min(x + bw - 4, sx + 18)), y + bh - 3, Glass.mulAlpha(0x30FFFFFF, a), Glass.mulAlpha(0x08FFFFFF, a));
		Fx.textCentered(g, font, banner, x + bw / 2f, y + 12, 1.5f, Glass.mulAlpha(0xFF000000 | bannerColor, a));
		Fx.textCentered(g, font, bannerSub, x + bw / 2f, y + 26, 0.8f, Glass.mulAlpha(0xFFC9D3E3, a));
	}
}
