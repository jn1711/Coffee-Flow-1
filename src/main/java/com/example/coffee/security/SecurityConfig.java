package com.example.coffee.security;

import static org.springframework.http.HttpMethod.*;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.servlet.DispatcherType;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.*;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {
  @Bean PasswordEncoder encoder() { return new BCryptPasswordEncoder(); }

  @Bean AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
    return config.getAuthenticationManager();
  }

  @Bean SecretKey signingKey(@Value("${coffee.security.jwt-secret}") String secret) {
    byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
    if (secret.isBlank() || bytes.length < 32) throw new IllegalArgumentException("JWT_SECRET requires 32 bytes");
    return new SecretKeySpec(bytes, "HmacSHA256");
  }

  @Bean JwtEncoder jwtEncoder(SecretKey key) {
    return new NimbusJwtEncoder(new ImmutableSecret<>(key));
  }

  @Bean JwtDecoder jwtDecoder(SecretKey key, Accounts accounts) {
    var decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
    OAuth2TokenValidator<Jwt> identity = jwt ->
        jwt.getExpiresAt() != null && accounts.matchesIdentity(jwt.getSubject(), jwt.getClaimAsString("uid"))
            ? OAuth2TokenValidatorResult.success()
            : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token"));
    decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(new JwtTimestampValidator(Duration.ZERO), identity));
    return decoder;
  }

  @Bean SecurityFilterChain security(HttpSecurity http, SecurityErrors errors) throws Exception {
    var authorities = new JwtGrantedAuthoritiesConverter();
    authorities.setAuthoritiesClaimName("roles");
    authorities.setAuthorityPrefix("ROLE_");
    var converter = new JwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(authorities);
    return http.csrf(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable).formLogin(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable).requestCache(AbstractHttpConfigurer::disable)
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(r -> r.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
            .requestMatchers(POST, "/api/auth/register", "/api/auth/login").permitAll()
            .requestMatchers(GET, "/actuator/health", "/actuator/info", "/swagger-ui.html", "/swagger-ui/**",
                "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml").permitAll()
            .requestMatchers("/actuator", "/actuator/**").denyAll()
            .requestMatchers(GET, "/api/v2/suppliers/ingredients/{ingredient}").hasRole("ADMIN")
            .requestMatchers(POST, "/orders", "/api/v1/orders", "/api/v2/orders").hasAnyRole("USER","ADMIN")
            .requestMatchers(GET, "/orders/{id}", "/api/v1/orders/{id}", "/api/v2/orders/{id}", "/api/v2/orders").hasAnyRole("USER","ADMIN")
            .requestMatchers(PATCH, "/api/v2/orders/{id}").hasAnyRole("USER","ADMIN")
            .requestMatchers(DELETE, "/api/v2/orders/{id}").hasAnyRole("USER","ADMIN")
            .anyRequest().authenticated())
        .exceptionHandling(e -> e.authenticationEntryPoint(errors).accessDeniedHandler(errors))
        .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(converter))
            .authenticationEntryPoint(errors).accessDeniedHandler(errors)).build();
  }
}
