package com.example.coffee.store;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class OrderStatusStore {
	private final ConcurrentHashMap<String, String> statuses = new ConcurrentHashMap<>();

	public void put(String correlationId, String status) {
		statuses.put(correlationId, status);
	}

	public void putIfAbsent(String correlationId, String status) {
		statuses.putIfAbsent(correlationId, status);
	}

	public void transition(String correlationId, String expected, String next) {
		statuses.replace(correlationId, expected, next);
	}

	public void remove(String id) { statuses.remove(id); }

	public Optional<String> get(String correlationId) {
		return Optional.ofNullable(statuses.get(correlationId));
	}
}
