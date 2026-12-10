package com.example.coffee.store;

import com.example.coffee.event.Drink;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class InventoryStore {
	private static final int BEANS_LOW = 30;
	private static final int MILK_LOW = 150;

	private int beansG = 90;
	private int milkMl = 400;

	public synchronized Reservation reserve(Drink drink) {
		if (beansG < drink.beansG) {
			return new Reservation(Optional.of("beans"), false, beansG, false, milkMl);
		}
		if (milkMl < drink.milkMl) {
			return new Reservation(Optional.of("milk"), false, beansG, false, milkMl);
		}

		int previousBeansG = beansG;
		int previousMilkMl = milkMl;
		beansG -= drink.beansG;
		milkMl -= drink.milkMl;
		return new Reservation(
				Optional.empty(),
				previousBeansG > BEANS_LOW && beansG <= BEANS_LOW,
				beansG,
				previousMilkMl > MILK_LOW && milkMl <= MILK_LOW,
				milkMl);
	}

	public synchronized int beansG() {
		return beansG;
	}

	public synchronized int milkMl() {
		return milkMl;
	}

	public record Reservation(Optional<String> missingIngredient, boolean beansCrossedLow,
			int beansRemaining, boolean milkCrossedLow, int milkRemaining) {}
}
