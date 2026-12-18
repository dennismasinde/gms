package io.madden.security;

import com.vaadin.flow.server.VaadinSession;
import io.madden.auth.SignedIn;
import io.madden.auth.StaffAccount;
import io.madden.auth.StaffAccountRepository;
import java.util.Arrays;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

@Component
public class CurrentRole {
    private final boolean demo;
    private final StaffAccountRepository staff;

    CurrentRole(Environment env, StaffAccountRepository staff) {
        demo = env.acceptsProfiles(Profiles.of("demo"));
        this.staff = staff;
    }

    public boolean isDemo() { return demo; }

    private SignedIn user() {
        return (SignedIn) VaadinSession.getCurrent().getSession().getAttribute(SignedIn.class.getName());
    }

    public String email() {
        if (demo) return "demo:" + get();
        return user() == null ? null : user().email();
    }

    public String name() {
        if (demo) return "Demo " + get();
        return user() == null ? null : (user().name() == null ? user().email() : user().name());
    }

    /** Looked up every time, so disabling a staff account takes effect on their next click. */
    public Role get() {
        if (demo) {
            var role = VaadinSession.getCurrent().getAttribute(Role.class);
            return role == null ? Role.OWNER : role;
        }
        if (user() == null) return null;
        return staff.findByEmailIgnoreCase(user().email()).filter(StaffAccount::isEnabled)
                .map(StaffAccount::getRole).orElse(Role.MEMBER);
    }

    public void set(Role role) {
        if (demo) VaadinSession.getCurrent().setAttribute(Role.class, role);
    }

    public void signOut() {
        VaadinSession.getCurrent().getSession().invalidate();
    }

    public boolean canOpen(Class<?> view) {
        var allowed = view.getAnnotation(Allowed.class);
        var role = get();
        return role != null && allowed != null && Arrays.asList(allowed.value()).contains(role);
    }
}
