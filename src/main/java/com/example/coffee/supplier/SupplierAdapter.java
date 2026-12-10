package com.example.coffee.supplier;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;

@Component
public class SupplierAdapter implements SupplierGateway {
  @JsonIgnoreProperties(ignoreUnknown = true)
  record SupplierIngredientDto(
      String ingredientCode,
      @com.fasterxml.jackson.databind.annotation.JsonDeserialize(using = QuantityDeserializer.class)
          Integer availableQuantity,
      String unit) {}

  public static class QuantityDeserializer
      extends com.fasterxml.jackson.databind.JsonDeserializer<Integer> {
    @Override
    public Integer deserialize(
        com.fasterxml.jackson.core.JsonParser parser,
        com.fasterxml.jackson.databind.DeserializationContext context)
        throws java.io.IOException {
      if (!parser.hasToken(com.fasterxml.jackson.core.JsonToken.VALUE_NUMBER_INT))
        throw com.fasterxml.jackson.databind.JsonMappingException.from(
            parser, "availableQuantity must be an integer");
      return parser.getIntValue();
    }
  }

  private final RestClient client;

  public SupplierAdapter(RestClient supplierClient) {
    client = supplierClient;
  }

  @Override
  @CircuitBreaker(name = "supplier")
  @Retry(name = "supplier")
  public IngredientAvailability availability(String ingredient) {
    try {
      var dto =
          client
              .get()
              .uri("/ingredients/{ingredient}", ingredient)
              .retrieve()
              .body(SupplierIngredientDto.class);
      return toDomain(dto, ingredient);
    } catch (HttpClientErrorException.NotFound e) {
      throw new SupplierIngredientNotFoundException();
    } catch (ResourceAccessException e) {
      if (e.getRootCause() instanceof javax.net.ssl.SSLException)
        throw new SupplierUnavailableException(e);
      throw new TransientSupplierException(e);
    } catch (HttpServerErrorException e) {
      int status = e.getStatusCode().value();
      if (status == 500 || status == 502 || status == 503 || status == 504)
        throw new TransientSupplierException(e);
      throw new SupplierUnavailableException(e);
    } catch (RestClientException e) {
      throw new SupplierUnavailableException(e);
    }
  }

  private IngredientAvailability toDomain(SupplierIngredientDto dto, String requested) {
    if (dto == null
        || !requested.equals(dto.ingredientCode())
        || dto.availableQuantity() == null
        || dto.availableQuantity() < 0
        || dto.unit() == null
        || dto.unit().isBlank()) throw new SupplierUnavailableException();
    return new IngredientAvailability(dto.ingredientCode(), dto.availableQuantity(), dto.unit());
  }
}
