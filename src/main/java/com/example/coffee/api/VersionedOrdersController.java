package com.example.coffee.api;

import com.example.coffee.event.Drink;
import com.example.coffee.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public class VersionedOrdersController {
  @Schema(description = "Тапсырыстың нақты ағымдағы күйі")
  public record OrderResponse(
      @Schema(example = "31cdd75a-61c0-40ad-bd0c-b30691de598c") String orderId,
      @Schema(example = "C1") String customerId,
      @Schema(example = "LATTE") Drink drink,
      @Schema(
              example = "READY",
              allowableValues = {"NEW", "PREPARING", "READY", "REJECTED"})
          String status) {}

  private final OrderService orders;

  public VersionedOrdersController(OrderService orders) {
    this.orders = orders;
  }

  private OrderService.Order find(String id) {
    return orders
        .find(id)
        .orElseThrow(
            () -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found"));
  }

  @Operation(summary = "Тапсырыс қабылдау: мәтіндік correlationId", deprecated = true)
  @ApiResponse(responseCode = "202", description = "Тапсырыс қабылданды")
  @PostMapping("/api/v1/orders")
  public ResponseEntity<String> createV1(@Valid @RequestBody OrderRequest request) {
    return ResponseEntity.accepted().body(orders.place(
            request.customerId(),
            request.drink()));
  }

  @Operation(summary = "Тапсырыстың мәтіндік күйін алу", deprecated = true)
  @GetMapping("/api/v1/orders/{id}")
  public String getV1(@PathVariable String id) {
    return OrderMapper.toV1(find(id));
  }

  @Operation(summary = "Тапсырыс қабылдау: JSON жауап")
  @ApiResponse(responseCode = "202", description = "Тапсырыс қабылданды")
  @PostMapping("/api/v2/orders")
  public ResponseEntity<OrderResponse> createV2(@Valid @RequestBody OrderRequest request) {
    return ResponseEntity.accepted()
        .body(OrderMapper.toV2(find(orders.place(
                request.customerId(),
                request.drink()))));
  }

  @Operation(summary = "Тапсырыс деректері мен күйін алу")
  @GetMapping("/api/v2/orders/{id}")
  public OrderResponse getV2(@PathVariable String id) {
    return OrderMapper.toV2(find(id));
  }
}
