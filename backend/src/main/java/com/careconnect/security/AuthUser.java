package com.careconnect.security;

import com.careconnect.domain.Role;
import java.util.UUID;

/** Authenticated principal. Role and department are always loaded from the database, never from the client. */
public record AuthUser(UUID id, String email, Role role, UUID departmentId) {}
