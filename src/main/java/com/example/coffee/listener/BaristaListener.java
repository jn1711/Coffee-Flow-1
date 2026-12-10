package com.example.coffee.listener;

import com.example.coffee.event.DrinkPrepared;
import com.example.coffee.event.IngredientsReserved;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class BaristaListener {
	private static final Logger log = LoggerFactory.getLogger(BaristaListener.class);
	private final ApplicationEventPublisher publisher;

	public BaristaListener(ApplicationEventPublisher publisher) {
		this.publisher = publisher;
	}

	@EventListener
	public void on(IngredientsReserved event) {
		log.info("Preparing {} for order {}", event.drink(), event.correlationId());
		publisher.publishEvent(DrinkPrepared.of(
				event.correlationId(), event.customerId(), event.drink()));
	}
}
