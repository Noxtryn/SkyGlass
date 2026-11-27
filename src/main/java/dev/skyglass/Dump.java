package dev.skyglass;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Writes the open container (title + every slot) to a text file, to help adapting menu layouts and title patterns. */
public final class Dump {
	private Dump() {
	}

	public static void current() {
		Minecraft mc = Minecraft.getInstance();
		if (!(mc.gui.screen() instanceof ContainerScreen cs)) return;
		ChestMenu menu = cs.getMenu();
		String title = cs.getTitle().getString();
		StringBuilder sb = new StringBuilder();
		sb.append("title: ").append(title).append('\n');
		sb.append("rows: ").append(menu.getRowCount()).append('\n');
		for (int i = 0; i < menu.getRowCount() * 9; i++) {
			ItemStack s = menu.getSlot(i).getItem();
			if (s.isEmpty()) continue;
			sb.append(String.format("%2d  %-34s x%-2d  %s%n", i, s.getItem().toString(), s.getCount(), ItemUtil.name(s)));
			for (String l : ItemUtil.lore(s)) sb.append("      | ").append(l).append('\n');
		}
		try {
			Path dir = GlassConfig.dir().resolve("dumps");
			Files.createDirectories(dir);
			String safe = title.replaceAll("[^A-Za-z0-9._-]+", "_");
			Path f = dir.resolve(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + "-" + safe + ".txt");
			Files.writeString(f, sb.toString());
			if (mc.player != null) mc.player.sendSystemMessage(Component.literal("[SkyGlass] Dumped \"" + title + "\" to " + f));
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Dump failed", e);
		}
	}
}
