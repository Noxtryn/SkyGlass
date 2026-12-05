package dev.skyglass.combat;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Items on the ground with their name and worth (5.2, phase 6): while a slayer quest runs (and a minute after), every dropped item near
 * you shows "Revenant Flesh x12 · 1.2k" over it, in its rarity's colour. Only in sight - walls hide the text like any name. The items
 * near you are found four times a second; each item's text is made once.
 */
public final class GroundItems {
	private GroundItems() {
	}

	static final int MAX = 16;
	private record Label(Entity item, String text, int rgb) {
	}

	private static List<Label> labels = List.of();
	private static final Map<ItemStack, Object[]> MADE = new WeakHashMap<>();
	private static int tick;

	/** "Revenant Flesh x12 · 1.2k" - the worth left out when it is not known. */
	static String text(String name, int count, double worth) {
		String n = name.strip() + (count > 1 ? " x" + count : "");
		return worth > 0 ? n + " · " + Prices.fmt(worth) : n;
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (++tick % 5 != 0) return;
			try {
				scan(mc);
			} catch (RuntimeException e) {
				dev.skyglass.debug.DebugLog.error("combat.GroundItems", e);
				labels = List.of();
			}
		});
	}

	private static void scan(Minecraft mc) {
		GlassConfig cfg = GlassConfig.get();
		// 5.2: while slaying, and (phase 13) while you fish - what was caught lies on the ground
		boolean on = cfg.groundItemNames && SlayerHelper.slaying() || cfg.groundItemNamesFishing && dev.skyglass.fishing.SeaCreatures.fishingActive();
		if (!on || mc.player == null || mc.level == null) {
			labels = List.of();
			return;
		}
		List<Label> out = new ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof ItemEntity ie) || e.distanceToSqr(mc.player) > 12 * 12) continue;
			ItemStack s = ie.getItem();
			if (s.isEmpty()) continue;
			Object[] made = MADE.get(s);
			if (made == null || (Integer) made[2] != s.getCount()) {
				TextColor c = s.getHoverName().getStyle().getColor();
				String name = dev.skyglass.util.Rx.noCodes(s.getHoverName().getString());
				made = new Object[] {text(name, s.getCount(), dev.skyglass.data.ItemValue.stack(s)), c == null ? 0xFFFFFF : c.getValue(), s.getCount()};
				MADE.put(s, made);
			}
			out.add(new Label(e, (String) made[0], (Integer) made[1]));
			if (out.size() >= MAX) break;
		}
		labels = out;
	}

	/** Per frame: each text over its item, where the item is drawn this frame. */
	public static void emit() {
		List<Label> list = labels;
		if (list.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		for (Label l : list) {
			if (l.item().isRemoved()) continue;
			Gizmos.billboardText(l.text(), l.item().getPosition(pt).add(0, 0.75, 0), TextGizmo.Style.forColorAndCentered(0xFF000000 | l.rgb()));
		}
	}
}
