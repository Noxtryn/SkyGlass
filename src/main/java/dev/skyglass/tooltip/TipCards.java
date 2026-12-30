package dev.skyglass.tooltip;

import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.EnchantColors;
import dev.skyglass.data.Prices;
import dev.skyglass.data.SbKey;
import dev.skyglass.debug.DebugLog;
import dev.skyglass.gui.Letters;
import dev.skyglass.gui.Theme;
import dev.skyglass.mixin.ClientTextTooltipAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.world.item.ItemStack;

/**
 * Where every tooltip of the game passes through (mixin/GuiGraphicsExtractorMixin): its lines are answered with one {@link TipCard}. An item's is read and laid
 * out, any other text only gets the letters. The last card is kept: the game asks for the same tooltip again in every frame.
 */
public final class TipCards {
	private TipCards() {
	}

	private static TipCard card;
	private static long cardKey, strangeKey;
	/** A card failed for a reason that has nothing to do with its text: Minecraft's own lines until the next start. */
	static boolean broken;

	/** Whether item tooltips are laid out by SkyGlass. */
	public static boolean on() {
		return GlassConfig.get().tipCard && !broken;
	}

	/** Whatever goes wrong with a card costs the card, never the game. */
	static void fail(Throwable t) {
		if (!broken) SkyGlass.LOGGER.error("The item tooltip failed: Minecraft's own until the next start", t);
		broken = true;
		card = null;
		DebugLog.error("tooltip.TipCards", t);
	}

	/** Whether the frame around it is Minecraft's: then its letters and its colours are, too. */
	static boolean plain() {
		return Theme.classic() || !GlassConfig.get().glassTooltips;
	}

	/** The components to draw in place of {@code parts}; {@code stack}: the item they tell of, null for any other tooltip. */
	public static List<ClientTooltipComponent> swap(List<ClientTooltipComponent> parts, ItemStack stack) {
		if (parts.isEmpty() || !on()) return parts;
		boolean item = stack != null && !stack.isEmpty();
		if (!item && plain()) return parts;
		try {
			List<FormattedCharSequence> text = new ArrayList<>(parts.size());
			List<ClientTooltipComponent> out = new ArrayList<>(2);
			out.add(null);
			for (ClientTooltipComponent c : parts) {
				if (c.getClass() == ClientTextTooltip.class) text.add(((ClientTextTooltipAccessor) c).skyglass$text());
				else out.add(c); // a bundle's content, another mod's picture: stays, under the card
			}
			if (text.isEmpty() || out.size() > 3) return parts; // another mod lays this one out itself
			TipCard c = card(text, item ? stack : null);
			if (c == null) return parts;
			c.alone = out.size() == 1;
			out.set(0, c);
			return out;
		} catch (Throwable t) {
			fail(t);
			return parts;
		}
	}

	/** Null: a line in it that cannot be laid out; this tooltip stays the game's. */
	private static TipCard card(List<FormattedCharSequence> text, ItemStack stack) {
		String id = stack == null ? "" : SbKey.idOf(stack);
		List<Prices.GemSlot> slots = id.isEmpty() ? null : Prices.gemSlots(id);
		Key k = new Key();
		for (FormattedCharSequence line : text) {
			line.accept(k);
			k.add('\n');
		}
		GlassConfig cfg = GlassConfig.get();
		k.add(plain() ? 1 : 2);
		k.add((cfg.ownLetters ? 1 : 0) | (cfg.tipStatParts ? 2 : 0) | (cfg.enchantNumbers ? 4 : 0) | (cfg.enchantChroma ? 8 : 0) | (cfg.enchantHideDesc ? 16 : 0) | (cfg.itemStacking ? 32 : 0) | (cfg.enchantColors ? 64 : 0));
		int room = Minecraft.getInstance().getWindow().getGuiScaledHeight();
		k.add((int) Minecraft.getInstance().getWindow().getGuiScale());
		k.add(room);
		k.add(cfg.accent);
		k.add(System.identityHashCode(slots));
		if (stack != null) {
			k.add(System.identityHashCode(stack.getItem()));
			k.add(System.identityHashCode(stack.get(DataComponents.CUSTOM_DATA)));
		}
		if (card != null && k.value == cardKey) return card;
		if (k.value == strangeKey) return null;
		try {
			TipCard made = make(Minecraft.getInstance().font, text.stream().map(TipLine::of).toList(), stack, slots, room);
			card = made;
			cardKey = k.value;
			return made;
		} catch (RuntimeException e) {
			strangeKey = k.value;
			DebugLog.error("tooltip.TipCards:card", e);
			return null;
		}
	}

	/** {@code room}: how high the screen is; a card that is higher is laid out closer. */
	static TipCard make(Font font, List<TipLine> lines, ItemStack stack, List<Prices.GemSlot> slots, int room) {
		GlassConfig cfg = GlassConfig.get();
		TipReader.Read read = stack == null ? TipReader.lines(lines)
				: TipReader.read(lines, new TipReader.Known(SbKey.data(stack), slots, cfg.enchantHideDesc, EnchantColors.isAxe(stack), cfg.itemStacking));
		TipCard made = new TipCard(font, read, stack, false);
		return made.getHeight(font) + 12 <= room ? made : new TipCard(font, read, stack, true);
	}

	/** Everything a card depends on, as one number. */
	private static final class Key implements FormattedCharSink {
		long value = 1125899906842597L;

		void add(int v) {
			value = value * 1000003L + v;
		}

		@Override
		public boolean accept(int at, Style style, int letter) {
			add(letter);
			add(style.getColor() == null ? -1 : style.getColor().getValue());
			add((style.isBold() ? 1 : 0) | (style.isItalic() ? 2 : 0) | (style.isStrikethrough() ? 4 : 0) | (style.isObfuscated() ? 8 : 0) | (style.isUnderlined() ? 16 : 0));
			return true;
		}
	}
}
