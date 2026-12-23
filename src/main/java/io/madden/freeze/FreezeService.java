package io.madden.freeze;

import io.madden.domain.*;
import io.madden.security.Role;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FreezeService {
    private final FreezeRequestRepository requests;
    private final SubscriptionRepository subscriptions;

    FreezeService(FreezeRequestRepository requests, SubscriptionRepository subscriptions) {
        this.requests = requests; this.subscriptions = subscriptions;
    }

    private static LocalDate today() { return LocalDate.now(ZoneId.of("Africa/Nairobi")); }

    private Subscription freezable(Member m, LocalDate start) {
        var sub = subscriptions.findFirstByMemberOrderByEndDateDesc(m)
                .orElseThrow(() -> new IllegalStateException("There is no membership to freeze."));
        if (sub.getPlan().getDurationDays() <= 1) throw new IllegalStateException("Day passes cannot be frozen.");
        if (sub.getFrozenUntil() != null) throw new IllegalStateException("This membership has already been frozen once.");
        if (sub.statusOn(today()) == SubscriptionStatus.EXPIRED) throw new IllegalStateException("This membership has expired. Renew it first.");
        if (!start.isBefore(sub.getEndDate())) throw new IllegalStateException("The freeze must start before the membership ends.");
        return sub;
    }

    @Transactional
    public FreezeRequest request(Member m, LocalDate start, int days, String reason, String by) {
        if (days < 7 || days > 30) throw new IllegalStateException("A freeze lasts between 7 and 30 days.");
        if (start == null || start.isBefore(today()) || start.isAfter(today().plusDays(30)))
            throw new IllegalStateException("Choose a start date within the next 30 days.");
        if (reason == null || reason.isBlank()) throw new IllegalStateException("Give a reason, such as travel or injury.");
        if (requests.existsByMemberAndStatus(m, FreezeRequest.Status.PENDING))
            throw new IllegalStateException("A request for this member is already waiting for approval.");
        freezable(m, start);
        return requests.save(new FreezeRequest(m, start, days, reason.trim(), by));
    }

    @Transactional
    public void approve(Long id, String by, Role role, String note) {
        managerOnly(role);
        var r = requests.findById(id).orElseThrow();
        if (r.getStatus() != FreezeRequest.Status.PENDING) throw new IllegalStateException("Already decided.");
        freezable(r.getMember(), r.getStartDate()).freeze(r.getStartDate(), r.getDays());
        r.decide(FreezeRequest.Status.APPROVED, by, note);
    }

    @Transactional
    public void reject(Long id, String by, Role role, String note) {
        managerOnly(role);
        var r = requests.findById(id).orElseThrow();
        if (r.getStatus() != FreezeRequest.Status.PENDING) throw new IllegalStateException("Already decided.");
        r.decide(FreezeRequest.Status.REJECTED, by, note);
    }

    /** Ends a freeze early, or cancels one that has not started, and returns the unused days. */
    @Transactional
    public void end(Long subscriptionId, Role role) {
        managerOnly(role);
        subscriptions.findById(subscriptionId).orElseThrow().cancelFreeze(today());
    }

    private static void managerOnly(Role role) {
        if (role != Role.OWNER && role != Role.MANAGER) throw new IllegalStateException("Only a manager or owner can do this.");
    }
}
