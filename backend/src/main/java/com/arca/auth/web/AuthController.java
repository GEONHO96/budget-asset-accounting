package com.arca.auth.web;

import com.arca.auth.dto.LoginRequest;
import com.arca.auth.dto.LoginResponse;
import com.arca.auth.dto.RegisterRequest;
import com.arca.auth.service.AuthService;
import com.arca.common.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /** 회원가입. 기본 권한은 USER. role 상향은 관리자가 별도 API로 수행(미구현). */
    @PostMapping("/register")
    public ApiResponse<LoginResponse.UserInfo> register(@Valid @RequestBody RegisterRequest req) {
        return ApiResponse.ok(authService.register(req));
    }

    /** 로그인 — JWT 발급. */
    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest req) {
        return ApiResponse.ok(authService.login(req));
    }
}
