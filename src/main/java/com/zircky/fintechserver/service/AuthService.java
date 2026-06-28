package com.zircky.fintechserver.service;

import static com.zircky.fintechserver.api.AuthModels.*;
import static com.zircky.fintechserver.service.ServiceSupport.conflict;

import com.zircky.fintechserver.entity.AuthSessionEntity;
import com.zircky.fintechserver.entity.UserEntity;
import com.zircky.fintechserver.error.ApiException;
import com.zircky.fintechserver.repository.AuthSessionRepository;
import com.zircky.fintechserver.repository.UserRepository;
import com.zircky.fintechserver.security.AuthenticatedUser;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
  private static final SecureRandom SECURE_RANDOM = new SecureRandom();
  private final UserRepository userRepository;
  private final AuthSessionRepository sessionRepository;
  private final PasswordEncoder passwordEncoder;
  private final Duration sessionTtl;
  private final Clock clock;

  @Autowired
  public AuthService(
      UserRepository userRepository,
      AuthSessionRepository sessionRepository,
      PasswordEncoder passwordEncoder,
      @Value("${app.auth.session-ttl:30d}") Duration sessionTtl) {
    this(userRepository, sessionRepository, passwordEncoder, sessionTtl, Clock.systemUTC());
  }

  AuthService(
      UserRepository userRepository,
      AuthSessionRepository sessionRepository,
      PasswordEncoder passwordEncoder,
      Duration sessionTtl,
      Clock clock) {
    this.userRepository = userRepository;
    this.sessionRepository = sessionRepository;
    this.passwordEncoder = passwordEncoder;
    this.sessionTtl = sessionTtl;
    this.clock = clock;
  }

  public RegistrationStatusResponse registrationStatus() {
    return new RegistrationStatusResponse(userRepository.count() == 0);
  }

  @Transactional
  public AuthResponse register(RegisterRequest request) {
    if (userRepository.count() != 0) {
      throw conflict("The owner account has already been registered");
    }
    validatePasswordBytes(request.password());
    Instant now = clock.instant();
    UserEntity user = userRepository.saveAndFlush(new UserEntity(
        UUID.randomUUID(), normalizeEmail(request.email()),
        passwordEncoder.encode(request.password()), now, now));
    return createSession(user, now);
  }

  @Transactional
  public AuthResponse login(LoginRequest request) {
    UserEntity user = userRepository.findByEmailIgnoreCase(normalizeEmail(request.email()))
        .orElseThrow(AuthService::invalidCredentials);
    if (!passwordEncoder.matches(request.password(), user.passwordHash())) {
      throw invalidCredentials();
    }
    Instant now = clock.instant();
    sessionRepository.deleteAllByExpiresAtBefore(now);
    return createSession(user, now);
  }

  @Transactional(readOnly = true)
  public Optional<AuthenticatedUser> authenticate(String rawToken) {
    if (rawToken == null || rawToken.isBlank()) return Optional.empty();
    return sessionRepository.findByTokenHashAndExpiresAtAfter(hashToken(rawToken), clock.instant())
        .flatMap(session -> userRepository.findById(session.userId()))
        .map(this::principal);
  }

  @Transactional
  public void logout(String rawToken) {
    if (rawToken != null && !rawToken.isBlank()) {
      sessionRepository.deleteByTokenHash(hashToken(rawToken));
    }
  }

  @Transactional
  public AuthResponse changePassword(ChangePasswordRequest request) {
    UserEntity user = getCurrentUser();

    if (passwordEncoder.matches(request.currentPassword(), request.newPassword())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
    }

    Instant now = clock.instant();
    UserEntity updated  = userRepository.save(new UserEntity(user.id(), user.email(), passwordEncoder.encode(request.newPassword()), now, now));

    sessionRepository.deleteAllByUserId(user.id());
    return createSession(updated, now);
  }

  public UserResponse userResponse(AuthenticatedUser user) {
    return new UserResponse(user.id(), user.email(), user.createdAt());
  }

  private AuthResponse createSession(UserEntity user, Instant now) {
    byte[] tokenBytes = new byte[32];
    SECURE_RANDOM.nextBytes(tokenBytes);
    String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
    Instant expiresAt = now.plus(sessionTtl);
    sessionRepository.save(new AuthSessionEntity(
        UUID.randomUUID(), user.id(), hashToken(rawToken), expiresAt, now));
    return new AuthResponse(rawToken, "Bearer", expiresAt, userResponse(principal(user)));
  }

  private AuthenticatedUser principal(UserEntity user) {
    return new AuthenticatedUser(user.id(), user.email(), user.createdAt());
  }

  private static String normalizeEmail(String email) {
    return email.trim().toLowerCase(Locale.ROOT);
  }

  private static void validatePasswordBytes(String password) {
    if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
      throw new com.zircky.fintechserver.error.ApiException(
          HttpStatus.BAD_REQUEST, "Password must not exceed 72 UTF-8 bytes");
    }
  }

  private static com.zircky.fintechserver.error.ApiException invalidCredentials() {
    return new com.zircky.fintechserver.error.ApiException(
        HttpStatus.UNAUTHORIZED, "Invalid email or password");
  }

  private UserEntity getCurrentUser() {
    String user = SecurityContextHolder.getContext().getAuthentication().getName();
    return userRepository.findById(UUID.fromString(user)).orElseThrow(() -> new IllegalStateException("User not found"));
  }

  static String hashToken(String token) {
    try {
      return HexFormat.of().formatHex(
          MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
    } catch (java.security.NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 is unavailable", exception);
    }
  }

}
