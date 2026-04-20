package com.arca.auth.dto;

import com.arca.master.user.domain.UserRole;

public record LoginResponse(
        String accessToken,
        long expiresInSeconds,
        UserInfo user
) {
    public record UserInfo(Long id, String email, String name, UserRole role) {}
}
