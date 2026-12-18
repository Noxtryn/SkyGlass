package dev.skyglass.mining;

import java.util.concurrent.ThreadLocalRandom;

/** One plan per supply. A failed request waits for fresh stock instead of polling with /gfs. */
final class RefillPlan {
	private long before, watchUntil, due, expected, sentAt;
	private long stockAtSend;
	private boolean received;

	void watch(long now, long count) {
		if (count > 0 && (now > watchUntil || count > before)) {
			before = count;
			watchUntil = now + 2500;
		}
	}

	boolean active() {
		return before > 0 || due != 0;
	}

	void observe(long now, long count) {
		if (now > watchUntil) before = 0;
		if (count < before) {
			before = 0;
			if (received) sentAt = 0;
			expected = count;
			due = now + ThreadLocalRandom.current().nextLong(750, 1501);
		}
		if (count >= 64 || count < expected) due = 0;
		if (count > expected) {
			received = true;
			expected = count;
		}
	}

	long request(long now, long count, Long stock) {
		if (due == 0 || now < due || count >= 64) return 0;
		if (stock != null && stock <= 0) {
			stockAtSend = stock;
			return 0;
		}
		if (sentAt != 0) {
			if (stock != null && stock < stockAtSend) stockAtSend = stock;
			if (now - sentAt < 3000 || stock == null || stock <= stockAtSend) return 0;
		}
		long amount = Math.min(64 - count, stock == null ? 64 : stock);
		sentAt = now;
		received = false;
		stockAtSend = stock == null ? 0 : stock;
		expected = count;
		return amount;
	}
}
