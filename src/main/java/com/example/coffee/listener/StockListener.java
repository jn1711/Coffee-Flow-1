package com.example.coffee.listener;

import com.example.coffee.event.IngredientsReserved;
import com.example.coffee.event.LowStockDetected;
import com.example.coffee.event.OrderPlaced;
import com.example.coffee.event.OrderRejected;
import com.example.coffee.store.InventoryStore;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class StockListener {
	private final InventoryStore inventory;
	private final ApplicationEventPublisher publisher;

	public StockListener(InventoryStore inventory, ApplicationEventPublisher publisher) {
		this.inventory = inventory;
		this.publisher = publisher;
	}

	@EventListener
	public void on(OrderPlaced event) {
		InventoryStore.Reservation reservation = inventory.reserve(event.drink());
		Optional<String> missing = reservation.missingIngredient();
		if (missing.isPresent()) {
			publisher.publishEvent(OrderRejected.of(event.correlationId(), "Not enough " + missing.get()));
			return;
		}

		publisher.publishEvent(IngredientsReserved.of(
				event.correlationId(), event.customerId(), event.drink()));
		if (reservation.beansCrossedLow()) {
			publisher.publishEvent(LowStockDetected.of(
					event.correlationId(), "beans", reservation.beansRemaining()));
		}
		if (reservation.milkCrossedLow()) {
			publisher.publishEvent(LowStockDetected.of(
					event.correlationId(), "milk", reservation.milkRemaining()));
		}
	}
}
