package com.example.coffee.listener;

import com.example.coffee.event.DrinkPrepared;
import com.example.coffee.event.LoyaltyRewardEarned;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class LoyaltyListener {
	private final ConcurrentMap<String, Integer> counters = new ConcurrentHashMap<>();
	private final ApplicationEventPublisher publisher;

	public LoyaltyListener(ApplicationEventPublisher publisher) {
		this.publisher = publisher;
	}

	@EventListener
	public void on(DrinkPrepared event) {
		int count = counters.merge(event.customerId(), 1, Integer::sum);
		if (count % 5 == 0) {
			publisher.publishEvent(LoyaltyRewardEarned.of(event.correlationId(), event.customerId()));
		}
	}
}
