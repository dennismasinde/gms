package io.madden.auth;

import io.madden.security.Role;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
public class StaffAccount {
    @Id @GeneratedValue private Long id;
    @Column(unique = true, nullable = false) private String email;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR) private Role role;
    private boolean enabled = true;
    private String displayName;
    @Column(length = 400) private String bio;

    /** What members see: the display name, or the part of the email before the @. */
    public String getDisplayName() {
        return displayName != null && !displayName.isBlank() ? displayName : email.substring(0, email.indexOf('@'));
    }
    public String getBio() { return bio == null ? "" : bio; }
    public void setProfile(String displayName, String bio) { this.displayName = displayName; this.bio = bio; }

    protected StaffAccount() {}
    public StaffAccount(String email, Role role) { this.email = email.trim().toLowerCase(); this.role = role; }
    public String getEmail() { return email; }
    public Role getRole() { return role; }
    public boolean isEnabled() { return enabled; }
    public void setRole(Role role) { this.role = role; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
