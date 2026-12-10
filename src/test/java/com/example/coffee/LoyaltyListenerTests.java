package com.example.coffee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.example.coffee.event.Drink;
import com.example.coffee.event.DrinkPrepared;
import com.example.coffee.event.LoyaltyRewardEarned;
import com.example.coffee.listener.LoyaltyListener;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

class LoyaltyListenerTests {
	@Test
	void publishesRewardOnlyForEveryFifthPreparedDrink() {
		ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
		LoyaltyListener listener = new LoyaltyListener(publisher);

		for (int i = 1; i <= 5; i++) {
			listener.on(new DrinkPrepared(
					"event-" + i, "order-" + i, Instant.now(), "C1", Drink.ESPRESSO));
			if (i < 5) {
				verify(publisher, never()).publishEvent(any(LoyaltyRewardEarned.class));
			}
		}

		var eventCaptor = org.mockito.ArgumentCaptor.forClass(LoyaltyRewardEarned.class);
		verify(publisher).publishEvent(eventCaptor.capture());
		assertThat(eventCaptor.getValue().customerId()).isEqualTo("C1");
		assertThat(eventCaptor.getValue().correlationId()).isEqualTo("order-5");
	}
}
