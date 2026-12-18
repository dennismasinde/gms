package io.madden.auth;

import io.madden.security.Role;
import jakarta.persistence.*;

@Entity
public class StaffAccount {
    @Id @GeneratedValue private Long id;
    @Column(unique = true, nullable = false) private String email;
    @Enumerated(EnumType.STRING) private Role role;
    private boolean enabled = true;

    protected StaffAccount() {}
    public StaffAccount(String email, Role role) { this.email = email.trim().toLowerCase(); this.role = role; }
    public String getEmail() { return email; }
    public Role getRole() { return role; }
    public boolean isEnabled() { return enabled; }
    public void setRole(Role role) { this.role = role; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
