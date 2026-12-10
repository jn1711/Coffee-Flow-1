package com.example.coffee.security;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;

public record Credentials(
    @NotBlank @Size(max = 100) @Schema(example = "student") String username,
    @NotBlank @Size(min = 8, max = 72)
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Schema(format = "password", example = "ChooseYourOwn123", accessMode = Schema.AccessMode.WRITE_ONLY) String password) {

  static boolean validPassword(String value) {
    return value != null && !value.isBlank() && value.codePointCount(0, value.length()) >= 8
        && value.getBytes(StandardCharsets.UTF_8).length <= 72;
  }

  @JsonIgnore
  @AssertTrue(message = "Password must fit the BCrypt byte limit")
  public boolean isPasswordLengthValid() {
    return validPassword(password);
  }

  @Override public String toString() { return "Credentials[redacted]"; }
}
