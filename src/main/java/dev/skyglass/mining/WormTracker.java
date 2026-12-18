package dev.skyglass.mining;
import dev.skyglass.SkyGlass;
import dev.skyglass.gui.Titles;
import dev.skyglass.util.Rx;
import dev.skyglass.world.NameCache;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.AllowGame;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.Game;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Display.TextDisplay;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.debug.DebugLog;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.ui.Bands;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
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
		ClientReceiveMessageEvents.ALLOW_GAME.register((AllowGame)(msg, overlay) -> {
			spawnLine(Rx.noCodes(msg.getString()).strip());
			return true;
		});
		ClientReceiveMessageEvents.GAME.register((Game)(msg, overlay) -> {
			if (!overlay && BoardReader.island() == Island.HOLLOWS) {
				String t = Rx.noCodes(msg.getString()).strip();
				if (SCATHA_PET.matcher(t).find()) {
					pets++;
					if (DebugLog.on) {
						DebugLog.hit("chat.WormTracker.pet");
					}

					if (GlassConfig.get().wormTracker) {
						LuckShow.big("SCATHA PET", t.replaceFirst("^PET DROP! ", ""), 16739288, null, 0.0, false);
					}
				}
			}
		});
	}

	private static void tick(Minecraft mc) {
		if (DebugLog.on && mc.player != null) {
			DebugLog.state("mining.WormTracker.active", BoardReader.island() == Island.HOLLOWS, "island " + BoardReader.island());
		}

		if (pendingWorld != null && pendingWorld != mc.level) {
			pendingSince = 0L;
			pendingWorld = null;
			Titles.clearWorm();
		}

		if (mc.player != null && mc.level != null && (pendingSince != 0L || BoardReader.island() == Island.HOLLOWS)) {
			GlassConfig cfg = GlassConfig.get();
			long now = System.currentTimeMillis();
			ticks++;
			if (DebugLog.on) {
				DebugLog.hit("mining.WormTracker.tick");
				if (DebugLog.due("worm")) {
					debug(mc, cfg, now);
				}
			}

			if (ticks % (pendingSince > 0L ? 2 : 10) == 0) {
				look(mc, cfg, now);
			}

			if (ticks % 10 == 0 && BoardReader.island() == Island.HOLLOWS) {
				fishing(mc, cfg);
			}
		}
	}

	/**
	 * The debug recording, once a second in the Crystal Hollows: the switches, the session, every name tag around that looks like a worm
	 * or a Scatha (and how many tags there are at all), and why the card and the board row show or do not.
	 */
	private static void debug(Minecraft mc, GlassConfig cfg, long now) {
		StringBuilder b = new StringBuilder("cfg[wormTracker=" + cfg.wormTracker + " wormFishing=" + cfg.wormFishing + " wormCard=" + cfg.wormCard + " wormCap=" + cfg.wormCap + " boardEnabled=" + cfg.boardEnabled
				+ " boardMining=" + cfg.boardMining + " boardMineExtra=" + cfg.boardMineExtra + "] session[worms=" + worms + " scathas=" + scathas + " pets=" + pets + "] lastSpawn="
				+ (lastSpawn == 0 ? "never" : (now - lastSpawn) / 1000 + "s ago") + " pending=" + (pendingSince > 0 ? (now - pendingSince) + "ms" : "no") + " fishWorms=" + fishWorms);
		int stands = 0, named = 0, like = 0;
		StringBuilder tags = new StringBuilder();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e.distanceToSqr(mc.player) > 48 * 48) continue;
			boolean stand = e instanceof ArmorStand;
			if (stand) stands++;
			String n = e.hasCustomName() ? dev.skyglass.world.NameCache.plain(e) : e instanceof net.minecraft.world.entity.Display.TextDisplay td && td.textRenderState() != null ? td.textRenderState().text().getString() : "";
			if (n.isEmpty()) continue;
			named++;
			String low = n.toLowerCase(java.util.Locale.ROOT);
			if (!low.contains("worm") && !low.contains("scatha")) continue;
			if (like++ < 12) tags.append(String.format(java.util.Locale.ROOT, " [%s \"%s\" %.1fm%s]", net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath(), n,
					Math.sqrt(e.distanceToSqr(mc.player)), stand ? "" : " NOT an armor stand: the tracker does not see it"));
		}
		b.append(" around48[armorStands=").append(stands).append(" named=").append(named).append(" wormLike=").append(like).append(']').append(tags);
		boolean scatha = cfg.wormCard && cfg.wormTracker && lastSpawn > 0, fish = cfg.wormCard && cfg.wormFishing && fishWorms > 0;
		b.append(" card=").append(scatha || fish ? (mc.gui.screen() != null ? "hidden(a screen is open)" : "shown") : "hidden(" + (!cfg.wormCard ? "wormCard is off" : lastSpawn == 0 && fishWorms == 0 ? "no spawn heard, no fishing worms" : "wormTracker / wormFishing off") + ")");
		String row = boardLine();
		b.append(" boardRow=").append(row == null ? "none(" + (!cfg.wormTracker && !cfg.wormFishing ? "both switches off" : lastSpawn == 0 ? "no spawn heard yet" : now - lastSpawn >= 600_000 ? "last spawn over 10 min ago" : "?") + (fishWorms == 0 ? ", no fishing worms" : "") + ")"
				: "\"" + row + "\"" + (cfg.boardEnabled && cfg.boardMining && cfg.boardMineExtra ? "" : " but the board's mining rows are off"));
		DebugLog.log("worm", b.toString());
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

	/** The fishing worms alive around you (1.57.2: the board's fishing rows leave their "Nearby" out while this row says it). */
	public static int fishWorms() {
		return fishWorms;
	}

	/**
	 * (1.57.1) The board's worm row in the Crystal Hollows (the card starts off), or null when there is nothing to show: while you farm
	 * Scathas - a worm came in the last ten minutes - the worms of the session, when the next can come and the Scathas ("5 · next in 12s ·
	 * Scatha 2"); while you fish worms, the ones alive around you ("7/10 around").
	 */
	public static String boardLine() {
		GlassConfig cfg = GlassConfig.get();
		long now = System.currentTimeMillis();
		StringBuilder b = new StringBuilder();
		if (cfg.wormTracker && lastSpawn > 0 && now - lastSpawn < 600_000) {
			long left = COOLDOWN_MS - (now - lastSpawn);
			b.append(worms + scathas).append(left > 0 ? " · next in " + (left + 999) / 1000 + "s" : " · next now").append(" · Scatha ").append(scathas);
		}
		if (cfg.wormFishing && fishWorms > 0) {
			if (b.length() > 0) b.append(" · ");
			b.append(fishWorms).append('/').append(cfg.wormCap).append(" around");
		}
		if (b.length() > 0 && DebugLog.on) DebugLog.hit("mining.WormTracker.boardLine");
		return b.length() == 0 ? null : b.toString();
	}

	/** The card (in the Crystal Hollows, once a worm came or worms swim around you). */
	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (mc.player == null || mc.gui.screen() != null || BoardReader.island() != Island.HOLLOWS) return;
		boolean scatha = cfg.wormCard && cfg.wormTracker && lastSpawn > 0, fish = cfg.wormCard && cfg.wormFishing && fishWorms > 0;
		if (!scatha && !fish) return;
		if (DebugLog.on) DebugLog.hit("mining.WormTracker.render");
		long now = System.currentTimeMillis();
		if (card == null || now - cardAt > 250) { // the card anew four times a second, not every frame
			card = build(cfg, scatha, fish, now);
			card.layout(mc.font);
			cardAt = now;
		}
		Widget w = card;
		int x = 4, y = g.guiHeight() / 3;
		HudLayout.begin(g, "worms", x, y, WIDTH, w.height());
		try {
			w.draw(g, mc.font, x, y);
		} finally {
			HudLayout.end(g);
		}
	}

	private static Widget card;
	private static long cardAt;

	private static final int WIDTH = 160;

	private static Widget build(GlassConfig cfg, boolean scatha, boolean fish, long now) {
		Widget w = Widget.of("worms", scatha ? Signs.PICKAXE : Signs.HOOK, PINK, scatha ? "Scatha farming" : "Worm fishing", WIDTH);
		if (scatha) {
			w.hero(String.valueOf(worms + scathas), worms + scathas == 1 ? "worm" : "worms").heroColor(0xFF000000 | Bands.readable(PINK));
			long left = COOLDOWN_MS - (now - lastSpawn);
			int c = left > 0 ? Hues.MONEY : Hues.GOOD;
			w.bar(null, "Next one can come", Ui.FIELD, left > 0 ? (left + 999) / 1000 + "s" : "now", "", left > 0 ? 1f - left / (float) COOLDOWN_MS : 1f, c).sign(Signs.CLOCK, c);
			w.band(Signs.STAR, "This session", PINK);
			w.row(null, "Scathas", Ui.FIELD, String.valueOf(scathas), "", 0xFF000000 | Hues.MONEY).sign(Signs.STAR);
			if (lastScatha > 0) w.row("Since the last", ago(now - lastScatha)).sign(Signs.HOURGLASS);
			w.row("Worm Membranes", String.valueOf(worms + 4 * scathas)).sign(Signs.BAG); // a Stoneworm drops 1, a Scatha 4
			if (pets > 0) w.row(null, "Scatha pets", Ui.FIELD, String.valueOf(pets), "", 0xFF000000 | Hues.MONEY).sign(Signs.PAW);
		}
		if (fish) {
			if (scatha) w.band(Signs.HOOK, "Worm fishing", Hues.FISHING);
			w.bar(null, "Worms around you", Ui.FIELD, fishWorms + " / " + cfg.wormCap, "", Math.min(1f, fishWorms / (float) cfg.wormCap), Hues.FISHING).sign(Signs.FISH, Hues.FISHING);
		}
		return w;
	}

	private static String ago(long ms) {
		long s = ms / 1000;
		return s >= 60 ? (s / 60) + "m " + (s % 60) + "s" : s + "s";
	}

	private static Object pendingWorld;

	private static final Map<Integer, long[]> SEEN = new HashMap<>();

	private static Object seenIn;

	static final long EARLY_MS = 1500L;

	static final long WAIT_MS = 8000L;

	static boolean spawnMessage(String line) {
		return "You hear the sound of something approaching...".equals(line) || line.equals("You hear the sound of something approaching…");
	}

	static boolean duplicate(long last, long now) {
		return last > 0L && now >= last && now - last < 5000L;
	}

	public static void spawnLine(String line) {
		if (spawnMessage(line) && (BoardReader.onHypixel() || BoardReader.island() == Island.HOLLOWS)) {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level != null && mc.player != null) {
				long now = System.currentTimeMillis();
				if (!duplicate(lastSpawn, now)) {
					if (DebugLog.on) {
						DebugLog.hit("chat.WormTracker.spawn");
					}

					if (sessionStart == 0L) {
						sessionStart = now;
					}

					pendingSince = now;
					lastSpawn = now;
					pendingWorld = mc.level;
					if (GlassConfig.get().wormTracker) {
						alarm("WORM COMING", "Watch for the burrow", 13206090, 1.0F);
					}
				}
			}
		}
	}

	static int kind(String name) {
		String n = name.toLowerCase(Locale.ROOT);
		if (!n.contains("[lvl") && !n.contains("'s ") && !n.contains("shard") && !n.contains("flaming") && !n.contains("water")) {
			return n.contains("scatha") ? 2 : (n.contains("worm") ? 1 : 0);
		} else {
			return 0;
		}
	}

	static boolean fresh(long first, long heard) {
		return first >= heard - 1500L;
	}

	private static String name(Entity e) {
		if (e instanceof ArmorStand) {
			return NameCache.plain(e);
		} else {
			return e instanceof TextDisplay td && td.textRenderState() != null ? Rx.noCodes(td.textRenderState().text().getString()).strip() : "";
		}
	}

	private static void look(Minecraft mc, GlassConfig cfg, long now) {
		if (seenIn != mc.level) {
			seenIn = mc.level;
			SEEN.clear();
		}

		Entity best = null;
		int kind = 0;

		for (Entity e : mc.level
			.getEntities(mc.player, mc.player.getBoundingBox().inflate(40.0), x -> x instanceof ArmorStand && x.hasCustomName() || x instanceof TextDisplay)) {
			int k = kind(name(e));
			if (k != 0) {
				long[] t = SEEN.computeIfAbsent(e.getId(), i -> new long[]{now, now});
				t[1] = now;
				if (pendingSince != 0L
					&& fresh(t[0], pendingSince)
					&& !(e.distanceToSqr(mc.player) > 400.0)
					&& (best == null || e.distanceToSqr(mc.player) < best.distanceToSqr(mc.player))) {
					best = e;
					kind = k;
				}
			}
		}

		SEEN.values().removeIf(tx -> now - tx[1] > 30000L);
		if (pendingSince != 0L) {
			if (best != null) {
				if (DebugLog.on) {
					DebugLog.hit("mining.WormTracker.detect");
					DebugLog.log(
						"worm",
						"detected "
							+ (kind == 2 ? "SCATHA" : "worm")
							+ " from tag \""
							+ name(best)
							+ "\" #"
							+ best.getId()
							+ " "
							+ (now - pendingSince)
							+ "ms after the sound; title shown="
							+ cfg.wormTracker
					);
				}

				pendingSince = 0L;
				if (kind == 2) {
					scathas++;
					lastScatha = now;
					if (cfg.wormTracker) {
						alarm("SCATHA!", "kill it - pet chance", 16739288, 2.0F);
					}
				} else {
					worms++;
					if (cfg.wormTracker) {
						Titles.worm("STONEWORM", "no Scatha this time", 13206090);
					}
				}
			} else if (now - pendingSince >= 8000L) {
				pendingSince = 0L;
				worms++;
				StringBuilder b = new StringBuilder();

				for (Entity ex : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(20.0), x -> name(x).startsWith("[Lv") && !name(x).startsWith("[Lvl"))) {
					if (b.length() < 300) {
						b.append(" \"").append(name(ex)).append('"');
					}
				}

				SkyGlass.LOGGER.info("A worm was heard, but no name of one came. Mobs around:{}", b.length() == 0 ? " none" : b);
			}
		}
	}

	private static void alarm(String title, String sub, int color, float pitch) {
		Titles.worm(title, sub, color);
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			mc.player.playSound((SoundEvent)SoundEvents.NOTE_BLOCK_PLING.value(), 1.0F, pitch);
		}
	}
}
