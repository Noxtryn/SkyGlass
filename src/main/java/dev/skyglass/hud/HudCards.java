package dev.skyglass.hud;

import dev.skyglass.SkyGlass;
import dev.skyglass.gui.Glass;
import dev.skyglass.pace.Cost;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Everything SkyGlass draws on the HUD above the vanilla sidebar's place, in drawing order (4.15: before, one long list in the mixin,
 * where one card that threw took the whole frame with it). Each is drawn on its own: a card that fails is skipped for that frame, and
 * after the third failure it stays off until the next start - the log says which one.
 * <p>
 * The list is built once; drawing it allocates nothing.
 */
public final class HudCards {
	private HudCards() {
	}

	static final int TRIES = 3;

	static final class Card {
		final String name;
		final Consumer<GuiGraphicsExtractor> draw;
		final Cost.Part cost;
		int failures;

		Card(String name, Consumer<GuiGraphicsExtractor> draw) {
			this.name = name;
			this.draw = draw;
			cost = Cost.part(Cost.Kind.HUD, name);
		}

		/** Draws it unless it failed too often. True when it failed just now. */
		boolean draw(GuiGraphicsExtractor g) {
			if (failures >= TRIES) return false;
			long t = Cost.measured() ? System.nanoTime() : 0;
			try {
				draw.accept(g);
				return false;
			} catch (RuntimeException | LinkageError e) {
				failures++;
				SkyGlass.LOGGER.warn("HUD card \"{}\" could not be drawn{}", name, failures >= TRIES ? " - it stays off until the next start" : "", e);
				dev.skyglass.debug.DebugLog.error("hud.HudCards:" + name, e);
				return true;
			} finally {
				if (t != 0) cost.add(System.nanoTime() - t);
			}
		}
	}

	private static final class List {
		static final Card[] ALL = {
				new Card("stats", dev.skyglass.gui.StatsHud::render),
				new Card("bestiary", dev.skyglass.board.BestiaryHud::render),
				new Card("crimson reputation", dev.skyglass.board.CrimsonReputation::render),
				new Card("route", dev.skyglass.nav.Route::renderHud),
				new Card("ghost race", dev.skyglass.race.Ghost::render),
				new Card("navigator", dev.skyglass.nav.Navigator::renderHud),
				new Card("minimap", dev.skyglass.map.MiniMap::render), // under the others: it is there all the time
				new Card("hollows map", dev.skyglass.mining.HollowsMap::render),
				new Card("commissions", dev.skyglass.mining.CommissionHud::render),
				new Card("shaft pity", dev.skyglass.board.ShaftPityHud::render),
				new Card("tracker", dev.skyglass.track.TrackerCard::render),
				new Card("titles", dev.skyglass.gui.Titles::render),
				new Card("trophy show", dev.skyglass.fishing.TrophyShow::render),
				new Card("bite", dev.skyglass.fishing.BiteRing::render),
				new Card("rare catch", dev.skyglass.fishing.RareCatchFx::render),
				new Card("trophy card", dev.skyglass.fishing.TrophyCard::render),
				new Card("sacks", dev.skyglass.data.Sacks::render),
				new Card("ironman", dev.skyglass.planner.Ironman::render),
				new Card("ghosts", dev.skyglass.combat.Ghosts::render),
				new Card("cold", dev.skyglass.mining.ColdMeter::render), // frost at the edges, under the cards
				new Card("pickaxe ability", dev.skyglass.mining.PickaxeAbility::render),
				new Card("break timer", dev.skyglass.mining.BreakTimer::render),
				new Card("boss timer", dev.skyglass.dungeon.BossFights::render),
				new Card("beach ball", dev.skyglass.seal.BeachView::render),
				new Card("powder chests", dev.skyglass.mining.PowderChests::renderCount),
				new Card("worms", dev.skyglass.mining.WormTracker::render),
				new Card("nucleus", dev.skyglass.mining.NucleusHelper::render),
				new Card("kings", dev.skyglass.mining.KingTalisman::render),
				new Card("mining effects", dev.skyglass.mining.MiningFx::render),
				new Card("damage numbers", dev.skyglass.combat.DamageNumbers::render),
				new Card("shards", dev.skyglass.foraging.Shards::render),
				new Card("diana", dev.skyglass.events.DianaCard::render),
				new Card("money making", dev.skyglass.mmm.MoneyHud::render),
				new Card("crown", dev.skyglass.hud.CrownAvariceHud::render),
				new Card("now playing", dev.skyglass.hud.NowPlaying::render),
				new Card("live player", dev.skyglass.hud.PlayerHud::render),
				new Card("shuriken", dev.skyglass.events.DianaMobs::renderShuriken),
				new Card("loot roll", dev.skyglass.events.DianaRoll::render),
				new Card("moments", dev.skyglass.gui.LuckShow::render),
				new Card("drop flight", dev.skyglass.gui.DropFly::render),
				new Card("ghost money", dev.skyglass.combat.GhostMoney::render),
				new Card("end", dev.skyglass.combat.EndHud::render),
				new Card("sea creatures", dev.skyglass.fishing.SeaCreatures::render),
				new Card("pet", dev.skyglass.hud.PetHud::render),
				new Card("agent pet", dev.skyglass.ai.AgentPet::render),
				new Card("deployables", dev.skyglass.combat.Deployables::render),
				new Card("extra parts", dev.skyglass.Addons::render),
				new Card("farming", dev.skyglass.garden.FarmingHud::render),
				new Card("crop milestone", dev.skyglass.garden.GardenHud::renderMilestone), // 6.12.2026, asked for: the Garden's cards
				new Card("pests", dev.skyglass.garden.GardenHud::renderPests),
				new Card("contest", dev.skyglass.garden.GardenHud::renderContest),
				new Card("farming weight", dev.skyglass.garden.GardenHud::renderWeight),
				new Card("visitors", dev.skyglass.garden.GardenHud::renderVisitors),
				new Card("composter", dev.skyglass.garden.GardenHud::renderComposter),
				new Card("slayer", dev.skyglass.combat.SlayerHelper::render),
				new Card("foraging", dev.skyglass.foraging.Foraging::render),
				new Card("safari", dev.skyglass.foraging.SafariRun::render),
				new Card("lasso", dev.skyglass.foraging.LassoHud::render),
				new Card("hoppity", dev.skyglass.events.Hoppity::render),
		};
	}

	/** The scoreboard, measured like the cards. True when it took vanilla's place. */
	public static boolean board(GuiGraphicsExtractor g) {
		if (!Cost.measured()) return dev.skyglass.board.BoardOverlay.render(g);
		long t = System.nanoTime();
		try {
			return dev.skyglass.board.BoardOverlay.render(g);
		} finally {
			Cost.part(Cost.Kind.HUD, "scoreboard").add(System.nanoTime() - t);
		}
	}

	public static void render(GuiGraphicsExtractor g) {
		dev.skyglass.gui.Theme.hud = true; // over the world: Classic draws without glass
		try {
			for (Card c : List.ALL) {
				if (c.draw(g)) Glass.abort(); // a card that failed inside a batch must not swallow the next ones
			}
		} finally {
			dev.skyglass.gui.Theme.hud = false;
		}
	}
}
