package com.zircky.fintechserver.security;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class SecurityProblemWriter {
  public void unauthorized(HttpServletResponse response) throws IOException {
    write(response, HttpStatus.UNAUTHORIZED, "Authentication is required");
  }

  public void forbidden(HttpServletResponse response) throws IOException {
    write(response, HttpStatus.FORBIDDEN, "Access is forbidden");
  }

  private void write(HttpServletResponse response, HttpStatus status, String detail)
      throws IOException {
    response.setStatus(status.value());
    response.setCharacterEncoding("UTF-8");
    response.setContentType("application/problem+json");
    response.getWriter().write("""
        {"type":"https://fintech.local/problems/%d","title":"%s","status":%d,"detail":"%s"}
        """.formatted(status.value(), status.getReasonPhrase(), status.value(), detail));
  }
}
