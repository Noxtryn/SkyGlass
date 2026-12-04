package dev.skyglass.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The game's own line to Mojang, for the sign-in of the roles when another mod has switched the chat key off (5.0). */
@Mixin(Minecraft.class)
public interface MinecraftKeysAccessor {
	@Accessor("userApiService")
	UserApiService skyglass$userApiService();
}
