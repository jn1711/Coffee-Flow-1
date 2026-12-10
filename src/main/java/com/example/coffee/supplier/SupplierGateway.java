package com.example.coffee.supplier;

public interface SupplierGateway {
  IngredientAvailability availability(String ingredient);
}
