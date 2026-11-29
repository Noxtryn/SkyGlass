package dev.skyglass.combat;

/**
 * What SkyGlass notes on a creeper's render state (mixin/CreeperRenderStateMixin): 0 = a creeper like any other, else a ghost of the
 * Mist that is drawn with a look of its own ({@link GhostLook}) - the number is 1 plus a few bits of its id, so every ghost breathes
 * at its own pace.
 */
public interface GhostState {
	int skyglass$ghost();

	void skyglass$ghost(int ghost);
}
