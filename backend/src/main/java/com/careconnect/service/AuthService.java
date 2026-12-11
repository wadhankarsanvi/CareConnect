package com.careconnect.service;

import com.careconnect.common.ApiException;
import com.careconnect.dto.Dtos.*;
import com.careconnect.repo.UserRepository;
import com.careconnect.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;
import java.util.UUID;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final AuditService audit;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt, AuditService audit) {
        this.users = users; this.encoder = encoder; this.jwt = jwt; this.audit = audit;
    }

    @Transactional
    public LoginResponse login(LoginRequest req) {
        var user = users.findByEmailIgnoreCase(req.email().trim())
                .filter(u -> u.isActive() && encoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> ApiException.unauthorized("Invalid email or password"));
        audit.log(user.getId(), "LOGIN", "USER", user.getId(), Map.of());
        return new LoginResponse(jwt.issue(user), Mapper.user(user));
    }

    @Transactional(readOnly = true)
    public UserDto me(UUID userId) {
        return users.findById(userId).map(Mapper::user)
                .orElseThrow(() -> ApiException.unauthorized("Unknown user"));
    }
}
