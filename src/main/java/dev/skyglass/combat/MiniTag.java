package dev.skyglass.combat;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.LuckShow;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;

/**
 * Tag every slayer miniboss once (1.57.12, asked for - the Park: Howling Cave and its other areas). Every miniboss near you, whoever
 * spawned it, gets a one-second title when it comes and glows through walls until you have hit it once. Your first hit plays a bright
 * note and its glow goes; a second hit on the same one plays a low note ("wrong - that one is done"). It only shows and tells: it never
 * aims, moves or hits for you. Only what is loaded around you counts, so it is always the area you are in.
 */
public final class MiniTag {
	private MiniTag() {
	}

	private static final int COLOR = 0xFFA030;
	private static final double RANGE = 64;

	/** One miniboss: its name, its tag and body, and how often you hit it. */
	private static final class Mini {
		final String name;
		final int tag;
		int hits;

		Mini(String name, int tag) {
			this.name = name;
			this.tag = tag;
		}
	}

	/** By the body's entity id. */
	private static Int2ObjectOpenHashMap<Mini> minis = new Int2ObjectOpenHashMap<>();
	private static int ticks;
	private static long titleAt;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(MiniTag::tick);
	}

	private static boolean here() {
		return GlassConfig.get().miniTag && BoardReader.island() == Island.PARK;
	}

	private static void tick(Minecraft mc) {
		if (++ticks % 5 != 0) return; // four times a second
		if (mc.player == null || mc.level == null || !here()) {
			if (!minis.isEmpty()) minis = new Int2ObjectOpenHashMap<>();
			return;
		}
		Int2ObjectOpenHashMap<Mini> next = new Int2ObjectOpenHashMap<>();
		String fresh = null;
		for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(RANGE), x -> x instanceof ArmorStand && x.hasCustomName())) {
			String tag = dev.skyglass.world.NameCache.plain(e);
			if (tag.indexOf('❤') < 0) continue; // a mob's tag carries its health
			String name = null;
			for (String m : Alerts.MINIBOSSES) {
				if (tag.contains(m)) {
					name = m;
					break;
				}
			}
			if (name == null) continue;
			Entity body = MobEsp.under(mc, e);
			if (body == null || dev.skyglass.world.EspLive.gone(body)) continue;
			Mini old = minis.get(body.getId());
			if (old == null) {
				old = new Mini(name, e.getId());
				fresh = name;
			}
			next.put(body.getId(), old);
		}
		minis = next;
		long now = System.currentTimeMillis();
		if (fresh != null && now - titleAt > 1200) { // one title per moment, also when several come at once
			titleAt = now;
			if (dev.skyglass.gui.Fx.none()) dev.skyglass.gui.Titles.showInstant("MINI-BOSS", fresh, COLOR);
			else LuckShow.alert("MINI-BOSS", fresh, COLOR);
			mc.player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.7f, 1.4f);
		}
	}

	/** From MinecraftMixin, your left click on an entity: the first hit on a miniboss is right, a second one is wrong. */
	public static void onAttack(Entity e) {
		if (e == null || minis.isEmpty()) return;
		Mini m = minis.get(e.getId());
		if (m == null) { // the click may land on the name tag
			for (Mini x : minis.values()) {
				if (x.tag == e.getId()) {
					m = x;
					break;
				}
			}
		}
		if (m == null) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		m.hits++;
		if (m.hits == 1) mc.player.playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.9f, 1.8f); // done
		else mc.player.playSound(SoundEvents.NOTE_BLOCK_BASS.value(), 1f, 0.6f); // already done
	}

	/** A miniboss you have not hit yet glows (-1: not one, or done). */
	public static int glowColor(Entity e) {
		if (minis.isEmpty()) return -1;
		Mini m = minis.get(e.getId());
		return m != null && m.hits == 0 ? COLOR : -1;
	}
}
