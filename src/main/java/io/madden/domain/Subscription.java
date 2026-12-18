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
    private LocalDate frozenUntil;

    protected Subscription() {}
    public Subscription(Member member, MembershipPlan plan, LocalDate startDate, LocalDate endDate) {
        this.member = member; this.plan = plan; this.startDate = startDate; this.endDate = endDate;
    }
    public MembershipPlan getPlan() { return plan; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    /** Status is worked out from the dates, so it can never go stale. */
    public SubscriptionStatus statusOn(LocalDate day) {
        if (frozenUntil != null && !day.isAfter(frozenUntil)) return SubscriptionStatus.FROZEN;
        if (day.isAfter(endDate)) return SubscriptionStatus.EXPIRED;
        if (!day.plusDays(3).isBefore(endDate)) return SubscriptionStatus.EXPIRING;
        return SubscriptionStatus.ACTIVE;
    }
}
