package com.example.coffee;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.coffee.event.LowStockDetected;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.event.*;
import org.springframework.test.web.servlet.MockMvc;

@org.springframework.security.test.context.support.WithMockUser(roles = "USER")
@SpringBootTest
@AutoConfigureMockMvc
@RecordApplicationEvents
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class OrderV2ControllerTest {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired ApplicationEvents events;

  @Test
  void actualPostDataAndSharedRejectedState() throws Exception {
    for (int i = 0; i < 3; i++) {
      String expected = i < 2 ? "READY" : "REJECTED";
      var response =
          mvc.perform(
                  post("/api/v2/orders")
                      .contentType("application/json")
                      .content("{\"customerId\":\"V2\",\"drink\":\"LATTE\"}"))
              .andExpect(status().isAccepted())
              .andExpect(header().doesNotExist("Sunset"))
              .andExpect(jsonPath("$.customerId").value("V2"))
              .andExpect(jsonPath("$.drink").value("LATTE"))
              .andExpect(jsonPath("$.status").value(expected))
              .andReturn();
      String id =
          json.readTree(response.getResponse().getContentAsString()).get("orderId").asText();
      mvc.perform(get("/api/v1/orders/" + id)).andExpect(content().string(expected));
      mvc.perform(get("/api/v2/orders/" + id)).andExpect(jsonPath("$.status").value(expected));
    }
    assertThat(
            events.stream(LowStockDetected.class)
                .filter(e -> e.ingredient().equals("milk"))
                .count())
        .isEqualTo(1);
  }

  @Test
  void validatesAllMalformedBodiesAndMissingFields() throws Exception {
    for (String body :
        new String[] {
          "",
          "{",
          "null",
          "{}",
          "{\"customerId\":\" \",\"drink\":\"LATTE\"}",
          "{\"customerId\":\"C1\"}",
          "{\"drink\":\"LATTE\"}"
        }) {
      mvc.perform(post("/api/v2/orders").contentType("application/json").content(body))
          .andExpect(status().isBadRequest())
          .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
          .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
          .andExpect(jsonPath("$.type").exists())
          .andExpect(jsonPath("$.title").exists())
          .andExpect(jsonPath("$.detail").exists())
          .andExpect(jsonPath("$.instance").value("/api/v2/orders"));
    }
  }

  @Test
  void legacyNotFoundAndV1ErrorHeadersRemainCompatible() throws Exception {
    mvc.perform(get("/orders/missing"))
        .andExpect(status().isNotFound())
        .andExpect(content().string(""));
    mvc.perform(get("/api/v1/orders/missing"))
        .andExpect(status().isNotFound())
        .andExpect(header().string("Deprecation", "@1796601600"))
        .andExpect(header().string("Sunset", "Mon, 07 Jun 2027 00:00:00 GMT"))
        .andExpect(header().string("Link", "</api/v2/orders/missing>; rel=\"successor-version\""))
        .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
  }

  @Test
  void invalidDrinkProblemHasCompleteContract() throws Exception {
    mvc.perform(
            post("/api/v2/orders")
                .contentType("application/json")
                .content("{\"customerId\":\"C1\",\"drink\":\"UNKNOWN\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.type").exists())
        .andExpect(jsonPath("$.title").exists())
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.detail").exists())
        .andExpect(jsonPath("$.instance").value("/api/v2/orders"))
        .andExpect(jsonPath("$.code").value("INVALID_DRINK"));
  }
}
