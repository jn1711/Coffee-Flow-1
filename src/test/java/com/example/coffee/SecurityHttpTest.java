package com.example.coffee;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SecurityHttpTest {
  @Autowired TestRestTemplate http;

  @Test void registerLoginCreateAndReadOverHttp() {
    var credentials = Map.of("username", UUID.randomUUID().toString(), "password", UUID.randomUUID().toString());
    assertThat(http.postForEntity("/api/auth/register", credentials, JsonNode.class).getStatusCode())
        .isEqualTo(HttpStatus.CREATED);
    var login = http.postForEntity("/api/auth/login", credentials, JsonNode.class);
    assertThat(login.getStatusCode()).isEqualTo(HttpStatus.OK);
    var headers = new HttpHeaders();
    headers.setBearerAuth(login.getBody().get("accessToken").asText());
    var created = http.postForEntity("/api/v2/orders",
        new HttpEntity<>(Map.of("customerId","demo","drink","LATTE"), headers), JsonNode.class);
    assertThat(created.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
    var own = http.exchange("/api/v2/orders/" + created.getBody().get("orderId").asText(),
        HttpMethod.GET, new HttpEntity<>(headers), JsonNode.class);
    assertThat(own.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(own.getBody()).isEqualTo(created.getBody());
  }

  @Test void swaggerAndBearerContractOverHttp() {
    assertThat(http.getForObject("/swagger-ui/index.html", String.class)).contains("swagger-ui");
    var docs = http.getForObject("/v3/api-docs/Coffee-Flow", JsonNode.class);
    assertThat(docs.at("/components/securitySchemes/bearerAuth/scheme").asText()).isEqualTo("bearer");
    var paths = docs.get("paths");
    assertThat(paths.get("/api/auth/login").at("/post/security").size()).isZero();
    assertThat(paths.get("/api/auth/register").at("/post/security").size()).isZero();
    assertThat(paths.get("/api/v2/orders").at("/post/security/0").has("bearerAuth")).isTrue();
    for (String version : List.of("v1", "v2"))
      assertThat(http.getForObject("/v3/api-docs/" + version, JsonNode.class).get("paths")
          .has("/api/" + version + "/orders")).isTrue();
  }
}
