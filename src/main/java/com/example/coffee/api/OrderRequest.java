package com.example.coffee.api;

import com.example.coffee.event.Drink;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

@Schema(description = "Кофе тапсырысы")
public record OrderRequest(
    @NotBlank @Size(max = 100) @Schema(example = "C1") String customerId,
    @NotNull @Schema(example = "LATTE") Drink drink) {}
