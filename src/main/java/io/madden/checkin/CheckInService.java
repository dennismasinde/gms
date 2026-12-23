package io.madden.checkin;

import io.madden.domain.*;
import io.madden.retention.Outreach;
import io.madden.security.Role;
import io.madden.retention.OutreachRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CheckInService {
    /** previousVisit is the visit before this one, or null for a first visit. */
    public record Result(Long memberId, SubscriptionStatus status, boolean granted, String memberName,
            String plan, LocalDate endDate, int streak, LocalDate previousVisit) {}

    private final MemberRepository members;
    private final SubscriptionRepository subscriptions;
    private final CheckInLogRepository logs;
    private final OutreachRepository outreach;

    CheckInService(MemberRepository members, SubscriptionRepository subscriptions, CheckInLogRepository logs,
            OutreachRepository outreach) {
        this.members = members; this.subscriptions = subscriptions; this.logs = logs; this.outreach = outreach;
    }

    /** An exact QR token wins; otherwise match on name or phone. */
    public List<Member> find(String text) {
        return members.findByQrToken(text).map(List::of)
                .orElseGet(() -> members.findTop10ByFullNameContainingIgnoreCaseOrPhoneContaining(text, text));
    }

    /** One visit for an expired member. A reason is required and is kept permanently in the check-in log. */
    @Transactional
    public Result override(Long memberId, String by, Role role, String reason) {
        if (role != Role.OWNER && role != Role.MANAGER) throw new IllegalStateException("Only a manager or owner can override.");
        if (reason == null || reason.trim().length() < 10) throw new IllegalStateException("Give a reason of at least 10 characters.");
        var m = members.findById(memberId).orElseThrow();
        var today = LocalDate.now(ZoneId.of("Africa/Nairobi"));
        var sub = subscriptions.findFirstByMemberOrderByEndDateDesc(m);
        var status = sub.map(s -> s.statusOn(today)).orElse(SubscriptionStatus.EXPIRED);
        if (status != SubscriptionStatus.EXPIRED) throw new IllegalStateException("Only an expired membership can be overridden.");
        var previous = m.getLastVisit();
        m.visit(today);
        logs.save(CheckInLog.override(m, by, reason.trim()));
        return new Result(m.getId(), status, true, m.getFullName(),
                sub.map(s -> s.getPlan().getName()).orElse("No membership"),
                sub.map(Subscription::getEndDate).orElse(null), m.getStreakDays(), previous);
    }

    @Transactional
    public Result checkIn(Long memberId) {
        var m = members.findById(memberId).orElseThrow();
        var today = LocalDate.now(ZoneId.of("Africa/Nairobi"));
        var sub = subscriptions.findFirstByMemberOrderByEndDateDesc(m);
        var status = sub.map(s -> s.statusOn(today)).orElse(SubscriptionStatus.EXPIRED);
        boolean granted = status == SubscriptionStatus.ACTIVE || status == SubscriptionStatus.EXPIRING;
        var previous = m.getLastVisit();
        if (granted) {
            m.visit(today);
            outreach.findByMember(m).forEach(o -> o.setStatus(Outreach.Status.RETURNED));
        }
        logs.save(new CheckInLog(m, granted, granted ? null : status.name()));
        return new Result(m.getId(), status, granted, m.getFullName(),
                sub.map(s -> s.getPlan().getName()).orElse("No membership"),
                sub.map(Subscription::getEndDate).orElse(null), m.getStreakDays(), previous);
    }
}
