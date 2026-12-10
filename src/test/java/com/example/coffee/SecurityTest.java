package com.example.coffee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.coffee.security.Accounts;
import com.fasterxml.jackson.databind.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityTest {
  static final String PASSWORD = UUID.randomUUID().toString();
  static final String ADMIN = UUID.randomUUID().toString();
  static final String KEY = UUID.randomUUID().toString();

  @DynamicPropertySource
  static void secrets(DynamicPropertyRegistry properties) {
    properties.add("USER1_PASSWORD", () -> PASSWORD);
    properties.add("USER2_PASSWORD", () -> PASSWORD);
    properties.add("ADMIN_PASSWORD", () -> ADMIN);
    properties.add("JWT_SECRET", () -> KEY);
  }

  @org.springframework.test.context.bean.override.mockito.MockitoBean
  com.example.coffee.supplier.SupplierService supplier;

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired Accounts accounts;
  @Autowired PasswordEncoder encoder;
  @Autowired JwtEncoder signer;
  @Autowired JwtDecoder decoder;

  private MockHttpServletRequestBuilder credentials(String route, String name, String password) throws Exception {
    return post("/api/auth/" + route).contentType(MediaType.APPLICATION_JSON)
        .content(json.writeValueAsBytes(Map.of("username", name, "password", password)));
  }

  private String token(String username) throws Exception {
    var result = mvc.perform(credentials("login", username, username.equals("admin") ? ADMIN : PASSWORD))
        .andExpect(status().isOk()).andExpect(jsonPath("$.expiresIn").value(900))
        .andExpect(jsonPath("$.password").doesNotExist()).andReturn();
    return json.readTree(result.getResponse().getContentAsByteArray()).get("accessToken").asText();
  }

  private String bearer(String username) throws Exception { return "Bearer " + token(username); }

  private void error(MockHttpServletRequestBuilder request, int status, String reason) throws Exception {
    mvc.perform(request).andExpect(status().is(status))
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(content().json("{\"status\":" + status + ",\"error\":\"" + reason + "\"}", true));
  }

  private String order(String path, String auth) throws Exception {
    var result = mvc.perform(post(path).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
        .content("{\"customerId\":\"user2\",\"owner\":\"user2\",\"drink\":\"LATTE\"}"))
        .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
    return path.contains("v2") ? json.readTree(result).get("orderId").asText() : result;
  }

  @Test void seededCredentialsAreBCrypt() {
    for (String name : List.of("user1", "user2", "admin")) {
      String hash = accounts.loadUserByUsername(name).getPassword();
      String raw = name.equals("admin") ? ADMIN : PASSWORD;
      assertThat(hash).startsWith("$2").isNotEqualTo(raw);
      assertThat(encoder.matches(raw, hash)).isTrue();
    }
  }

  @Test void registrationCannotAssignAdminAndDuplicateConflicts() throws Exception {
    String name = UUID.randomUUID().toString();
    var body = json.writeValueAsBytes(Map.of("username", name, "password", PASSWORD, "role", "ADMIN"));
    var request = post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body);
    var result = mvc.perform(request).andExpect(status().isCreated())
        .andExpect(jsonPath("$.role").value("USER")).andExpect(jsonPath("$.username").value(name)).andReturn();
    var profile = json.readTree(result.getResponse().getContentAsByteArray());
    UUID.fromString(profile.get("id").asText());
    assertThat(profile.size()).isEqualTo(3);
    assertThat(encoder.matches(PASSWORD, accounts.loadUserByUsername(name).getPassword())).isTrue();
    mvc.perform(request).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("USERNAME_TAKEN"));
    String auth = bearer(name);
    error(get("/api/v2/suppliers/ingredients/beans").header("Authorization", auth), 403, "Forbidden");
    String id = order("/api/v2/orders", auth);
    mvc.perform(get("/api/v2/orders/{id}", id).header("Authorization", auth))
        .andExpect(status().isOk()).andExpect(jsonPath("$.orderId").value(id));
  }

  @ParameterizedTest @ValueSource(strings = {"register", "login"})
  void invalidCredentialsAreBadRequests(String route) throws Exception {
    for (var invalid : List.of(Map.entry(" ", PASSWORD), Map.entry("a", " "), Map.entry("a", "1234567"),
        Map.entry("a", "ә".repeat(37)), Map.entry("a".repeat(101), PASSWORD))) {
      mvc.perform(credentials(route, invalid.getKey(), invalid.getValue())).andExpect(status().isBadRequest())
          .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
          .andExpect(jsonPath("$.trace").doesNotExist()).andExpect(jsonPath("$.passwordHash").doesNotExist());
    }
  }

  @Test void wrongCredentialsIndistinguishable() throws Exception {
    error(credentials("login", "user1", ADMIN), 401, "Unauthorized");
    error(credentials("login", "does-not-exist", ADMIN), 401, "Unauthorized");
  }

  @Test void anonymousAndBasicDenied() throws Exception {
    for (String path : List.of("/orders", "/api/v1/orders", "/api/v2/orders")) {
      error(post(path), 401, "Unauthorized");
      error(get(path + "/any"), 401, "Unauthorized");
    }
    error(get("/api/v2/orders").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic("admin", ADMIN)), 401, "Unauthorized");
  }

  @Test void jwtClaimsAndRepeatLogin() throws Exception {
    String signed = token("user1");
    int signatureStart = signed.lastIndexOf('.');
    var mac = javax.crypto.Mac.getInstance("HmacSHA256");
    mac.init(new javax.crypto.spec.SecretKeySpec(KEY.getBytes(java.nio.charset.StandardCharsets.UTF_8), "HmacSHA256"));
    byte[] digest = mac.doFinal(signed.substring(0, signatureStart).getBytes(java.nio.charset.StandardCharsets.US_ASCII));
    assertThat(Base64.getUrlDecoder().decode(signed.substring(signatureStart + 1))).isEqualTo(digest);
    var jwt = decoder.decode(signed);
    assertThat(jwt.getSubject()).isEqualTo("user1");
    assertThat(jwt.getHeaders().get("alg").toString()).isEqualTo("HS256");
    assertThat(jwt.getExpiresAt()).isEqualTo(jwt.getIssuedAt().plusSeconds(900));
    assertThat(jwt.getClaimAsStringList("roles")).containsExactly("USER");
    token("user1");
  }

  @Test void expiredSignedTokenRejected() throws Exception {
    var original = decoder.decode(token("user1"));
    var claims = JwtClaimsSet.builder().claims(m -> m.putAll(original.getClaims()))
        .issuedAt(Instant.now().minusSeconds(901)).expiresAt(Instant.now().minusSeconds(1)).build();
    String expired = signer.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    error(get("/api/v2/orders").header("Authorization", "Bearer " + expired), 401, "Unauthorized");
  }

  @Test void malformedAndAlteredTokensRejected() throws Exception {
    String jwt = token("user1");
    int i = jwt.lastIndexOf('.') + 1;
    String altered = jwt.substring(0, i) + (jwt.charAt(i) == 'A' ? 'B' : 'A') + jwt.substring(i + 1);
    for (String bad : List.of("invalid", altered))
      error(get("/api/v2/orders").header("Authorization", "Bearer " + bad), 401, "Unauthorized");
  }

  @ParameterizedTest @ValueSource(strings = {"/orders", "/api/v1/orders", "/api/v2/orders"})
  void ownershipAcrossVersions(String createPath) throws Exception {
    String owner = bearer("user1"), other = bearer("user2"), admin = bearer("admin");
    String id = order(createPath, owner);
    for (String path : List.of("/orders/", "/api/v1/orders/", "/api/v2/orders/")) {
      mvc.perform(get(path + id).header("Authorization", owner)).andExpect(status().isOk());
      error(get(path + id).header("Authorization", other), 403, "Forbidden");
      mvc.perform(get(path + id).header("Authorization", admin)).andExpect(status().isOk());
    }
    var path = "/api/v2/orders/" + id;
    var update = patch(path).contentType(MediaType.APPLICATION_JSON).content("{\"note\":\"pickup\",\"owner\":\"user2\"}");
    error(update.header("Authorization", other), 403, "Forbidden");
    error(delete(path).header("Authorization", other), 403, "Forbidden");
    mvc.perform(patch(path).header("Authorization", owner).contentType(MediaType.APPLICATION_JSON)
        .content("{\"note\":\"pickup\",\"owner\":\"user2\"}")).andExpect(status().isNoContent());
    error(get(path).header("Authorization", other), 403, "Forbidden");
    mvc.perform(get(path).header("Authorization", owner)).andExpect(jsonPath("$.note").value("pickup"));
    mvc.perform(delete(path).header("Authorization", owner)).andExpect(status().isNoContent());
    mvc.perform(get(path).header("Authorization", owner)).andExpect(status().isNotFound());
  }

  @Test void listFiltersByOwner() throws Exception {
    String alice = bearer("user1"), bob = bearer("user2");
    String a = order("/api/v2/orders", alice), b = order("/api/v1/orders", bob);
    assertThat(orderIds(alice)).contains(a).doesNotContain(b);
    assertThat(orderIds(bob)).contains(b).doesNotContain(a);
    assertThat(orderIds(bearer("admin"))).contains(a,b);
  }

  private List<String> orderIds(String bearer) throws Exception {
    var response = mvc.perform(get("/api/v2/orders").header("Authorization", bearer)).andExpect(status().isOk()).andReturn();
    return json.readTree(response.getResponse().getContentAsByteArray()).findValuesAsText("orderId");
  }

  @Test void adminCanCheckSupplierStock() throws Exception {
    org.mockito.Mockito.when(supplier.availability("beans"))
        .thenReturn(new com.example.coffee.supplier.IngredientAvailability("beans", 42, "g"));
    mvc.perform(get("/api/v2/suppliers/ingredients/beans").header("Authorization", bearer("admin")))
        .andExpect(status().isOk()).andExpect(jsonPath("$.availableQuantity").value(42));
  }

  @Test void actuatorExposure() throws Exception {
    for (String p : List.of("health","info"))
      mvc.perform(get("/actuator/" + p)).andExpect(status().isOk());
    String admin = bearer("admin");
    for (String p : List.of("env","beans","configprops","mappings","health/components")) {
      error(get("/actuator/" + p), 401, "Unauthorized");
      error(get("/actuator/" + p).header("Authorization", admin), 403, "Forbidden");
    }
  }
}
