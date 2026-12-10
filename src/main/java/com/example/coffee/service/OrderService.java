package com.example.coffee.service;

import com.example.coffee.event.Drink;
import com.example.coffee.event.OrderPlaced;
import com.example.coffee.store.OrderStatusStore;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

@Service
public class OrderService {
  public record Order(String orderId, String customerId, Drink drink, String status) {}

  private record Details(String customerId, Drink drink) {}

  private final ConcurrentHashMap<String, Details> details = new ConcurrentHashMap<>();
  private final ApplicationEventPublisher publisher;
  private final OrderStatusStore statuses;

  public OrderService(ApplicationEventPublisher publisher, OrderStatusStore statuses) {
    this.publisher = publisher;
    this.statuses = statuses;
  }

  public String place(String customerId, Drink drink) {
    OrderPlaced event = OrderPlaced.of(customerId, drink);
    details.put(event.correlationId(), new Details(customerId, drink));
    publisher.publishEvent(event);
    return event.correlationId();
  }

  public Optional<String> status(String id) {
    return statuses.get(id);
  }

  public Optional<Order> find(String id) {
    Details data = details.get(id);
    if (data == null) return Optional.empty();
    return statuses.get(id).map(status -> new Order(id, data.customerId(), data.drink(), status));
  }
}
