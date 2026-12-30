package dev.skyglass.dungeon;

import dev.skyglass.pace.Beat;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.util.Rx;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BinaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.world.phys.Vec3;

/**
 * The two boss fights SkyGlass helps with (26.12.2026, asked for): the Professor of Floor 3 and Livid of Floor 5, each also in Master Mode. This class listens to what
 * they say - with the moment the packet arrived, a chat event would be up to a tick late - and draws the one small timer both share, under the crosshair. What it all
 * means is worked out in {@link Professor} and {@link Livid}. Nothing is clicked, sent or held back.
 */
public final class BossFights {
	private BossFights() {
	}

	private record Line(String text, double at) {
	}

	/** What stands under the crosshair: large, small under it, a bar (a part below 0: none). */
	record Sign(String big, String small, double part, int rgb) {
	}

	private static final int WIDTH = 84, HEIGHT = 38;
	private static final ConcurrentLinkedQueue<Line> LINES = new ConcurrentLinkedQueue<>();
	/** The packets the network's thread has seen: the game handles each of them once more on its own. */
	private static final ConcurrentLinkedQueue<Object> SEEN = new ConcurrentLinkedQueue<>();
	private static ClientLevel level;

	public static void init() {
		Beat.end("dungeon.BossFights", BossFights::tick);
		Professor.init();
	}

	/** A ping packet of the server (mixin/PingPacketMixin): one comes in each of its ticks. */
	public static void pinged(boolean gameThread) {
		if (!gameThread) ServerClock.pinged();
	}

	/** Whether those pings are the server's ticks, one for one (27.12.2026, also for seal/BeachBall): if not, the game's own ticks have to do. */
	public static boolean ticksCounted() {
		return ServerClock.counted();
	}

	/** The world time (mixin/ClientPacketListenerMixin). */
	public static void timed(boolean gameThread) {
		if (!gameThread) ServerClock.timed();
	}

	/** A line of the chat as it arrives, before any mod could hide it. */
	public static void said(ClientboundSystemChatPacket packet, boolean gameThread) {
		if (packet.overlay() || gameThread && SEEN.remove(packet)) return;
		String text = Rx.noCodes(packet.content().getString()).strip();
		if (!counts(text)) return;
		LINES.add(new Line(text, ServerClock.now()));
		if (gameThread) return;
		if (SEEN.size() > 60) SEEN.clear();
		SEEN.add(packet);
	}

	private static boolean counts(String text) {
		return text.startsWith("[BOSS] ") || text.contains(" Guardian ") || text.startsWith("This ability is on cooldown") || text.startsWith("You do not have enough mana");
	}

	/** Whether this run is one of Master Mode ("The Catacombs (M3)" on the board). */
	static boolean master() {
		BoardState s = BoardReader.state();
		return s != null && s.location != null && s.location.contains("(M");
	}

	private static void tick(Minecraft mc) {
		if (mc.level != level) {
			level = mc.level;
			LINES.clear();
			Professor.leave();
			Livid.leave();
		}
		if (mc.level == null || mc.player == null) return;
		for (Line l; (l = LINES.poll()) != null; ) {
			Professor.line(mc, l.text, l.at);
			Livid.line(mc, l.text, l.at);
		}
		Professor.tick(mc);
		Livid.tick(mc);
	}

	/** What is drawn in the world: circles on the floor, which walls hide. */
	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		Professor.emit(mc);
		Livid.emit(mc);
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		Sign s = Professor.sign(mc);
		if (s == null) s = Livid.sign();
		// #full
		if (Livid.fighting()) LividEsp.render(g);
		// #end
		if (s != null) draw(g, mc.font, s);
	}

	static void draw(GuiGraphicsExtractor g, Font font, Sign s) {
		int x = (g.guiWidth() - WIDTH) / 2, y = g.guiHeight() / 2 + 14;
		HudLayout.begin(g, "bosstimer", x, y, WIDTH, HEIGHT);
		try {
			Component big = Component.literal(s.big).withStyle(Style.EMPTY.withBold(true));
			float scale = Math.min(2f, (WIDTH + 40f) / Math.max(1, font.width(big)));
			g.pose().pushMatrix();
			g.pose().translate(x + (WIDTH - font.width(big) * scale) / 2f, y);
			g.pose().scale(scale, scale);
			g.text(font, big, 0, 0, 0xFF000000 | s.rgb, true);
			g.pose().popMatrix();
			int below = y + 19;
			if (s.part >= 0) {
				GlassKit.bar(g, x, below, WIDTH, 6, (float) s.part, s.rgb);
				below += 9;
			}
			g.text(font, s.small, x + (WIDTH - font.width(s.small)) / 2, below, 0xFFE4EAF4, true);
		} finally {
			HudLayout.end(g);
		}
	}

	/** The floor under something that floats, up to {@code down} blocks below it. */
	static Vec3 floor(ClientLevel level, Vec3 p, int down) {
		BlockPos.MutableBlockPos b = BlockPos.containing(p).mutable();
		for (int i = 0; i <= down; i++, b.move(0, -1, 0)) {
			var shape = level.getBlockState(b).getCollisionShape(level, b);
			if (!shape.isEmpty()) return new Vec3(p.x, b.getY() + shape.max(net.minecraft.core.Direction.Axis.Y), p.z);
		}
		return p;
	}

	/**
	 * Where something thrown comes down, in the game's own steps: pulled down, slowed, moved - until {@code hit} says that a block is in the way.
	 *
	 * @return null when nothing was hit in {@code steps} ticks
	 */
	static Vec3 land(Vec3 p, Vec3 v, double drag, double gravity, int steps, BinaryOperator<Vec3> hit) {
		for (int i = 0; i < steps; i++) {
			v = v.add(0, -gravity, 0);
			Vec3 next = p.add(v), at = hit.apply(p, next);
			if (at != null) return at;
			p = next;
			v = v.scale(drag);
		}
		return null;
	}

	static double flat(Vec3 a, Vec3 b) {
		return Math.hypot(a.x - b.x, a.z - b.z);
	}
}
