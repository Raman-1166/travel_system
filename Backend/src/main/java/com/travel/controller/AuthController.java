package com.travel.controller;

import java.util.Map;

import com.travel.dto.GoogleCompleteRequest;
import com.travel.dto.GoogleLoginRequest;
import com.travel.dto.LoginRequest;
import com.travel.dto.LoginResponse;
import com.travel.dto.RegisterRequest;
import com.travel.service.UserService;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin("*")
public class AuthController {

    @Autowired
    private UserService userService;

    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("OK");
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@RequestBody LoginRequest request) {
        return ResponseEntity.ok(userService.login(request));
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.register(request));
    }

    @PostMapping("/google")
    public ResponseEntity<Map<String, Object>> googleLogin(@Valid @RequestBody GoogleLoginRequest request) {
        return ResponseEntity.ok(userService.googleLogin(request));
    }

    @PostMapping("/google/complete")
    public ResponseEntity<Map<String, Object>> completeGoogleRegistration(
            @Valid @RequestBody GoogleCompleteRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(userService.completeGoogleRegistration(request));
    }
}
