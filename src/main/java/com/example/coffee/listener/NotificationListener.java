package com.example.coffee.listener;

import com.example.coffee.event.DrinkPrepared;
import com.example.coffee.event.LowStockDetected;
import com.example.coffee.event.LoyaltyRewardEarned;
import com.example.coffee.event.OrderRejected;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationListener {
	private static final Logger log = LoggerFactory.getLogger(NotificationListener.class);

	@EventListener
	public void on(DrinkPrepared event) {
		log.info("[{}] Сіздің {} дайын", event.correlationId(), drinkName(event.drink().name()));
	}

	@EventListener
	public void on(OrderRejected event) {
		String ingredient = event.reason().endsWith("milk") ? "сүт" : "дән";
		log.info("[{}] Тапсырыс қабылданбады: {} жоқ ({})",
				event.correlationId(), ingredient, event.reason());
	}

	@EventListener
	public void on(LoyaltyRewardEarned event) {
		log.info("[{}] {} клиентіне тегін сусын тиесілі", event.correlationId(), event.customerId());
	}

	@EventListener
	public void on(LowStockDetected event) {
		String ingredient = event.ingredient().equals("milk") ? "Сүт" : "Дән";
		String unit = event.ingredient().equals("milk") ? "мл" : "г";
		log.info("[{}] Қызметкерлерге: {} таусылып барады, {} {} қалды",
				event.correlationId(), ingredient, event.remaining(), unit);
	}

	private String drinkName(String drink) {
		return switch (drink) {
			case "LATTE" -> "латтеңіз";
			case "CAPPUCCINO" -> "капучиноңыз";
			default -> "эспрессоңыз";
		};
	}
}
