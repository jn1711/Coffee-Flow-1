package com.example.coffee.event;

import java.time.Instant;
import java.util.UUID;

public record LowStockDetected(String eventId, String correlationId, Instant timestamp,
		String ingredient, int remaining) {
	public static LowStockDetected of(String correlationId, String ingredient, int remaining) {
		return new LowStockDetected(UUID.randomUUID().toString(), correlationId, Instant.now(), ingredient, remaining);
	}
}
