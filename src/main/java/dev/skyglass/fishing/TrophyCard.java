package dev.skyglass.fishing;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Theme;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.ui.Bands;
import dev.skyglass.ui.Signs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The trophy collection at a glance: every trophy fish (on the Crimson Isle) or trophy frog, its picture, its name and four dots for bronze,
 * silver, gold and diamond - filled for the tiers you have. A tier caught for the first time makes its dot pop and shine.
 */
public final class TrophyCard {
	private TrophyCard() {
	}

	static final String[][] FISH = {{"Blobfish", "BLOBFISH"}, {"Flyfish", "FLYFISH"}, {"Golden Fish", "GOLDEN_FISH"}, {"Gusher", "GUSHER"},
			{"Karate Fish", "KARATE_FISH"}, {"Lava Horse", "LAVA_HORSE"}, {"Mana Ray", "MANA_RAY"}, {"Moldfin", "MOLDFIN"},
			{"Obfuscated 1", "OBFUSCATED_FISH_1"}, {"Obfuscated 2", "OBFUSCATED_FISH_2"}, {"Obfuscated 3", "OBFUSCATED_FISH_3"},
			{"Skeleton Fish", "SKELETON_FISH"}, {"Slugfish", "SLUGFISH"}, {"Soul Fish", "SOUL_FISH"}, {"Steaming-Hot Flounder", "STEAMING_HOT_FLOUNDER"},
			{"Sulphur Skitter", "SULPHUR_SKITTER"}, {"Vanille", "VANILLE"}, {"Volcanic Stonefish", "VOLCANIC_STONEFISH"}};
	static final String[][] FROGS = {{"Common Frog", "COMMON_FROG"}, {"Wetlands Frog", "WETLANDS_FROG"}, {"Reality Hopper", "REALITY_HOPPER"},
			{"Exploding Frog", "EXPLODING_FROG"}, {"Blessed Frog", "BLESSED_FROG"}, {"Sea Frog", "SEA_FROG"}, {"Bullfrog", "BULLFROG"},
			{"Tree Frog", "TREE_FROG"}, {"Cave Frog", "CAVE_FROG"}, {"Highlands Frog", "HIGHLANDS_FROG"}, {"Puddle Jumper", "PUDDLE_JUMPER"}};
	static final String[] TIERS = {"BRONZE", "SILVER", "GOLD", "DIAMOND"};
	static final int[] TIER_COLOR = {0xD0843E, 0xE2EAF6, 0xFFB82E, 0x5CF2FF};
	private static long frogAt, caughtAt;
	private static final Fx.Smooth OPEN = new Fx.Smooth();

	/** A trophy frog was caught: the frog card shows for a while. */
	public static void frog() {
		frogAt = System.currentTimeMillis();
	}

	/** Any trophy was caught: the card opens for a few seconds. */
	public static void caught() {
		caughtAt = System.currentTimeMillis();
	}

