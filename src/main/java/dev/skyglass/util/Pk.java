package dev.skyglass.util;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;

/**
 * The particle packet's numbers. 26.3 made the packet a record with other names (and one speed per axis instead of one for all), so
 * everything that reads particles asks here (5.0, see {@link Mc}).
 */
public final class Pk {
	private Pk() {
	}

	public static ParticleOptions particle(ClientboundLevelParticlesPacket p) {
		return p.getParticle(); // #mc26.2
		//#mc26.3 return p.particle();
	}

	public static double x(ClientboundLevelParticlesPacket p) {
		return p.getX(); // #mc26.2
		//#mc26.3 return p.x();
	}

	public static double y(ClientboundLevelParticlesPacket p) {
		return p.getY(); // #mc26.2
		//#mc26.3 return p.y();
	}

	public static double z(ClientboundLevelParticlesPacket p) {
		return p.getZ(); // #mc26.2
		//#mc26.3 return p.z();
	}

	public static float xDist(ClientboundLevelParticlesPacket p) {
		return p.getXDist(); // #mc26.2
		//#mc26.3 return p.xDist();
	}

	public static float yDist(ClientboundLevelParticlesPacket p) {
		return p.getYDist(); // #mc26.2
		//#mc26.3 return p.yDist();
	}

	public static float zDist(ClientboundLevelParticlesPacket p) {
		return p.getZDist(); // #mc26.2
		//#mc26.3 return p.zDist();
	}

	/** The packet's speed. In 26.3 there is one per axis; a server that speaks the older protocol fills all three with the one it sent. */
	public static float speed(ClientboundLevelParticlesPacket p) {
		return p.getMaxSpeed(); // #mc26.2
		//#mc26.3 return p.xMaxSpeed();
	}

	public static int count(ClientboundLevelParticlesPacket p) {
		return p.getCount(); // #mc26.2
		//#mc26.3 return p.count();
	}
}
