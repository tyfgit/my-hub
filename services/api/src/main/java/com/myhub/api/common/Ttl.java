package com.myhub.api.common;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Redis TTL 抖动：基准 ±10%，防止同类 key 同时过期造成雪崩。
 */
public final class Ttl {

	private Ttl() {
	}

	public static Duration withJitter(Duration base) {
		long millis = base.toMillis();
		if (millis <= 10) {
			return base;
		}
		long delta = Math.max(1, Math.round(millis * 0.1));
		long jittered = ThreadLocalRandom.current().nextLong(millis - delta, millis + delta + 1);
		return Duration.ofMillis(jittered);
	}

}