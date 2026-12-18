package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.ModApi;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import dev.skyglass.data.Sacks;
import dev.skyglass.planner.Stock;
import java.util.Locale;
import net.minecraft.client.Minecraft;

public final class MiningRefill {
	private static final MiningRefill[] supplies = {
			new MiningRefill("ASCENSION_ROPE"), new MiningRefill("OIL_BARREL"), new MiningRefill("BIOFUEL")
	};
	private static Object connection;
	private static long nextCommand;
	private final String id;
	private RefillPlan plan = new RefillPlan();
	private int version = -1;
	private Long stock;

	private MiningRefill(String id) {
		this.id = id;
	}

	private static boolean enabled(Minecraft mc) {
		if (mc.player == null || mc.level == null || !GlassConfig.get().autoGetFromSack || BoardReader.isDemo()) return false;
		var board = BoardReader.state();
		return ModApi.skyblock() || (board != null && board.skyblock);
	}

	public static void use(Minecraft mc) {
		if (!enabled(mc)) return;
		String held = SbKey.idOf(mc.player.getMainHandItem());
		for (var supply : supplies) {
			if (supply.id.equals(held)) supply.plan.watch(System.currentTimeMillis(), Stock.inInventory(held));
		}
	}

	public static void tick(Minecraft mc) {
		Object current = enabled(mc) ? mc.player.connection : null;
		if (current != connection) {
			connection = current;
			nextCommand = 0;
			for (var supply : supplies) {
				supply.plan = new RefillPlan();
				supply.version = -1;
			}
		}
		if (current == null) return;
		var screen = mc.gui.screen();
		String title = screen == null ? "" : screen.getTitle().getString().toLowerCase(Locale.ROOT);
		boolean refuel = title.contains("drill anvil") || title.contains("refuel") || title.contains("composter");
		long now = System.currentTimeMillis();
		for (var supply : supplies) {
			boolean fuel = refuel && !supply.id.equals("ASCENSION_ROPE");
			if (!fuel && !supply.plan.active()) continue;
			long count = Stock.inInventory(supply.id);
			var cursor = mc.player.containerMenu.getCarried();
			if (supply.id.equals(SbKey.idOf(cursor))) count += cursor.getCount();
			supply.plan.observe(now, count);
			if (fuel) supply.plan.watch(now, count);
			if (screen != null || now < nextCommand || !supply.plan.active()) continue;
			if (supply.version != Sacks.version()) {
				supply.version = Sacks.version();
				supply.stock = Stock.inSacks(supply.id);
			}
			long amount = supply.plan.request(now, count, supply.stock);
			if (amount > 0) {
				mc.player.connection.sendCommand("gfs " + supply.id + " " + amount);
				nextCommand = now + 750;
			}
		}
	}
}
