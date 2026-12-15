package dev.skyglass.garden;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import dev.skyglass.util.Mc;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/**
 * Your own keys while you farm (6.12.2026, asked for; SkyHanni's idea, SkyGlass's own code): while you hold a farming tool on the Garden,
 * the keys chosen in Settings > Farming > Keys while you farm stand in for your usual ones - break, use, walk, jump, sneak. Put the tool
 * away, leave the Garden or open a menu and everything is as before; your Minecraft key settings are never touched.
 * <p>
 * One press stays one press: a key only stands in for another. SkyGlass never presses, holds or repeats anything. An action with a key of
 * its own is done by that key alone meanwhile, and a key that became a farming key does nothing else.
 */
public final class FarmKeys {
	private FarmKeys() {
	}

	/** The names of the farming keys in the config's key list start with this ("@farm.attack"). */
	public static final String PREFIX = "@farm.";
	/** The actions, in the order of {@link #actions}. */
	public static final String[] NAMES = {PREFIX + "attack", PREFIX + "use", PREFIX + "left", PREFIX + "right", PREFIX + "forward", PREFIX + "back",
			PREFIX + "jump", PREFIX + "sneak"};

	/** The farming keys are in use right now; the chosen ones as the config keeps them (-1: the usual key of that action). */
	private static boolean active;
	private static int[] keys = none();
	private static ItemStack toolFor;
	private static boolean tool;

	private static int[] none() {
		int[] k = new int[NAMES.length];
		Arrays.fill(k, -1);
		return k;
	}

	// ------------------------------------------------------------------------------------------------ which key does what (tested)

	/** The actions a pressed key does: those that were given this key. */
	static List<Integer> hit(int code, int[] chosen) {
		List<Integer> out = new ArrayList<>(2);
		if (code >= 0) for (int i = 0; i < chosen.length; i++) if (chosen[i] == code) out.add(i);
		return out;
	}

	/** Whether any action has a key of its own. */
	static boolean any(int[] chosen) {
		for (int k : chosen) if (k >= 0) return true;
		return false;
	}

	/** How many actions have a key of their own ("3 set"). */
	public static int count() {
		int n = 0;
		for (int k : chosen()) if (k >= 0) n++;
		return n;
	}

	private static int[] chosen() {
		int[] out = none();
		java.util.Map<String, Integer> binds = GlassConfig.get().keybinds;
		for (int i = 0; i < NAMES.length; i++) {
			Integer k = binds == null ? null : binds.get(NAMES[i]);
			if (k != null && k >= 0) out[i] = k;
		}
		return out;
	}

	/** Every action back to its usual key (the settings' button). */
	public static void clear() {
		for (String n : NAMES) GlassConfig.get().keybinds.remove(n);
		GlassConfig.save();
	}

	// ------------------------------------------------------------------------------------------------ in the game

	private static KeyMapping[] actions(Minecraft mc) {
		var o = mc.options;
		return new KeyMapping[] {o.keyAttack, o.keyUse, o.keyLeft, o.keyRight, o.keyUp, o.keyDown, o.keyJump, o.keyShift};
	}

	/**
	 * Where a pressed or released key goes while the farming keys are in use (asked by the mixin): the actions that have it, or - for the
	 * usual key of an action with one of its own - everything else on that key. null: as always.
	 */
	public static List<KeyMapping> route(InputConstants.Key key, List<KeyMapping> bound) {
		if (!active) return null;
		KeyMapping[] actions = actions(Minecraft.getInstance());
		List<Integer> hit = hit(Mc.saved(key), keys);
		if (!hit.isEmpty()) {
			List<KeyMapping> out = new ArrayList<>(hit.size());
			for (int i : hit) out.add(actions[i]);
			return out;
		}
		if (bound == null || bound.isEmpty()) return null;
		List<KeyMapping> out = new ArrayList<>(bound);
		boolean changed = false;
		for (int i = 0; i < actions.length; i++) if (keys[i] >= 0) changed |= out.remove(actions[i]);
		return changed ? out : null;
	}

	/** Physical attack state to restore when a tool lets go of the attack mapping. */
	public static boolean attackDown(Minecraft mc) {
		KeyMapping attack = mc.options.keyAttack;
		if (active && keys[0] >= 0) return Mc.keyDown(keys[0]);
		InputConstants.Key key = InputConstants.getKey(attack.saveString());
		List<KeyMapping> routed = route(key, List.of(attack));
		return (routed == null || routed.contains(attack)) && Mc.physicalKeyDown(mc, key);
	}

	public static void init() {
		ClientTickEvents.START_CLIENT_TICK.register(FarmKeys::tick);
	}

	private static void tick(Minecraft mc) {
		try {
			boolean menu = mc.gui.screen() != null;
			boolean on = !menu && wanted(mc);
			int[] now = on ? chosen() : keys;
			if (on && !any(now)) on = false;
			if (on == active && (!on || Arrays.equals(now, keys))) return;
			if (active && !menu) release(mc); // what a farming key held goes back to the usual keys (a menu has let go of everything already)
			active = on;
			if (on) {
				keys = now;
				take(mc);
			}
		} catch (RuntimeException e) {
			active = false;
			dev.skyglass.debug.DebugLog.error("garden.FarmKeys", e);
		}
	}

	/** On the Garden with a farming tool in hand (the tool is looked at again only when the stack in your hand changes). */
	private static boolean wanted(Minecraft mc) {
		if (!GlassConfig.get().farmKeys || mc.player == null || BoardReader.island() != Island.GARDEN) return false;
		ItemStack s = mc.player.getMainHandItem();
		if (s != toolFor) {
			toolFor = s;
			tool = Crop.farmingTool(SbKey.idOf(s));
		}
		return tool;
	}

	/** The farming keys take over: each action as its key is held now; what else those keys did is let go. */
	private static void take(Minecraft mc) {
		KeyMapping[] actions = actions(mc);
		for (KeyMapping m : mc.options.keyMappings) {
			if (m.isUnbound() || hit(usual(m), keys).isEmpty()) continue;
			if (m.isDown()) m.setDown(false);
		}
		for (int i = 0; i < actions.length; i++) if (keys[i] >= 0) set(actions[i], Mc.keyDown(keys[i]));
	}

	/** And back: each action as its usual key is held now. */
	private static void release(Minecraft mc) {
		KeyMapping[] actions = actions(mc);
		for (int i = 0; i < actions.length; i++) if (keys[i] >= 0) set(actions[i], Mc.keyDown(usual(actions[i])));
	}

	/** Only when it changes: an action set to "toggle" would flip with every call. */
	private static void set(KeyMapping m, boolean down) {
		if (m.isDown() != down) m.setDown(down);
	}

	/** The key an action has in Minecraft's own settings, as the config keeps keys. */
	private static int usual(KeyMapping m) {
		return Mc.saved(InputConstants.getKey(m.saveString()));
	}
}
