package dev.skyglass.combat;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/**
 * The quiver warning (5.2, phase 4 of {@code docs/PHASES-5X.md}): when the arrows in your quiver go below 50, below 10 and to none, a
 * short bold line says so. The count is read from the item Hypixel puts into the last hotbar slot ("Active Arrow: Flint Arrow (2,304)"),
 * twice a second, only on SkyBlock. Another kind of arrow starts the count over; nothing is said when the count is first seen.
 */
public final class QuiverWarn {
	private QuiverWarn() {
	}

	private static final Pattern ACTIVE = Pattern.compile("^Active Arrow: (.+?) \\((\\d[\\d,]*)\\)");
	/** The steps that get a warning, lowest first: when several are passed at once, the lowest one is said. */
	static final int[] STEPS = {0, 10, 50};

	private static String kind = "";
	private static int last = -1;
	private static ItemStack seen;
	private static Object seenLore;
	private static int tick;

	/** {kind, count} from the quiver item's lore, or null. */
	static Object[] read(List<String> lore) {
		for (String l : lore) {
			Matcher m = ACTIVE.matcher(l.strip());
			if (m.find()) return new Object[] {m.group(1), Integer.parseInt(m.group(2).replace(",", ""))};
		}
		return null;
	}

	/** The step the count went below (50, 10, or 0 for "empty") going from {@code before} to {@code now}; -1 for none. */
	static int crossed(int before, int now) {
		if (before < 0 || now < 0 || now >= before) return -1;
		for (int s : STEPS) {
			if (s == 0 ? now == 0 && before > 0 : now < s && before >= s) return s;
		}
		return -1;
	}

	/** What the line says for a step. */
	static String text(int step, int now) {
		return step == 0 ? "Quiver empty" : now + (now == 1 ? " arrow left" : " arrows left");
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (++tick % 10 != 0) return;
			try {
				check(mc);
			} catch (RuntimeException e) {
				dev.skyglass.debug.DebugLog.error("combat.QuiverWarn", e);
			}
		});
	}

	private static void check(Minecraft mc) {
		if (!GlassConfig.get().quiverWarn || mc.player == null) return;
		dev.skyglass.board.BoardState st = dev.skyglass.board.BoardReader.state();
		if (st == null || !st.skyblock) return;
		ItemStack s = mc.player.getInventory().getItem(8);
		Object lore = s.get(net.minecraft.core.component.DataComponents.LORE);
		if (s == seen && lore == seenLore) return; // the same item as last time: nothing changed
		seen = s;
		seenLore = lore;
		Object[] q = read(ItemUtil.lore(s));
		if (q == null) return; // no quiver item there right now (a menu, another island): the count is kept
		String k = (String) q[0];
		int n = (Integer) q[1];
		if (!k.equals(kind)) { // another kind of arrow: start over
			kind = k;
			last = n;
			return;
		}
		int step = crossed(last, n);
		last = n;
		if (step >= 0) dev.skyglass.gui.LuckShow.alert(text(step, n), k, step == 0 ? 0xFF5A4E : step == 10 ? 0xFF9F0A : 0xFFD60A);
	}
}
