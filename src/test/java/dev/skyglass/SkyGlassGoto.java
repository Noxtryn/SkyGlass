package dev.skyglass;

/** Hands the tests the /sg goto command as it is registered. */
public final class SkyGlassGoto {
	private SkyGlassGoto() {
	}

	public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> command() {
		return SkyGlassCommands.gotoCommand();
	}
}
