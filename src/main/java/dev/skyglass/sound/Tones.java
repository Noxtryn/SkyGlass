package dev.skyglass.sound;

import dev.skyglass.board.BoardReader;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.mining.PityBlock;
import dev.skyglass.ui.Flow;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.sounds.SoundEvents;

/**
 * Every sound SkyGlass makes goes through here (SkyGlass 7, phase 3). The features still say which of the game's sounds they mean, at which
 * pitch; with SkyGlass's own sounds on, the one that says the same is heard instead ({@link #of}), so a melody stays a melody and off
 * brings back exactly what was. Each feature's own sound switch decides as before. What counts a beat (Fire Freeze, Livid, the break timer) keeps the game's.
 */
public final class Tones {
	private Tones() {
	}

	private static final class Table {
		static final Map<SoundEvent, Tone> OWN = Map.ofEntries(
				Map.entry(SoundEvents.UI_BUTTON_CLICK.value(), Tone.TICK),
				Map.entry(SoundEvents.EXPERIENCE_ORB_PICKUP, Tone.PICK),
				Map.entry(SoundEvents.AMETHYST_BLOCK_CHIME, Tone.GLINT),
				Map.entry(SoundEvents.NOTE_BLOCK_BASS.value(), Tone.NO),
				Map.entry(SoundEvents.NOTE_BLOCK_BELL.value(), Tone.NEWS),
				Map.entry(SoundEvents.NOTE_BLOCK_CHIME.value(), Tone.READY),
				Map.entry(SoundEvents.PLAYER_LEVELUP, Tone.DONE),
				Map.entry(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, Tone.RARE),
				Map.entry(SoundEvents.NOTE_BLOCK_PLING.value(), Tone.ALERT));
	}

	/** The own sound in the place of this one of the game's; null: there is none, the game's is played. */
	static Tone of(SoundEvent s) {
		return Table.OWN.get(s);
	}

	/** What a feature wants to be heard. */
	public static void play(SoundEvent s, float volume, float pitch) {
		Tone t = GlassConfig.get().tones ? of(s) : null;
		if (t != null) sound(t, volume, pitch);
		else {
			var player = Minecraft.getInstance().player;
			if (player != null) player.playSound(s, volume, pitch);
		}
	}

	/** A switch, a window: nothing without SkyGlass's own sounds, where the game has none for it. */
	public static void touch(Tone t) {
		if (GlassConfig.get().tones) sound(t, 1f, 1f);
	}

	/** One of them to hear how the chosen pack sounds, whatever else is off. */
	public static void sample(Tone t) {
		if (GlassConfig.get().tones) sound(t, 1f, 1f);
	}

	/** From one screen to the next (mixin/GuiMixin): a window of SkyGlass opens or closes. */
	public static void screen(Screen from, Screen to) {
		if (from == to) return;
		if (Flow.own(to)) {
			if (from == null || !Flow.own(from)) touch(Tone.OPEN);
			else touch(Tone.TICK);
		} else if (to == null && Flow.own(from)) touch(Tone.CLOSE);
	}

