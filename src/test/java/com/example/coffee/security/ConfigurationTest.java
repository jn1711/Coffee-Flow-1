package com.example.coffee.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.*;
import org.springframework.core.io.ClassPathResource;

class ConfigurationTest {
  @Test void packagedSettingsResolveSecretsFromEnvironment() throws Exception {
    var settings = new YamlPropertySourceLoader()
        .load("coffee", new ClassPathResource("application.yml")).getFirst();
    var env = new StandardEnvironment();
    var variables = Map.of("admin-password", "ADMIN_PASSWORD", "user1-password", "USER1_PASSWORD",
        "user2-password", "USER2_PASSWORD", "jwt-secret", "JWT_SECRET");
    env.getPropertySources().addFirst(settings);
    for (var entry : variables.entrySet()) {
      String path = "coffee.security." + entry.getKey();
      assertThat(settings.getProperty(path)).isEqualTo("${" + entry.getValue() + "}");
      env.getPropertySources().addFirst(new SystemEnvironmentPropertySource(entry.getValue(),
          Map.of(entry.getValue(), "injected-value")));
      assertThat(env.getRequiredProperty(path)).isEqualTo("injected-value");
    }
    assertThat(settings.getProperty("management.endpoints.web.exposure.include")).isEqualTo("health,info");
    assertThat(settings.getProperty("server.error.include-stacktrace")).isEqualTo("never");
    assertThat(settings.getProperty("server.error.include-message")).isEqualTo("never");
  }
}
