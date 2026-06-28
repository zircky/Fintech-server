package com.zircky.fintechserver.security;

import java.time.Instant;
import java.util.UUID;

public record AuthenticatedUser(UUID id, String email, Instant createdAt) { }
