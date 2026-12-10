package com.example.coffee.listener;

import com.example.coffee.event.DrinkPrepared;
import com.example.coffee.event.IngredientsReserved;
import com.example.coffee.event.OrderPlaced;
import com.example.coffee.event.OrderRejected;
import com.example.coffee.store.OrderStatusStore;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class OrderStatusListener {
	private final OrderStatusStore statuses;

	public OrderStatusListener(OrderStatusStore statuses) {
		this.statuses = statuses;
	}

	@EventListener
	@Order(Ordered.HIGHEST_PRECEDENCE)
	public void on(OrderPlaced event) {
		statuses.putIfAbsent(event.correlationId(), "NEW");
	}

	@EventListener
	@Order(Ordered.HIGHEST_PRECEDENCE)
	public void on(IngredientsReserved event) {
		statuses.transition(event.correlationId(), "NEW", "PREPARING");
	}

	@EventListener
	@Order(Ordered.HIGHEST_PRECEDENCE)
	public void on(DrinkPrepared event) {
		statuses.put(event.correlationId(), "READY");
	}

	@EventListener
	@Order(Ordered.HIGHEST_PRECEDENCE)
	public void on(OrderRejected event) {
		statuses.put(event.correlationId(), "REJECTED");
	}
}
