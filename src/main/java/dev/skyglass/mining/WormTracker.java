package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Widget;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;

/**
 * Worms and Scathas of the Crystal Hollows (1.56.0) - for Scatha farming: when a worm comes ("You hear the sound of something
 * approaching...", 1 in 600 Hard Stone, 30 s apart, a fifth of them Scathas), a pop says which it is (SCATHA big and pink, a Stoneworm
 * small); a card counts worms and Scathas of the session, the time
 * since the last Scatha and until the next spawn can come, and the Scatha pets that dropped. And for worm membrane fishing: how many worms
 * are alive around you, with a title when there are as many as you set (time to kill them all at once).
 */
public final class WormTracker {
	private WormTracker() {
	}

	private static final String SPAWN = "You hear the sound of something approaching...";
	private static final Pattern SCATHA_PET = Pattern.compile("^PET DROP! Scatha\\b");
	/** The time between two worm spawns (the game's cooldown; the card counts it down). */
	static final long COOLDOWN_MS = 30_000;
	private static final int PINK = 0xFF6BD8, WORM = 0xC9824A;

	private static int worms, scathas, pets;
	private static long lastSpawn, lastScatha, sessionStart;
	/** A spawn was heard: which kind it is shows a moment later (the name above the mob). */
	private static long pendingSince;
	/** The worm names already around when the spawn was heard: the new one is the one not among them. */
	private static final java.util.Set<Integer> BEFORE = new java.util.HashSet<>();
	private static int ticks;
	/** Fishing: the worms alive around you, and whether the cap title was shown for this batch. */
	private static int fishWorms;
	private static boolean capShown;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(WormTracker::tick);
		ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
			if (overlay || BoardReader.island() != Island.HOLLOWS) return;
			String t = msg.getString().replaceAll("§.", "").strip();
			if (t.equals(SPAWN)) {
				long now = System.currentTimeMillis();
				if (sessionStart == 0) sessionStart = now;
				lastSpawn = now;
				pendingSince = now;
				BEFORE.clear();
				Minecraft mc = Minecraft.getInstance();
				if (mc.player != null && mc.level != null)
					for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(32), x -> x instanceof ArmorStand && x.hasCustomName())) {
						String n = dev.skyglass.world.NameCache.plain(e);
						if (n.contains("Scatha") || n.toLowerCase(java.util.Locale.ROOT).contains("worm")) BEFORE.add(e.getId());
					}
			} else if (SCATHA_PET.matcher(t).find()) {
				pets++;
				if (GlassConfig.get().wormTracker) LuckShow.big("SCATHA PET", t.replaceFirst("^PET DROP! ", ""), PINK, null, 0, false);
			}
		});
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null || BoardReader.island() != Island.HOLLOWS) return;
		GlassConfig cfg = GlassConfig.get();
		long now = System.currentTimeMillis();
		ticks++;
		if (pendingSince > 0 && now - pendingSince < 4000 && ticks % 2 == 0) { // which one came: the name above the new mob
			for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(16), x -> x instanceof ArmorStand && x.hasCustomName())) {
				if (BEFORE.contains(e.getId())) continue; // was there before the sound: an older one
				String n = dev.skyglass.world.NameCache.plain(e);
				// the Worm is called Stoneworm since August 2026; the fishing worms are not these
				boolean scatha = n.contains("Scatha"), worm = !scatha && n.toLowerCase(java.util.Locale.ROOT).contains("worm") && !n.contains("Flaming") && !n.contains("Water");
				if (!scatha && !worm) continue;
				pendingSince = 0;
				if (scatha) {
					scathas++;
					lastScatha = now;
					if (cfg.wormTracker) LuckShow.alert("SCATHA!", "kill it - pet chance", PINK);
				} else {
					worms++;
					if (cfg.wormTracker) LuckShow.say("Stoneworm", WORM);
				}
				break;
			}
		} else if (pendingSince > 0 && now - pendingSince >= 4000) { // heard but not seen: still a spawn
			pendingSince = 0;
			worms++;
		}
		if (ticks % 10 == 0) fishing(mc, cfg);
	}

	/** Worm membrane fishing: the worms alive within 30 blocks, and a title when the set number is reached. */
	private static void fishing(Minecraft mc, GlassConfig cfg) {
		int n = 0;
		AABB box = mc.player.getBoundingBox().inflate(30);
		for (Entity e : mc.level.getEntities(mc.player, box, x -> x instanceof ArmorStand && x.hasCustomName())) {
			String s = dev.skyglass.world.NameCache.plain(e);
			if ((s.contains("Flaming Worm") || s.contains("Water Worm")) && s.contains("❤")) n++;
		}
		fishWorms = n;
		if (!cfg.wormFishing) return;
		if (n >= cfg.wormCap && !capShown) {
			capShown = true;
			dev.skyglass.gui.Titles.show("WORM CAP", n + " worms alive - kill them all now", 0xFF8A3C);
		}
		if (n < cfg.wormCap / 2) capShown = false;
	}

	/** The card (in the Crystal Hollows, once a worm came or worms swim around you). */
	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (mc.player == null || mc.gui.screen() != null || BoardReader.island() != Island.HOLLOWS) return;
		boolean scatha = cfg.wormCard && cfg.wormTracker && lastSpawn > 0, fish = cfg.wormCard && cfg.wormFishing && fishWorms > 0;
		if (!scatha && !fish) return;
		long now = System.currentTimeMillis();
		if (card == null || now - cardAt > 250) { // the card anew four times a second, not every frame
			card = build(cfg, scatha, fish, now);
			card.layout(mc.font);
			cardAt = now;
		}
		Widget w = card;
		int x = 4, y = g.guiHeight() / 3;
		HudLayout.begin(g, "worms", x, y, 150, w.height());
		try {
			w.draw(g, mc.font, x, y);
		} finally {
			HudLayout.end(g);
		}
	}

	private static Widget card;
	private static long cardAt;

	private static Widget build(GlassConfig cfg, boolean scatha, boolean fish, long now) {
		Widget w = Widget.of("worms", Symbols.PICKAXE, PINK, scatha ? "Scatha farming" : "Worm fishing", 150);
		if (scatha) {
			w.hero(String.valueOf(worms + scathas), worms + scathas == 1 ? "worm" : "worms");
			w.row("Scathas", String.valueOf(scathas));
			w.row("Worm Membranes", String.valueOf(worms + 4 * scathas)); // a Stoneworm drops 1, a Scatha 4
			if (lastScatha > 0) w.row("Since the last Scatha", ago(now - lastScatha));
			long left = COOLDOWN_MS - (now - lastSpawn);
			w.bar("Next one can come", left > 0 ? (left + 999) / 1000 + "s" : "now", left > 0 ? 1f - left / (float) COOLDOWN_MS : 1f);
			if (pets > 0) w.row("Scatha pets", String.valueOf(pets));
		}
		if (fish) w.bar("Worms around you", fishWorms + " / " + cfg.wormCap, Math.min(1f, fishWorms / (float) cfg.wormCap));
		return w;
	}

	private static String ago(long ms) {
		long s = ms / 1000;
		return s >= 60 ? (s / 60) + "m " + (s % 60) + "s" : s + "s";
	}
}
