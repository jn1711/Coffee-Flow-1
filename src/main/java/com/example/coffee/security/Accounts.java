package com.example.coffee.security;

import com.example.coffee.api.ApiException;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class Accounts implements UserDetailsService {
  public record Profile(UUID id, String username, String role) {}
  private record Account(Profile profile, UserDetails principal) {}
  private final ConcurrentHashMap<String, Account> users = new ConcurrentHashMap<>();
  private final PasswordEncoder encoder;

  public Accounts(PasswordEncoder encoder, @Value("${coffee.security.user1-password}") String first,
      @Value("${coffee.security.user2-password}") String second,
      @Value("${coffee.security.admin-password}") String admin) {
    this.encoder = encoder;
    create("user1", first, "USER");
    create("user2", second, "USER");
    create("admin", admin, "ADMIN");
  }

  public Profile register(Credentials input) {
    return create(input.username(), input.password(), "USER");
  }

  private Profile create(String name, String password, String role) {
    if (!Credentials.validPassword(password)) throw new IllegalArgumentException("Invalid password length");
    var profile = new Profile(UUID.randomUUID(), name, role);
    var principal = User.withUsername(name).password(encoder.encode(password)).roles(role).build();
    if (users.putIfAbsent(name, new Account(profile, principal)) != null)
      throw new ApiException(HttpStatus.CONFLICT, "USERNAME_TAKEN", "Username already registered");
    return profile;
  }

  boolean matchesIdentity(String name, String id) {
    var account = name == null ? null : users.get(name);
    return account != null && account.profile().id().toString().equals(id);
  }

  Profile profile(String name) { return users.get(name).profile(); }

  @Override public UserDetails loadUserByUsername(String name) {
    var account = users.get(name);
    if (account == null) throw new UsernameNotFoundException("Invalid credentials");
    return User.withUserDetails(account.principal()).build();
  }
}
