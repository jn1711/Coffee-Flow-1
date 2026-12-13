package com.example.coffee.api;

import com.example.coffee.event.Drink;
import com.example.coffee.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Orders")
public class VersionedOrdersController {
  static final String EXAMPLE_ID = "31cdd75a-61c0-40ad-bd0c-b30691de598c";

  @Schema(description = "Тапсырыстың нақты ағымдағы күйі")
  public record OrderResponse(
      @Schema(example = "31cdd75a-61c0-40ad-bd0c-b30691de598c") String orderId,
      @Schema(example = "C1") String customerId,
      @Schema(example = "LATTE") Drink drink,
      @Schema(
              example = "READY",
              allowableValues = {"NEW", "PREPARING", "READY", "REJECTED"})
          String status,
      @JsonInclude(JsonInclude.Include.NON_NULL) String note) {}

  private final OrderService orders;

  public VersionedOrdersController(OrderService orders) {
    this.orders = orders;
  }

  public record Note(@NotBlank @Size(max = 250) @Schema(example = "Takeaway") String note) {}

  @Operation(summary = "Қолжетімді тапсырыстар тізімі")
  @GetMapping("/api/v2/orders")
  public List<OrderResponse> list(Authentication caller) {
    boolean admin = caller.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    return orders.visible(caller.getName(), admin).stream().map(OrderMapper::toV2).toList();
  }

  @Operation(summary = "Тапсырыс жазбасына ескертпе қосу")
  @PreAuthorize("hasRole('ADMIN') or @ownershipService.permits(#id, authentication)")
  @PatchMapping("/api/v2/orders/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void update(@Parameter(example = EXAMPLE_ID) @PathVariable String id, @Valid @RequestBody Note input) {
    if (!orders.updateNote(id, input.note())) throw missing();
  }

  @Operation(summary = "Тапсырыс жазбасын тарихтан өшіру")
  @PreAuthorize("hasRole('ADMIN') or @ownershipService.permits(#id, authentication)")
  @DeleteMapping("/api/v2/orders/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@Parameter(example = EXAMPLE_ID) @PathVariable String id) {
    if (!orders.delete(id)) throw missing();
  }

  private ApiException missing() {
    return new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found");
  }

  private OrderService.Order find(String id) {
    return orders.find(id).orElseThrow(this::missing);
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
  @PreAuthorize("hasRole('ADMIN') or @ownershipService.permits(#id, authentication)")
  @GetMapping("/api/v1/orders/{id}")
  public String getV1(@Parameter(example = EXAMPLE_ID) @PathVariable String id) {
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
  @PreAuthorize("hasRole('ADMIN') or @ownershipService.permits(#id, authentication)")
  @GetMapping("/api/v2/orders/{id}")
  public OrderResponse getV2(@Parameter(example = EXAMPLE_ID) @PathVariable String id) {
    return OrderMapper.toV2(find(id));
  }
}
