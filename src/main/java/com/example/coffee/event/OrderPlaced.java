package com.example.coffee.event;

import java.time.Instant;
import java.util.UUID;

public record OrderPlaced(String eventId, String correlationId, Instant timestamp,
		String customerId, Drink drink) {
	public static OrderPlaced of(String customerId, Drink drink) {
		String correlationId = UUID.randomUUID().toString();
		return new OrderPlaced(UUID.randomUUID().toString(), correlationId, Instant.now(), customerId, drink);
	}
}