	private static final float GEM_VOLUME = 0.78f;
	static final java.util.List<SoundEvent> GEMS = java.util.stream.Stream.of("gemstone_break", "gemstone_break_low", "gemstone_break_mid", "gemstone_break_high")
			.map(path -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("skyglass", path))).toList();
	/** How a gemstone can break (1.1.2027): four strokes of each, all but the kick without bass and in tune with the chain's climb. */
	private static final String[] GEM_KEYS = {"crystal", "thock", "kick", "glass", "marble", "bubble", "drop", "chime", "ice", "wood"};
	public static final String[] GEM_NAMES = {"Crystal", "Thock", "Kick", "Glass", "Marble", "Bubble", "Drop", "Chime", "Ice", "Wood"};
	private static final int KICK = 2;
	static final java.util.List<java.util.List<SoundEvent>> STYLES = java.util.Arrays.stream(GEM_KEYS).map(k -> k.equals("kick") ? GEMS : four("gem_" + k)).toList();
	/** The one this mineshaft brought, -1: the one you chose. */
	private static int rolled = -1;
	private static final java.util.List<Integer> BAG = new java.util.ArrayList<>();

	private static java.util.List<SoundEvent> four(String name) {
		return java.util.stream.IntStream.rangeClosed(1, 4).mapToObj(i -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("skyglass", name + "_" + i))).toList();
	}

	private static java.util.List<SoundEvent> gems() {
		return STYLES.get(playing(GlassConfig.get()));
	}

	static int playing(GlassConfig c) {
		return c.gemSoundShafts && rolled >= 0 ? rolled : gemStyle(c);
	}

	/** You came into another mineshaft: another break, each once before one comes again. */
	public static void nextGem() {
		GlassConfig c = GlassConfig.get();
		if (c.gemSoundShafts) rolled = draw(BAG, playing(c), java.util.concurrent.ThreadLocalRandom.current());
	}

	static int draw(java.util.List<Integer> bag, int now, java.util.random.RandomGenerator random) {
		if (bag.isEmpty()) for (int i = 0; i < GEM_KEYS.length; i++) if (i != KICK) bag.add(i);
		int at = random.nextInt(bag.size());
		if (bag.get(at) == now && bag.size() > 1) at = (at + 1) % bag.size();
		if (bag.get(at) != now) return bag.remove(at);
		bag.clear(); // only the one that plays was left
		return draw(bag, now, random);
	}

	public static int gemStyle(GlassConfig c) {
		return Math.max(0, java.util.Arrays.asList(GEM_KEYS).indexOf(c.gemSound));
	}

	/** Chosen in the settings: heard at once. */
	public static void gemStyle(GlassConfig c, int i) {
		c.gemSound = GEM_KEYS[Math.floorMod(i, GEM_KEYS.length)];
		rolled = -1;
		sampleGemstone();
	}

	/** What happens while you mine, besides the break itself: a mark of the chain, an empty vein, a corpse you opened. */
	public enum Mining {
		MARK, VEIN, CORPSE;

		final SoundEvent event = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("skyglass", "mining_" + name().toLowerCase(java.util.Locale.ROOT)));
	}

	public static void mining(Mining m, float pitch) {
		GlassConfig c = GlassConfig.get();
		if (!c.tones || !c.miningFxSounds || c.toneVolume <= 0.005f) return;
		float v = 0.6f * c.toneVolume, p = Math.max(0.5f, Math.min(2f, pitch));
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(m.event, p, v)); // #mc<26.4
		//#mc26.4 Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.core.Holder.direct(m.event), p, v));
	}

	private static int preview;

	/** All four once in each group, with no repeat across groups. The preview has its own fixed order. */
	static final class Variants {
		private final int[] order = java.util.stream.IntStream.range(0, GEMS.size()).toArray();
		private int cursor = order.length, previous = -1;

		int next(java.util.random.RandomGenerator random) {
			if (cursor == order.length) {
				for (int i = order.length - 1; i > 0; i--) {
					int j = random.nextInt(i + 1);
					int swap = order[i];
					order[i] = order[j];
					order[j] = swap;
				}
				if (order[0] == previous) {
					order[0] = order[1];
					order[1] = previous;
				}
				cursor = 0;
			}
			previous = order[cursor++];
			return previous;
		}
	}

	private static final Variants VARIANTS = new Variants();

	/** A confirmed block change and its break effect can arrive in either order. */
	static final class Breaks {
		// At most one new target per tick. Keep the last half second across aim changes.
		private final BlockPos[] positions = new BlockPos[12];
		private final long[] seen = new long[positions.length], played = new long[positions.length];
		private int cursor;
		private Object world;

		void world(Object level) {
			if (world == level) return;
			world = level;
			java.util.Arrays.fill(positions, null);
		}

		private int slot(BlockPos pos) {
			for (int i = 0; i < positions.length; i++) if (pos.equals(positions[i])) return i;
			return -1;
		}

		void aim(BlockPos pos, long now) {
			int i = slot(pos);
			if (i < 0) {
				i = cursor;
				cursor = (cursor + 1) % positions.length;
				positions[i] = pos.immutable();
				played[i] = -1;
			}
			seen[i] = now;
		}

		boolean recent(BlockPos pos, long now) {
			int i = slot(pos);
			return i >= 0 && now >= seen[i] && now - seen[i] <= 500;
		}

		boolean first(BlockPos pos, long now) {
			int i = slot(pos);
			if (i < 0) {
				aim(pos, now);
				i = slot(pos);
			}
			if (played[i] >= 0 && now - played[i] < 500) return false;
			played[i] = now;
			return true;
		}
	}

	private static final Breaks BREAKS = new Breaks();

	public static void mining(Minecraft mc) {
		BREAKS.world(mc.level);
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.tones || !cfg.gemstoneSound || cfg.toneVolume <= 0 || mc.player == null || mc.level == null) return;
		if (mc.gui.screen() != null || !mc.options.keyAttack.isDown() || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
		BlockPos pos = hit.getBlockPos();
		BlockState state = mc.level.getBlockState(pos);
		if (dev.skyglass.mining.GemColors.ofState(state) >= 0 && PityBlock.gemstone(state, BoardReader.island(), pos.getZ()))
			BREAKS.aim(pos, System.currentTimeMillis());
	}

	/** Server replacement can follow a switch to the next block or release of the attack key. */
	public static void replaced(BlockPos pos, BlockState state) {
		if (!state.isAir() && !state.is(net.minecraft.world.level.block.Blocks.BEDROCK)) return;
		long now = System.currentTimeMillis();
		if (BREAKS.world == Minecraft.getInstance().level && BREAKS.recent(pos, now)) playGem(pos, now);
	}

	/** Also catch instant breaks before the first mining tick. */
	public static void gemstone(BlockPos pos, BlockState state) {
		if (dev.skyglass.mining.GemColors.ofState(state) < 0) return;
		Minecraft mc = Minecraft.getInstance();
		BREAKS.world(mc.level);
		long now = System.currentTimeMillis();
		if (!BREAKS.recent(pos, now)) {
			if (!mc.options.keyAttack.isDown() || !(mc.hitResult instanceof BlockHitResult hit)
					|| hit.getType() != HitResult.Type.BLOCK || !pos.equals(hit.getBlockPos())) return;
			if (!PityBlock.gemstone(state, BoardReader.island(), pos.getZ())) return;
		}
		playGem(pos, now);
	}

	/** Only replace a vanilla glass break at our own gemstone. A delayed sound may follow the block update. */
	public static boolean replaceGlass(SoundInstance sound) {
		if (sound.isRelative() || sound.getSource() != SoundSource.BLOCKS || !sound.getIdentifier().getNamespace().equals("minecraft")) return false;
		Minecraft mc = Minecraft.getInstance();
		if (!mc.isSameThread() || mc.level == null || BREAKS.world != mc.level) return false;
		BlockPos pos = BlockPos.containing(sound.getX(), sound.getY(), sound.getZ());
		long now = System.currentTimeMillis();
		return BREAKS.recent(pos, now) && playGem(pos, now);
	}

	private static boolean playGem(BlockPos pos, long now) {
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		BREAKS.world(mc.level);
		if (!cfg.tones || !cfg.gemstoneSound || cfg.toneVolume <= 0 || mc.level == null || mc.player == null || mc.gui.screen() != null) return false;
		if (BREAKS.first(pos, now)) {
			int index = VARIANTS.next(java.util.concurrent.ThreadLocalRandom.current());
			mc.level.playLocalSound(pos, gems().get(index), SoundSource.BLOCKS, GEM_VOLUME * cfg.toneVolume, playing(cfg) == KICK ? 1f : dev.skyglass.mining.GemRush.climb(), false);
		}
		return true;
	}

	public static void sampleGemstone() {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (mc.level != null && mc.player != null && cfg.tones && cfg.gemstoneSound && cfg.toneVolume > 0) {
			mc.level.playLocalSound(mc.player.blockPosition(), gems().get(preview), SoundSource.BLOCKS, GEM_VOLUME * cfg.toneVolume, 1f, false);
			preview = (preview + 1) % GEMS.size();
		}
	}

	private static final Gate GATE = new Gate();

	private static void sound(Tone t, float volume, float pitch) {
		GlassConfig c = GlassConfig.get();
		if (t.touch() && !c.toneTouch) return;
		float v = (t.touch() ? 0.7f : Math.min(1f, volume)) * c.toneVolume; // the game's click is far louder: its numbers say nothing here
		if (v <= 0.005f || !GATE.lets(t, pitch, System.currentTimeMillis())) return;
		float p = Math.max(0.5f, Math.min(2f, t.touch() ? 1f + (pitch - 1f) * 0.5f : pitch));
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(t.event(SoundPack.chosen()), p, v)); // #mc<26.4
		//#mc26.4 Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.core.Holder.direct(t.event(SoundPack.chosen())), p, v));
	}

	/** Two at once are noise: the one with more to say is heard. A run of the same one is a melody and goes through. */
	static final class Gate {
		static final long APART = 180, TWICE = 40;
		private Tone last;
		private float pitch;
		private long at;

		boolean lets(Tone t, float p, long now) {
			long age = now - at;
			if (last != null && age >= 0) {
				if (age < APART && t.ordinal() < last.ordinal()) return false;
				if (age < TWICE && t == last && p == pitch) return false;
			}
			last = t;
			pitch = p;
			at = now;
			return true;
		}
	}
}
