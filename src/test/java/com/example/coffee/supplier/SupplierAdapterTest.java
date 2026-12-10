package com.example.coffee.supplier;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class SupplierAdapterTest {
  MockRestServiceServer server;
  SupplierAdapter adapter;

  @BeforeEach
  void setup() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://supplier.test");
    server = MockRestServiceServer.bindTo(builder).build();
    adapter = new SupplierAdapter(builder.build());
  }

  @Test
  void ignoresUnknownFields() {
    server
        .expect(requestTo("http://supplier.test/ingredients/beans"))
        .andRespond(
            withSuccess(
                """
{"ingredientCode":"beans","availableQuantity":1000,"unit":"g","newField":"unexpected"}
""",
                MediaType.APPLICATION_JSON));
    assertThat(adapter.availability("beans"))
        .isEqualTo(new IngredientAvailability("beans", 1000, "g"));
    server.verify();
  }

  @Test
  void rejectsMissingRequiredField() {
    server
        .expect(requestTo("http://supplier.test/ingredients/beans"))
        .andRespond(
            withSuccess(
                "{\"ingredientCode\":\"beans\",\"unit\":\"g\"}", MediaType.APPLICATION_JSON));
    assertThatThrownBy(() -> adapter.availability("beans"))
        .isInstanceOf(SupplierUnavailableException.class);
    server.verify();
  }

  @Test
  void distinguishes404() {
    server
        .expect(requestTo("http://supplier.test/ingredients/missing"))
        .andRespond(withStatus(HttpStatus.NOT_FOUND));
    assertThatThrownBy(() -> adapter.availability("missing"))
        .isInstanceOf(SupplierIngredientNotFoundException.class);
    server.verify();
  }

  @Test
  void rejectsMalformedJson() {
    server
        .expect(requestTo("http://supplier.test/ingredients/beans"))
        .andRespond(withSuccess("{broken", MediaType.APPLICATION_JSON));
    assertThatThrownBy(() -> adapter.availability("beans"))
        .isInstanceOf(SupplierUnavailableException.class);
    server.verify();
  }

  @Test
  void mapsNormalResponse() {
    server
        .expect(requestTo("http://supplier.test/ingredients/beans"))
        .andRespond(
            withSuccess(
                "{\"ingredientCode\":\"beans\",\"availableQuantity\":1000,\"unit\":\"g\"}",
                MediaType.APPLICATION_JSON));
    assertThat(adapter.availability("beans"))
        .isEqualTo(new IngredientAvailability("beans", 1000, "g"));
    server.verify();
  }

  @Test
  void domainDoesNotDependOnExternalDto() {
    for (var field : IngredientAvailability.class.getRecordComponents())
      assertThat(field.getType()).isIn(String.class, int.class);
  }

  @Test
  void rejectsChangedQuantityType() {
    server
        .expect(requestTo("http://supplier.test/ingredients/beans"))
        .andRespond(
            withSuccess(
                "{\"ingredientCode\":\"beans\",\"availableQuantity\":\"1000\",\"unit\":\"g\"}",
                MediaType.APPLICATION_JSON));
    assertThatThrownBy(() -> adapter.availability("beans"))
        .isInstanceOf(SupplierUnavailableException.class);
    server.verify();
  }

  @Test
  void rejectsFractionalQuantityInsteadOfTruncating() {
    server
        .expect(requestTo("http://supplier.test/ingredients/beans"))
        .andRespond(
            withSuccess(
                "{\"ingredientCode\":\"beans\",\"availableQuantity\":1000.5,\"unit\":\"g\"}",
                MediaType.APPLICATION_JSON));
    assertThatThrownBy(() -> adapter.availability("beans"))
        .isInstanceOf(SupplierUnavailableException.class);
    server.verify();
  }
}
