package com.example.coffee;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

@org.springframework.security.test.context.support.WithMockUser(roles = "USER")
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class OrderV1ContractTest {
    @Autowired MockMvc mvc;
    @Test void versionsShareActualOrderAndHeaders() throws Exception {
        String id = mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON)
                .content("{\"customerId\":\"C1\",\"drink\":\"LATTE\"}"))
                .andExpect(status().isAccepted()).andExpect(header().string("Deprecation", "@1796601600"))
                .andExpect(header().string("Sunset", "Mon, 07 Jun 2027 00:00:00 GMT"))
                .andReturn().getResponse().getContentAsString();
        UUID.fromString(id);
        mvc.perform(get("/api/v1/orders/{id}", id)).andExpect(status().isOk())
                .andExpect(content().string("READY"))
                .andExpect(header().string("Link", "</api/v2/orders/" + id + ">; rel=\"successor-version\""));
        mvc.perform(get("/api/v2/orders/{id}", id)).andExpect(status().isOk())
                .andExpect(header().doesNotExist("Deprecation"))
                .andExpect(jsonPath("$.orderId").value(id)).andExpect(jsonPath("$.customerId").value("C1"))
                .andExpect(jsonPath("$.drink").value("LATTE")).andExpect(jsonPath("$.status").value("READY"));
    }
    @Test void errorsAreProblemDetails() throws Exception {
        mvc.perform(get("/api/v2/orders/missing")).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
        mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON).content("{\"drink\":\"BOGUS\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_DRINK"));
    }
}
