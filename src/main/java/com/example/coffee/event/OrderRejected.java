package com.example.coffee.event;

import java.time.Instant;
import java.util.UUID;

public record OrderRejected(String eventId, String correlationId, Instant timestamp, String reason) {
	public static OrderRejected of(String correlationId, String reason) {
		return new OrderRejected(UUID.randomUUID().toString(), correlationId, Instant.now(), reason);
	}
}
