package com.example.coffee.api;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import java.net.URI;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice(assignableTypes = {VersionedOrdersController.class, SupplierController.class, OrderController.class, com.example.coffee.security.AuthController.class})
public class ApiExceptionHandler {
  @ExceptionHandler(org.springframework.web.bind.MethodArgumentNotValidException.class)
  ProblemDetail validation() {
    return problem(
        HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Required fields are missing or invalid");
  }

  @ExceptionHandler(ApiException.class)
  ProblemDetail handle(ApiException ex) {
    return problem(ex.status, ex.code, ex.getMessage());
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  ProblemDetail invalid(HttpMessageNotReadableException ex) {
    boolean drink =
        ex.getCause() instanceof InvalidFormatException e
            && e.getTargetType() == com.example.coffee.event.Drink.class;
    return problem(
        HttpStatus.BAD_REQUEST,
        drink ? "INVALID_DRINK" : "VALIDATION_FAILED",
        drink ? "Invalid drink" : "Invalid request body");
  }

  @ExceptionHandler(com.example.coffee.supplier.SupplierUnavailableException.class)
  ProblemDetail supplierUnavailable() {
    ProblemDetail result =
        problem(
            HttpStatus.SERVICE_UNAVAILABLE,
            "SUPPLIER_UNAVAILABLE",
            "Supplier service is temporarily unavailable");
    result.setTitle("Supplier service unavailable");
    return result;
  }

  @ExceptionHandler(com.example.coffee.supplier.SupplierIngredientNotFoundException.class)
  ProblemDetail supplierNotFound() {
    return problem(
        HttpStatus.NOT_FOUND, "SUPPLIER_INGREDIENT_NOT_FOUND", "Supplier ingredient not found");
  }

  private ProblemDetail problem(HttpStatus status, String code, String detail) {
    ProblemDetail result = ProblemDetail.forStatusAndDetail(status, detail);
    result.setType(URI.create("urn:coffee-flow:error:" + code.toLowerCase(java.util.Locale.ROOT)));
    result.setProperty("code", code);
    return result;
  }
}
