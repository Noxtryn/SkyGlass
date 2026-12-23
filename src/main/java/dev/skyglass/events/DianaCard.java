package dev.skyglass.events;

import static dev.skyglass.events.DianaSolver.*;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Hues;
import dev.skyglass.mmm.MoneyCards;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.data.Prices;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Titles;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static dev.skyglass.events.Diana.*;

/** Diana: the card on the HUD (4.28: out of {@link Diana}). */
public final class DianaCard {
	private DianaCard() {
	}

	// ------------------------------------------------------------------------------------------------ the card

	static dev.skyglass.ui.Widget card;
	static long cardAt;

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		long now = System.currentTimeMillis();
		if (!cfg.diana || mc.player == null || mc.level == null || mc.gui.screen() != null || !inHub()) return;
		syncGuessLevel(mc);
		if (cfg.dianaGuess || cfg.dianaBurrows) renderMarkers(g, mc);
		// Marker visibility must not depend on the loot card's activity timer.
		if (lastAt == 0 || now - lastAt > 600_000) return;
		if (dirty && now - savedAt > 30_000) save();
	}

	/** The spades of the ritual and the Daedalus weapons (21.12.2026). */
	static final java.util.Set<String> SPADES = java.util.Set.of("ANCESTRAL_SPADE", "ARCHAIC_SPADE", "DEIFIC_SPADE");
	static final java.util.Set<String> BLADES = java.util.Set.of("DAEDALUS_BLADE", "DAEDALUS_AXE", "STARRED_DAEDALUS_AXE");
	private static boolean kit;
	private static long kitAt;

	/** Whether these SkyBlock ids hold a spade of the ritual and a Daedalus weapon. */
	static boolean ritualKit(java.util.Collection<String> ids) {
		boolean spade = false, blade = false;
		for (String id : ids) {
			if (SPADES.contains(id)) spade = true;
			if (BLADES.contains(id)) blade = true;
		}
		return spade && blade;
	}

	/** Whether the player carries both right now (the inventory read at most twice a second). */
	static boolean ritualKit(long now) {
		if (now - kitAt < 500 && now >= kitAt) return kit;
		kitAt = now;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return kit = false;
		java.util.List<String> ids = new java.util.ArrayList<>();
		var inv = mc.player.getInventory();
		int max = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			var stack = inv.getItem(i);
			String id = dev.skyglass.data.SbKey.idOf(stack);
			ids.add(id);
			if (SPADES.contains(id)) max = Math.max(max, chainLength(stack));
		}
		Diana.spadeMax = max;
		return kit = ritualKit(ids);
	}

	private static final java.util.regex.Pattern CHAIN_LEN = java.util.regex.Pattern.compile("Maximum Burrow Chain Length:\\s*(\\d+)");

	/** The spade's own longest chain, read from its lore (Erudite's +2 is already in the number Hypixel writes). */
	private static int chainLength(net.minecraft.world.item.ItemStack stack) {
		for (String line : dev.skyglass.data.ItemUtil.lore(stack)) {
			var m = CHAIN_LEN.matcher(line.replaceAll("\u00a7.", ""));
			if (m.find()) try {
				return Integer.parseInt(m.group(1));
			} catch (NumberFormatException ignored) {
			}
		}
		return 0;
	}

	/** The ritual as a money making method: its card stands in {@link dev.skyglass.mmm.MoneyHud} (4.16). */
	public static final dev.skyglass.mmm.Method METHOD = new dev.skyglass.mmm.Method() {
		@Override public String key() {
			return "diana";
		}

		@Override public boolean active(long now) {
			// in the Hub, within ten minutes of the last thing the ritual did - or for as long as its tools are carried (21.12.2026: a pause)
			return GlassConfig.get().diana && lastAt != 0 && inHub() && (now - lastAt <= 600_000 || ritualKit(now));
		}

		@Override public boolean dominant(long now) {
			// 21.12.2026 (asked for): with a spade and a Daedalus weapon in the inventory only the Diana card, never the combat one
			return active(now) && ritualKit(now);
		}

		@Override public long activityAt() {
			return lastAt;
		}

		@Override public dev.skyglass.ui.Widget card(long now, net.minecraft.client.gui.Font font) {
			if (card == null || now - cardAt > (MONEY.counting(now) ? 33 : 1000)) card = build(now, font);
			return card;
		}

		@Override public int[] spot(GuiGraphicsExtractor g) {
			return new int[] {6, Math.round(g.guiHeight() * 0.36f)};
		}
	};


	/** Screen-space ESP: no world-render distance or frustum cutoff. Offscreen targets get directional edge labels. */
	static void renderMarkers(GuiGraphicsExtractor g, Minecraft mc) {
		if (MARKS.isEmpty()) return;
		var cam = mc.gameRenderer.mainCamera();
		var fw = cam.forwardVector();
		var lv = cam.leftVector();
		Vec3 forward = new Vec3(fw.x(), fw.y(), fw.z()).normalize();
		Vec3 right = new Vec3(-lv.x(), -lv.y(), -lv.z()).normalize();
		Vec3 up = right.cross(forward).normalize();
		double fov = cam.getFov();
		if (fov < 5 || fov > 170) fov = mc.options.fov().get();
		int w = g.guiWidth(), h = g.guiHeight();
		if (w < 40 || h < 40) return;
		// Place nearest first; offset overlapping labels vertically without hiding them.
		List<int[]> used = new ArrayList<>();
		List<String> texts = new ArrayList<>(MARKS.size());
		for (int i = 0; i < MARKS.size(); i++) {
			Mark m = MARKS.get(i);
			Vec3 rel = m.labelAt.subtract(cam.position());
			if (m.width < 0) m.width = mc.font.width(m.label);
			DianaEsp.Point p = DianaEsp.project(rel.dot(right), rel.dot(up), rel.dot(forward), fov, w, h, (m.width + 18) / 2.0 + 4);
			String label = m.label;
			int tw = m.width;
			if (p.edge()) {
				String arrow = String.valueOf(p.arrow());
				if (!arrow.equals(m.edgeArrow)) {
					m.edgeArrow = arrow;
					m.edgeLabel = arrow + " " + m.label;
					m.edgeWidth = mc.font.width(m.edgeLabel);
				}
				label = m.edgeLabel;
				tw = m.edgeWidth;
			}
			int x = Math.max(2, Math.min(w - tw - 2, (int) Math.round(p.x()) - tw / 2));
			int y = DianaEsp.freeY(x, tw, (int) Math.round(p.y()) - 4, h, used);
			used.add(new int[] {x - 2, y - 2, x + tw + 2, y + 10});
			texts.add(label);
		}
		dev.skyglass.gui.Glass.begin();
		try {
			for (int[] box : used) dev.skyglass.gui.Glass.rect(g, box[0], box[1], box[2], box[3], 0xB0101622);
		} finally {
			dev.skyglass.gui.Glass.end(g);
		}
		for (int i = 0; i < used.size(); i++) g.text(mc.font, texts.get(i), used.get(i)[0] + 2, used.get(i)[1] + 2, 0xFF000000 | MARKS.get(i).rgb, true);
	}

	static long savedAt;

	static int bright(int rgb) {
		return 0xFF000000 | dev.skyglass.ui.Bands.readable(rgb);
	}

	/** Each rare mob in a colour of its own. */
	static int rareColor(String mob) {
		return switch (mob) {
			case "Minos Inquisitor" -> 0xFFFFAA00;
			case "Sphinx" -> 0xFFFFE35A;
			case "King Minos" -> 0xFFC77DFF;
			default -> 0xFFFF6A5C; // Manticore
		};
	}

	/**
	 * The card (asked for, 1.12.2026): it never starts over - the big number is everything the ritual ever made you (the coins dug out
	 * and every drop at today's price), counting up as a drop pays in, with the profit per hour and the burrows per hour of all your
	 * digging time under it. Every line is all time too. 7.12.2026: in the scoreboard's look - the burrows, the mobs and the loot each under
	 * a band, every line with its symbol and in its own colour.
	 */
	static dev.skyglass.ui.Widget build(long now, Font font) {
		cardAt = now;
		long live = tail(now), allMs = total.activeMs + live; // the clock: what is kept plus the part still running
		boolean paused = playAt == 0 || now - playAt > PAUSE_MS;
		MONEY.update(activeMs + live);
		boolean fx = !dev.skyglass.gui.Fx.none();
		// all time: what was there before this session at today's prices, plus what this session made (that part counts up)
		double before = total.coins - session.coins;
		List<Object[]> loot = new ArrayList<>(); // id, count, value
		for (Map.Entry<String, Long> e : total.loot.entrySet()) {
			if (e.getValue() <= 0) continue;
			double price = dev.skyglass.track.Tracker.price(e.getKey());
			before += price * (e.getValue() - session.loot.getOrDefault(e.getKey(), 0L));
			loot.add(new Object[] {e.getKey(), e.getValue(), price * e.getValue()});
		}
		loot.sort(java.util.Comparator.<Object[], Boolean>comparing(row -> !DianaRewards.FEATHER.equals(row[0]))
				.thenComparing(row -> now - LIT.getOrDefault(row[0], 0L) >= 1_500)
				.thenComparing((a, b) -> Double.compare((Double) b[2], (Double) a[2])));
		String shownSession = MONEY.shownText(now); // moves the number on; its value is read below
		double allTime = before + MONEY.profit(), shown = fx ? before + MONEY.shownValue() : allTime;
		double hours = allMs / 3_600_000.0;
		long secs = allMs / 1000;
		dev.skyglass.ui.Widget w = dev.skyglass.ui.Widget.of("diana", Signs.SHOVEL, GOLD, "Diana", WIDTH)
				.trailing((secs >= 3600 ? secs / 3600 + "h " : "") + (secs / 60 % 60) + "m " + (secs % 60 < 10 ? "0" : "") + secs % 60 + "s" + (paused ? " · paused" : ""));
		float fresh = fx ? MONEY.fresh(now) : 0f;
		w.hero(shown >= 100_000_000 ? Prices.fmt(shown) : dev.skyglass.util.Num.grouped(Math.round(shown)), "coins").heroSign(Signs.COIN)
				.heroColor(dev.skyglass.gui.Glass.lerp(0xFF000000 | MoneyCards.GOLD, 0xFF6BE68A, fresh * 0.8f));
		w.row(null, "Per hour", Ui.FIELD, allMs < 60_000 ? "" : Prices.fmt(allTime / hours), allMs < 60_000 ? "after the first minute" : "all time", 0xFF000000 | Hues.GOOD).sign(Signs.UP, Hues.GOOD);
		if (GlassConfig.get().mmmGoals) {
			float progress = MONEY.shownGoalProgress(fx);
			w.bar(null, "Session goal", MoneyCards.QUIET, Prices.fmt(MONEY.shownGoal(fx)), Math.round(progress * 100) + "%", progress, GOLD).sign(Signs.FLAG, GOLD);
		}
		long flashAt = DianaRewardsFx.flashAt();
		if (flashAt > 0 && now - flashAt < 1500) w.flash(flashAt, GOLD);
		boolean recentDig = now - chainAt < 600_000;
		int chainRow = chainMax > 0 ? chainMax : spadeMax; // 6.2: the spade's own max chain length when the dig line hasn't given one
		w.band(Signs.SHOVEL, "Burrows", Hues.GOOD);
		w.row(null, "Burrows", Ui.FIELD, dev.skyglass.util.Num.grouped(total.burrows), allMs >= 60_000 ? dev.skyglass.util.Num.grouped(Math.round(total.burrows / hours)) + "/h" : "", 0xFF000000 | Hues.GOOD).sign(Signs.SHOVEL);
		// the warp worth taking to the place the way leads to (asked for: shown, with its key)
		if (hint != null && now - hintAt < 2000) w.row(null, "Warp " + hint.name(), 0xFF55E6FF, warpKey(), "saves " + hintSaved + "m").sign(Signs.WARP).lit(hintSince);
		int open = openChains(now);
		if (recentDig && chainRow > 0) {
			int left = Math.max(0, chainRow - chainNow);
			w.bar(null, "Chain", MoneyCards.QUIET, chainNow + "/" + chainRow, left > 0 ? left + " left" : open > 1 ? open + " open" : "row done",
					chainNow / (float) Math.max(1, chainRow), chainNow >= chainRow ? 0xFFD25A : 0x9FE7FF).sign(Signs.CHAIN, chainNow >= chainRow ? 0xFFD25A : 0x9FE7FF);
		}
		w.band(Signs.SKULL, "Mobs", 0xFF8A80);
		w.row(null, "Mobs", Ui.FIELD, dev.skyglass.util.Num.grouped(total.mobs), allMs >= 60_000 ? dev.skyglass.util.Num.grouped(Math.round(total.mobs / hours)) + "/h" : "", 0xFFFF8A80).sign(Signs.SWORD);
		for (String r : RARE) { // the four rare ones, each in its colour: how many, and how many mobs since the last
			long n = total.rare.getOrDefault(r, 0L), since = total.since.getOrDefault(r, 0L);
			if (n == 0 && since == 0 && !r.equals("Minos Inquisitor")) continue;
			w.row(null, r, n > 0 ? rareColor(r) : MoneyCards.QUIET, n + "×", since + " since").sign(Signs.SKULL).lit(LIT.getOrDefault(r, 0L));
		}
		long inqs = total.rare.getOrDefault("Minos Inquisitor", 0L), sinceChim = total.sinceDrop.getOrDefault(DianaRewards.CHIMERA, 0L);
		if (inqs > 0 && sinceChim > 0) w.row(null, "Inqs since Chimera", Ui.FIELD, String.valueOf(sinceChim), "", sinceChim >= 40 ? 0xFFFF6A5C : 0xFFFFD25A).sign(Signs.HOURGLASS);
		w.band(Signs.BAG, "Loot", Hues.MONEY);
		if (total.coins > 0) w.row(null, "Coins dug out", Ui.FIELD, Prices.fmt(total.coins), "", 0xFF000000 | MoneyCards.GOLD).sign(Signs.COIN).lit(LIT.getOrDefault("coins", 0L));
		long crown = dev.skyglass.hud.CrownAvariceHud.equippedCoins();
		if (!GlassConfig.get().crownAvariceHud && crown >= 0) w.row(null, "Crown of Avarice", Ui.FIELD, dev.skyglass.util.Num.grouped(crown), "collected", 0xFFFFD25A).sign(Signs.CROWN);
		// the loot of all time, the most valuable first, each in its rarity's colour
		int max = Math.max(3, GlassConfig.get().profitItems), shownRows = 0, rest = 0;
		double restValue = 0;
		for (Object[] l : loot) {
			String id = (String) l[0];
			double value = (Double) l[2];
			if (shownRows >= max) {
				rest++;
				restValue += value;
				continue;
			}
			shownRows++;
			String name = lootName(id, NAMES.get(id));
			int rgb = dev.skyglass.data.Rarity.rgbOf(Icons.tier(id), 0xFFC94A);
			w.item(Icons.of(id), Icons.clean(name), bright(rgb), value >= 1 ? Prices.fmt(value) : "-", dev.skyglass.util.Num.grouped((Long) l[1]) + "×", 0xFF000000 | Hues.COINS)
					.share(allTime > 0 ? value / allTime : 0).lit(LIT.getOrDefault(id, 0L));
		}
		if (rest > 0) w.row(null, "+ " + rest + " · /sg diana stats", dev.skyglass.ui.Ui.SECONDARY,
				restValue >= 1 ? Prices.fmt(restValue) : "", "", dev.skyglass.ui.Ui.SECONDARY);
		List<String> parts = new ArrayList<>();
		if (total.bestMf > 0) parts.add("best MF " + total.bestMf + "% (" + total.bestMfItem + ")");
		if (session.burrows > 0) parts.add("this session " + dev.skyglass.util.Num.grouped(session.burrows) + " burrows, " + Prices.fmt(MONEY.profit()));
		if (!parts.isEmpty()) w.foot(String.join(" · ", parts));
		return w.layout(font);
	}

	static void save() {
		dirty = false;
		savedAt = System.currentTimeMillis();
		if (file == null) return;
		try {
			Saved sv = new Saved();
			sv.total = total;
			sv.eventBase = eventBase;
			sv.eventLastAt = eventLastAt;
			sv.past = past;
			dev.skyglass.util.Saver.write(file, GSON.toJson(sv)); // the text here, the disk elsewhere
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Diana numbers could not be saved: {}", e.toString());
		}
	}

	/** Writes the all-time numbers now (the game is closing). */
	public static void flush() {
		if (playAt > 0) { // the running part of the clock goes into the kept time
			long add = tail(System.currentTimeMillis());
			activeMs += add;
			total.activeMs += add;
			playAt = 0;
			dirty = true;
		}
		if (dirty) save();
		dev.skyglass.util.Saver.flush();
	}
}
