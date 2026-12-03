package dev.skyglass.mixin;
import java.util.ArrayList;
import java.util.Collection;
import dev.skyglass.combat.GhostAreaPack;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
/** Repository order is low to high priority; selected Ghost overlays always go last. */
@Mixin(PackRepository.class)
public abstract class GhostPackPriorityMixin {
    @ModifyVariable(method = "setSelected", at = @At("HEAD"), argsOnly = true)
    private Collection<String> skyglass$priority(Collection<String> ids) {
        var ordered = new ArrayList<String>();
        for (String id : ids) if (!GhostAreaPack.matches(id)) ordered.add(id);
        for (String id : ids) if (GhostAreaPack.matches(id)) ordered.add(id);
        return ordered;
    }
}
