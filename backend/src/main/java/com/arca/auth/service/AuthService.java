package com.arca.auth.service;

import com.arca.auth.dto.LoginRequest;
import com.arca.auth.dto.LoginResponse;
import com.arca.auth.dto.RegisterRequest;
import com.arca.auth.jwt.JwtTokenProvider;
import com.arca.common.exception.BusinessException;
import com.arca.common.exception.ErrorCode;
import com.arca.master.department.domain.Department;
import com.arca.master.department.repository.DepartmentRepository;
import com.arca.master.user.domain.User;
import com.arca.master.user.domain.UserRole;
import com.arca.master.user.domain.UserStatus;
import com.arca.master.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;

    @Transactional
    public LoginResponse.UserInfo register(RegisterRequest req) {
        if (userRepository.existsByEmail(req.email())) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }
        Department dept = null;
        if (req.departmentId() != null) {
            dept = departmentRepository.findById(req.departmentId())
                    .orElseThrow(() -> new BusinessException(ErrorCode.DEPARTMENT_NOT_FOUND));
        }

        User user = User.builder()
                .email(req.email())
                .password(passwordEncoder.encode(req.password()))
                .name(req.name())
                .department(dept)
                .role(UserRole.USER)
                .status(UserStatus.ACTIVE)
                .build();
        User saved = userRepository.save(user);
        return new LoginResponse.UserInfo(saved.getId(), saved.getEmail(), saved.getName(), saved.getRole());
    }

    public LoginResponse login(LoginRequest req) {
        User user = userRepository.findByEmail(req.email())
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED,
                        "이메일 또는 비밀번호가 올바르지 않습니다."));

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "비활성 계정입니다.");
        }
        if (!passwordEncoder.matches(req.password(), user.getPassword())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED,
                    "이메일 또는 비밀번호가 올바르지 않습니다.");
        }

        String token = tokenProvider.issue(user.getId(), user.getEmail(), user.getRole().name());
        return new LoginResponse(
                token,
                tokenProvider.expirationMillis() / 1000L,
                new LoginResponse.UserInfo(user.getId(), user.getEmail(), user.getName(), user.getRole()));
    }
}
