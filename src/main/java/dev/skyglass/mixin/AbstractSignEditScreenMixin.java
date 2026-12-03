package dev.skyglass.mixin;

import dev.skyglass.gui.SignHelper;
import net.minecraft.client.gui.font.TextFieldHelper;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** The sign editor's text, for the search suggestions and the calculator (see {@link SignHelper}). */
@Mixin(AbstractSignEditScreen.class)
public abstract class AbstractSignEditScreenMixin implements SignHelper.Access {
	@org.spongepowered.asm.mixin.injection.Inject(method = "extractRenderState", at = @org.spongepowered.asm.mixin.injection.At("HEAD"), cancellable = true)
	private void skyglass$hideMarketSign(net.minecraft.client.gui.GuiGraphicsExtractor graphics,
			int mouseX, int mouseY, float partialTick, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		if (SignHelper.replacesSign((AbstractSignEditScreen) (Object) this)) ci.cancel();
	}

	@Shadow
	@Final
	private String[] messages;
	@Shadow
	private int line;
	@Shadow
	private TextFieldHelper signField;

	@Shadow
	private void setMessage(String message) {
	}

	@Shadow
	private void onDone() {
	}

	@Override
	public String skyglass$first() {
		return messages[0];
	}

	@Override
	public int skyglass$line() {
		return line;
	}

	@Override
	public void skyglass$setFirst(String s) {
		int was = line;
		line = 0;
		setMessage(s);
		if (signField != null) signField.setCursorToEnd();
		line = was == 0 ? 0 : was;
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
