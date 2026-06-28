package com.zircky.fintechserver.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class AuthModels {
  private AuthModels() {
  }

  public record RegisterRequest(
      @NotBlank @Email @Size(max = 320) String email,
      @NotBlank @Size(min = 8, max = 72) String password) {
  }

  public record LoginRequest(
      @NotBlank @Email @Size(max = 320) String email,
      @NotBlank @Size(max = 72) String password) {
  }

  public record ChangePasswordRequest(
      @NotBlank @Size(min = 8, max = 72) String currentPassword,
      @NotBlank @Size(min = 8, max = 72) String newPassword
  ) {}

  public record UserResponse(UUID id, String email, Instant createdAt) {
  }

  public record AuthResponse(
      String accessToken, String tokenType, Instant expiresAt, UserResponse user) {
  }

  public record RegistrationStatusResponse(boolean registrationAvailable) {
  }
}
