package com.ecommerce.engine.controller;

import com.ecommerce.engine.security.JwtService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "JWT token issuance for Customer and Admin roles")
public class AuthController {

    private final JwtService jwtService;

    public AuthController(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Operation(summary = "Issue a signed JWT token for Customer or Admin session")
    @PostMapping("/login")
    public Map<String, String> login(@RequestBody Map<String, String> body) {
        String username = body.getOrDefault("username", "Aarav");
        if (username.isBlank()) username = "Aarav";
        String role = "ADMIN".equalsIgnoreCase(body.get("role")) ? "ADMIN" : "CUSTOMER";
        String token = jwtService.generateToken(username, role);
        return Map.of("token", token, "username", username, "role", role);
    }
}
