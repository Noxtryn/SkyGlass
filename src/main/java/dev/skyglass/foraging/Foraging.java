package dev.skyglass.foraging;

import dev.skyglass.pace.Beat;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Foraging on Galatea, the Park and Torrhus: a card with the tree you cut (its kind and how far it is broken), your sweep with the tree's
 * toughness, the logs per hit and what cost you sweep (axe thrown, wrong style), the logs gained and how many an hour, the Forest Whispers per hour from the board; a TIMBER title
 * when a tree falls and your share of it; full honeyhives, lushlilacs, sea lumies and ruby veilshrooms outlined through walls.
 */
public final class Foraging {
	private Foraging() {
	}

	private static final Pattern TREE = Pattern.compile("^(\\w+) TREE (\\d+)%$");
	private static final Pattern SWEEP = Pattern.compile("^Sweep Details: ([\\d,.]+)\\S? Sweep");
	private static final Pattern TOUGH = Pattern.compile("^(.+?) Tree Toughness: ([\\d,.]+) ([\\d,.]+) Logs");
	private static final Pattern PENALTY = Pattern.compile("^(.+?): -([\\d,.]+)% Sweep ([\\d,.]+) Logs(?: (.+))?$");
	private static final Pattern TIMBER = Pattern.compile("^TIMBER! You felled the entire (\\w+) Tree!$");
	private static final Pattern SHARE = Pattern.compile("^You helped cut ([\\d.]+)% of the (.+) Tree\\.$");
	private static final Pattern WHISPERS = Pattern.compile("Whispers: ([\\d,]+)");

	private static String tree = "";
	private static int treePct = -1;
	private static String sweep = "", toughType = "", tough = "", logs = "", penalty = "";
	private static long sweepAt, treeAt;
	private static long whispersStart = -1, whispersNow = -1, whispersFrom;
	private static long lastSeenForaging;
	private static long detailsAt;

	private record Mark(BlockPos pos, int color) {
	}

	private static volatile List<Mark> marks = List.of();
	private static int ticks = dev.skyglass.pace.Beat.phase();

	public static void init() {
		Beat.end("foraging.Foraging", Foraging::tick);
		net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.register((player, level, hand, pos, dir) -> {
			if (level.isClientSide() && player == Minecraft.getInstance().player && level.getBlockState(pos).is(net.minecraft.tags.BlockTags.LOGS)) logHit(pos);
			return net.minecraft.world.InteractionResult.PASS;
		});
	}

	// ------------------------------------------------------------------------------------------------ the tree gift in one line

