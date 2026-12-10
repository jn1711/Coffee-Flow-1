package com.example.coffee.security;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Auth")
public class AuthController {
  public record Token(String accessToken, String tokenType, int expiresIn) {}
  private final Accounts accounts;
  private final AuthenticationManager manager;
  private final JwtEncoder encoder;

  public AuthController(Accounts accounts, AuthenticationManager manager, JwtEncoder encoder) {
    this.accounts = accounts;
    this.manager = manager;
    this.encoder = encoder;
  }

  @Operation(summary = "USER тіркеу")
  @ApiResponse(responseCode = "201", description = "USER тіркелді", useReturnTypeSchema = true)
  @ApiResponse(responseCode = "409", description = "Username already registered")
  @PostMapping("/register")
  @ResponseStatus(HttpStatus.CREATED)
  public Accounts.Profile register(@Valid @RequestBody Credentials credentials) {
    return accounts.register(credentials);
  }

  @Operation(summary = "15 минутқа JWT алу")
  @PostMapping("/login")
  public Token login(@Valid @RequestBody Credentials credentials) {
    var auth = manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
        credentials.username(), credentials.password()));
    var profile = accounts.profile(auth.getName());
    Instant now = Instant.now();
    var claims = JwtClaimsSet.builder().subject(profile.username()).issuedAt(now)
        .expiresAt(now.plusSeconds(900)).claim("uid", profile.id().toString())
        .claim("roles", List.of(profile.role())).build();
    var header = JwsHeader.with(MacAlgorithm.HS256).build();
    return new Token(encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue(), "Bearer", 900);
  }
}
