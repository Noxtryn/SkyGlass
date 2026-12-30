package dev.skyglass.events;

import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import java.io.BufferedWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Diana, phase D2 (docs/DIANA-PLAN.md): the burrows around you, found by the particles the server sends for them, and a recorder.
 * <ul>
 * <li><b>Burrows nearby</b>: while you hold a spade in the Hub, a block that keeps sending enchanting-table particles is a burrow; what
 * comes with them says which kind - magic crits a <b>start</b> (green), crits a <b>mob</b> (red), dripping lava a <b>treasure</b>
 * (gold). Each is boxed through walls with its kind until you dug it (or ten minutes passed). First version: the particle kinds are
 * the ones the ritual has used for years - whether they still hold after the rework is checked with the recorder.</li>
 * <li><b>The recorder</b> ({@code /skyglass diana record}): for five minutes every particle and sound near you, each spade use and
 * each chat line of the ritual go into config/skyglass/debug/diana-&lt;time&gt;.log - the facts the exact burrow finder is built
 * from. Nothing leaves the computer.</li>
 * </ul>
 */
public final class DianaScan {
	private DianaScan() {
	}

	// asked for (1.12.2026): a plain burrow blue, a treasure gold, a mob fox red; one to close has a colour none of them has
	static final int START = 0x4DA3FF, MOB = 0xE0541F, TREASURE = 0xFFC93A, CLOSE = 0xFF69B4;
	private static final long KEEP_MS = 600_000;
	/**
	 * A burrow sends its particles about fourteen times a second while the spade is in your hand (the recording of 1.12.2026). So with
	 * the spade out for this long next to a marked place that sends nothing, there is no burrow there (any more).
	 */
	static final long GONE_MS = 2500;
	static final double GONE_BLOCKS = 10;
	/** Since when the spade is in your hand (0: it is not). */
	private static long spadeSince;
	private static long tidied;

	/** Whether the spade has been in your hand for at least {@code ms}. */
	static boolean spadeHeld(long now, long ms) {
		return spadeSince > 0 && now - spadeSince >= ms;
	}

	/** "Poof! You have cleared your griffin burrows!": none of them is left. */
	static void clear() {
		BURROWS.clear();
		DUG.clear();
	}

	/** The burrows whose particles were seen, as places to dig (events/Diana puts them in order and draws them). */
	static void spots(java.util.List<DianaPick.Spot> out, boolean includeNearby) {
		syncLevel(Minecraft.getInstance());
		for (Burrow b : BURROWS.values()) {
			int k = b.kind();
			if (!includeNearby && !b.closing) continue;
			if (k == 0 && b.enchant < 2 && !b.closing) continue;
			if (!DianaSolver.seenBlock(new BlockPos(b.x, b.y, b.z))) continue;
			DianaPick.Spot s = new DianaPick.Spot();
			s.x = b.x + 0.5;
			s.y = b.y + 1;
			s.z = b.z + 0.5;
			s.kind = k;
			s.closing = b.closing;
			s.mobOpened = b.mobOpened;
			s.start = k == 1 && !b.closing;
			s.sure = true;
			s.key = BlockPos.asLong(b.x, b.y, b.z);
			int step = DianaSolver.stepOf(s.key);
			s.step = step >> 8;
			s.of = step & 255;
			out.add(s);
		}
	}

	/** One burrow: its block, how often its particles came, the votes for each kind, when it was last seen. */
	private static final class Burrow {
		final int x, y, z;
		int enchant;
		/** What its last particles said: 0 not sure yet, 1 plain (a start, or emptied), 2 mob, 3 treasure. */
		int last;
		long seen;
		/** Its mob is out: the burrow has to be clicked once more to close it. */
		boolean closing;
		/** A server-confirmed mob opening suppresses navigation until the burrow is closed. */
		boolean mobOpened;
		/** Its kind was told by a tone already. */
		boolean told;
		/** Put there from the spade's guess when a mob came out (no particle of its own seen yet). */
		boolean fake;

		Burrow(int x, int y, int z) {
			this.x = x;
			this.y = y;
			this.z = z;
		}

		/**
		 * 0 not sure yet, 1 plain, 2 mob, 3 treasure - what its particles say now, not what most of them said: a treasure burrow you
		 * emptied goes on as a plain one until you close it (the recording of 1.12.2026), and it showed "Treasure" to the end.
		 */
		int kind() {
			return last;
		}
	}

	private static final Map<Long, Burrow> BURROWS = new java.util.HashMap<>();
	/** A few trailing particle packets can arrive after the server reports that a burrow is gone. */
	private static final Map<Long, Long> DUG = new java.util.HashMap<>();
	private static final long DUG_MS = 750;
	private static ClientLevel level;
	private static ItemStack heldStack;
	private static boolean heldSpade;