	/**
	 * Hypixel's tree gift (a block of many lines) as one line: "Tree gift · 33.2% of the Fig Tree · +12 rewards · Bonus: …"; hovering it
	 * shows the whole message. Null when the message has no share line.
	 */
	public static net.minecraft.network.chat.Component compactGift(String plain, net.minecraft.network.chat.Component full) {
		String share = null, rewards = null;
		List<String> bonus = new ArrayList<>();
		boolean inBonus = false;
		for (String raw : plain.split("\n")) {
			String l = raw.strip();
			if (l.equals("BONUS GIFT")) inBonus = true;
			Matcher sh = SHARE.matcher(l);
			if (sh.matches()) share = sh.group(1) + "% of the " + sh.group(2) + " Tree";
			Matcher rw = REWARDS.matcher(l);
			if (rw.find()) rewards = "+" + rw.group(1) + " rewards";
			Matcher bi = BONUS_ITEM.matcher(l);
			if (inBonus && bi.matches()) bonus.add(bi.group(1).strip() + " (" + bi.group(2) + "%)");
			Matcher ph = PHANTOM.matcher(l);
			if (ph.matches()) bonus.add(ph.group(1).strip());
			Matcher bk = BOOK.matcher(l);
			if (bk.matches()) bonus.add(bk.group(1) + " " + bk.group(2));
		}
		if (share == null) return null;
		net.minecraft.network.chat.MutableComponent line = net.minecraft.network.chat.Component.literal("Tree gift ").withStyle(net.minecraft.ChatFormatting.GREEN, net.minecraft.ChatFormatting.BOLD)
				.append(net.minecraft.network.chat.Component.literal("· " + share).withStyle(s -> s.withBold(false).withColor(net.minecraft.ChatFormatting.WHITE)));
		if (rewards != null) line.append(net.minecraft.network.chat.Component.literal(" · " + rewards).withStyle(s -> s.withBold(false).withColor(net.minecraft.ChatFormatting.GOLD)));
		if (!bonus.isEmpty()) line.append(net.minecraft.network.chat.Component.literal(" · Bonus: " + String.join(", ", bonus)).withStyle(s -> s.withBold(false).withColor(net.minecraft.ChatFormatting.LIGHT_PURPLE)));
		return line.withStyle(s -> s.withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(full)));
	}

	// ------------------------------------------------------------------------------------------------ logs per hour

	/** The logs of one kind gained in this session: how many, since when, and when the last ones came. */
	private static final class Logs {
		long count, from, at;
	}

	private static final java.util.Map<String, Logs> LOGS = new java.util.HashMap<>();
	/** The kind that came last ("Fig Log"): the card's row is about it. */
	private static String lastLog = "";

	/**
	 * An item came in - into the inventory or a sack, as the tracker saw it ({@code track/Tracker}): logs gained on a foraging island are
	 * counted for the card's row "Fig Log · 12.4k · 3.1k/h". An enchanted log counts as the 160 it is made of. Only what comes in counts
	 * (logs you put away are not taken off); a kind starts over after twenty quiet minutes, like the trees and the gifts.
	 */
	public static void onItem(String name, long delta) {
		if (delta <= 0 || name == null || !name.endsWith(" Log") || !GlassConfig.get().foragingHud || !here()) return;
		String kind = dev.skyglass.util.Rx.noCodes(name).strip();
		boolean enchanted = kind.startsWith("Enchanted ");
		if (enchanted) kind = kind.substring(10);
		long now = System.currentTimeMillis();
		Logs l = LOGS.get(kind);
		if (l == null || now - l.at > 20 * 60_000) {
			if (LOGS.size() > 16) LOGS.clear(); // a handful of kinds at most
			l = new Logs();
			l.from = now;
			LOGS.put(kind, l);
		}
		l.count += delta * (enchanted ? 160 : 1);
		l.at = now;
		lastLog = kind;
	}

	// ------------------------------------------------------------------------------------------------ plain tree breaking

	/** Where you hit a log last, and when: Hypixel's breaking animation plays there. */
	private static volatile BlockPos logHitAt;
	private static volatile long logHitTime;

	private static void logHit(BlockPos pos) {
		logHitAt = pos.immutable();
		logHitTime = System.currentTimeMillis();
	}

	/**
	 * Hypixel's animation of a log you break - a turning or falling copy of it: not drawn, the log is simply broken (Foraging > Plain tree
	 * breaking). Falling logs always; a log shown by a display only near the log you hit in the last five seconds, since a tree may be
	 * built of such displays too.
	 */
	public static boolean hideTreeAnimation(net.minecraft.world.entity.Entity e) {
		boolean falling = e instanceof net.minecraft.world.entity.item.FallingBlockEntity;
		if (!falling && !(e instanceof net.minecraft.world.entity.Display.BlockDisplay) && !(e instanceof net.minecraft.world.entity.Display.ItemDisplay)) return false;
		if (!GlassConfig.get().plainTrees || !here() || !logShown(e)) return false;
		if (falling) return true;
		BlockPos at = logHitAt;
		return at != null && System.currentTimeMillis() - logHitTime < 5000 && e.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(at)) < 8 * 8;
	}

	private static boolean logShown(net.minecraft.world.entity.Entity e) {
		if (e instanceof net.minecraft.world.entity.item.FallingBlockEntity f) return f.getBlockState().is(net.minecraft.tags.BlockTags.LOGS);
		if (e instanceof net.minecraft.world.entity.Display.BlockDisplay b) return b.blockRenderState() != null && b.blockRenderState().blockState().is(net.minecraft.tags.BlockTags.LOGS);
		if (e instanceof net.minecraft.world.entity.Display.ItemDisplay d) return d.itemRenderState() != null && d.itemRenderState().itemStack().is(net.minecraft.tags.ItemTags.LOGS);
		return false;
	}

	/** A log that only turns (the same log, another axis) on a foraging island: kept as it is - the log is simply broken. */
	public static boolean keepLog(BlockState now, BlockState next) {
		if (now == next || !GlassConfig.get().plainTrees || !now.is(net.minecraft.tags.BlockTags.LOGS) || now.getBlock() != next.getBlock()) return false;
		var axis = net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS;
		if (!now.hasProperty(axis) || !next.hasProperty(axis) || now.getValue(axis) == next.getValue(axis)) return false;
		if (now.setValue(axis, next.getValue(axis)) != next) return false; // more than the axis changed: a real change
		return here();
	}

	private static boolean here() {
		Island is = BoardReader.island();
		return is != null && is.foraging();
	}

	/** A chat line (colours taken out); true when it should not be shown. */
	public static boolean onChat(String t) {
		GlassConfig cfg = GlassConfig.get();
		if (t.indexOf('\n') >= 0) { // one message with several lines (a tree gift): each line on its own, the message stays
			for (String line : t.split("\n")) onChat(line);
			return false;
		}
		GalateaInfo.onChat(t.strip()); // honeyhives, contest brackets
		if (!cfg.foragingHud && !cfg.foragingTitles && !cfg.treeGiftTitle && !cfg.foragingMoments && !cfg.fallenGlow) return false;
		long now = System.currentTimeMillis();
		String s = t.strip();
		Matcher fm = PHANTOM.matcher(s);
		if (fm.matches() && cfg.fallenGlow) { // the mob that fell glows (its name, not its look: several look like a phantom)
			FELL.addLast(fm.group(1).strip());
			if (FELL.size() > 4) FELL.removeFirst();
			fellAt = now;
		}
		Matcher m = SWEEP.matcher(s);
		if (m.find()) {
			sweep = m.group(1);
			penalty = "";
			sweepAt = detailsAt = now;
			return cfg.foragingHideSweepChat;
		}
		if (now - detailsAt < 1500) {
			Matcher tm = TOUGH.matcher(s);
			if (tm.find()) {
				toughType = tm.group(1);
				tough = tm.group(2);
				logs = tm.group(3);
				return cfg.foragingHideSweepChat;
			}
			Matcher pm = PENALTY.matcher(s);
			if (pm.matches()) {
				penalty = pm.group(1) + " -" + pm.group(2) + "%" + (pm.group(4) != null ? " (" + pm.group(4).replace("!", "").strip() + ")" : "");
				return cfg.foragingHideSweepChat;
			}
		}
		// the gifts of this session for the card: how many, and the rewards they gave
		Matcher gs = SHARE.matcher(s);
		if (gs.matches()) {
			if (giftsFrom == 0 || now - lastGiftAt > 20 * 60_000) { // a new session after twenty quiet minutes
				gifts = 0;
				giftRewards = 0;
				giftsFrom = now;
			}
			gifts++;
			lastGiftAt = now;
		}
		Matcher gr = REWARDS.matcher(s);
		if (gr.find() && now - lastGiftAt < 5000) giftRewards += Long.parseLong(gr.group(1).replace(",", ""));
		// the trees felled count for the card whatever the titles are set to (1.56.7: they only counted with the title on)
		Matcher tb = TIMBER.matcher(s);
		if (tb.matches()) {
			if (felledFrom == 0 || now - felledAt > 20 * 60_000) { // a new session after twenty quiet minutes
				felled = 0;
				felledFrom = now;
			}
			felled++;
			felledAt = now;
			lastTree = tb.group(1);
			giftAt = now;
			if (cfg.foragingTitles) treeTitle("TIMBER!", tb.group(1) + " Tree felled");
		}
		if (gs.matches()) {
			treeShare = gs.group(1) + "% of the " + gs.group(2) + " Tree";
			giftAt = now;
			if (cfg.treeGiftTitle && now - giftStampAt > 4000) {
				giftStampAt = now;
				treeTitle("TREE GIFT", "you cut " + treeShare);
			}
		}
		if (cfg.foragingMoments) moments(s);
		return false;
	}

	// ------------------------------------------------------------------------------------------------ the tree title (1.56.7)

	/**
	 * The tree title ("TREE GIFT - you cut 62% of the Fig Tree", "TIMBER!") is an element of its own: whether it shows (Foraging > Trees),
	 * how big (the size setting, and the HUD editor's own scale) and where (the HUD editor: "Tree gift title") are yours to choose. Until
	 * moved it stands above the crosshair.
	 */
	private static net.minecraft.network.chat.Component ttTitle;
	private static String ttSub = "";
	private static long ttAt;
	private static final long TT_LIFE = 1600;

	private static void treeTitle(String title, String sub) {
		ttTitle = net.minecraft.network.chat.Component.literal(title).withStyle(net.minecraft.ChatFormatting.BOLD);
		ttSub = sub == null ? "" : sub;
		ttAt = System.currentTimeMillis();
	}

	private static void renderTreeTitle(GuiGraphicsExtractor g, Minecraft mc, GlassConfig cfg, long now) {
		long el = now - ttAt;
		if (ttTitle == null || el > TT_LIFE) return;
		Font font = mc.font;
		float size = Math.max(0.5f, Math.min(2.5f, cfg.treeTitleSize / 100f));
		float sc = 1.6f * size;
		int tw = Math.round(font.width(ttTitle) * sc), sw = Math.round(font.width(ttSub) * size);
		int w = Math.max(tw, sw) + 4, h = Math.round(9 * sc + (ttSub.isEmpty() ? 0 : 3 + 9 * size));
		float x = (g.guiWidth() - w) / 2f, y = g.guiHeight() / 2f - 50 - 4 * sc;
		float a = el > TT_LIFE - 300 ? (TT_LIFE - el) / 300f : Math.min(1f, el / 80f);
		dev.skyglass.hud.HudLayout.begin(g, "treetitle", x, y, w, h);
		try {
			g.pose().pushMatrix();
			g.pose().translate(x + w / 2f, y);
			g.pose().scale(sc, sc);
			g.text(font, ttTitle, -font.width(ttTitle) / 2, 0, dev.skyglass.gui.Glass.mulAlpha(0xFF6BE68A, a), true);
			g.pose().popMatrix();
			if (!ttSub.isEmpty()) {
				g.pose().pushMatrix();
				g.pose().translate(x + w / 2f, y + 9 * sc + 3);
				g.pose().scale(size, size);
				g.text(font, ttSub, -font.width(ttSub) / 2, 0, dev.skyglass.gui.Glass.mulAlpha(0xFFFFFFFF, a * 0.9f), true);
				g.pose().popMatrix();
			}
		} finally {
			dev.skyglass.hud.HudLayout.end(g);
		}
	}

	private static long giftAt, giftStampAt, bonusAt, felledFrom, felledAt, giftsFrom, lastGiftAt, giftRewards;
	private static int felled, gifts;
	private static String lastTree = "";
	private static final dev.skyglass.gui.Fx.Smooth TREE_BAR = new dev.skyglass.gui.Fx.Smooth();
	private static String treeShare = "";
	private static final Pattern BONUS_ITEM = Pattern.compile("^(.+?) \\(([\\d.]+)%\\)$");
	private static final Pattern PHANTOM = Pattern.compile("^A (.+) fell from the Tree!$");
	private static final Pattern BOOK = Pattern.compile("^Enchanted Book \\((.+) ([IVXLC]+)\\)$");
	private static final Pattern REWARDS = Pattern.compile("^\\+([\\d,]+) rewards gained!");
	private static final Pattern PB = Pattern.compile("PERSONAL BEST!? ?:? ?You increased your (\\w+) Collection by ([\\d,]+)");

	/** The log of a tree kind ("Fig" -> its log) for the stamps; an oak log when unknown. */
	private static net.minecraft.world.item.ItemStack logOf(String tree) {
		net.minecraft.world.item.ItemStack st = dev.skyglass.data.Icons.of(tree.strip().toUpperCase(java.util.Locale.ROOT).replace(' ', '_') + "_LOG");
		return st != null ? st : new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_LOG);
	}

	/**
	 * The lucky moments of foraging: a tree gift's bonus (a rare reward pops, stamps or gets the big show by its chance), a phantom falling
	 * from the tree, an enchanted book, a Queen Bee refilling the honeyhive, a personal best in a contest, finding Hideyho.
	 */
	private static void moments(String s) {
		long now = System.currentTimeMillis();
		if (s.equals("BONUS GIFT")) {
			bonusAt = now;
			return;
		}
		Matcher rw = REWARDS.matcher(s);
		if (rw.find() && now - giftAt < 5000) {
			dev.skyglass.gui.LuckShow.pop("+" + rw.group(1) + " rewards" + (treeShare.isEmpty() ? "" : " · " + treeShare), 0x6BE68A, null);
			return;
		}
		Matcher ph = PHANTOM.matcher(s);
		if (ph.matches()) { // several mobs look like a phantom: the stamp says the one Hypixel names ("A Moonglade … fell from the Tree!")
			String mob = ph.group(1).strip();
			dev.skyglass.gui.LuckShow.stamp(mob.toUpperCase(java.util.Locale.ROOT), "fell from the tree", 0xB45CFF, null);
			return;
		}
		Matcher bk = BOOK.matcher(s);
		if (bk.matches() && now - bonusAt < 8000) {
			dev.skyglass.gui.LuckShow.stamp("BOOK!", bk.group(1) + " " + bk.group(2), 0xFF7AD9, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ENCHANTED_BOOK));
			return;
		}
		Matcher bi = BONUS_ITEM.matcher(s);
		if (bi.matches() && now - bonusAt < 8000) {
			String item = bi.group(1).strip();
			double pct = Double.parseDouble(bi.group(2));
			String id = dev.skyglass.garden.Visitors.idOf(item);
			net.minecraft.world.item.ItemStack pic = dev.skyglass.data.Icons.of(id);
			if (pct < 1) dev.skyglass.gui.LuckShow.big("BONUS GIFT", item + "  (" + bi.group(2) + "%)", 0xFF7AD9, pic, 0, true);
			else if (pct < 5) dev.skyglass.gui.LuckShow.stamp("BONUS GIFT", item + "  (" + bi.group(2) + "%)", 0xC060FF, pic);
			else dev.skyglass.gui.LuckShow.pop("+ " + item + "  (" + bi.group(2) + "%)", 0x6BE68A, pic);
			return;
		}
		if (s.equals("QUEEN BEE! The Honeyhive instantly refilled with loot!")) {
			dev.skyglass.gui.LuckShow.stamp("QUEEN BEE!", "the honeyhive is full again", 0xFFC93A, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.HONEYCOMB));
			return;
		}
		Matcher pb = PB.matcher(s);
		if (pb.find()) {
			dev.skyglass.gui.LuckShow.big("PERSONAL BEST", "+" + pb.group(2) + " " + pb.group(1) + " in the contest", 0xFFC93A, logOf(pb.group(1)), 0, true);
			return;
		}
		if (s.equals("[MOB] Hideyho: Hehe, you found me!") || s.equals("[MOB] Hideyho: Aah! You found me!")) {
			dev.skyglass.gui.LuckShow.flash("FOUND!", "Hideyho", 0x6BE68A);
		}
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null || !here()) {
			marks = List.of();
			treeTags = List.of();
			FALLEN.clear(); // mob ids belong to other mobs in another world
			return;
		}
		GlassConfig cfg = GlassConfig.get();
		long now = System.currentTimeMillis();
		lastSeenForaging = now;
		// still breaking a log (a tough one takes long): the animation window stays open
		if (cfg.plainTrees && mc.gameMode != null && mc.gameMode.isDestroying() && mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult bh
				&& mc.level.getBlockState(bh.getBlockPos()).is(net.minecraft.tags.BlockTags.LOGS)) logHit(bh.getBlockPos());
		if (++ticks % 5 == 0 && cfg.foragingHud) {
			// the tree progress tag nearest to you: "FIG TREE 45%"
			double best = 20 * 20;
			for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(20), x -> x instanceof ArmorStand && x.hasCustomName())) {
				Matcher m = TREE.matcher(dev.skyglass.world.NameCache.plain(e).strip());
				if (!m.matches()) continue;
				double d = e.distanceToSqr(mc.player);
				if (d < best) {
					best = d;
					tree = m.group(1).charAt(0) + m.group(1).substring(1).toLowerCase(Locale.ROOT);
					treePct = Integer.parseInt(m.group(2));
					treeAt = now;
				}
			}
			// Forest Whispers from the board, for whispers per hour
			BoardState st = BoardReader.state();
			if (st != null) {
				for (String line : st.lines) {
					Matcher w = WHISPERS.matcher(line);
					if (!w.find()) continue;
					long v = Long.parseLong(w.group(1).replace(",", ""));
					if (whispersStart < 0 || v < whispersNow) {
						whispersStart = v;
						whispersFrom = now;
					}
					whispersNow = v;
				}
			}
		}
		if (ticks % 10 == 0) {
			trees(mc, cfg);
			fallen(mc, cfg, now);
		}
		if (ticks % 20 == 0) {
			if (!cfg.foragingHighlight || !dev.skyglass.world.Soft.on()) {
				if (!marks.isEmpty()) dev.skyglass.mining.BlockGlow.clear("foraging");
				marks = List.of();
				return;
			}
			List<Mark> next = new ArrayList<>();
			// only the chunk sections that hold one of these blocks at all are looked through
			dev.skyglass.world.BlockScan.around(mc.level, mc.player.blockPosition(), 48, 16, 24, st -> st.is(Blocks.BEE_NEST) || st.is(Blocks.FLOWERING_AZALEA)
					|| st.is(Blocks.SEA_PICKLE) || st.is(Blocks.CRIMSON_FUNGUS), (pos, st) -> {
						int c = markColor(st);
						if (c >= 0) next.add(new Mark(pos, c));
					}, 400);
			marks = next;
			java.util.Map<net.minecraft.core.BlockPos, Integer> want = new java.util.HashMap<>();
			for (Mark m : next) want.put(m.pos, m.color);
			dev.skyglass.mining.BlockGlow.show("foraging", want); // 6.0: a glowing contour, no boxes
		}
	}

	// ------------------------------------------------------------------------------------------------ trees and fallen mobs

	/** The trees being cut around you: their progress tags ("FIG TREE 45%"), shown through walls. */
	private static List<Integer> treeTags = List.of();
	/** Mobs that fell from a tree (id -> until when they glow), and the names Hypixel gave the last ones. */
	private static final it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap FALLEN = new it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap();
	private static final java.util.ArrayDeque<String> FELL = new java.util.ArrayDeque<>();
	private static long fellAt;

	private static void trees(Minecraft mc, GlassConfig cfg) {
		if (!cfg.foragingTrees) {
			treeTags = List.of();
			return;
		}
		List<Integer> out = new ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof ArmorStand) || !e.hasCustomName() || e.distanceToSqr(mc.player) > 96 * 96) continue;
			if (TREE.matcher(dev.skyglass.world.NameCache.plain(e).strip()).matches()) out.add(e.getId());
		}
		treeTags = out;
	}

	/** After "A … fell from the Tree!": the mob with that name near you glows for a minute (or until it is gone). */
	private static void fallen(Minecraft mc, GlassConfig cfg, long now) {
		if (!cfg.fallenGlow) {
			FALLEN.clear();
			return;
		}
		FALLEN.int2LongEntrySet().removeIf(en -> {
			Entity e = mc.level.getEntity(en.getIntKey());
			return en.getLongValue() < now || e == null || !e.isAlive();
		});
		if (FELL.isEmpty() || now - fellAt > 4000) {
			FELL.clear();
			return;
		}
		for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(32), x -> x instanceof ArmorStand && x.hasCustomName())) {
			String tag = dev.skyglass.world.NameCache.plain(e);
			for (String name : FELL) {
				if (!tag.contains(name)) continue;
				Entity body = dev.skyglass.combat.MobEsp.under(mc, e);
				if (body != null && !(body instanceof net.minecraft.world.entity.player.Player) && !FALLEN.containsKey(body.getId())) FALLEN.put(body.getId(), now + 60_000);
			}
		}
	}

	/** The glow of a mob that fell from a tree (purple), or -1. */
	public static int glowColor(Entity e) {
		return FALLEN.isEmpty() || !FALLEN.containsKey(e.getId()) ? -1 : 0xB45CFF;
	}

	/** The colour of a block worth a box (a full honeyhive, lushlilac, sea lumies, ruby veilshroom), or -1. */
	private static int markColor(BlockState s) {
		if (s.is(Blocks.BEE_NEST) && s.getValue(BeehiveBlock.HONEY_LEVEL) >= 5) return 0xFFC94A; // a full honeyhive
		if (s.is(Blocks.FLOWERING_AZALEA)) return 0xFF55FF; // lushlilac
		if (s.is(Blocks.SEA_PICKLE)) return 0x55FFFF; // sea lumies
		if (s.is(Blocks.CRIMSON_FUNGUS)) return 0xB45CFF; // ruby veilshroom
		return -1;
	}

	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		net.minecraft.client.multiplayer.ClientLevel level = mc.level;
		if (level == null || mc.player == null) return;
		// the trees being cut, through walls: fresh ones green (a big share of the tree gift is still there), nearly felled ones orange
		for (int id : treeTags) {
			Entity e = level.getEntity(id);
			if (e == null || !e.isAlive() || e.distanceToSqr(mc.player) < 10 * 10) continue; // a near one shows its own tag
			Matcher m = TREE.matcher(dev.skyglass.world.NameCache.plain(e).strip());
			if (!m.matches()) continue;
			int pct = Integer.parseInt(m.group(2));
			int c = pct < 34 ? 0x6BE68A : pct < 67 ? 0xFFD60A : 0xFF9F0A;
			String kind = m.group(1).charAt(0) + m.group(1).substring(1).toLowerCase(Locale.ROOT);
			Gizmos.billboardText(kind + " " + pct + "%", e.position().add(0, e.getBbHeight() + 0.6, 0),
					net.minecraft.gizmos.TextGizmo.Style.forColorAndCentered(0xFF000000 | c).withScale(0.9f)).setAlwaysOnTop();
		}
	}

	/** The card as last built, when, and the tree bar it was built with (-1: none). */
	private static dev.skyglass.ui.Widget card;
	private static long cardAt;
	private static float cardBar = -1;
	/** The log picture of the tree being cut, looked up once per tree. */
	private static String iconTree;
	private static net.minecraft.world.item.ItemStack treeIcon;

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (mc.player == null) return;
		long now = System.currentTimeMillis();
		renderTreeTitle(g, mc, cfg, now); // its own element, whatever the card is set to
		if (!cfg.foragingHud || mc.gui.screen() != null || !here()) return;
		boolean treeOn = now - treeAt < 10_000 && treePct >= 0;
		float bar = treeOn ? TREE_BAR.to(treePct / 100f, 10f) : -1f; // eased in every frame
		// 1.56.29: built four times a second, and again whenever the easing bar moved by about a pixel - not every frame (the rows, the
		// rates, the weather and the hives were all worked out anew in each one)
		if (now - cardAt > 250 || Math.abs(bar - cardBar) > 0.008f) {
			cardAt = now;
			cardBar = bar;
			card = buildCard(mc, now, treeOn, bar);
		}
		if (card != null) card.show(g, mc.font, 6, Math.round(g.guiHeight() * 0.36f));
	}

	/** The card with what there is to say, laid out; null when there is nothing. */
	private static dev.skyglass.ui.Widget buildCard(Minecraft mc, long now, boolean treeOn, float bar) {
		boolean sweepOn = now - sweepAt < 60_000 && !sweep.isEmpty();
		long gained = whispersNow - whispersStart;
		boolean whisperOn = whispersStart >= 0 && gained > 0;
		boolean felledOn = felled > 0 && now - felledAt < 10 * 60_000;
		String weather = GalateaInfo.weatherRow(), traps = GalateaInfo.trapsRow(), lottery = GalateaInfo.lottery();
		int hives = GalateaInfo.readyHives();
		boolean giftsOn = gifts > 0 && now - lastGiftAt < 20 * 60_000;
		Logs lg = LOGS.get(lastLog);
		boolean logsOn = lg != null && lg.count > 0 && now - lg.at < 10 * 60_000;
		if (!treeOn && !sweepOn && !whisperOn && !felledOn && !giftsOn && !logsOn && weather.isEmpty() && traps.isEmpty() && hives == 0 && lottery.isEmpty()) return null;
		dev.skyglass.ui.Widget w = dev.skyglass.ui.Widget.of("foraging", Signs.TREE, Hues.FORAGING, "Foraging", 164);
		if (treeOn) {
			if (!tree.equals(iconTree)) {
				iconTree = tree;
				treeIcon = logOf(tree);
			}
			w.bar(treeIcon, tree + " Tree", dev.skyglass.ui.Ui.LABEL, treePct + "%", "", bar, Hues.FORAGING).sign(tree.startsWith("Fig") ? Signs.FIG : tree.startsWith("Mangrove") ? Signs.MANGROVE : Signs.TREE);
		}
		if (felledOn) {
			double fh = (now - felledFrom) / 3_600_000.0;
			w.row("Trees felled", String.valueOf(felled), fh > 0.02 ? Math.round(felled / fh) + "/h" : "").sign(Signs.AXE);
		}
		if (giftsOn) {
			double gh = (now - giftsFrom) / 3_600_000.0;
			w.row("Tree gifts", gifts + (giftRewards > 0 ? " · +" + String.format(Locale.ROOT, "%,d", giftRewards) : ""), gh > 0.02 ? Math.round(gifts / gh) + "/h" : "").sign(Signs.TREE_GIFT, Hues.MONEY);
		}
		if (logsOn) { // "Fig Log  12.4k  3.1k/h": what came into the inventory and the sacks
			double lh = (now - lg.from) / 3_600_000.0;
			w.row(lastLog, dev.skyglass.data.Prices.fmt(lg.count), lh > 0.02 ? dev.skyglass.data.Prices.fmt(Math.round(lg.count / lh)) + "/h" : "").sign(Signs.BAG, 0xD9A46B);
		}
		if (sweepOn) {
			w.band(Signs.AXE, "Your axe", Hues.FARMING);
			w.row("Sweep", sweep).sign(Signs.AXE);
			if (!tough.isEmpty()) w.row(toughType + " toughness", tough).sign(Signs.SHIELD);
			if (!logs.isEmpty()) w.row("Logs per hit", logs).sign(Signs.TREE);
			if (!penalty.isEmpty()) w.row(null, penalty, 0xFFFF6A5C, "", "").sign(Signs.INFO);
		}
		w.band(Signs.GALATEA, "Around you", Hues.WHISPERS);
		if (whisperOn) {
			double h = (now - whispersFrom) / 3_600_000.0;
			w.row("Whispers / h", h > 0.01 ? String.format(Locale.ROOT, "%,d", Math.round(gained / h)) : "-").sign(Signs.WHISPERS);
		}
		if (!lottery.isEmpty()) w.row("Lottery", lottery).sign(Signs.STAR, Hues.MONEY);
		if (!weather.isEmpty()) w.row(null, weather, 0xFFC9B6FF, "", "").sign(weather.startsWith("Moon") ? Signs.MOON : Signs.BOLT);
		if (hives > 0) w.row("Honeyhives ready", String.valueOf(hives)).sign(Signs.BEE, Hues.MONEY);
		if (!traps.isEmpty()) w.row("Huntraps full", traps).sign(Signs.LAND_TRAP, Hues.GOOD);
		return w.layout(mc.font);
	}
}
