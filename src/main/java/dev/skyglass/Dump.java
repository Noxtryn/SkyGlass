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

/**
 * Writes the open container (title + every slot) to a text file, to help adapting menu layouts and title patterns; and
 * {@code /skyglass dump nearby}: every entity within 24 blocks (type, name with its colours, equipment, displays, riders) and the rare
 * blocks within 12 - how Hypixel builds a place's mobs, nests and walls, so the ESP can be fitted to it.
 */
public final class Dump {
	private Dump() {
	}

	/** Every entity within 24 blocks and the rare blocks within 12 into config/skyglass/dumps; returns the file. */
	public static Path nearby() throws java.io.IOException {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) throw new java.io.IOException("not in a world");
		StringBuilder sb = new StringBuilder();
		dev.skyglass.board.BoardState st = dev.skyglass.board.BoardReader.state();
		sb.append("island: ").append(dev.skyglass.board.BoardReader.island()).append("   location: ").append(st == null ? "" : st.location).append('\n');
		if (st != null) for (String l : st.lines) sb.append("board | ").append(l).append('\n');
		sb.append("me: ").append(at(mc.player.position())).append("\n\n# entities within 24 blocks (nearest first)\n");
		java.util.List<net.minecraft.world.entity.Entity> list = new java.util.ArrayList<>();
		for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) if (e != mc.player && e.distanceToSqr(mc.player) <= 24 * 24) list.add(e);
		list.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(mc.player)));
		for (net.minecraft.world.entity.Entity e : list) {
			sb.append(String.format(java.util.Locale.ROOT, "%-30s #%-6d at %s  %.1fm", net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()), e.getId(), at(e.position()),
					Math.sqrt(e.distanceToSqr(mc.player))));
			if (e.isInvisible()) sb.append("  invisible");
			if (e.isCurrentlyGlowing()) sb.append("  glowing");
			if (e.isNoGravity()) sb.append("  no-gravity");
			if (e instanceof net.minecraft.world.entity.LivingEntity le && le.isBaby()) sb.append("  baby");
			if (e instanceof net.minecraft.world.entity.decoration.ArmorStand a) sb.append(a.isSmall() ? "  small" : "").append(a.isMarker() ? "  marker" : "");
			sb.append(String.format(java.util.Locale.ROOT, "  box %.2fx%.2f", e.getBbWidth(), e.getBbHeight()));
			if (e.getVehicle() != null) sb.append("  riding #").append(e.getVehicle().getId());
			if (!e.getPassengers().isEmpty()) sb.append("  carries ").append(e.getPassengers().stream().map(p -> "#" + p.getId()).toList());
			sb.append('\n');
			if (e.hasCustomName()) sb.append("      name: ").append(styled(e.getCustomName())).append('\n');
			if (e instanceof net.minecraft.world.entity.LivingEntity le) {
				for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
					ItemStack s = le.getItemBySlot(slot);
					if (!s.isEmpty()) sb.append("      ").append(slot.getName()).append(": ").append(item(s)).append('\n');
				}
			}
			if (e instanceof net.minecraft.world.entity.Display.BlockDisplay bd && bd.blockRenderState() != null) sb.append("      block: ").append(bd.blockRenderState().blockState()).append('\n');
			if (e instanceof net.minecraft.world.entity.Display.ItemDisplay idp && idp.itemRenderState() != null) sb.append("      item: ").append(item(idp.itemRenderState().itemStack())).append('\n');
			if (e instanceof net.minecraft.world.entity.Display.TextDisplay td && td.textRenderState() != null) sb.append("      text: ").append(styled(td.textRenderState().text())).append('\n');
			if (e instanceof net.minecraft.world.entity.item.FallingBlockEntity fb) sb.append("      block: ").append(fb.getBlockState()).append('\n');
			if (e instanceof net.minecraft.world.entity.item.ItemEntity ie) sb.append("      item: ").append(item(ie.getItem())).append('\n');
		}
		// blocks: how many of each kind within 12 blocks, and where the rare kinds are (a mound, a wall, a pedestal is usually rare)
		sb.append("\n# blocks within 12 blocks (rare ones with their places)\n");
		java.util.Map<String, java.util.List<String>> blocks = new java.util.TreeMap<>();
		net.minecraft.core.BlockPos c = mc.player.blockPosition();
		for (net.minecraft.core.BlockPos p : net.minecraft.core.BlockPos.betweenClosed(c.offset(-12, -12, -12), c.offset(12, 12, 12))) {
			net.minecraft.world.level.block.state.BlockState s = mc.level.getBlockState(p);
			if (s.isAir()) continue;
			blocks.computeIfAbsent(s.toString(), k -> new java.util.ArrayList<>()).add(p.getX() + "," + p.getY() + "," + p.getZ());
		}
		for (java.util.Map.Entry<String, java.util.List<String>> en : blocks.entrySet()) {
			sb.append(String.format(java.util.Locale.ROOT, "%6d  %s", en.getValue().size(), en.getKey()));
			if (en.getValue().size() <= 6) sb.append("  at ").append(String.join("  ", en.getValue()));
			sb.append('\n');
		}
		Path dir = GlassConfig.dir().resolve("dumps");
		Files.createDirectories(dir);
		Path f = dir.resolve("nearby-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".txt");
		Files.writeString(f, sb.toString());
		return f;
	}

	private static String at(net.minecraft.world.phys.Vec3 v) {
		return String.format(java.util.Locale.ROOT, "%.1f, %.1f, %.1f", v.x, v.y, v.z);
	}

	/** A text with its colours: "{#FFAA00}Foxtrot {#555555}[Lv5]". */
	private static String styled(Component c) {
		StringBuilder b = new StringBuilder();
		c.visit((style, text) -> {
			if (style.getColor() != null) b.append("{#").append(String.format("%06X", style.getColor().getValue() & 0xFFFFFF)).append('}');
			b.append(text);
			return java.util.Optional.empty();
		}, net.minecraft.network.chat.Style.EMPTY);
		return b.toString().replace("\n", " / ");
	}

	/** An item: its kind, name, SkyBlock id and - for heads - the skin's texture id. */
	private static String item(ItemStack s) {
		StringBuilder b = new StringBuilder(s.getItem().toString());
		if (s.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) b.append(" \"").append(ItemUtil.name(s)).append('"');
		String id = dev.skyglass.data.SbKey.idOf(s);
		if (!id.isEmpty()) b.append(" id ").append(id);
		net.minecraft.world.item.component.ResolvableProfile p = s.get(net.minecraft.core.component.DataComponents.PROFILE);
		if (p != null) {
			for (com.mojang.authlib.properties.Property prop : p.partialProfile().properties().get("textures")) {
				try {
					String json = new String(java.util.Base64.getDecoder().decode(prop.value()), java.nio.charset.StandardCharsets.UTF_8);
					String url = com.google.gson.JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("textures").getAsJsonObject("SKIN").get("url").getAsString();
					b.append(" skin ").append(url.substring(url.lastIndexOf('/') + 1));
				} catch (RuntimeException ignored) {
					// not a skin
				}
			}
		}
		return b.toString();
	}

	/** The open menu as text: title, rows and every filled slot with name, lore and item data; null when no menu of this kind is open. */
	public static String describe() {
		Minecraft mc = Minecraft.getInstance();
		String title;
		int count;
		net.minecraft.world.inventory.AbstractContainerMenu menu;
		StringBuilder sb = new StringBuilder();
		if (mc.gui.screen() instanceof ContainerScreen cs) {
			ChestMenu chest = cs.getMenu();
			menu = chest;
			title = cs.getTitle().getString();
			count = chest.getRowCount() * 9;
			sb.append("title: ").append(title).append('\n');
			sb.append("rows: ").append(chest.getRowCount()).append('\n');
		} else if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen is) {
			// the own inventory (1.57.19): armour, the 36 slots and the off hand, for items that have no chest to lie in
			menu = is.getMenu();
			title = "Inventory";
			count = menu.slots.size();
			sb.append("title: ").append(title).append('\n');
		} else {
			return null;
		}
		for (int i = 0; i < count; i++) {
			ItemStack s = menu.getSlot(i).getItem();
			if (s.isEmpty()) continue;
			sb.append(String.format("%2d  %-34s x%-2d  %s%n", i, s.getItem().toString(), s.getCount(), ItemUtil.name(s)));
			for (String l : ItemUtil.lore(s)) sb.append("      | ").append(l).append('\n');
			// the item's own data (1.56.11): which keys an item really carries is what the data features have to be checked against
			net.minecraft.nbt.CompoundTag data = dev.skyglass.data.SbKey.data(s);
			if (data != null && !data.isEmpty()) {
				String d = data.toString();
				sb.append("      # ").append(d.length() > 1500 ? d.substring(0, 1500) + " …" : d).append('\n');
			}
		}
		return sb.toString();
	}

	public static void current() {
		Minecraft mc = Minecraft.getInstance();
		String text = describe();
		if (text == null) return;
		String title = mc.gui.screen() instanceof ContainerScreen cs ? cs.getTitle().getString() : "Inventory";
		try {
			Path dir = GlassConfig.dir().resolve("dumps");
			Files.createDirectories(dir);
			String safe = title.replaceAll("[^A-Za-z0-9._-]+", "_");
			Path f = dir.resolve(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + "-" + safe + ".txt");
			Files.writeString(f, text);
			if (mc.player != null) mc.player.sendSystemMessage(Component.literal("[SkyGlass] Dumped \"" + title + "\" to " + f));
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Dump failed", e);
		}
	}
}
