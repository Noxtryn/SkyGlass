package dev.skyglass.world;

/** A framed map's render state with a note on it: which piece of your own picture it shows, or -1 (put there by mixin/MapRenderStateMixin, see {@link HubMap}). */
public interface HubMapPiece {
	int skyglass$piece();

	void skyglass$piece(int cell);
}
