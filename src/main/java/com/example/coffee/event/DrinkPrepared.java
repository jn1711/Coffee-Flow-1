package com.example.coffee.event;

import java.time.Instant;
import java.util.UUID;

public record DrinkPrepared(String eventId, String correlationId, Instant timestamp,
		String customerId, Drink drink) {
	public static DrinkPrepared of(String correlationId, String customerId, Drink drink) {
		return new DrinkPrepared(UUID.randomUUID().toString(), correlationId, Instant.now(), customerId, drink);
	}
}
