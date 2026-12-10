package com.example.coffee.supplier;

public class SupplierUnavailableException extends RuntimeException {
  public SupplierUnavailableException() {
    super("Supplier service is temporarily unavailable");
  }

  public SupplierUnavailableException(Throwable cause) {
    super("Supplier service is temporarily unavailable", cause);
  }
}