	private static ItemStack icon(String id, String fish) {
		// the picture of the best tier you have, else bronze
		for (int t = 3; t >= 0; t--) {
			if (!Trophies.has(fish, TIERS[t]) && t > 0) continue;
			ItemStack s = dev.skyglass.data.Prices.icon(id + "_" + TIERS[t]);
			if (s != null) return s;
		}
		return null;
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.trophyCard || mc.player == null || mc.gui.screen() != null) return;
		long now = System.currentTimeMillis();
		boolean rod = mc.player.getMainHandItem().getItem() instanceof net.minecraft.world.item.FishingRodItem || mc.player.fishing != null;
		boolean fish = BoardReader.island() == Island.CRIMSON && rod;
		boolean frogs = !fish && (now - frogAt < 600_000) && rod;
		if (!fish && !frogs) return;
		draw(g, mc.font, fish, now - caughtAt < 8000 || mc.options.keyShift.isDown());
	}

	static void draw(GuiGraphicsExtractor g, Font font, boolean fish, boolean open) {
		String[][] list = fish ? FISH : FROGS;
		boolean classic = Theme.classic();
		// small (one line with the progress) while you fish; open for a few seconds after a trophy, or while you sneak
		float o = OPEN.to(open ? 1f : 0f, 9f);
		int cols = 2, rowsN = (list.length + 1) / 2, cw = 116, rh = 11;
		int head = classic ? 16 : Bands.HEAD + 3, w = cols * cw + 10, full = head + 4 + rowsN * rh + 4;
		int h = Math.round(head + (full - head) * o);
		int have = 0;
		for (String[] f : list) for (String t : TIERS) if (Trophies.has(f[0], t)) have++;
		// under the fishing card when it is there, else on the left at mid height
		HudLayout.Box under = HudLayout.last("fishing");
		int x = 6, y = under != null && HudLayout.visible("fishing") ? Math.round(under.y() + under.h() + 4) : Math.round(g.guiHeight() * 0.55f);
		HudLayout.begin(g, "trophies", x, y, w, h);
		try {
			int gold = 0xFFD24A, r = GlassConfig.get().cornerRadius <= 0 ? 0 : Math.min(14, GlassConfig.get().cornerRadius + 2);
			Glass.begin();
			try {
				GlassKit.pane(g, x, y, w, h, Math.min(r, h / 2));
				if (!classic) {
					if (h < head + r) Bands.field(g, x, y, w, h, Math.min(r, h / 2), gold, 1f); // closed it is the head alone
					else Bands.head(g, x, y, w, r, gold, 1f);
				}
			} finally {
				Glass.end(g);
			}
			String title = fish ? "Trophy Fish" : "Trophy Frogs", prog = have + "/" + list.length * 4;
			if (classic) {
				g.text(font, title + ":", x + 7, y + 4, 0xFF000000 | Theme.titleColor(0xFFD24A), true);
				g.text(font, prog, x + 11 + font.width(title + ":"), y + 4, Theme.C_VALUE, true);
			} else { // the title, the whole collection as a row of cells, how many
				Signs.begin();
				Signs.draw(Signs.TROPHY, x + 6.5f, y + 5.5f, 9, 0xFFFFFFFF);
				Signs.end(g);
				g.text(font, title, x + 19, y + 6, dev.skyglass.ui.Ui.LABEL, Theme.textShadow());
				g.text(font, prog, x + w - 7 - font.width(prog), y + 6, 0xFF000000 | Bands.NOTE, Theme.textShadow());
				int bx = x + 19 + font.width(title) + 6, bw = x + w - 7 - font.width(prog) - 5 - bx;
				if (bw > 10) Glass.meter(g, bx, y + 9, bw, 2.5f, have / (float) (list.length * 4), gold, 1f);
			}
			if (o < 0.15f) return;
			g.enableScissor(x, y, x + w, y + h);
			for (int i = 0; i < list.length; i++) {
				int cx0 = x + 5 + (i / rowsN) * cw, cy0 = y + head + (classic ? 2 : 3) + (i % rowsN) * rh;
				String name = list[i][0];
				boolean any = false;
				for (String t : TIERS) any |= Trophies.has(name, t);
				ItemStack ic = icon(list[i][1], name);
				g.pose().pushMatrix();
				g.pose().translate(cx0 + 1, cy0);
				g.pose().scale(0.5f, 0.5f);
				g.item(ic != null ? ic : new ItemStack(fish ? Items.TROPICAL_FISH : Items.LILY_PAD), 0, 0);
				g.pose().popMatrix();
				String shown = Glass.ellipsize(font, name, cw - (classic ? 58 : 52));
				if (classic) g.text(font, shown, cx0 + 12, cy0, any ? Theme.C_LABEL : 0xFF8A8A8A, true); // the game's letters only at whole sizes
				else Glass.textScaled(g, font, shown, cx0 + 12, cy0 + 1, 0.85f, any ? 0xFFE4EAF4 : 0xFF6A7486);
				// four dots: bronze, silver, gold, diamond
				for (int t = 0; t < 4; t++) {
					float dx = cx0 + cw - 40 + t * 9 + 3, dy = cy0 + 4;
					boolean got = Trophies.has(name, TIERS[t]);
					long since = Trophies.sinceNew(name, TIERS[t]);
					if (since >= 0 && since < 2500) {
						float q = since / 2500f;
						Fx.sprite(g, Fx.GLOW, dx, dy, 18 + 10 * (1 - q), TIER_COLOR[t], 0.9f * (1 - q));
						float s = q < 0.2f ? 1f + 1.4f * (q / 0.2f) : 1f + 1.4f * Math.max(0f, 1f - (q - 0.2f) / 0.3f);
						Fx.arc(g, dx, dy, 2.2f * s, 2.2f * s, 0, 360, 0xFF000000 | TIER_COLOR[t]);
					} else if (got) {
						Fx.arc(g, dx, dy, 1.6f, 3.2f, 0, 360, 0xFF000000 | TIER_COLOR[t]);
					} else {
						Fx.arc(g, dx, dy, 2.6f, 0.9f, 0, 360, 0x50000000 | TIER_COLOR[t]);
					}
				}
			}
			g.disableScissor();
		} finally {
			HudLayout.end(g);
		}
	}
}
