package com.example.coffee;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.coffee.supplier.*;
import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@org.springframework.security.test.context.support.WithMockUser(roles = "ADMIN")
@SpringBootTest
@AutoConfigureMockMvc
class ResilienceIntegrationTest {
  static final AtomicInteger calls = new AtomicInteger();
  static final ExecutorService executor = Executors.newCachedThreadPool();
  static final HttpServer server = start();

  static HttpServer start() {
    try {
      var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
      server.setExecutor(executor);
      server.createContext(
          "/ingredients/",
          exchange -> {
            int count = calls.incrementAndGet();
            String ingredient =
                exchange.getRequestURI().getPath().substring("/ingredients/".length());
            int status =
                switch (ingredient) {
                  case "missing" -> 404;
                  case "badrequest" -> 400;
                  case "down" -> 503;
                  case "recover" -> count == 1 ? 503 : 200;
                  default -> 200;
                };
            if (ingredient.equals("slow"))
              try {
                Thread.sleep(400);
              } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
              }
            byte[] body =
                ("{\"ingredientCode\":\""
                        + ingredient
                        + "\",\"availableQuantity\":1000,\"unit\":\"g\",\"newField\":true}")
                    .getBytes(StandardCharsets.UTF_8);
            if (ingredient.equals("invalid"))
              body = "{\"ingredientCode\":\"invalid\"}".getBytes(StandardCharsets.UTF_8);
            try {
              exchange.getResponseHeaders().set("Content-Type", "application/json");
              exchange.sendResponseHeaders(status, body.length);
              exchange.getResponseBody().write(body);
            } catch (java.io.IOException ignored) {
              /* Client can time out before the server writes. */
            } finally {
              exchange.close();
            }
          });
      server.start();
      return server;
    } catch (java.io.IOException e) {
      throw new ExceptionInInitializerError(e);
    }
  }

  @DynamicPropertySource
  static void properties(DynamicPropertyRegistry r) {
    r.add("supplier.base-url", () -> "http://127.0.0.1:" + server.getAddress().getPort());
    r.add("supplier.read-timeout", () -> "100ms");
    r.add(
        "resilience4j.circuitbreaker.instances.supplier.wait-duration-in-open-state",
        () -> "300ms");
    r.add("resilience4j.retry.instances.supplier.wait-duration", () -> "10ms");
    r.add("resilience4j.circuitbreaker.instances.supplier.minimum-number-of-calls", () -> 4);
    r.add(
        "resilience4j.circuitbreaker.instances.supplier.permitted-number-of-calls-in-half-open-state",
        () -> 2);
  }

  @Autowired SupplierGateway gateway;
  @Autowired CircuitBreakerRegistry registry;
  @Autowired MockMvc mvc;
  CircuitBreaker breaker;

  @BeforeEach
  void reset() {
    calls.set(0);
    breaker = registry.circuitBreaker("supplier");
    breaker.reset();
  }

  @AfterAll
  static void close() {
    server.stop(0);
    executor.shutdownNow();
  }

  @Test
  void retryRecoversAndBreakerCountsOneLogicalCall() {
    assertThat(gateway.availability("recover").availableQuantity()).isEqualTo(1000);
    assertThat(calls.get()).isEqualTo(2);
    assertThat(breaker.getMetrics().getNumberOfSuccessfulCalls()).isEqualTo(1);
    assertThat(breaker.getMetrics().getNumberOfFailedCalls()).isZero();
  }

  @Test
  void allRetriesFailWith503AndCoffeeStillWorks() throws Exception {
    mvc.perform(get("/api/v2/suppliers/ingredients/down"))
        .andExpect(status().isServiceUnavailable())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Supplier service unavailable"))
        .andExpect(jsonPath("$.code").value("SUPPLIER_UNAVAILABLE"))
        .andExpect(jsonPath("$.type").exists())
        .andExpect(jsonPath("$.instance").value("/api/v2/suppliers/ingredients/down"));
    assertThat(calls.get()).isEqualTo(3);
    assertThat(breaker.getMetrics().getNumberOfFailedCalls()).isEqualTo(1);
    String id =
        mvc.perform(
                post("/orders")
                    .contentType("application/json")
                    .content("{\"customerId\":\"offline\",\"drink\":\"ESPRESSO\"}"))
            .andExpect(status().isAccepted())
            .andReturn()
            .getResponse()
            .getContentAsString();
    mvc.perform(get("/orders/" + id))
        .andExpect(status().isOk())
        .andExpect(content().string("READY"));
  }

  @Test
  void noRetryFor404OrOther4xx() {
    assertThatThrownBy(() -> gateway.availability("missing"))
        .isInstanceOf(SupplierIngredientNotFoundException.class);
    assertThat(calls.get()).isEqualTo(1);
    assertThat(breaker.getMetrics().getNumberOfBufferedCalls()).isZero();
    assertThatThrownBy(() -> gateway.availability("badrequest"))
        .isInstanceOf(SupplierUnavailableException.class);
    assertThat(calls.get()).isEqualTo(2);
  }

  @Test
  void readTimeoutActuallyInterruptsWaitingAndRetries() {
    long start = System.nanoTime();
    assertThatThrownBy(() -> gateway.availability("slow"))
        .isInstanceOf(TransientSupplierException.class);
    assertThat(calls.get()).isEqualTo(3);
    assertThat(Duration.ofNanos(System.nanoTime() - start))
        .isBetween(Duration.ofMillis(250), Duration.ofSeconds(3));
  }

  @Test
  void opensStopsHttpAndRecoversThroughHalfOpen() throws Exception {
    for (int i = 0; i < 4; i++)
      assertThatThrownBy(() -> gateway.availability("down"))
          .isInstanceOf(SupplierUnavailableException.class);
    assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
    assertThat(calls.get()).isEqualTo(12);
    assertThatThrownBy(() -> gateway.availability("beans"))
        .isInstanceOf(CallNotPermittedException.class);
    assertThat(calls.get()).isEqualTo(12);
    mvc.perform(get("/api/v2/suppliers/ingredients/beans"))
        .andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.code").value("SUPPLIER_UNAVAILABLE"));
    assertThat(calls.get()).isEqualTo(12);
    Thread.sleep(350); // Short test configuration; the next real call triggers HALF_OPEN.
    gateway.availability("beans");
    assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.HALF_OPEN);
    gateway.availability("beans");
    assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    assertThat(calls.get()).isEqualTo(14);
  }

  @Test
  void invalidExternalContractIsNotRetried() {
    assertThatThrownBy(() -> gateway.availability("invalid"))
        .isInstanceOf(SupplierUnavailableException.class);
    assertThat(calls.get()).isEqualTo(1);
  }
}
