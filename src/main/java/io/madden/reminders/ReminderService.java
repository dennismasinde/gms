package io.madden.reminders;

import io.madden.domain.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReminderService implements CommandLineRunner {
    private final MemberRepository members;
    private final SubscriptionRepository subscriptions;
    private final ReminderRepository reminders;

    ReminderService(MemberRepository members, SubscriptionRepository subscriptions, ReminderRepository reminders) {
        this.members = members; this.subscriptions = subscriptions; this.reminders = reminders;
    }

    /** Runs at startup too, so a day the app was switched off is caught up. */
    @Override
    public void run(String... args) { generate(); }

    @Scheduled(cron = "0 0 6 * * *", zone = "Africa/Nairobi")
    @Transactional
    public int generate() {
        var today = LocalDate.now(ZoneId.of("Africa/Nairobi"));
        int made = 0;
        for (var m : members.findAll()) {
            var sub = subscriptions.findFirstByMemberOrderByEndDateDesc(m).orElse(null);
            // Day passes need no reminder, and frozen or already expired members are not nudged
            if (sub == null || sub.getPlan().getDurationDays() <= 1) continue;
            var status = sub.statusOn(today);
            if (status == SubscriptionStatus.FROZEN || status == SubscriptionStatus.EXPIRED) continue;
            long left = ChronoUnit.DAYS.between(today, sub.getEndDate());
            // Only the most urgent stage that applies, so a catch-up never sends three at once
            var kind = left <= 0 ? Reminder.Kind.EXPIRY_0 : left <= 1 ? Reminder.Kind.EXPIRY_1
                    : left <= 7 ? Reminder.Kind.EXPIRY_7 : null;
            if (kind == null) continue;
            var key = "EXP-" + m.getId() + "-" + sub.getEndDate() + "-" + kind;
            if (reminders.existsByDedupeKey(key)) continue;
            var when = left == 0 ? "today" : left == 1 ? "tomorrow" : "on " + sub.getEndDate() + " (in " + left + " days)";
            reminders.save(new Reminder(m, sub.getPlan(), kind, "Your " + sub.getPlan().getName()
                    + " membership expires " + when + ". Renew to keep your access.", sub.getEndDate(), key));
            made++;
        }
        return made;
    }

    public long unread(String email) {
        return members.findByEmailIgnoreCase(email).map(reminders::countByMemberAndReadAtIsNull).orElse(0L);
    }

    public List<Reminder> forMember(Member m) { return reminders.findByMemberOrderByCreatedAtDesc(m); }

    @Transactional
    public void markAllRead(Member m) { reminders.findByMemberAndReadAtIsNull(m).forEach(Reminder::markRead); }
}
