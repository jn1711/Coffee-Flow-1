package com.example.coffee.event;

public enum Drink {
	ESPRESSO(18, 0),
	CAPPUCCINO(18, 120),
	LATTE(18, 200);

	public final int beansG;
	public final int milkMl;

	Drink(int beansG, int milkMl) {
		this.beansG = beansG;
		this.milkMl = milkMl;
	}
}
