package com.linkedinclone.common.security;

import lombok.Builder;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Spring Security {@link UserDetails} implementation populated from JWT claims.
 *
 * JWT claims used:
 *   sub   → userId
 *   email → email
 *   roles → List<String> (e.g. ["ROLE_USER", "ROLE_ADMIN"])
 */
@Getter
@Builder
public class UserPrincipal implements UserDetails {

    private final String userId;
    private final String email;
    private final List<String> roles;

    // -------------------------------------------------------------------------
    // UserDetails contract
    // -------------------------------------------------------------------------

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return roles.stream()
                .map(SimpleGrantedAuthority::new)
                .collect(Collectors.toList());
    }

    /** Password is not stored in the principal — authentication is JWT-based. */
    @Override
    public String getPassword() {
        return null;
    }

    /** Username is the email address. */
    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }

    // -------------------------------------------------------------------------
    // Factory
    // -------------------------------------------------------------------------

    public static UserPrincipal of(String userId, String email, List<String> roles) {
        return UserPrincipal.builder()
                .userId(userId)
                .email(email)
                .roles(roles != null ? roles : List.of())
                .build();
    }

    public boolean hasRole(String role) {
        return roles.contains(role);
    }
}
