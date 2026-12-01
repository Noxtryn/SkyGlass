package dev.skyglass.events;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The loot roll (3.4, docs/PARTY-ROLES-PLAN.md P2 - asked for, 1.12.2026): what a rare mob left you is shown like a slot machine. A
 * row of items runs through the middle of the screen for three seconds, slows down and stops with your real loot in the marked slot;
 * then the drop flies into your inventory as always, and its chat line - held back until then - appears.
 * <p>
 * It changes nothing about the loot: the server has decided it before the roll begins, the roll only shows it. The other items in
 * the row are the things the ritual can give - decoration. No background, at most nine item pictures a frame, nothing at all with
 * Effects: Off or with the switch off (Events > Diana > "Loot roll").
 */
public final class DianaRoll {
	private DianaRoll() {
	}

	private static final long ROLL_MS = 3000, STAND_MS = 650;
	private static final int SLOT = 26, SHOWN = 9, STRIP = 46, LAND = STRIP - 5;
	/** What the ritual can leave: the row is made of these. */
	private static final String[] POOL = {"ANCIENT_CLAW", "ENCHANTED_GOLD", "ENCHANTED_ANCIENT_CLAW", "GRIFFIN_FEATHER", "DAEDALUS_STICK", "MINOS_RELIC",
			DianaRewards.CHIMERA, "BRAIN_FOOD", "CROWN_OF_GREED", "SHIMMERING_WOOL", "MANTI_CORE", "FATEFUL_STINGER", "DWARF_TURTLE_SHELMET", "ANTIQUE_REMEDIES",
			"CROCHET_TIGER_PLUSHIE", "WASHED_UP_SOUVENIR", "MYTHOS_FRAGMENT", "ENCHANTED_IRON", "HILT_OF_REVELATIONS", "CRETAN_URN"};

	private static final List<ItemStack> ROW = new ArrayList<>(STRIP);
	private static final Random RND = new Random();
	private static long startAt;
	private static int rgb, lastTick;
	private static String label = "";
	private static Runnable after;

	/** Whether a roll is running (its last moment, when the loot stands still, included). */
	public static boolean active() {
		return startAt > 0 && System.currentTimeMillis() - startAt < ROLL_MS + STAND_MS;
	}

	/**
	 * Until when a chat line is held back: a mob's drop line while its roll runs - it appears when the roll has stopped. 0: show it now.
	 */
	public static long holdUntil(String plain) {
		if (!active() || DianaRewards.mobDrop(plain) == null) return 0;
		return startAt + ROLL_MS + STAND_MS;
	}

	/**
	 * Starts the roll for a loot you got. {@code then} runs when it has stopped (the drop flying in, the title, the tone).
	 *
	 * @return false when no roll is shown (switched off, effects off, one is running, no picture): the caller does it the plain way
	 */
	static boolean start(String id, String name, long amount, int color, Runnable then) {
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		if (!cfg.dianaRoll || Fx.none() || active() || mc.player == null) return false;
		ItemStack won = icon(id);
		if (won == null) return false;
		ROW.clear();
		String before = "";
		for (int i = 0; i < STRIP; i++) {
			if (i == LAND) {
				ROW.add(won);
				continue;
			}
			String pick;
			ItemStack st;
			int tries = 0;
			do { // never the same twice in a row, never the loot itself right beside its slot
				pick = POOL[RND.nextInt(POOL.length)];
				st = icon(pick);
			} while ((st == null || pick.equals(before) || Math.abs(i - LAND) <= 2 && pick.equals(id)) && ++tries < 12);
			before = pick;
			ROW.add(st == null ? new ItemStack(Items.GOLD_NUGGET) : st);
		}
		startAt = System.currentTimeMillis();
		rgb = color & 0xFFFFFF;
		label = "+" + amount + " " + name;
		after = then;
		lastTick = -1;
		return true;
	}

