package io.madden.domain;

import jakarta.persistence.*;
import java.time.*;

@Entity
public class Subscription {
    @Id @GeneratedValue
    private Long id;
    @ManyToOne(optional = false)
    private Member member;
    @ManyToOne(optional = false)
    private MembershipPlan plan;
    private LocalDate startDate;
    private LocalDate endDate;
    private LocalDate frozenFrom;
    private LocalDate frozenUntil;

    protected Subscription() {}
    public Subscription(Member member, MembershipPlan plan, LocalDate startDate, LocalDate endDate) {
        this.member = member; this.plan = plan; this.startDate = startDate; this.endDate = endDate;
    }
    public MembershipPlan getPlan() { return plan; }
    public Long getId() { return id; }
    public Member getMember() { return member; }
    public LocalDate getFrozenFrom() { return frozenFrom; }
    public LocalDate getFrozenUntil() { return frozenUntil; }

    /** The end date moves out by the frozen days, so the member loses nothing. */
    public void freeze(LocalDate from, int days) {
        frozenFrom = from;
        frozenUntil = from.plusDays(days - 1L);
        endDate = endDate.plusDays(days);
    }

    /** Stops a freeze that has started or is still to come, and gives back the unused days. */
    public void cancelFreeze(LocalDate today) {
        if (frozenUntil == null) return;
        if (frozenFrom.isAfter(today)) {
            endDate = endDate.minusDays(java.time.temporal.ChronoUnit.DAYS.between(frozenFrom, frozenUntil) + 1);
            frozenFrom = null;
            frozenUntil = null;
        } else if (!today.isAfter(frozenUntil)) {
            endDate = endDate.minusDays(java.time.temporal.ChronoUnit.DAYS.between(today, frozenUntil) + 1);
            frozenUntil = today.minusDays(1);
        }
    }

    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    /** Status is worked out from the dates, so it can never go stale. */
    public SubscriptionStatus statusOn(LocalDate day) {
        if (frozenUntil != null && !day.isAfter(frozenUntil) && (frozenFrom == null || !day.isBefore(frozenFrom)))
            return SubscriptionStatus.FROZEN;
        if (day.isAfter(endDate)) return SubscriptionStatus.EXPIRED;
        if (!day.plusDays(3).isBefore(endDate)) return SubscriptionStatus.EXPIRING;
        return SubscriptionStatus.ACTIVE;
    }
}
