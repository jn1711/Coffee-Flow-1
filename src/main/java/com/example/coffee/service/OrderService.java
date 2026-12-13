package com.example.coffee.service;

import com.example.coffee.event.Drink;
import com.example.coffee.event.OrderPlaced;
import com.example.coffee.store.OrderStatusStore;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class OrderService {
  public record Order(String orderId, String customerId, Drink drink, String status, String note) {}
  private record Details(String owner, String customerId, Drink drink, String note) {}

  private final ConcurrentHashMap<String, Details> details = new ConcurrentHashMap<>();
  private final ApplicationEventPublisher publisher;
  private final OrderStatusStore statuses;

  public OrderService(ApplicationEventPublisher publisher, OrderStatusStore statuses) {
    this.publisher = publisher;
    this.statuses = statuses;
  }

  public String place(String customerId, Drink drink) {
    var owner = SecurityContextHolder.getContext().getAuthentication().getName();
    OrderPlaced event = OrderPlaced.of(customerId, drink);
    publisher.publishEvent(event);
    details.put(event.correlationId(), new Details(owner, customerId, drink, null));
    return event.correlationId();
  }

  public Optional<String> owner(String id) {
    return Optional.ofNullable(details.get(id)).map(Details::owner);
  }

  public List<Order> visible(String username, boolean admin) {
    return details.entrySet().stream()
        .filter(entry -> admin || entry.getValue().owner().equals(username))
        .flatMap(entry -> find(entry.getKey()).stream()).toList();
  }

  public Optional<String> status(String id) {
    return find(id).map(Order::status);
  }

  public Optional<Order> find(String id) {
    Details data = details.get(id);
    if (data == null) return Optional.empty();
    return statuses.get(id).map(s -> new Order(id, data.customerId(), data.drink(), s, data.note()));
  }

  public boolean updateNote(String id, String note) {
    return details.computeIfPresent(id, (key, d) -> new Details(d.owner(), d.customerId(), d.drink(), note)) != null;
  }

  public boolean delete(String id) {
    if (details.remove(id) == null) return false;
    statuses.remove(id);
    return true;
  }
}
