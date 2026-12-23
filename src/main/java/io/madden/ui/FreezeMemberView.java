package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.Route;
import io.madden.domain.*;
import io.madden.freeze.*;
import io.madden.security.*;
import java.time.LocalDate;
import java.time.ZoneId;

@Route("freeze")
@Allowed({Role.MEMBER})
public class FreezeMemberView extends VerticalLayout {
    private final FreezeService service;
    private final FreezeRequestRepository requests;
    private final CurrentRole current;
    private final Member member;
    private final Div history = new Div();

    public FreezeMemberView(MemberRepository members, FreezeService service, FreezeRequestRepository requests, CurrentRole current) {
        this.service = service; this.requests = requests; this.current = current;
        member = members.findByEmailIgnoreCase(current.email()).orElse(null);
        var header = Ui.pageHeader("Pause Membership", "Pause once per membership for 7 to 30 days. A manager approves it, and your end date moves out by the days you pause.");
        if (member == null) {
            add(header, new Span("No membership is linked to this email. Ask at the front desk."));
            return;
        }
        var today = LocalDate.now(ZoneId.of("Africa/Nairobi"));
        var start = new DatePicker("Start date");
        start.setValue(today);
        start.setMin(today);
        start.setMax(today.plusDays(30));
        start.setWidthFull();
        var days = new Select<Integer>();
        days.setLabel("Length");
        days.setItems(7, 14, 21, 30);
        days.setItemLabelGenerator(d -> d + " days");
        days.setValue(14);
        days.setWidthFull();
        var reason = new TextField("Reason (travel, injury…)");
        reason.setWidthFull();
        var send = new Button("Send request", e -> {
            try {
                service.request(member, start.getValue(), days.getValue(), reason.getValue(), current.email());
                reason.clear();
                Notification.show("Request sent");
                refresh();
            } catch (IllegalStateException ex) {
                Notification.show(ex.getMessage());
            }
        });
        send.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        send.setWidthFull();
        add(header, Ui.card("Request a pause", start, days, reason, send), Ui.card("My requests", history));
        refresh();
    }

    private void refresh() {
        history.removeAll();
        for (var r : requests.findByMemberOrderByRequestedAtDesc(member)) {
            var kind = r.getStatus() == FreezeRequest.Status.APPROVED ? "ok" : r.getStatus() == FreezeRequest.Status.REJECTED ? "bad" : "warn";
            var note = r.getDecisionNote() == null || r.getDecisionNote().isBlank() ? "" : " · " + r.getDecisionNote();
            var row = new Div(new Span(r.getDays() + " days from " + r.getStartDate() + note), Ui.badge(r.getStatus().name(), kind));
            row.addClassName("gms-row");
            history.add(row);
        }
        if (history.getChildren().findAny().isEmpty()) history.add(new Span("No requests yet."));
    }
}
