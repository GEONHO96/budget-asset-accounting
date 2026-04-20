package com.arca.auth.jwt;

import com.arca.master.user.domain.UserRole;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Spring Security 의 Authentication principal 에 들어가는 값 객체.
 * UserDetails 구현을 통해 password/authorities 를 제공하지만,
 * 실제 도메인 로직에서는 {@link #userId()} / {@link #role()} 만 쓰면 됨.
 */
public record ArcaUserPrincipal(
        Long userId,
        String email,
        String hashedPassword,
        UserRole role,
        boolean active
) implements UserDetails {

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override public String getPassword() { return hashedPassword; }
    @Override public String getUsername() { return email; }
    @Override public boolean isAccountNonExpired()     { return active; }
    @Override public boolean isAccountNonLocked()      { return active; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled()               { return active; }
}
