package com.zircky.fintechserver.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.zircky.fintechserver.api.AuthModels.LoginRequest;
import com.zircky.fintechserver.api.AuthModels.RegisterRequest;
import com.zircky.fintechserver.entity.AuthSessionEntity;
import com.zircky.fintechserver.entity.UserEntity;
import com.zircky.fintechserver.error.ApiException;
import com.zircky.fintechserver.repository.AuthSessionRepository;
import com.zircky.fintechserver.repository.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
  private static final Instant NOW = Instant.parse("2026-06-14T10:00:00Z");

  @Mock
  UserRepository userRepository;
  @Mock
  AuthSessionRepository sessionRepository;
  @Mock
  PasswordEncoder passwordEncoder;

  private AuthService authService;

  @BeforeEach
  void setUp() {
    authService = new AuthService(
        userRepository,
        sessionRepository,
        passwordEncoder,
        Duration.ofDays(30),
        Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void registrationHashesPasswordAndCreatesExpiringSession() {
    when(userRepository.count()).thenReturn(0L);
    when(passwordEncoder.encode("correct-password")).thenReturn("bcrypt-hash");
    when(userRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

    var response = authService.register(
        new RegisterRequest(" Owner@Example.com ", "correct-password"));

    ArgumentCaptor<UserEntity> user = ArgumentCaptor.forClass(UserEntity.class);
    verify(userRepository).saveAndFlush(user.capture());
    assertThat(user.getValue().email()).isEqualTo("owner@example.com");
    assertThat(user.getValue().passwordHash()).isEqualTo("bcrypt-hash");

    ArgumentCaptor<AuthSessionEntity> session =
        ArgumentCaptor.forClass(AuthSessionEntity.class);
    verify(sessionRepository).save(session.capture());
    assertThat(session.getValue().tokenHash())
        .isEqualTo(AuthService.hashToken(response.accessToken()));
    assertThat(session.getValue().expiresAt()).isEqualTo(NOW.plus(Duration.ofDays(30)));
    assertThat(response.accessToken()).doesNotContain("correct-password");
  }

  @Test
  void secondOwnerRegistrationIsRejected() {
    when(userRepository.count()).thenReturn(1L);

    assertThatThrownBy(() -> authService.register(
        new RegisterRequest("second@example.com", "correct-password")))
        .isInstanceOf(ApiException.class)
        .hasMessage("The owner account has already been registered");
  }

  @Test
  void loginRejectsWrongPassword() {
    UserEntity user = new UserEntity(
        UUID.randomUUID(), "owner@example.com", "bcrypt-hash", NOW, NOW);
    when(userRepository.findByEmailIgnoreCase("owner@example.com"))
        .thenReturn(Optional.of(user));
    when(passwordEncoder.matches("wrong-password", "bcrypt-hash")).thenReturn(false);

    assertThatThrownBy(() -> authService.login(
        new LoginRequest("owner@example.com", "wrong-password")))
        .isInstanceOf(ApiException.class)
        .hasMessage("Invalid email or password");
  }
}
