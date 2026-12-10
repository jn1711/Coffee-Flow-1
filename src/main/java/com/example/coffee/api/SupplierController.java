package com.example.coffee.api;

import com.example.coffee.supplier.*;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v2/suppliers/ingredients")
public class SupplierController {
  public record AvailabilityResponse(String ingredientCode, int availableQuantity, String unit) {}

  private final SupplierService service;

  public SupplierController(SupplierService service) {
    this.service = service;
  }

  @Operation(summary = "Сыртқы жеткізушідегі ингредиент қолжетімділігін тексеру")
  @GetMapping("/{ingredient}")
  public AvailabilityResponse availability(@PathVariable String ingredient) {
    var data = service.availability(ingredient);
    return new AvailabilityResponse(data.ingredientCode(), data.availableQuantity(), data.unit());
  }
}
