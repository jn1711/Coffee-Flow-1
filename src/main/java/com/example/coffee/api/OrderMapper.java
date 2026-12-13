package com.example.coffee.api;

import com.example.coffee.service.OrderService.Order;

public final class OrderMapper {
  private OrderMapper() {}

  public static VersionedOrdersController.OrderResponse toV2(Order order) {
    return new VersionedOrdersController.OrderResponse(
        order.orderId(), order.customerId(), order.drink(), order.status(), order.note());
  }

  public static String toV1(Order order) {
    return order.status();
  }
}
