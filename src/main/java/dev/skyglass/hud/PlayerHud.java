package dev.skyglass.hud;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.mixin.PlayerHudStateInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector2f;

/** A live front-facing render snapshot; never changes the player's entity or camera. */
public final class PlayerHud {
    private PlayerHud() {}
    public static void render(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (failed || !GlassConfig.get().livePlayerHud || mc.player == null || mc.level == null) return;
        // 4.14: only on SkyBlock, and by default at the top left - the bottom left is where the chat is
        if (!dev.skyglass.board.BoardReader.onHypixel() || dev.skyglass.board.BoardReader.island() == dev.skyglass.board.Island.UNKNOWN) return;
        int x = 8, y = 8, w = 76, h = 116;
        HudLayout.begin(g, "live-player", x, y, w, h);
        try {
            if (GlassConfig.get().livePlayerHudBackground) GlassKit.pane(g, x, y, w, h, GlassConfig.get().cornerRadius);
            if (!dev.skyglass.gui.Glass.visible(g, x + 3, y + 3, w - 6, h - 6)) return;
            var state = PlayerHudStateInvoker.skyglass$extract(mc.player);
            state.lightCoords = net.minecraft.util.LightCoordsUtil.FULL_BRIGHT; // #mc26.2
            if (state instanceof net.minecraft.client.renderer.entity.state.ArmedEntityRenderState armed) {
                refreshVacuumHand(mc, armed.rightHandItemState, armed.rightHandItemStack,
                        net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND);
                refreshVacuumHand(mc, armed.leftHandItemState, armed.leftHandItemStack,
                        net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND);
            }
            // only the player: no name or score over the head, no shadow, no glow outline, no fire
            state.nameTag = null;
            state.scoreText = null;
            state.shadowPieces.clear();
            state.outlineColor = 0;
            state.displayFireAnimation = false;
            if (state instanceof LivingEntityRenderState living) {
                // Lock the observer in front of the body; the head looks straight at you too (15.12.2026: turned and tilted it looked odd).
                living.bodyRot = 180f;
                living.yRot = 0f;
                living.xRot = 0f;
                living.hasRedOverlay = false;
                living.boundingBoxWidth /= living.scale;
                living.boundingBoxHeight /= living.scale;
                living.scale = 1f;
            }
            // Entity picture-in-picture ignores the GUI pose: resolve its screen rectangle explicitly.
            var pose = g.pose();
            Vector2f topLeft = pose.transformPosition(new Vector2f(x + 3, y + 3));
            Vector2f bottomRight = pose.transformPosition(new Vector2f(x + w - 3, y + h - 3));
            float hudScale = (float) Math.hypot(pose.m00(), pose.m01());
            // 6.2 (asked for): a bit smaller than before (was 47) so the figure sits normally in the card with room around it
            g.entity(state, 40f * hudScale, new Vector3f(0, state.boundingBoxHeight / 2f + 0.0625f, 0),
                    new Quaternionf().rotateZ((float) Math.PI), new Quaternionf(), Math.round(topLeft.x), Math.round(topLeft.y),
                    Math.round(bottomRight.x), Math.round(bottomRight.y));
        } catch (RuntimeException e) {
            failed = true; // one broken figure must not take the rest of the HUD with it
            dev.skyglass.SkyGlass.LOGGER.warn("The live player card could not be drawn and stays off until the next start", e);
        } finally {
            HudLayout.end(g);
        }
    }

    private static boolean failed;
    /** Resolve the HUD's own hand snapshot after entity extraction, including custom item-model components. */
    private static void refreshVacuumHand(Minecraft mc,
            net.minecraft.client.renderer.item.ItemStackRenderState target,
            net.minecraft.world.item.ItemStack stack, net.minecraft.world.item.ItemDisplayContext context) {
        if (stack == null || !dev.skyglass.combat.Ghosts.vacuumGauntlet(stack)) return;
        var rendered = stack.copy();
        rendered.set(net.minecraft.core.component.DataComponents.ITEM_MODEL,
                net.minecraft.resources.Identifier.fromNamespaceAndPath("skyglass", "ghost_vacuum_gauntlet_hud"));
        mc.getItemModelResolver().updateForLiving(target, rendered, context, mc.player);
    }

}
