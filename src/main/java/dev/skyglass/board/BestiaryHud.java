package dev.skyglass.board;

import dev.skyglass.combat.SlayerHelper;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.data.SbKey;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class BestiaryHud {
	public record Mob(String area, String name, String texture, String item) { }
	record Progress(String name, long left, String value, float fraction) { }
	static final Comparator<Progress> PRIORITY = Comparator.comparingLong(
			(Progress row) -> row.left() == 0 ? Long.MAX_VALUE - 1 : row.left()).thenComparing(Progress::name);
	private static final Pattern PROGRESS = Pattern.compile("^(.+?)(?: (?:[IVXLCDM]+|[0-9]+))?\\s*:\\s*(?:([\\d,]+)\\s*/\\s*([\\d,]+)|(MAX(?:ED)?)(?: OUT)?)$", Pattern.CASE_INSENSITIVE);
	private static final Pattern MAXED = Pattern.compile("^(.+?)\\s+MAX(?:ED)?(?: OUT)?$", Pattern.CASE_INSENSITIVE);
	private static final Map<String, ItemStack> HEADS = new HashMap<>();
	private static final int AUTOMATIC_ROWS = 8;
	private static Widget card;
	private static Object world;
	private static boolean diana;
	private static int ticks;
	private BestiaryHud() { }

	private static final class Catalog {
		static final List<Mob> MOBS = read();
		static final Map<String, Mob> BY_NAME = index();
		static final List<Mob> PICKS = MOBS.stream().filter(mob -> BY_NAME.get(key(mob.name())) == mob).toList();
		static final Map<String, Set<String>> AREAS = areas();
		private static Map<String, Set<String>> areas() {
			Map<String, Set<String>> map = new HashMap<>();
			for (Mob mob : MOBS) map.computeIfAbsent(key(mob.name()), ignored -> new HashSet<>()).add(mob.area());
			return map;
		}
		private static Map<String, Mob> index() {
			Map<String, Mob> map = new HashMap<>();
			for (Mob mob : MOBS) {
				map.merge(key(mob.name()), mob, (first, next) -> first.texture().isBlank() ? next : first);
			}
			return map;
		}
		private static List<Mob> read() {
			List<Mob> mobs = new ArrayList<>();
			try (var in = BestiaryHud.class.getResourceAsStream("/assets/skyglass/data/bestiary.tsv")) {
				if (in == null) return List.of();
				try (var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
					reader.lines().forEach(line -> {
						String[] fields = line.split("\\t", -1);
						if (fields.length >= 2 && fields.length <= 4) mobs.add(new Mob(fields[0], fields[1],
								fields.length >= 3 ? fields[2] : "", fields.length == 4 ? fields[3] : ""));
					});
				}
			} catch (IOException e) {
				dev.skyglass.SkyGlass.LOGGER.warn("Could not read the Bestiary catalog", e);
			}
			return mobs.stream().sorted(Comparator.comparing(Mob::name)).toList();
		}
	}

	public static List<Mob> mobs() { return Catalog.PICKS; }
	public static String key(String name) { return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", ""); }

	public static ItemStack icon(Mob mob) {
		if (mob == null) return HEADS.computeIfAbsent("", ignored -> new ItemStack(Items.SKELETON_SKULL));
		return HEADS.computeIfAbsent(mob.name(), ignored -> {
			if (!mob.texture().isBlank()) return Icons.head("bestiary:" + mob.name(), "#" + mob.texture());
			ItemStack item = Icons.of(mob.item());
			return item == null || item.isEmpty() ? new ItemStack(Items.SKELETON_SKULL) : item;
		});
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(BestiaryHud::tick);
		UseItemCallback.EVENT.register((player, level, hand) -> spade(player, level, hand));
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> spade(player, level, hand));
	}

	private static InteractionResult spade(net.minecraft.world.entity.player.Player player, Object level, InteractionHand hand) {
		Minecraft mc = Minecraft.getInstance();
		if (player == mc.player && level == mc.level && hand == InteractionHand.MAIN_HAND && GlassConfig.get().bestiaryHud && BoardReader.island() == Island.HUB) {
			String id = SbKey.idOf(player.getItemInHand(hand));
			if (id != null && id.matches("(ANCESTRAL|ARCHAIC|DEIFIC)_SPADE")) {
				world = mc.level;
				diana = true;
			}
		}
		return InteractionResult.PASS;
	}

	private static String area(Island island) {
		return switch (island) {
			case HUB -> "hub";
			case PRIVATE -> "dynamic";
			case FARMING -> "farming_1";
			case GARDEN -> "garden";
			case SPIDER -> "combat_1";
			case END -> "combat_3";
			case CRIMSON -> "crimson_isle";
			case DEEP_CAVERNS -> "mining_2";
			case DWARVEN, MINESHAFT -> "mining_3";
			case HOLLOWS -> "crystal_hollows";
			case PARK -> "foraging_1";
			case GALATEA -> "foraging_2";
			case TORRHUS -> "foraging_3";
			case WINTER -> "jerry";
			case KUUDRA -> "kuudra";
			case CATACOMBS -> "catacombs";
			case BAYOU -> "backwater_bayou";
			case LOTUS -> "lotus_atoll";
			case SAFARI -> "safari";
			default -> "";
		};
	}

	static boolean include(String name, Island island, SlayerHelper.Kind slayer, boolean diana) {
		String id = key(name);
		Set<String> areas = Catalog.AREAS.getOrDefault(id, Set.of());
		if (slayer == SlayerHelper.Kind.REVENANT) return areas.contains("revenant") || id.equals("graveyardzombie") || id.matches(".*(revenant|atoned|deformed).*");
		if (slayer == SlayerHelper.Kind.SVEN) return areas.contains("sven") || id.matches(".*(sven|packmaster|packenforcer|packdefender).*");
		if (slayer == SlayerHelper.Kind.TARANTULA) return id.matches(".*(spider|tarantula|broodfather|vermin|arachne).*");
		if (slayer == SlayerHelper.Kind.VOID) return id.matches(".*(enderman|voidling|voidgloom|zealot).*");
		if (slayer == SlayerHelper.Kind.INFERNO) return id.matches(".*(blaze|demon|inferno|quazii|typhoeus).*");
		if (slayer == SlayerHelper.Kind.VAMPIRE) return id.matches(".*(vampire|thrall|fledgling|bloodfiend).*");
		if (island == Island.HUB && diana) return areas.contains("mythological_creatures");
		if (island == Island.HUB && id.equals("shinypig")) return false;
		return areas.contains(area(island)) || island == Island.WINTER && areas.contains("winter");
	}

	private static void tick(Minecraft mc) {
		if (mc.level != world) { world = mc.level; diana = false; card = null; }
		if (!GlassConfig.get().bestiaryHud || mc.player == null || mc.level == null) { card = null; diana = false; return; }
		if (++ticks % 10 != 0) return;
		Island island = BoardReader.island();
		if (island == Island.UNKNOWN) { card = null; return; }
		BoardState state = BoardReader.state();
		SlayerHelper.Kind slayer = state == null ? SlayerHelper.Kind.OTHER : SlayerHelper.kindOf(state.slayerBoss);
		if (island != Island.HUB || slayer != SlayerHelper.Kind.OTHER) diana = false;
		var tab = BoardReader.tab();
		var widget = tab.wPrefix("bestiary");
		List<String> lines = widget == null ? tab.lines("bestiary") : widget.lines();
		Widget next = Widget.of("bestiary", Symbols.SKULL, Ui.MINT, "Bestiary", 172);
		boolean automatic = GlassConfig.get().bestiaryMode != 1;
		boolean missingWidget = widget == null && lines.isEmpty();
		if (!automatic && missingWidget) {
			card = next.row("Enable Bestiary in /widget", "").foot("Show all details on every island.").layout(mc.font);
			return;
		}
		next.trailing(GlassConfig.get().bestiaryMode == 1 ? "Selected"
				: slayer != SlayerHelper.Kind.OTHER ? "Slayer" : diana ? "Diana" : "Island");
		List<Progress> progress = new ArrayList<>();
		boolean hasDetails = false;
		for (String raw : lines) {
			Progress row = parse(raw);
			if (row == null) continue;
			hasDetails = true;
			boolean matches = GlassConfig.get().bestiaryMode == 1
					? GlassConfig.get().bestiaryMobs.contains(key(row.name()))
					: include(row.name(), island, slayer, diana);
			if (matches) progress.add(row);
		}
		progress.sort(PRIORITY);
		if (missingWidget) next.foot("Enable Bestiary in /widget on this island.");
		else if (!hasDetails) next.foot("Show all Bestiary details in /widget.");
		else if (progress.isEmpty()) next.foot(GlassConfig.get().bestiaryMode == 1 ? "No selected mobs in this widget." : "No matching mobs in this widget.");
		int shown = 0;
		Set<String> visible = new HashSet<>();
		for (Progress p : progress) {
			if (shown >= (automatic ? AUTOMATIC_ROWS : 7)) break;
			if (!visible.add(key(p.name()))) continue;
			ItemStack head = icon(Catalog.BY_NAME.get(key(p.name())));
			if (p.left() == Long.MAX_VALUE) next.row(head, p.name(), Ui.SECONDARY, p.value(), "", Ui.SECONDARY);
			else next.bar(head, p.name(), Ui.LABEL, p.value(), "", p.fraction(), Ui.MINT);
			shown++;
		}
		if (automatic && shown < AUTOMATIC_ROWS) {
			for (Mob mob : mobs()) {
				if (shown >= AUTOMATIC_ROWS) break;
				if (!include(mob.name(), island, slayer, diana) || !visible.add(key(mob.name()))) continue;
				next.row(icon(mob), mob.name(), Ui.SECONDARY, "—", "");
				shown++;
			}
			for (; shown < AUTOMATIC_ROWS; shown++) next.row("—", "");
		}
		card = next.layout(mc.font);
	}

	static Progress parse(String raw) {
		String text = raw.replaceAll("§.", "").strip();
		var match = PROGRESS.matcher(text);
		if (!match.matches()) {
			var max = MAXED.matcher(text);
			return max.matches() ? new Progress(max.group(1).strip(), Long.MAX_VALUE, "MAX", 1) : null;
		}
		String name = match.group(1).strip();
		if (match.group(4) != null) return new Progress(name, Long.MAX_VALUE, "MAX", 1);
		try {
			long current = Long.parseLong(match.group(2).replace(",", "")), target = Long.parseLong(match.group(3).replace(",", ""));
			if (target <= 0) return null;
			return new Progress(name, Math.max(0, target - current), match.group(2) + "/" + match.group(3),
					Math.min(1, (float) current / target));
		} catch (NumberFormatException ignored) { return null; }
	}

	public static void render(GuiGraphicsExtractor graphics) {
		if (card != null && GlassConfig.get().bestiaryHud) card.show(graphics, Minecraft.getInstance().font, graphics.guiWidth() - 179, 110);
	}
}
