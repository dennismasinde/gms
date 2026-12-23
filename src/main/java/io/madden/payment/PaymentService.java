package io.madden.payment;

import io.madden.domain.*;
import io.madden.pos.PosSale;
import io.madden.pos.PosService;
import io.madden.schedule.Booking;
import io.madden.schedule.ScheduleService;
import io.madden.security.Role;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class PaymentService {
    public record Checkout(String reference, String redirectUrl, boolean simulated) {}

    private final PesapalClient pesapal;
    private final PaymentRepository payments;
    private final MemberRepository members;
    private final MembershipPlanRepository plans;
    private final SubscriptionRepository subscriptions;
    private final TransactionTemplate tx;
    private final boolean simulated;
    private final PosService pos;
    private final ScheduleService schedule;

    PaymentService(PesapalClient pesapal, PaymentRepository payments, MemberRepository members,
            MembershipPlanRepository plans, SubscriptionRepository subscriptions,
            PlatformTransactionManager manager, Environment env,
            PosService pos, ScheduleService schedule, @Value("${pesapal.consumer-key:}") String key) {
        this.pos = pos; this.schedule = schedule;
        this.pesapal = pesapal; this.payments = payments; this.members = members;
        this.plans = plans; this.subscriptions = subscriptions;
        this.tx = new TransactionTemplate(manager);
        this.simulated = key.isBlank() && env.acceptsProfiles(Profiles.of("demo"));
    }

    public Checkout start(Long memberId, Long planId) {
        var p = payments.save(new Payment("GYM-" + UUID.randomUUID().toString().substring(0, 12),
                members.findById(memberId).orElseThrow(), plans.findById(planId).orElseThrow()));
        var m = p.getMember();
        return submit(p, m.getFullName(), m.getEmail(), m.getPhone(), p.getPlan().getName() + " membership");
    }

    /** Payment for a place held on a class or personal training session. */
    public Checkout startBooking(Booking booking) {
        var p = payments.save(new Payment("GYM-" + UUID.randomUUID().toString().substring(0, 12), booking));
        var m = booking.getMember();
        return submit(p, m.getFullName(), m.getEmail(), m.getPhone(), booking.getSession().getTitle() + " booking");
    }

    public Checkout startSale(PosSale sale, String phone) {
        var p = payments.save(new Payment("GYM-" + UUID.randomUUID().toString().substring(0, 12), sale));
        return submit(p, "Walk-in Customer", "", phone, "Shop sale " + sale.getId());
    }

    private Checkout submit(Payment p, String name, String email, String phone, String description) {
        if (simulated) return new Checkout(p.getTxRef(), null, true);
        try {
            var n = PesapalNames.split(name);
            var result = pesapal.submitOrder(new PesapalClient.SubmitRequest(p.getTxRef(), "KES", p.getAmountKes(),
                    description, new PesapalClient.BillingAddress(
                    email, phone, n.first(), n.middle(), n.last(), null, "Nairobi", "Nairobi")));
            p.setOrderTrackingId(result.orderTrackingId());
            payments.save(p);
            return new Checkout(p.getTxRef(), result.redirectUrl(), false);
        } catch (RuntimeException e) {
            p.finish(Payment.Status.FAILED, null);
            payments.save(p);
            throw e;
        }
    }

    /** Cash taken at the desk. Owners and managers only, with a receipt number kept for the audit trail. */
    public void recordCash(Long memberId, Long planId, String by, Role role, String receipt) {
        if (role != Role.OWNER && role != Role.MANAGER) throw new IllegalStateException("Only a manager or owner can record cash.");
        var member = members.findById(memberId).orElseThrow();
        var plan = plans.findById(planId).orElseThrow();
        if (!plan.isActive()) throw new IllegalStateException("That plan is no longer on sale.");
        if (payments.existsByMemberAndChannelAndPaidAtAfter(member, "Cash", Instant.now().minusSeconds(120)))
            throw new IllegalStateException("A cash payment was just recorded for this member. Check before recording another.");
        tx.executeWithoutResult(t -> {
            var p = payments.save(new Payment("CASH-" + UUID.randomUUID().toString().substring(0, 12), member, plan));
            p.setChannel("Cash");
            p.setRecordedBy(by, receipt);
            activate(p, "CASH");
        });
    }

    public Payment.Status status(String reference) {
        return payments.findByTxRef(reference).orElseThrow().getStatus();
    }

    /** Asks Pesapal for the real status. The network call stays outside the transaction. */
    public void verify(String reference) {
        var id = payments.findByTxRef(reference).orElseThrow().getOrderTrackingId();
        if (id != null) refresh(id);
    }

    public void refresh(String trackingId) {
        var s = pesapal.getStatus(trackingId);
        var state = s.statusDescription().toUpperCase(Locale.ROOT);
        tx.executeWithoutResult(t -> payments.findForUpdateByTxRef(s.merchantReference())
                .filter(p -> trackingId.equals(p.getOrderTrackingId()))
                .ifPresent(p -> {
                    if (p.getStatus() == Payment.Status.COMPLETED || p.getStatus() == Payment.Status.REVIEW) return;
                    if (state.equals("COMPLETED")) {
                        boolean ok = s.amount() != null && "KES".equalsIgnoreCase(s.currency())
                                && s.amount().compareTo(BigDecimal.valueOf(p.getAmountKes())) == 0;
                        p.setChannel(s.paymentMethod());
                        if (ok) activate(p, s.confirmationCode());
                        else p.finish(Payment.Status.REVIEW, s.confirmationCode());
                    } else if (state.equals("FAILED") || state.equals("REVERSED")) {
                        p.finish(Payment.Status.FAILED, null);
                    }
                }));
    }

    public void simulateSuccess(String reference) {
        if (!simulated) throw new IllegalStateException("Simulation is off.");
        tx.executeWithoutResult(t -> payments.findForUpdateByTxRef(reference)
                .filter(p -> p.getStatus() == Payment.Status.PENDING)
                .ifPresent(p -> {
                    p.setChannel("Simulated");
                    activate(p, "SIMULATED");
                }));
    }

    private void activate(Payment p, String code) {
        if (p.getBooking() != null) {
            schedule.confirmPaid(p.getBooking().getId());
            p.finish(Payment.Status.COMPLETED, code);
            return;
        }
        if (p.getSale() != null) {
            pos.markPaid(p.getSale().getId());
            p.finish(Payment.Status.COMPLETED, code);
            return;
        }
        var today = LocalDate.now(ZoneId.of("Africa/Nairobi"));
        // Extend from the current end date so early renewals lose no days
        var base = subscriptions.findFirstByMemberOrderByEndDateDesc(p.getMember())
                .map(Subscription::getEndDate).filter(d -> !d.isBefore(today)).orElse(today.minusDays(1));
        subscriptions.save(new Subscription(p.getMember(), p.getPlan(), base.plusDays(1),
                base.plusDays(p.getPlan().getDurationDays())));
        p.finish(Payment.Status.COMPLETED, code);
    }
}
