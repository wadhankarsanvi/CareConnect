package com.careconnect.web;

import com.careconnect.dto.Dtos.*;
import com.careconnect.security.AuthUser;
import com.careconnect.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class AuthController {
    private final AuthService auth;
    public AuthController(AuthService auth) { this.auth = auth; }

    @GetMapping("/health")
    public Map<String, String> health() { return Map.of("status", "UP"); }

    @PostMapping("/auth/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) { return auth.login(req); }

    @GetMapping("/auth/me")
    public UserDto me(@AuthenticationPrincipal AuthUser me) { return auth.me(me.id()); }
}
