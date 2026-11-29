package lk.doh.security;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lk.doh.entity.AdminUser;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Spring Security {@link UserDetails} adapter exposing admin identity without leaking credentials.
 */
public class AdminPrincipal implements UserDetails {

    private final UUID adminId;
    private final String email;
    private final String fullName;
    private final String passwordHash;
    private final String role;
    private final boolean active;
    private final Collection<? extends GrantedAuthority> authorities;

    public AdminPrincipal(AdminUser user) {
        this.adminId = user.getId();
        this.email = user.getEmail();
        this.fullName = user.getFullName();
        this.passwordHash = user.getPasswordHash();
        this.role = user.getRole();
        this.active = user.isActive();
        this.authorities = List.of(new SimpleGrantedAuthority(user.getRole()));
    }

    public UUID getAdminId() {
        return adminId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getRole() {
        return role;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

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
        return active;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return active;
    }

    @Override
    public String toString() {
        return "AdminPrincipal[adminId=" + adminId + ", role=" + role + "]";
    }
}

