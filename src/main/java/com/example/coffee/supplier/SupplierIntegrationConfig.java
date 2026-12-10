package com.example.coffee.supplier;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class SupplierIntegrationConfig {
  @Bean
  RestClient supplierClient(
      RestClient.Builder builder,
      @Value("${supplier.base-url}") String baseUrl,
      @Value("${supplier.connect-timeout}") Duration connectTimeout,
      @Value("${supplier.read-timeout}") Duration readTimeout) {
    var factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(connectTimeout);
    factory.setReadTimeout(readTimeout);
    return builder.baseUrl(baseUrl).requestFactory(factory).build();
  }
}
