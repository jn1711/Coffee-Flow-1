package com.example.coffee.event;

import java.time.Instant;
import java.util.UUID;

public record LoyaltyRewardEarned(String eventId, String correlationId, Instant timestamp, String customerId) {
	public static LoyaltyRewardEarned of(String correlationId, String customerId) {
		return new LoyaltyRewardEarned(UUID.randomUUID().toString(), correlationId, Instant.now(), customerId);
	}
}
