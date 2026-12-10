package com.example.coffee.api;

import com.example.coffee.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Orders")
@RequestMapping("/orders")
public class OrderController {
  private final OrderService orders;

  public OrderController(OrderService orders) {
    this.orders = orders;
  }

  @Operation(summary = "Legacy тапсырыс құру")
  @PostMapping
  public ResponseEntity<String> place(@Valid @RequestBody OrderRequest request) {
    return ResponseEntity.accepted().body(orders.place(request.customerId(), request.drink()));
  }

  @PreAuthorize("hasRole('ADMIN') or @ownershipService.permits(#id, authentication)")
  @Operation(summary = "Legacy тапсырыс күйін оқу")
  @GetMapping("/{id}")
  public ResponseEntity<String> status(@PathVariable String id) {
    return orders
        .status(id)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.status(404).contentType(MediaType.APPLICATION_JSON).build());
  }
}
