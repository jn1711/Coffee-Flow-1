package com.example.coffee.supplier;

/** Only transient transport errors and retryable HTTP statuses. */
public class TransientSupplierException extends SupplierUnavailableException {
  public TransientSupplierException(Throwable cause) {
    super(cause);
  }
}
