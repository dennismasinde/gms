package io.madden.notices;

import io.madden.auth.StaffAccountRepository;
import io.madden.security.Role;
import java.util.LinkedHashSet;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NoticeService {
    private final NoticeRepository notices;
    private final StaffAccountRepository staff;

    NoticeService(NoticeRepository notices, StaffAccountRepository staff) {
        this.notices = notices; this.staff = staff;
    }

    /** The session's trainer, plus every enabled manager and owner, each get one copy. */
    @Transactional
    public void notifyTrainerAndManagers(String trainerEmail, String message) {
        var to = new LinkedHashSet<String>();
        if (trainerEmail != null) to.add(trainerEmail.toLowerCase());
        staff.findAll().stream().filter(a -> a.isEnabled() && (a.getRole() == Role.OWNER || a.getRole() == Role.MANAGER))
                .forEach(a -> to.add(a.getEmail().toLowerCase()));
        to.forEach(email -> notices.save(new Notice(email, message)));
    }

    public long unread(String email) {
        return email == null ? 0 : notices.countByRecipientAndReadAtIsNull(email.toLowerCase());
    }

    public List<Notice> recent(String email) { return notices.findTop50ByRecipientOrderByCreatedAtDesc(email.toLowerCase()); }

    @Transactional
    public void markRead(Long id, String email) {
        notices.findById(id).filter(n -> n.getRecipient().equalsIgnoreCase(email)).ifPresent(Notice::markRead);
    }

    @Transactional
    public void markAllRead(String email) {
        notices.findByRecipientAndReadAtIsNull(email.toLowerCase()).forEach(Notice::markRead);
    }
}
