package dev.skyglass.mmm;

/** Visual timing of a money swarm; independent of the actual reward ledger. */
public record MoneyFlight(long firstLanding, int count, int stagger) {
	public MoneyFlight {
		if (count < 1 || stagger < 1) throw new IllegalArgumentException("Invalid swarm timing");
	}

	public long lastLanding() {
		return firstLanding + (long) (count - 1) * stagger;
	}

	public int landed(long now) {
		if (now < firstLanding) return 0;
		return (int) Math.min(count, 1 + (now - firstLanding) / stagger);
	}

	public double remaining(double value, long now) {
		return value * (count - landed(now)) / count;
	}
}
