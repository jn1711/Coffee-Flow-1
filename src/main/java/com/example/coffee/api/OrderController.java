package com.example.coffee.api;

import com.example.coffee.event.Drink;
import com.example.coffee.service.OrderService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/orders")
public class OrderController {
  private final OrderService orders;

  public OrderController(OrderService orders) {
    this.orders = orders;
  }

  @PostMapping
  public ResponseEntity<String> place(@RequestBody OrderRequest request) {
    return ResponseEntity.accepted().body(orders.place(request.customerId(), request.drink()));
  }

  @GetMapping("/{id}")
  public ResponseEntity<String> status(@PathVariable String id) {
    return orders
        .status(id)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  public record OrderRequest(String customerId, Drink drink) {}
}
