package com.example.coffee.event;

import java.time.Instant;
import java.util.UUID;

public record IngredientsReserved(String eventId, String correlationId, Instant timestamp,
		String customerId, Drink drink) {
	public static IngredientsReserved of(String correlationId, String customerId, Drink drink) {
		return new IngredientsReserved(UUID.randomUUID().toString(), correlationId, Instant.now(), customerId, drink);
	}
}
