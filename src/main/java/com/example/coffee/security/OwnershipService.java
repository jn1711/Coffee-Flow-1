package com.example.coffee.security;

import com.example.coffee.service.OrderService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class OwnershipService {
  private final OrderService orders;

  public OwnershipService(OrderService orders) { this.orders = orders; }

  public boolean permits(String id, Authentication caller) {
    // Missing IDs proceed to each API version's established 404 handler.
    return orders.owner(id).map(caller.getName()::equals).orElse(true);
  }
}
