package io.madden.auth;

import io.madden.security.Role;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/** Emails in APP_OWNER_EMAILS are always enabled owners, so you cannot be locked out. */
@Component
class OwnerBootstrap implements CommandLineRunner {
    private final StaffAccountRepository staff;
    private final String emails;

    OwnerBootstrap(StaffAccountRepository staff, @Value("${app.security.owner-emails:}") String emails) {
        this.staff = staff; this.emails = emails;
    }

    @Override
    public void run(String... args) {
        for (var email : emails.split(",")) {
            if (email.isBlank()) continue;
            var account = staff.findByEmailIgnoreCase(email.trim()).orElseGet(() -> new StaffAccount(email, Role.OWNER));
            account.setRole(Role.OWNER);
            account.setEnabled(true);
            staff.save(account);
        }
    }
}
