package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.skyglass.gui.SignHelper;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** The sign editor's text, for the search suggestions and the calculator (see {@link SignHelper}) - Minecraft 26.4: every line is a field of its own. */
@Mixin(AbstractSignEditScreen.class)
public abstract class AbstractSignEditScreenMixin extends Screen implements SignHelper.Access {
	protected AbstractSignEditScreenMixin(Component title) {
		super(title);
	}

	@Shadow
	@Final
	private String[] messages;

	@Shadow
	private void setMessage(int line, String message) {
	}

	@Shadow
	private void onDone() {
	}

	/** The board, which belongs to the background now, while SkyGlass's search stands in its place. */
	@WrapOperation(method = "extractBackground",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractSignEditScreen;extractSignBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
	private void skyglass$hideMarketSign(AbstractSignEditScreen self, GuiGraphicsExtractor g, Operation<Void> original) {
		if (!SignHelper.replacesSign(self)) original.call(self, g);
	}

	/** ... and its lines and button: the sign's class leaves drawing them to {@link Screen}. */
	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		if (!SignHelper.replacesSign(this)) super.extractRenderState(g);
	}

	/** The field of a line: they are the window's only ones, from the top. */
	private EditBox skyglass$box(int line) {
		int i = 0;
		for (var c : children()) if (c instanceof EditBox b && i++ == line) return b;
		return null;
	}

	@Override
	public String skyglass$first() {
		return messages[0];
	}

	@Override
	public int skyglass$line() {
		for (int i = 0; i < messages.length; i++) {
			EditBox b = skyglass$box(i);
			if (b != null && b.isFocused()) return i;
		}
		return 0;
	}

	@Override
	public void skyglass$setFirst(String s) {
		EditBox b = skyglass$box(0);
		if (b != null) {
			b.setValue(s);
			b.moveCursorToEnd(false);
		}
		setMessage(0, s); // the field says it, too - unless it had its own idea of what fits
	}

	@Override
	public String skyglass$lines() {
		return String.join("\n", messages);
	}

	@Override
	public void skyglass$done() {
		onDone();
	}
}