	private static ItemStack icon(String id) {
		ItemStack st = Icons.of(id);
		if (st != null && !st.isEmpty()) return st;
		if (id.equals(DianaRewards.CHIMERA) || id.equals(DianaRewards.LOOTING)) return new ItemStack(Items.ENCHANTED_BOOK);
		if (id.equals(DianaRewards.FEATHER)) return new ItemStack(Items.FEATHER);
		return null;
	}

	/** Called every frame of the HUD (mixin/HudMixin). */
	public static void render(GuiGraphicsExtractor g) {
		if (startAt == 0) return;
		long t = System.currentTimeMillis() - startAt;
		Minecraft mc = Minecraft.getInstance();
		if (t >= ROLL_MS + STAND_MS || mc.player == null) { // it has stopped: the drop flies in, the line appears
			startAt = 0;
			ROW.clear();
			Runnable r = after;
			after = null;
			if (r != null) r.run();
			return;
		}
		if (mc.gui.screen() != null) return; // a menu is open: the roll goes on unseen and ends in time
		int w = g.guiWidth(), h = g.guiHeight();
		float cx = w / 2f, cy = h * 0.40f;
		// where the row stands: it starts fast and comes to rest on the loot (ease out), slot LAND in the middle at the end
		float p = Math.min(1f, t / (float) ROLL_MS), e = 1 - (1 - p) * (1 - p) * (1 - p) * (1 - p);
		float pos = e * LAND; // the slot that is in the middle, as a number with a fraction
		int mid = Math.round(pos);
		if (mid != lastTick && p < 1f) { // a slot passes the mark: a tick, higher towards the end
			lastTick = mid;
			if (GlassConfig.get().luckSounds) mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.18f, 0.9f + 0.9f * p);
		}
		boolean stopped = p >= 1f;
		float pop = stopped ? Math.min(1f, (t - ROLL_MS) / 180f) : 0f;
		int half = SHOWN / 2;
		int x0 = Math.round(cx - (half + 0.5f) * SLOT), x1 = Math.round(cx + (half + 0.5f) * SLOT);
		// the mark: two thin lines above and below the middle slot and its frame in the loot's colour once it stands
		Glass.begin();
		try {
			int mx = Math.round(cx - SLOT / 2f), my = Math.round(cy - SLOT / 2f);
			int line = stopped ? 0xFF000000 | Glass.lighten(rgb, 0.25f) : 0xE6FFFFFF;
			Glass.outline(g, mx, my, SLOT, SLOT, 6, line);
			Glass.round(g, Math.round(cx) - 1, my - 7, 2, 5, 1, line);
			Glass.round(g, Math.round(cx) - 1, my + SLOT + 2, 2, 5, 1, line);
		} finally {
			Glass.end(g);
		}
		g.enableScissor(x0, Math.round(cy - SLOT), x1, Math.round(cy + SLOT));
		for (int i = Math.max(0, mid - half - 1); i <= Math.min(STRIP - 1, mid + half + 1); i++) {
			float dx = (i - pos) * SLOT, far = Math.abs(dx) / (half * SLOT);
			if (far > 1.15f) continue;
			// larger in the middle, smaller towards the ends (an item cannot fade, so it shrinks away)
			float scale = (i == LAND && stopped ? 1.35f + 0.35f * pop : 1.25f) * Math.max(0.25f, 1f - far * far * 0.75f);
			g.pose().pushMatrix();
			g.pose().translate(cx + dx, cy);
			g.pose().scale(scale, scale);
			g.pose().translate(-8, -8);
			g.item(ROW.get(i), 0, 0);
			g.pose().popMatrix();
		}
		g.disableScissor();
		if (stopped && pop > 0.05f) {
			int tw = mc.font.width(label);
			Glass.textScaled(g, mc.font, label, cx - tw * 0.6f, cy + SLOT / 2f + 10, 1.2f, (Math.round(255 * pop) << 24) | Glass.lighten(rgb, 0.2f));
		}
	}
}
