package dev.skyglass.foraging;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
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
 * toughness, the logs per hit and what cost you sweep (axe thrown, wrong style), the Forest Whispers per hour from the board; a TIMBER title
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
	private static boolean hideDetails;
	private static long detailsAt;

	private record Mark(BlockPos pos, int color) {
	}

	private static volatile List<Mark> marks = List.of();
	private static int ticks;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(Foraging::tick);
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
		if (!cfg.foragingHud && !cfg.foragingTitles && !cfg.foragingMoments) return false;
		long now = System.currentTimeMillis();
		String s = t.strip();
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
		if (cfg.foragingTitles) {
			Matcher tb = TIMBER.matcher(s);
			if (tb.matches()) {
				if (felledFrom == 0 || System.currentTimeMillis() - felledAt > 20 * 60_000) { // a new session after twenty quiet minutes
					felled = 0;
					felledFrom = System.currentTimeMillis();
				}
				felled++;
				felledAt = System.currentTimeMillis();
				lastTree = tb.group(1);
				dev.skyglass.gui.LuckShow.flash("TIMBER!", tb.group(1) + " Tree felled", 0x6BE68A);
				giftAt = System.currentTimeMillis();
			}
			Matcher sh = SHARE.matcher(s);
			if (sh.matches()) {
				treeShare = sh.group(1) + "% of the " + sh.group(2) + " Tree";
				giftAt = System.currentTimeMillis();
				if (System.currentTimeMillis() - giftStampAt > 4000) {
					giftStampAt = System.currentTimeMillis();
					dev.skyglass.gui.LuckShow.flash("TREE GIFT", "you cut " + treeShare, 0x6BE68A);
				}
			}
		}
		if (cfg.foragingMoments) moments(s);
		return false;
	}

	private static long giftAt, giftStampAt, bonusAt, felledFrom, felledAt;
	private static int felled;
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
		if (ph.matches()) {
			dev.skyglass.gui.LuckShow.stamp("PHANTOM", ph.group(1) + " fell from the tree", 0xB45CFF, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PHANTOM_MEMBRANE));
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
			return;
		}
		GlassConfig cfg = GlassConfig.get();
		long now = System.currentTimeMillis();
		lastSeenForaging = now;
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
		if (ticks % 20 == 0) {
			if (!cfg.foragingHighlight) {
				marks = List.of();
				return;
			}
			List<Mark> next = new ArrayList<>();
			// only the chunk sections that hold one of these blocks at all are looked through
			dev.skyglass.world.BlockScan.around(mc.level, mc.player.blockPosition(), 24, 10, 14, st -> st.is(Blocks.BEE_NEST) || st.is(Blocks.FLOWERING_AZALEA)
					|| st.is(Blocks.SEA_PICKLE) || st.is(Blocks.CRIMSON_FUNGUS), (pos, st) -> {
						int c = markColor(st);
						if (c >= 0) next.add(new Mark(pos, c));
					}, 200);
			marks = next;
		}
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
		net.minecraft.client.multiplayer.ClientLevel level = Minecraft.getInstance().level;
		if (level == null) return;
		for (Mark m : marks) {
			if (markColor(level.getBlockState(m.pos)) != m.color) continue; // picked or harvested: gone this frame
			Gizmos.cuboid(new AABB(m.pos).deflate(0.1), GizmoStyle.strokeAndFill(0xFF000000 | m.color, 2f, 0x30000000 | m.color)).setAlwaysOnTop();
		}
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.foragingHud || mc.player == null || mc.gui.screen() != null || !here()) return;
		long now = System.currentTimeMillis();
		boolean treeOn = now - treeAt < 10_000 && treePct >= 0;
		boolean sweepOn = now - sweepAt < 60_000 && !sweep.isEmpty();
		long gained = whispersNow - whispersStart;
		boolean whisperOn = whispersStart >= 0 && gained > 0;
		boolean felledOn = felled > 0 && now - felledAt < 10 * 60_000;
		if (!treeOn && !sweepOn && !whisperOn && !felledOn) return;
		// built every frame: the tree's bar eases as it breaks
		dev.skyglass.ui.Widget w = dev.skyglass.ui.Widget.of("foraging", dev.skyglass.ui.Symbols.TREE, dev.skyglass.ui.Ui.GREEN, "Foraging", 150);
		if (treeOn) w.bar(logOf(tree), tree + " Tree", dev.skyglass.ui.Ui.LABEL, treePct + "%", "", TREE_BAR.to(treePct / 100f, 10f), 0x6BE68A);
		if (felledOn) {
			double fh = (now - felledFrom) / 3_600_000.0;
			w.row("Trees felled", String.valueOf(felled), fh > 0.02 ? Math.round(felled / fh) + "/h" : "");
		}
		if (sweepOn) {
			w.row("Sweep", sweep);
			if (!tough.isEmpty()) w.row(toughType + " toughness", tough);
			if (!logs.isEmpty()) w.row("Logs per hit", logs);
			if (!penalty.isEmpty()) w.row(null, penalty, 0xFFFF6A5C, "", "");
		}
		if (whisperOn) {
			double h = (now - whispersFrom) / 3_600_000.0;
			w.row("Whispers / h", h > 0.01 ? String.format(Locale.ROOT, "%,d", Math.round(gained / h)) : "-");
		}
		w.layout(mc.font).show(g, mc.font, 6, Math.round(g.guiHeight() * 0.36f));
	}
}
