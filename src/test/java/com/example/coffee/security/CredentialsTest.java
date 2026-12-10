package com.example.coffee.security;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

class CredentialsTest {
  @Test void bcryptLimitCountsUtf8Bytes() {
    try (var factory = Validation.buildDefaultValidatorFactory()) {
      var validator = factory.getValidator();
      assertThat(validator.validate(new Credentials("student", "ә".repeat(36)))).isEmpty();
      assertThat(validator.validate(new Credentials("student", "ә".repeat(37)))).isNotEmpty();
      assertThat(validator.validate(new Credentials("student", "☕".repeat(7)))).isNotEmpty();
      assertThat(validator.validate(new Credentials("student", "😀".repeat(4)))).isNotEmpty();
      assertThat(validator.validate(new Credentials("student", "a".repeat(72)))).isEmpty();
      assertThat(validator.validate(new Credentials("student", "a".repeat(73)))).isNotEmpty();
    }
  }
}
