package io.madden.ui;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.qrcode.QRCodeWriter;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.Route;
import io.madden.auth.StaffAccountRepository;
import io.madden.auth.StaffAccount;
import io.madden.domain.*;
import io.madden.payment.*;
import io.madden.schedule.*;
import io.madden.security.*;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Comparator;

/** The member's home page: entry pass, membership and renewal, bookings, progress highlights and payments. */
@Route("my-pass")
@Allowed({Role.MEMBER})
public class MemberPassView extends VerticalLayout implements BeforeEnterObserver {
    private static final ZoneId NAIROBI = ZoneId.of("Africa/Nairobi");
    private final MemberRepository members;
    private final ProgressRecordRepository progress;
    private final CurrentRole current;
    private final SubscriptionRepository subscriptions;
    private final MembershipPlanRepository plans;
    private final PaymentService payments;
    private final CheckInLogRepository checkIns;
    private final BookingRepository bookings;
    private final PaymentRepository paymentRecords;
    private final StaffAccountRepository staff;

    public MemberPassView(MemberRepository members, ProgressRecordRepository progress, CurrentRole current,
            SubscriptionRepository subscriptions, MembershipPlanRepository plans, PaymentService payments,
            CheckInLogRepository checkIns, BookingRepository bookings, PaymentRepository paymentRecords,
            StaffAccountRepository staff) {
        this.members = members; this.progress = progress; this.current = current; this.subscriptions = subscriptions;
        this.plans = plans; this.payments = payments; this.checkIns = checkIns; this.bookings = bookings;
        this.paymentRecords = paymentRecords; this.staff = staff;
        members.findByEmailIgnoreCase(current.email()).ifPresent(this::show);
    }

