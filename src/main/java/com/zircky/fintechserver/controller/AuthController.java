package com.zircky.fintechserver.controller;

import static com.zircky.fintechserver.api.AuthModels.*;

import com.zircky.fintechserver.api.AuthModels;
import com.zircky.fintechserver.security.AuthenticatedUser;
import com.zircky.fintechserver.security.BearerTokenFilter;
import com.zircky.fintechserver.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
  private final AuthService authService;

  public AuthController(AuthService authService) {
    this.authService = authService;
  }

  @GetMapping("/registration-status")
  RegistrationStatusResponse registrationStatus() {
    return authService.registrationStatus();
  }

  @PostMapping("/register")
  ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
  }

  @PostMapping("/login")
  AuthResponse login(@Valid @RequestBody LoginRequest request) {
    return authService.login(request);
  }

  @GetMapping("/me")
  UserResponse me(@AuthenticationPrincipal AuthenticatedUser user) {
    return authService.userResponse(user);
  }

  @PostMapping("/logout")
  ResponseEntity<Void> logout(HttpServletRequest request) {
    authService.logout(BearerTokenFilter.token(request));
    return ResponseEntity.noContent().build();
  }

  @PostMapping("/password")
  ResponseEntity<AuthResponse> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
    return ResponseEntity.status(HttpStatus.NO_CONTENT).body(authService.changePassword(request));
  }
}
