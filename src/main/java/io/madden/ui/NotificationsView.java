package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.Route;
import io.madden.domain.*;
import io.madden.payment.*;
import io.madden.reminders.ReminderService;
import io.madden.security.*;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Route("notifications")
@Allowed({Role.MEMBER})
public class NotificationsView extends VerticalLayout {
    public NotificationsView(MemberRepository members, ReminderService reminders, PaymentService payments, CurrentRole current) {
        var header = Ui.pageHeader("Notifications", "Reminders about your membership.");
        var member = members.findByEmailIgnoreCase(current.email()).orElse(null);
        if (member == null) {
            add(header, new Span("No membership is linked to this email. Ask at the front desk."));
            return;
        }
        var time = DateTimeFormatter.ofPattern("d MMM HH:mm").withZone(ZoneId.of("Africa/Nairobi"));
        var card = Ui.card(null);
        var all = reminders.forMember(member);
        if (all.isEmpty()) card.add(new Span("No notifications."));
        for (int i = 0; i < all.size(); i++) {
            var r = all.get(i);
            var tile = new Div(VaadinIcon.CLOCK.create());
            tile.addClassNames("gms-tile", "gms-tile--warn");
            var message = new Div(new Div(r.getMessage()), new Div(time.format(r.getCreatedAt())));
            message.getChildren().reduce((a, b) -> b).ifPresent(c -> c.getElement().getClassList().add("gms-person__sub"));
            var left = new Div(tile, message);
            left.addClassName("gms-inline");
            var row = new Div(left);
            row.addClassName("gms-row");
            var actions = new Div();
            actions.addClassName("gms-inline");
            if (!r.isRead()) actions.add(Ui.badge("NEW", "warn"));
            // Only the latest reminder offers renewal, so an old one cannot buy the wrong plan
            if (i == 0 && r.getPlan() != null && r.getPlan().isActive()) {
                var plan = r.getPlan();
                var renew = new Button("Renew · KES " + String.format("%,d", plan.getPriceKes()), e -> {
                    try {
                        PaymentDialog.open(payments, payments.start(member.getId(), plan.getId()), plan.getPriceKes(),
                                () -> Notification.show("Membership renewed"));
                    } catch (PesapalException ex) {
                        Notification.show(ex.getMessage());
                    }
                });
                renew.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL);
                actions.add(renew);
            }
            row.add(actions);
            card.add(row);
        }
        add(header, card);
        // The list is built first, so what was new on this visit still shows as NEW
        reminders.markAllRead(member);
    }
}
