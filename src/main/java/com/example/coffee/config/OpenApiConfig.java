package com.example.coffee.config;

import io.swagger.v3.oas.models.*;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.*;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.*;

@Configuration
public class OpenApiConfig {
  @Bean
  OpenAPI coffeeApi() {
    return new OpenAPI().components(new Components().addSecuritySchemes("bearerAuth",
        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
        .info(new Info().title("Coffee-Flow API").version("2.0"));
  }

  @Bean
  GroupedOpenApi allEndpoints() {
    return GroupedOpenApi.builder().group("Coffee-Flow").pathsToMatch("/orders/**", "/orders", "/api/**",
        "/actuator/health", "/actuator/info").build();
  }

  @Bean
  GroupedOpenApi apiV1() {
    return group("v1");
  }

  @Bean
  GroupedOpenApi apiV2() {
    return group("v2");
  }

  private GroupedOpenApi group(String version) {
    return GroupedOpenApi.builder()
        .group(version)
        .pathsToMatch("/api/" + version + "/**")
        .addOpenApiCustomizer(api -> api.getInfo().setVersion(version))
        .build();
  }

  @Bean
  GlobalOpenApiCustomizer contracts() {
    return api -> {
      Schema<?> problem =
          new ObjectSchema()
              .addProperty(
                  "type", new StringSchema().example("urn:coffee-flow:error:order_not_found"))
              .addProperty("title", new StringSchema().example("Not Found"))
              .addProperty("status", new IntegerSchema().example(404))
              .addProperty("detail", new StringSchema().example("Order not found"))
              .addProperty("instance", new StringSchema().example("/api/v2/orders/missing"))
              .addProperty("code", new StringSchema().example("ORDER_NOT_FOUND"));
      problem.setRequired(
          java.util.List.of("type", "title", "status", "detail", "instance", "code"));
      if (api.getComponents() == null) api.setComponents(new Components());
      api.getComponents().addSchemas("ApiProblem", problem);
      api.getPaths()
          .forEach(
              (path, item) ->
                  item.readOperationsMap()
                      .forEach(
                          (method, operation) -> {
                            if (path.startsWith("/actuator")) return;
                            boolean auth = path.startsWith("/api/auth/");
                            if (!auth) {
                              operation.addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
                              securityError(operation, "401", "Unauthorized");
                              securityError(operation, "403", "Forbidden");
                            } else {
                              operation.setSecurity(java.util.List.of());
                              if (path.endsWith("/login")) securityError(operation, "401", "Unauthorized");
                              operation.getResponses().addApiResponse("400", new ApiResponse().description("Invalid credentials format"));
                              return;
                            }
                            if (method == PathItem.HttpMethod.DELETE || method == PathItem.HttpMethod.PATCH) {
                              operation.getResponses().addApiResponse("404", new ApiResponse().description("Order not found"));
                              if (method == PathItem.HttpMethod.PATCH)
                                operation.getResponses().addApiResponse("400", new ApiResponse().description("Invalid note"));
                              return;
                            }
                            if (method == PathItem.HttpMethod.GET && path.equals("/api/v2/orders")) return;
                            if (!path.startsWith("/api/") && !path.startsWith("/orders")) return;
                            boolean supplier = path.contains("/suppliers/");
                            boolean post = method == PathItem.HttpMethod.POST;
                            String success = post ? "202" : "200";
                            if (post) operation.getResponses().remove("200");
                            ApiResponse response = operation.getResponses().get(success);
                            if (response == null) {
                              response = new ApiResponse().description("Тапсырыс қабылданды");
                              var schema =
                                  (path.startsWith("/api/v1/") || path.startsWith("/orders"))
                                      ? new StringSchema()
                                      : new Schema<>().$ref("#/components/schemas/OrderResponse");
                              response.setContent(
                                  new Content()
                                      .addMediaType(
                                          (path.startsWith("/api/v1/") || path.startsWith("/orders"))
                                              ? "text/plain"
                                              : "application/json",
                                          new MediaType().schema(schema)));
                              operation.getResponses().addApiResponse(success, response);
                            }
                            if (response.getContent() != null
                                && response.getContent().containsKey("*/*")) {
                              MediaType media = response.getContent().remove("*/*");
                              response
                                  .getContent()
                                  .addMediaType(
                                      (path.startsWith("/api/v1/") || path.startsWith("/orders"))
                                          ? "text/plain"
                                          : "application/json",
                                      media);
                            }
                            if (post && operation.getRequestBody() != null)
                              operation
                                  .getRequestBody()
                                  .getContent()
                                  .values()
                                  .forEach(
                                      media ->
                                          media.setExample(
                                              java.util.Map.of(
                                                  "customerId", "C1", "drink", "LATTE")));
                            if (response.getContent() != null)
                              response
                                  .getContent()
                                  .values()
                                  .forEach(
                                      media -> {
                                        if (path.startsWith("/api/v1/") || path.startsWith("/orders"))
                                          media.setExample(
                                              post
                                                  ? "31cdd75a-61c0-40ad-bd0c-b30691de598c"
                                                  : "READY");
                                        else if (!supplier)
                                          media.setExample(
                                              java.util.Map.of(
                                                  "orderId",
                                                  "31cdd75a-61c0-40ad-bd0c-b30691de598c",
                                                  "customerId",
                                                  "C1",
                                                  "drink",
                                                  "LATTE",
                                                  "status",
                                                  "READY"));
                                        else
                                          media.setExample(
                                              java.util.Map.of(
                                                  "ingredientCode",
                                                  "beans",
                                                  "availableQuantity",
                                                  1000,
                                                  "unit",
                                                  "g"));
                                      });
                            for (String status :
                                post
                                    ? java.util.List.of("400")
                                    : supplier
                                        ? java.util.List.of("404", "503")
                                        : java.util.List.of("404"))
                              operation
                                  .getResponses()
                                  .addApiResponse(
                                      status,
                                      new ApiResponse()
                                          .description("RFC 9457 қате жауабы")
                                          .content(
                                              new Content()
                                                  .addMediaType(
                                                      "application/problem+json",
                                                      new MediaType()
                                                          .schema(
                                                              new Schema<>()
                                                                  .$ref(
                                                                      "#/components/schemas/ApiProblem")))));
                            if (path.startsWith("/orders/") && !post)
                              operation.getResponses().addApiResponse("404", new ApiResponse().description("Order not found (empty body)"));
                            if (path.startsWith("/api/v1/")) {
                              operation.setDeprecated(true);
                              operation
                                  .getResponses()
                                  .values()
                                  .forEach(
                                      r -> {
                                        r.addHeaderObject(
                                            "Deprecation",
                                            new Header()
                                                .schema(new StringSchema().example("@1796601600")));
                                        r.addHeaderObject(
                                            "Sunset",
                                            new Header()
                                                .schema(
                                                    new StringSchema()
                                                        .example("Mon, 07 Jun 2027 00:00:00 GMT")));
                                        r.addHeaderObject(
                                            "Link",
                                            new Header()
                                                .schema(
                                                    new StringSchema()
                                                        .example(
                                                            "<"
                                                                + path.replace(
                                                                    "/api/v1/", "/api/v2/")
                                                                + ">; rel=\"successor-version\"")));
                                      });
                            }
                          }));
    };
  }

  private static void securityError(Operation operation, String status, String reason) {
    operation.getResponses().addApiResponse(status, new ApiResponse().description(reason)
        .content(new Content().addMediaType("application/json", new MediaType()
            .schema(new ObjectSchema().addProperty("status", new IntegerSchema()).addProperty("error", new StringSchema()))
            .example(java.util.Map.of("status", Integer.parseInt(status), "error", reason)))));
  }
}
