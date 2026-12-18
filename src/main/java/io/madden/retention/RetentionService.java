package io.madden.retention;

import io.madden.domain.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class RetentionService {
    public record AtRisk(Member member, long daysAway) {}

    private final MemberRepository members;
    private final SubscriptionRepository subscriptions;
    private final OutreachRepository outreach;

    RetentionService(MemberRepository members, SubscriptionRepository subscriptions, OutreachRepository outreach) {
        this.members = members; this.subscriptions = subscriptions; this.outreach = outreach;
    }

    /** Paid-up members with no visit for 10 days or more. */
    public List<AtRisk> atRisk() {
        var today = LocalDate.now(ZoneId.of("Africa/Nairobi"));
        var result = new ArrayList<AtRisk>();
        for (var m : members.findAll()) {
            subscriptions.findFirstByMemberOrderByEndDateDesc(m).ifPresent(s -> {
                var status = s.statusOn(today);
                if (status != SubscriptionStatus.ACTIVE && status != SubscriptionStatus.EXPIRING) return;
                var since = m.getLastVisit() != null ? m.getLastVisit() : s.getStartDate();
                long days = ChronoUnit.DAYS.between(since, today);
                if (days >= 10) result.add(new AtRisk(m, days));
            });
        }
        return result;
    }

    public List<Outreach> recent() { return outreach.findTop20ByOrderBySentAtDesc(); }
    public void record(Member member, String sender) { outreach.save(new Outreach(member, sender)); }
    public void update(Outreach o, Outreach.Status status) { o.setStatus(status); outreach.save(o); }
}
