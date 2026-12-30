package dev.skyglass.inventory;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.util.Rx;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/**
 * A button for the Chocolate Factory in the SkyBlock menu (15.12.2026, asked for), right above Storage: there the menu has an empty pane. The
 * item is only put there on your screen, so it has its tooltip and its light like every other; a click on it is not sent - it opens the factory
 * with the game's own command, one for one click. Should Hypixel ever put a button there, theirs stays.
 */
public final class FactoryButton {
	private FactoryButton() {
	}

	private static final String COMMAND = "chocolatefactory";
	private static ItemStack button;
	private static long clickedAt;

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof ContainerScreen cs) || !Rx.noCodes(screen.getTitle().getString()).strip().equals("SkyBlock Menu")) return;
			ScreenEvents.afterTick(screen).register(s -> place(cs));
		});
	}

	/** Puts the button in, again whenever the server has sent the pane anew. */
	private static void place(ContainerScreen cs) {
		if (!GlassConfig.get().factoryButton) return;
		List<Slot> slots = cs.getMenu().slots;
		for (int i = 9; i < slots.size(); i++) {
			Slot storage = slots.get(i);
			if (storage.container instanceof Inventory) return;
			if (!storage.hasItem() || !Rx.noCodes(storage.getItem().getHoverName().getString()).strip().equals("Storage")) continue;
			Slot above = slots.get(i - 9);
			if (above.getItem() != button && SlotMarks.blank(above.getItem())) above.set(button());
			return;
		}
	}

	private static ItemStack button() {
		if (button != null) return button;
		ItemStack s = new ItemStack(Items.COCOA_BEANS);
		s.set(DataComponents.CUSTOM_NAME, text("Chocolate Factory", ChatFormatting.GREEN));
		List<Component> lore = new ArrayList<>();
		lore.add(text("Your rabbits, their upgrades and", ChatFormatting.GRAY));
		lore.add(text("the chocolate they made meanwhile.", ChatFormatting.GRAY));
		lore.add(Component.empty());
		lore.add(text("Also accessible via /cf", ChatFormatting.DARK_GRAY));
		lore.add(Component.empty());
		lore.add(text("Click to open!", ChatFormatting.YELLOW));
		s.set(DataComponents.LORE, new ItemLore(lore));
		return button = s;
	}

	private static Component text(String t, ChatFormatting color) {
		return Component.literal(t).withStyle(st -> st.withColor(color).withItalic(false));
	}

	/** A click on the button: true, and it is never sent to the server. */
	public static boolean clicked(Screen s, Slot slot) {
		if (button == null || slot == null || slot.getItem() != button) return false;
		Minecraft mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		if (mc.player == null || now - clickedAt < Math.max(500, GlassConfig.get().commandCooldownMs)) return true;
		clickedAt = now;
		dev.skyglass.sound.Tones.play(SoundEvents.UI_BUTTON_CLICK.value(), 0.22f, 1.1f);
		if (!(s instanceof ContainerScreen cs) || !dev.skyglass.DemoScreens.isDemo(cs.getMenu())) mc.player.connection.sendCommand(COMMAND);
		return true;
	}
}
