package dev.skyglass.combat;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

/**
 * Your hand swings when you use a right-click ability (5.2, phase 4): an item whose text says "Ability: ... RIGHT CLICK" (Hyperion,
 * Pickonimbus ...). Only the picture on your screen - Minecraft's swing that sends nothing ({@code swing(hand, false)}); the click itself
 * goes out exactly as before.
 */
public final class AbilitySwing {
	private AbilitySwing() {
	}

	private static final Pattern ABILITY = Pattern.compile("^Ability: .+RIGHT CLICK$");
	private static final Map<ItemStack, Boolean> KNOWN = new WeakHashMap<>();

	/** Whether an item's text names a right-click ability. */
	static boolean ability(List<String> lore) {
		for (String l : lore) if (ABILITY.matcher(l.strip()).find()) return true;
		return false;
	}

	public static void init() {
		// after the click guards: a click they withhold stops before this one
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (!level.isClientSide() || player != Minecraft.getInstance().player || !GlassConfig.get().abilitySwing) return InteractionResult.PASS;
			ItemStack s = player.getItemInHand(hand);
			if (s.isEmpty()) return InteractionResult.PASS;
			if (!KNOWN.computeIfAbsent(s, st -> ability(ItemUtil.lore(st)))) return InteractionResult.PASS;
			// both send a packet only on a server's level - on the client they only start the animation
			player.swing(hand, false); // #mc26.2
			//#mc26.3 player.swing(hand, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
			return InteractionResult.PASS;
		});
	}
}
