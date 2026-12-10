package com.example.coffee.supplier;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.springframework.stereotype.Service;

@Service
public class SupplierService {
  private final SupplierGateway gateway;

  public SupplierService(SupplierGateway gateway) {
    this.gateway = gateway;
  }

  public IngredientAvailability availability(String ingredient) {
    try {
      return gateway.availability(ingredient);
    } catch (CallNotPermittedException e) {
      throw new SupplierUnavailableException(e);
    }
  }
}