    /** Someone who has signed in but never joined goes to the sign-up form. */
    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (members.findByEmailIgnoreCase(current.email()).isEmpty()) event.forwardTo(JoinView.class);
    }

    private void show(Member m) {
        removeAll();
        var today = LocalDate.now(NAIROBI);
        var sub = subscriptions.findFirstByMemberOrderByEndDateDesc(m).orElse(null);
        var status = sub == null ? null : sub.statusOn(today);
        var renew = new Button("Quick Renewal", e -> openRenew(m, sub));
        renew.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        renew.addClassName("gms-wide");
        var first = m.getFullName().split(" ")[0];
        var header = Ui.pageHeader("Welcome back, " + first + "!", today.format(DateTimeFormatter.ofPattern("EEEE, d MMM yyyy")), renew);
        var left = new Div(passCard(m, sub, status, today));
        left.addClassName("gms-stack");
        var right = new Div(membershipCard(m, sub, status), bookingsCard(m), progressCard(m), transactionsCard(m));
        right.addClassName("gms-stack");
        var split = new Div(left, right);
        split.addClassName("gms-split");
        add(header, split);
    }

    private Div passCard(Member m, Subscription sub, SubscriptionStatus status, LocalDate today) {
        var card = new Div();
        card.addClassName("gms-passcard");
        var qr = new Image("data:image/png;base64," + qr(m.getQrToken()), "Entry QR code");
        qr.setWidth("220px");
        var qrBox = new Div(qr);
        qrBox.addClassName("gms-qr");
        var tag = new Div("THE ARENA — MEMBER PASS");
        tag.addClassName("gms-passcard__tag");
        var name = new Div(m.getFullName().toUpperCase());
        name.addClassName("gms-passcard__name");
        var id = new Div("Member ID: ARENA-M-" + String.format("%05d", m.getId()));
        id.addClassName("gms-person__sub");
        var kind = status == null ? "muted" : switch (status) {
            case ACTIVE -> "ok";
            case EXPIRING, FROZEN -> "warn";
            default -> "bad";
        };
        var label = status == null ? "NO MEMBERSHIP" : switch (status) {
            case ACTIVE -> "ACTIVE • " + sub.getPlan().getName().toUpperCase();
            case EXPIRING -> "EXPIRING SOON";
            case FROZEN -> "PAUSED";
            default -> "EXPIRED";
        };
        card.add(tag, name, id, qrBox, Ui.badge(label, kind));
        if (sub != null) {
            long days = ChronoUnit.DAYS.between(today, sub.getEndDate());
            var end = sub.getEndDate().format(DateTimeFormatter.ofPattern("d MMM yyyy"));
            card.add(new Div(days >= 0 ? "Expires " + end + " (" + days + " days left)" : "Expired on " + end));
        }
        var stats = new Div(new Div(new Span("Workout streak"), strong(m.getStreakDays() + " days")),
                new Div(new Span("Total visits"), strong(String.valueOf(checkIns.countByMemberAndGrantedTrue(m)))));
        stats.addClassName("gms-passcard__stats");
        card.add(stats);
        return card;
    }

    private static Span strong(String text) {
        var value = new Span(text);
        value.getStyle().set("display", "block").set("font-size", "1.15rem").set("font-weight", "700").set("color", "var(--gms-gold)");
        return value;
    }

    private Div membershipCard(Member m, Subscription sub, SubscriptionStatus status) {
        var card = Ui.card("Membership Status & Renewal");
        if (sub == null) {
            card.add(new Div("No membership yet. Choose a plan to activate your pass."));
        } else {
            var p = sub.getPlan();
            var name = new Div(p.getName());
            name.addClassName("gms-person__name");
            var price = Ui.mono("KES " + String.format("%,d", p.getPriceKes()) + " / " + p.getDurationDays() + (p.getDurationDays() == 1 ? " day" : " days"));
            price.addClassName("gms-gold");
            var until = new Div(status == SubscriptionStatus.FROZEN ? "Paused until " + sub.getFrozenUntil() + " · ends " + sub.getEndDate()
                    : "Valid until " + sub.getEndDate().format(DateTimeFormatter.ofPattern("d MMM yyyy")));
            until.addClassName("gms-person__sub");
            card.add(name, price, until);
        }
        var actions = new Div();
        actions.addClassName("gms-inline");
        var renew = new Button(sub == null ? "Choose a plan" : "Renew Membership via Pesapal", e -> openRenew(m, sub));
        renew.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL);
        actions.add(renew);
        boolean freezable = sub != null && sub.getPlan().getDurationDays() > 1
                && (status == SubscriptionStatus.ACTIVE || status == SubscriptionStatus.EXPIRING);
        if (freezable) {
            var freeze = new Button("Request Membership Freeze", e -> e.getSource().getUI().ifPresent(ui -> ui.navigate(FreezeMemberView.class)));
            freeze.addThemeVariants(ButtonVariant.LUMO_SMALL);
            actions.add(freeze);
        }
        actions.getStyle().set("margin-top", "0.75rem");
        card.add(actions);
        return card;
    }

    private Div bookingsCard(Member m) {
        var card = Ui.card("Upcoming Classes & Bookings");
        var now = LocalDateTime.now(NAIROBI);
        var when = DateTimeFormatter.ofPattern("EEE d MMM HH:mm");
        var upcoming = bookings.findByMemberAndStatus(m, Booking.Status.BOOKED).stream()
                .filter(b -> b.getSession().getStartTime().isAfter(now)
                        && b.getSession().getStatus() == TrainingSession.Status.SCHEDULED)
                .sorted(Comparator.comparing((Booking b) -> b.getSession().getStartTime())).limit(4).toList();
        for (var b : upcoming) {
            var s = b.getSession();
            var coach = staff.findByEmailIgnoreCase(s.getTrainerEmail()).map(StaffAccount::getDisplayName).orElse(s.getTrainerEmail());
            var row = new Div(new Span(s.getStartTime().format(when) + " — " + s.getTitle() + " with " + coach
                    + (s.getRoom() == null || s.getRoom().isBlank() ? "" : " (" + s.getRoom() + ")")), Ui.badge("Confirmed", "ok"));
            row.addClassName("gms-row");
            card.add(row);
        }
        if (upcoming.isEmpty()) card.add(new Div("No bookings yet."));
        var book = new Button("Book New Class / PT Session", e -> e.getSource().getUI().ifPresent(ui -> ui.navigate(ClassesView.class)));
        book.addThemeVariants(ButtonVariant.LUMO_SMALL);
        book.getStyle().set("margin-top", "0.5rem");
        card.add(book);
        return card;
    }

    private Div progressCard(Member m) {
        var card = Ui.card("Fitness & Progress Highlights");
        var all = progress.findByMemberOrderByRecordedAt(m);
        if (all.isEmpty()) {
            card.add(new Div("No assessments yet. Your trainer will record your first one."));
            return card;
        }
        var first = all.get(0).values();
        var last = all.get(all.size() - 1).values();
        var units = new String[] {" kg", "%", " cm", " kg", " kg", " kg"};
        var tiles = new Div();
        tiles.addClassName("gms-grid");
        for (int i = 0; i < last.length; i++) {
            if (last[i] == null) continue;
            var change = first[i] == null || all.size() == 1 ? null : String.format("%+.1f since first", last[i] - first[i]);
            tiles.add(Ui.kpi(OperationsView.METRICS[i].replaceAll(" \\(.*\\)", ""), last[i] + units[i], change));
        }
        card.add(tiles);
        var history = new Button("Full history", e -> openHistory(all));
        history.addThemeVariants(ButtonVariant.LUMO_SMALL);
        history.getStyle().set("margin-top", "0.5rem");
        card.add(history);
        return card;
    }

    private void openHistory(java.util.List<ProgressRecord> all) {
        var dialog = new Dialog();
        dialog.setHeaderTitle("My progress history");
        var date = DateTimeFormatter.ofPattern("d MMM yyyy").withZone(NAIROBI);
        for (var r : all.reversed()) {
            var parts = new java.util.ArrayList<String>();
            var values = r.values();
            for (int i = 0; i < values.length; i++) if (values[i] != null) parts.add(OperationsView.METRICS[i] + ": " + values[i]);
            var row = new Div(new Span(date.format(r.getRecordedAt())), new Span(String.join(" · ", parts)));
            row.addClassName("gms-row");
            dialog.add(row);
        }
        dialog.getFooter().add(new Button("Close", e -> dialog.close()));
        dialog.open();
    }

    private Div transactionsCard(Member m) {
        var card = Ui.card("Recent Transactions");
        var date = DateTimeFormatter.ofPattern("d MMM yyyy").withZone(NAIROBI);
        for (var p : paymentRecords.findTop5ByMemberAndStatusOrderByPaidAtDesc(m, Payment.Status.COMPLETED)) {
            var type = p.getBooking() != null ? "Class booking" : p.getPlan() != null ? p.getPlan().getName() : "Payment";
            var row = new Div(new Span(date.format(p.getPaidAt()) + " — " + type + " — KES " + String.format("%,d", p.getAmountKes())
                    + " via " + p.getChannel()), Ui.badge("Completed", "ok"));
            row.addClassName("gms-row");
            card.add(row);
        }
        if (card.getChildren().count() == 1) card.add(new Div("No payments yet."));
        return card;
    }

    private void openRenew(Member m, Subscription sub) {
        var dialog = new Dialog();
        dialog.setHeaderTitle(sub == null ? "Choose a plan" : "Renew your membership");
        var plan = new Select<MembershipPlan>();
        plan.setLabel("Plan");
        plan.setItems(plans.findByActiveTrueOrderByPriceKes());
        plan.setItemLabelGenerator(p -> p.getName() + " · KES " + p.getPriceKes());
        if (sub != null && sub.getPlan().isActive()) plan.setValue(sub.getPlan());
        var pay = new Button("Pay with M-Pesa / Card", e -> {
            if (plan.isEmpty()) { Notification.show("Choose a plan first."); return; }
            dialog.close();
            try {
                PaymentDialog.open(payments, payments.start(m.getId(), plan.getValue().getId()), plan.getValue().getPriceKes(), () -> show(m));
            } catch (PesapalException ex) {
                Notification.show(ex.getMessage());
            }
        });
        pay.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.add(plan);
        dialog.getFooter().add(new Button("Cancel", e -> dialog.close()), pay);
        dialog.open();
    }

    private static String qr(String token) {
        try (var out = new ByteArrayOutputStream()) {
            MatrixToImageWriter.writeToStream(new QRCodeWriter().encode(token, BarcodeFormat.QR_CODE, 320, 320), "PNG", out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (com.google.zxing.WriterException | java.io.IOException e) {
            throw new IllegalStateException("Could not draw the QR code", e);
        }
    }
}
