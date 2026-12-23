package io.madden.ui;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.Route;
import io.madden.checkin.CheckInService;
import io.madden.domain.*;
import io.madden.payment.*;
import io.madden.pos.PosService;
import io.madden.security.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

@Route("checkin")
@Allowed({Role.OWNER, Role.MANAGER, Role.FRONT_DESK})
public class CheckInView extends VerticalLayout {
    private static final ZoneId NAIROBI = ZoneId.of("Africa/Nairobi");
    private final CheckInService service;
    private final PaymentService payments;
    private final MembershipPlanRepository plans;
    private final CheckInLogRepository logs;
    private final CurrentRole current;
    private final Div results = new Div();
    private final Div stream = new Div();

    public CheckInView(CheckInService service, PaymentService payments, MembershipPlanRepository plans,
            CheckInLogRepository logs, ProductRepository products, PosService pos, CurrentRole current,
            CategoryRepository categories) {
        this.service = service; this.payments = payments; this.plans = plans; this.logs = logs; this.current = current;
        var search = new TextField();
        search.setPlaceholder("Scan a pass, or type a name or phone");
        search.setPrefixComponent(VaadinIcon.SEARCH.create());
        search.setWidthFull();
        search.setAutofocus(true);
        search.addKeyPressListener(Key.ENTER, e -> search(search.getValue().trim()));
        var register = new Button("Walk-in registration", VaadinIcon.PLUS.create(),
                e -> UI.getCurrent().navigate(MembersView.class));
        var scan = new Button("Scan", VaadinIcon.CAMERA.create(), e -> openScanner());
        var top = new Div(search, scan, register);
        top.getStyle().set("display", "flex").set("gap", "0.75rem").set("width", "100%");

        results.add(new Span("Ready. A USB scanner types the code and presses Enter for you."));
        stream.addClassName("gms-stream");
        var left = new Div(Ui.card("Check-in terminal", results));
        left.addClassName("gms-stack");
        var right = new Div(new PosPanel(products, categories, pos, payments, current));
        right.addClassName("gms-stack");
        var split = new Div(left, right);
        split.addClassName("gms-split");
        add(top, split, Ui.card("Recent check-ins", stream));
        refreshStream();
    }

    private void openScanner() {
        var dialog = new Dialog();
        dialog.setHeaderTitle("Scan a member pass");
        var scanner = new QrScanner(code -> { dialog.close(); search(code); }, () -> {
            dialog.close();
            Notification.show("The camera is not available. Allow camera access, and use https or localhost.");
        });
        dialog.add(scanner);
        dialog.getFooter().add(new Button("Close", e -> dialog.close()));
        dialog.addOpenedChangeListener(e -> { if (!e.isOpened()) scanner.stop(); });
        dialog.open();
    }

    private void search(String text) {
        results.removeAll();
        if (text.isEmpty()) return;
        var found = service.find(text);
        if (found.isEmpty()) results.add(new Span("No member found."));
        else if (found.size() == 1 && found.get(0).getQrToken().equals(text)) show(found.get(0).getId());
        for (var m : found) {
            if (found.size() == 1 && m.getQrToken().equals(text)) break;
            var row = new Div(new Span(m.getFullName() + " · " + m.getPhone()),
                    new Button("Check in", e -> show(m.getId())));
            row.addClassName("gms-line");
            results.add(row);
        }
    }

    private void show(Long memberId) { render(service.checkIn(memberId)); }

    private void render(CheckInService.Result r) {
        var memberId = r.memberId();
        var today = LocalDate.now(NAIROBI);
        var kind = !r.granted() ? "bad" : (r.status() == SubscriptionStatus.EXPIRING || r.status() == SubscriptionStatus.EXPIRED) ? "warn" : "ok";
        var title = !r.granted() ? "ACCESS BLOCKED · " + r.status()
                : r.status() == SubscriptionStatus.EXPIRED ? "ACCESS GRANTED · MANAGER OVERRIDE"
                : r.status() == SubscriptionStatus.EXPIRING ? "ACCESS GRANTED · EXPIRING SOON" : "ACCESS GRANTED";
        var box = new Div(new Div(title));
        box.getChildren().findFirst().ifPresent(c -> c.getElement().getClassList().add("gms-decision__title"));
        box.addClassNames("gms-decision", "gms-decision--" + kind);
        box.add(row("Member", r.memberName()), row("Membership", r.plan()));
        if (r.endDate() != null) {
            long days = ChronoUnit.DAYS.between(today, r.endDate());
            box.add(row("Expires", r.endDate() + (days >= 0 ? " (" + days + " days left)" : " (" + -days + " days overdue)")));
        }
        if (r.granted()) box.add(row("Streak", r.streak() + " days"));
        box.add(row("Previous visit", r.previousVisit() == null ? "First visit"
                : r.previousVisit().equals(today) ? "Today" : r.previousVisit().toString()));
        results.removeAll();
        results.add(box);
        if (r.status() == SubscriptionStatus.EXPIRING || r.status() == SubscriptionStatus.EXPIRED) {
            var actions = new Div();
            actions.getStyle().set("display", "flex").set("gap", "0.5rem").set("flex-wrap", "wrap");
            for (var plan : plans.findByActiveTrueOrderByPriceKes())
                actions.add(new Button(plan.getName() + " · KES " + plan.getPriceKes(), e -> pay(memberId, plan)));
            if (!r.granted() && r.status() == SubscriptionStatus.EXPIRED
                    && (current.get() == Role.OWNER || current.get() == Role.MANAGER))
                actions.add(new Button("Manager override", e -> override(memberId)));
            results.add(actions);
        }
        refreshStream();
    }

    private void override(Long memberId) {
        var dialog = new Dialog();
        dialog.setHeaderTitle("Manager override");
        var reason = new TextArea("Reason (kept permanently in the audit log)");
        reason.setWidthFull();
        dialog.add(new Span("This lets the member in for one visit. Their renewal is still due."), reason);
        var confirm = new Button("Grant one visit", e -> {
            try {
                var r = service.override(memberId, current.email(), current.get(), reason.getValue());
                dialog.close();
                render(r);
                refreshStream();
            } catch (IllegalStateException ex) {
                Notification.show(ex.getMessage());
            }
        });
        confirm.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.getFooter().add(new Button("Cancel", e -> dialog.close()), confirm);
        dialog.open();
    }

    private static Div row(String label, String value) {
        var l = new Span(label);
        l.addClassName("gms-decision__label");
        var row = new Div(l, new Span(value));
        row.addClassName("gms-decision__row");
        return row;
    }

    private void refreshStream() {
        stream.removeAll();
        var time = DateTimeFormatter.ofPattern("HH:mm").withZone(NAIROBI);
        for (var log : logs.findTop8ByOrderByCheckInTimeDesc()) {
            var item = new Div(new Span(time.format(log.getCheckInTime()) + " · " + log.getMember().getFullName()),
                    log.isGranted() ? Ui.badge("Granted", "ok") : Ui.badge("Blocked", "bad"));
            item.addClassName("gms-stream__item");
            stream.add(item);
        }
        if (stream.getChildren().findAny().isEmpty()) stream.add(new Span("No check-ins yet."));
    }

    private void pay(Long memberId, MembershipPlan plan) {
        try {
            PaymentDialog.open(payments, payments.start(memberId, plan.getId()), plan.getPriceKes(), () -> show(memberId));
        } catch (PesapalException e) {
            Notification.show(e.getMessage());
        }
    }
}