	private static void syncLevel(Minecraft mc) {
		if (mc.level == level) return;
		level = mc.level;
		clear();
		spadeSince = 0;
		tidied = 0;
	}

	static boolean recentlyDug(BlockPos pos) {
		syncLevel(Minecraft.getInstance());
		Long when = DUG.get(pos.asLong());
		return when != null && System.currentTimeMillis() - when < DUG_MS;
	}

	private static boolean inHub() {
		try {
			return BoardReader.island() == Island.HUB;
		} catch (RuntimeException e) {
			return false;
		}
	}

	/** Whether the item in your hand is one of Diana's spades (looked up once per stack). */
	static boolean holdingSpade(Minecraft mc) {
		if (mc.player == null) return false;
		ItemStack s = mc.player.getMainHandItem();
		if (s != heldStack) {
			heldStack = s;
			String id = s.isEmpty() ? null : SbKey.idOf(s);
			heldSpade = id != null && id.endsWith("_SPADE") && (id.startsWith("ANCESTRAL") || id.startsWith("ARCHAIC") || id.startsWith("DEIFIC"));
		}
		return heldSpade;
	}

	public static void onParticle(ClientboundLevelParticlesPacket packet) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		if (recording) record(packet, mc);
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.diana || !cfg.dianaBurrows) return;
		if (!inHub()) return;
		syncLevel(mc);
		ParticleType<?> t = dev.skyglass.util.Pk.particle(packet).getType();
		int count = dev.skyglass.util.Pk.count(packet);
		float speed = dev.skyglass.util.Pk.speed(packet), dx = r2(dev.skyglass.util.Pk.xDist(packet)), dy = r2(dev.skyglass.util.Pk.yDist(packet)), dz = r2(dev.skyglass.util.Pk.zDist(packet));
		// the burrow is the block under the particles
		int x = (int) Math.floor(dev.skyglass.util.Pk.x(packet)), y = (int) Math.floor(dev.skyglass.util.Pk.y(packet)) - 1, z = (int) Math.floor(dev.skyglass.util.Pk.z(packet));
		long key = BlockPos.asLong(x, y, z);
		long now = System.currentTimeMillis();
		if (t == ParticleTypes.LARGE_SMOKE && speed == 0.01f && dev.skyglass.util.Pk.xDist(packet) == 0f && dev.skyglass.util.Pk.yDist(packet) == 0f && dev.skyglass.util.Pk.zDist(packet) == 0f) {
			if (BURROWS.remove(key) != null) DUG.put(key, now);
			return;
		}
		// each kind of particle comes in one exact shape (how many, how fast, how far spread): anything else is not a burrow's
		boolean enchant = t == ParticleTypes.ENCHANT && count == 5 && speed == 0.05f && dx == 0.5f && dy == 0.4f && dz == 0.5f;
		boolean start = t == ParticleTypes.ENCHANTED_HIT && count == 4 && speed == 0.01f && dx == 0.5f && dy == 0.1f && dz == 0.5f;
		boolean mob = t == ParticleTypes.CRIT && count == 3 && speed == 0.01f && dx == 0.5f && dy == 0.1f && dz == 0.5f;
		boolean treasure = t == ParticleTypes.DRIPPING_LAVA && count == 2 && speed == 0.01f && dx == 0.35f && dy == 0.1f && dz == 0.35f;
		if (!enchant && !start && !mob && !treasure) return;
		Long dugAt = DUG.get(key);
		if (dugAt != null && now - dugAt < DUG_MS) return;
		Burrow b = BURROWS.get(key);
		if (b == null) {
			if (!DianaSolver.seenBlock(new BlockPos(x, y, z))) return;
			BURROWS.put(key, b = new Burrow(x, y, z));
			// the real burrow next to one that was only guessed there: it takes its place
			for (Iterator<Burrow> it = BURROWS.values().iterator(); it.hasNext(); ) {
				Burrow f = it.next();
				if (f.fake && Math.abs(f.x - x) <= 3 && Math.abs(f.z - z) <= 3 && Math.abs(f.y - y) <= 3) {
					b.closing = true;
					b.mobOpened |= f.mobOpened;
					b.told = true;
					it.remove();
				}
			}
		}
		b.fake = false;
		b.seen = now;
		if (enchant) b.enchant++;
		else b.last = start ? 1 : mob ? 2 : 3;
		if (!b.told && b.kind() != 0) { // its kind is known now: one tone, a different one for each kind
			b.told = true;
			tone(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, b.kind() == 1 ? 1.6f : b.kind() == 2 ? 0.7f : 1.2f);
		}
	}

	/** A short tone for the burrows (the spade found one, its kind is known, it waits to be closed) - with the switch, not with sounds off. */
	static void tone(net.minecraft.sounds.SoundEvent sound, float pitch) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && GlassConfig.get().dianaSounds) dev.skyglass.sound.Tones.play(sound, 0.7f, pitch);
	}

	/**
	 * The server confirmed an opening. Mark the clicked block even if its particles had not arrived yet.
	 */
	static void closing(BlockPos click, BlockPos guess, Vec3 me, boolean mob) {
		if (mob) tone(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(), 0.8f); // a mob is out - heard whether or not its burrow is known
		syncLevel(Minecraft.getInstance());
		Burrow near = click == null ? nearest(me) : BURROWS.get(click.asLong());
		BlockPos place = click == null ? guess : click;
		if (near == null && place != null) {
			BURROWS.put(place.asLong(), near = new Burrow(place.getX(), place.getY(), place.getZ()));
			near.last = 1;
			near.told = true;
			near.fake = click == null;
		}
		if (near == null) return;
		near.closing = true;
		near.mobOpened |= mob;
		near.seen = System.currentTimeMillis();
		DUG.remove(BlockPos.asLong(near.x, near.y, near.z));
	}

	private static float r2(float v) {
		return Math.round(v * 100f) / 100f;
	}

	/** The top centres of the burrows seen by their own particles: their kind is known, or they were opened and wait to be closed. */
	static void seen(java.util.List<Vec3> out) {
		syncLevel(Minecraft.getInstance());
		for (Burrow b : BURROWS.values()) {
			if (b.kind() == 0 && !b.closing) continue;
			if (DianaSolver.seenBlock(new BlockPos(b.x, b.y, b.z))) out.add(new Vec3(b.x + 0.5, b.y + 1, b.z + 0.5));
		}
	}

	/** Whether one of those lies within {@code r} blocks of a place. */
	static boolean seenNear(Vec3 p, double r) {
		syncLevel(Minecraft.getInstance());
		for (Burrow b : BURROWS.values()) {
			if (b.kind() == 0 && !b.closing) continue;
			if (p.distanceToSqr(b.x + 0.5, b.y + 1, b.z + 0.5) < r * r && DianaSolver.seenBlock(new BlockPos(b.x, b.y, b.z))) return true;
		}
		return false;
	}

	/** How closely a recent clicked block matches the server's acknowledgement. */
	static int clickConfidence(BlockPos pos, int kind) {
		Burrow b = BURROWS.get(pos.asLong());
		if (b == null) return 0;
		if (kind == 1 && b.closing) return 3;
		return b.kind() == kind && !b.closing ? 2 : 1;
	}

	public static void onSound(ClientboundSoundPacket packet) {
		if (recording) record(packet);
	}

	private static Burrow nearest(Vec3 me) {
		Burrow near = null;
		double bd = 5 * 5;
		for (Burrow b : BURROWS.values()) {
			double d = me.distanceToSqr(b.x + 0.5, b.y + 1, b.z + 0.5);
			if (d < bd) {
				bd = d;
				near = b;
			}
		}
		return near;
	}

	/** The server confirmed that a burrow was dug. Remove that block, preserving the other chains. */
	static void dug(BlockPos click, Vec3 me) {
		syncLevel(Minecraft.getInstance());
		Burrow near = click == null ? nearest(me) : BURROWS.get(click.asLong());
		if (click == null && near == null) return;
		long key = click == null ? BlockPos.asLong(near.x, near.y, near.z) : click.asLong();
		BURROWS.remove(key);
		DUG.put(key, System.currentTimeMillis());
		if (near != null && near.closing) tone(net.minecraft.sounds.SoundEvents.CHEST_CLOSE, 1.3f);
	}

	/** No burrow: no block has this number (its height is far below the world). */
	static final long NONE = BlockPos.asLong(0, -2048, 0);

	/** The block of a burrow that is sure of its kind within {@code r} blocks of a place (the arrow's burrow is known), or {@link #NONE}. */
	static long near(Vec3 p, double r) {
		for (Burrow b : BURROWS.values()) {
			if (b.kind() == 0) continue;
			if (p.distanceToSqr(b.x + 0.5, b.y + 1, b.z + 0.5) < r * r
					&& DianaSolver.seenBlock(new BlockPos(b.x, b.y, b.z))) return BlockPos.asLong(b.x, b.y, b.z);
		}
		return NONE;
	}

	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		if (recording && now > recordUntil) stopRecording();
		syncLevel(mc);
		if (mc.player == null) return;
		if (!holdingSpade(mc)) spadeSince = 0;
		else if (spadeSince == 0) spadeSince = now;
		if (now - tidied < 250) return; // the burrows are drawn by events/Diana; here only the ones that are gone are taken out
		tidied = now;
		DUG.values().removeIf(when -> now - when >= DUG_MS);
		if (BURROWS.isEmpty()) return;
		boolean watch = spadeHeld(now, GONE_MS);
		Vec3 me = mc.player.position();
		for (Iterator<Burrow> it = BURROWS.values().iterator(); it.hasNext(); ) {
			Burrow b = it.next();
			if (now - b.seen > (b.kind() == 0 && !b.closing ? 20_000 : KEEP_MS)) it.remove();
			// the spade is in your hand, you stand next to it and it sends nothing: it is gone (it disappears at once, not after minutes)
			else if (!b.closing && watch && mc.level != null && mc.level.isLoaded(new BlockPos(b.x, b.y, b.z)) && now - b.seen > GONE_MS && me.distanceToSqr(b.x + 0.5, b.y + 1, b.z + 0.5) < GONE_BLOCKS * GONE_BLOCKS) it.remove();
		}
	}

	// ------------------------------------------------------------------------------------------------ the recorder

	private static volatile boolean recording;
	private static long recordUntil, recordStart;
	private static BufferedWriter out;
	private static int lines;
	private static Path recordFile;

	/** /skyglass diana record: five minutes of what the ritual sends, into a file - or stops it. */
	public static String toggleRecording() {
		if (recording) {
			Path f = recordFile;
			stopRecording();
			return "Diana recording stopped: " + f;
		}
		try {
			Path dir = GlassConfig.dir().resolve("debug");
			Files.createDirectories(dir);
			recordFile = dir.resolve("diana-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".log");
			out = Files.newBufferedWriter(recordFile, StandardCharsets.UTF_8);
			recordStart = System.currentTimeMillis();
			recordUntil = recordStart + 300_000;
			lines = 0;
			recording = true;
			write("# SkyGlass " + SkyGlass.version() + " - Diana recording. P = particle (kind x y z | spread | speed count | colour), S = sound (name x y z volume pitch), "
					+ "U = spade used (you: x y z yaw pitch), C = chat, M = you (x y z)");
			return "Recording Diana for five minutes: use your spade, dig burrows, fight a mob. /sg diana record again stops it.";
		} catch (Exception e) {
			recording = false;
			return "Could not start the recording: " + e.getMessage();
		}
	}

	private static void stopRecording() {
		recording = false;
		try {
			if (out != null) out.close();
		} catch (Exception ignored) {
			// the file is as far as it got
		}
		out = null;
	}

	private static void write(String s) {
		if (out == null || lines > 200_000) return;
		try {
			out.write((System.currentTimeMillis() - recordStart) + " " + s);
			out.newLine();
			if (++lines % 200 == 0) out.flush();
		} catch (Exception e) {
			stopRecording();
		}
	}

	private static String f(double v) {
		return String.format(Locale.ROOT, "%.2f", v);
	}

	private static void record(ClientboundLevelParticlesPacket p, Minecraft mc) {
		if (mc.player.distanceToSqr(dev.skyglass.util.Pk.x(p), dev.skyglass.util.Pk.y(p), dev.skyglass.util.Pk.z(p)) > 80 * 80) return;
		ParticleOptions o = dev.skyglass.util.Pk.particle(p);
		var id = net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(o.getType());
		String colour = "";
		if (o instanceof net.minecraft.core.particles.DustParticleOptions d) {
			org.joml.Vector3f c = d.getColor();
			colour = " | " + f(c.x()) + " " + f(c.y()) + " " + f(c.z());
		}
		write("P " + (id == null ? "?" : id.getPath()) + " " + f(dev.skyglass.util.Pk.x(p)) + " " + f(dev.skyglass.util.Pk.y(p)) + " " + f(dev.skyglass.util.Pk.z(p)) + " | " + f(dev.skyglass.util.Pk.xDist(p)) + " " + f(dev.skyglass.util.Pk.yDist(p)) + " "
				+ f(dev.skyglass.util.Pk.zDist(p)) + " | " + f(dev.skyglass.util.Pk.speed(p)) + " " + dev.skyglass.util.Pk.count(p) + colour);
	}

	private static void record(ClientboundSoundPacket p) {
		write("S " + p.getSound().getRegisteredName() + " " + f(p.getX()) + " " + f(p.getY()) + " " + f(p.getZ()) + " " + f(p.getVolume()) + " " + String.format(Locale.ROOT, "%.4f", p.getPitch()));
	}

	/** The spade was used (events/Diana): where you stood and looked. */
	static void recordUse(Minecraft mc) {
		if (!recording || mc.player == null) return;
		write("U " + f(mc.player.getX()) + " " + f(mc.player.getY()) + " " + f(mc.player.getZ()) + " " + f(mc.player.getYRot()) + " " + f(mc.player.getXRot()));
	}

	/** A chat line of the ritual, and where you stood. */
	static void recordChat(String line) {
		if (!recording) return;
		Minecraft mc = Minecraft.getInstance();
		write("C " + line);
		if (mc.player != null) write("M " + f(mc.player.getX()) + " " + f(mc.player.getY()) + " " + f(mc.player.getZ()));
	}
}
