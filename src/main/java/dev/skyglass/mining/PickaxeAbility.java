package dev.skyglass.mining;

import dev.skyglass.pace.Beat;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Titles;
import dev.skyglass.util.Rx;
import java.util.List;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * Your pickaxe ability at the crosshair (15.12.2026): a thin ring that closes while it is on cooldown; as long as the ability itself runs
 * (Mining Speed Boost) it is green and runs out instead. Only with a mining tool in hand, where you mine. The times: {@link AbilityClock}.
 */
public final class PickaxeAbility {
	private PickaxeAbility() {
	}

	static final AbilityClock CLOCK = new AbilityClock();
	private static final int GREEN = 0x6BE68A;
	private static final float R = 10f;
	private static int ticks = dev.skyglass.pace.Beat.phase();
	/** A mining tool is in your hand where you mine; what its text says. */
	private static boolean active, pickobulusText;
	private static long textCooldown;
	private static ItemStack read;

	public static void init() {
		Beat.end("mining.PickaxeAbility", PickaxeAbility::tick);
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay) return;
			String t = message.getString();
			if (!t.contains("ickaxe") && !t.contains("now available!") && !t.contains("has expired!") && !t.contains("Pickobulus")) return;
			String plain = Rx.noCodes(t).strip();
			long now = System.currentTimeMillis();
			if (CLOCK.line(plain, textCooldown, now) && plain.startsWith("You used your Pickobulus")) Pickobulus.thrown(now);
			else Pickobulus.line(plain, now);
		});
	}

	static boolean miningIsland() {
		Island is = BoardReader.island();
		return is == Island.DWARVEN || is == Island.HOLLOWS || is == Island.MINESHAFT || is == Island.DEEP_CAVERNS || is == Island.GOLD_MINE;
	}

	private static void tick(Minecraft mc) {
		if (++ticks % 4 == 0) look(mc);
		Pickobulus.tick(mc, active && (pickobulusText || CLOCK.name().equals("Pickobulus")));
	}

	/** A Pickobulus is in your hand and can be thrown. */
	static boolean pickobulusReady(long now) {
		return active && (pickobulusText || CLOCK.name().equals("Pickobulus")) && CLOCK.ready(now);
	}

	private static void look(Minecraft mc) {
		active = false;
		if (mc.player == null || mc.level == null || !miningIsland()) return;
		ItemStack s = mc.player.getMainHandItem();
		if (s.isEmpty() || !dev.skyglass.inventory.ClickGuards.miningTool(s)) return;
		active = true;
		if (s == read) return; // its text only when another one is in hand
		read = s;
		List<String> lore = ItemUtil.lore(s);
		pickobulusText = false;
		boolean ability = false;
		for (String l : lore) {
			if (l.contains("Ability: ")) ability = true;
			if (l.contains("Ability: Pickobulus")) pickobulusText = true;
		}
		if (ability) textCooldown = AbilityClock.inText(lore);
	}

	/** A block changed on the client. */
	public static void changed(net.minecraft.core.BlockPos pos) {
		Pickobulus.changed(pos);
	}

	/** The Pickobulus preview in the world. */
	public static void emit() {
		Pickobulus.emit();
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (!active || !GlassConfig.get().abilityRing || mc.gui.screen() != null) return;
		long now = System.currentTimeMillis();
		float cx = g.guiWidth() / 2f, cy = g.guiHeight() / 2f;
		float runs = CLOCK.effect(now);
		if (runs >= 0) {
			Fx.arc(g, cx, cy, R, 1.5f, 0, 360, 0x28FFFFFF);
			Fx.arc(g, cx, cy, R, 1.8f, 0, runs * 360f, 0xE0000000 | GREEN);
			return;
		}
		float done = CLOCK.done(now);
		if (done >= 0) {
			Fx.arc(g, cx, cy, R, 1.5f, 0, 360, 0x28FFFFFF);
			Fx.arc(g, cx, cy, R, 1.8f, 0, done * 360f, 0xC0000000 | Titles.BLUE);
			return;
		}
		long since = CLOCK.sinceReady(now);
		if (since < 500 && !Fx.none()) Fx.arc(g, cx, cy, R, 1.8f, 0, 360, Glass.argb(Math.round(0xE0 * (1 - since / 500f)), Titles.BLUE)); // back: it lights up once
	}
}
