/** Purpose: REST controller for user registration and JWT login | Caller: HTTP /api/v1/auth/** | Deps: AuthUseCase, RequestContextFilter | Public API: register, login | Side Effects: Delegates user writes & audit logs. */
package com.allobank.splitbill.api.controller;

import com.allobank.splitbill.api.dto.ApiResponse;
import com.allobank.splitbill.api.dto.AuthDtos.LoginRequest;
import com.allobank.splitbill.api.dto.AuthDtos.LoginResponse;
import com.allobank.splitbill.api.dto.AuthDtos.RegisterRequest;
import com.allobank.splitbill.api.dto.AuthDtos.UserResponse;
import com.allobank.splitbill.application.usecase.AuthUseCase;
import com.allobank.splitbill.domain.port.UserRepository.UserAccount;
import com.allobank.splitbill.infrastructure.security.RequestContextFilter;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthUseCase authUseCase;

    public AuthController(AuthUseCase authUseCase) {
        this.authUseCase = authUseCase;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<UserResponse>> register(@Valid @RequestBody RegisterRequest req) {
        UserAccount user = authUseCase.register(req.username(), req.password(), RequestContextFilter.currentRequestId());
        var data = new UserResponse(user.id(), user.username(), user.createdAt());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("USER_REGISTERED", "User account created.", data));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponse>> login(@Valid @RequestBody LoginRequest req) {
        AuthUseCase.LoginResult res = authUseCase.login(req.username(), req.password(), RequestContextFilter.currentRequestId());
        var data = new LoginResponse(res.userId(), res.username(), "Bearer", res.accessToken(), res.expiresIn());
        return ResponseEntity.ok(ApiResponse.ok("LOGIN_SUCCESS", "Authentication succeeded.", data));
    }
}
