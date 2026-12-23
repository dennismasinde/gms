package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.Route;
import io.madden.domain.*;
import io.madden.freeze.*;
import io.madden.security.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Route("freezes")
@Allowed({Role.OWNER, Role.MANAGER, Role.FRONT_DESK})
public class FreezesView extends VerticalLayout {
    private static final ZoneId NAIROBI = ZoneId.of("Africa/Nairobi");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy");
    private final FreezeService service;
    private final FreezeRequestRepository requests;
    private final SubscriptionRepository subscriptions;
    private final MemberRepository members;
    private final CurrentRole current;
    private final Div body = new Div();
    private final Pills pills = new Pills(List.of("All", "In Progress", "Scheduled"), 0, i -> refresh());

    public FreezesView(FreezeService service, FreezeRequestRepository requests, SubscriptionRepository subscriptions,
            MemberRepository members, CurrentRole current) {
        this.service = service; this.requests = requests; this.subscriptions = subscriptions;
        this.members = members; this.current = current;
        var request = new Button("Request Freeze", VaadinIcon.PLUS.create(), e -> openRequest());
        request.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        body.getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "1rem").set("width", "100%");
        add(Ui.pageHeader("Membership Freezes",
                "Pause memberships for travel or injury (7–30 days). Expiry dates extend automatically upon return.", request), body);
        refresh();
    }

    private boolean isManager() { return current.get() == Role.OWNER || current.get() == Role.MANAGER; }

    private void act(Runnable action) {
        try { action.run(); refresh(); }
        catch (IllegalStateException ex) { Notification.show(ex.getMessage()); }
    }

    private void refresh() {
        body.removeAll();
        var today = LocalDate.now(NAIROBI);
        var pending = requests.findByStatusOrderByRequestedAt(FreezeRequest.Status.PENDING);
        var live = subscriptions.findByFrozenUntilGreaterThanEqual(today).stream().filter(s -> s.getFrozenFrom() != null).toList();
        long frozen = live.stream().filter(s -> !s.getFrozenFrom().isAfter(today)).count();
        int paused = requests.findAll().stream().filter(r -> r.getStatus() == FreezeRequest.Status.APPROVED).mapToInt(FreezeRequest::getDays).sum();
        body.add(Ui.grid(Ui.kpi("Waiting for Approval", String.valueOf(pending.size()), null, "warn"),
                Ui.kpi("Currently Frozen", String.valueOf(frozen), null, "gold"),
                Ui.kpi("Scheduled Upcoming", String.valueOf(live.size() - frozen), null, "info"),
                Ui.kpi("Total Days Paused", String.valueOf(paused))));

        var waiting = Ui.card("Waiting for Approval · " + pending.size());
        for (var r : pending) waiting.add(pendingRow(r));
        if (pending.isEmpty()) waiting.add(new Span("No requests waiting."));
        body.add(waiting);

        var grid = new Grid<Subscription>();
        grid.addComponentColumn(s -> Ui.person(s.getMember().getFullName(), s.getPlan().getName())).setHeader("Member").setFlexGrow(2);
        grid.addComponentColumn(s -> {
            var w = new Span(s.getFrozenFrom().format(DAY) + " → " + s.getFrozenUntil().format(DAY));
            w.addClassName("gms-person__name");
            return w;
        }).setHeader("Freeze window");
        grid.addColumn(s -> (ChronoUnit.DAYS.between(s.getFrozenFrom(), s.getFrozenUntil()) + 1) + " days").setHeader("Duration");
        grid.addColumn(s -> requests.findFirstByMemberAndStatusAndStartDateOrderByRequestedAtDesc(s.getMember(),
                FreezeRequest.Status.APPROVED, s.getFrozenFrom()).map(FreezeRequest::getReason).orElse("—")).setHeader("Reason");
        grid.addComponentColumn(s -> s.getFrozenFrom().isAfter(today) ? Ui.badge("Scheduled", "info") : Ui.badge("In Progress", "warn")).setHeader("Status");
        grid.addComponentColumn(s -> {
            var actions = new Div();
            actions.addClassName("gms-actions");
            if (isManager()) {
                var end = new Button(s.getFrozenFrom().isAfter(today) ? "Cancel" : "Unfreeze Early",
                        e -> act(() -> service.end(s.getId(), current.get())));
                end.addThemeVariants(ButtonVariant.LUMO_SMALL);
                actions.add(end);
            }
            return actions;
        }).setHeader("Actions").setAutoWidth(true).setFlexGrow(0);
        int tab = pills.selected();
        grid.setItems(live.stream().filter(s -> tab == 0 || (tab == 1) == !s.getFrozenFrom().isAfter(today)).toList());
        grid.setAllRowsVisible(true);
        var head = new Div(new Span("Freezes in Progress or Scheduled"), pills);
        head.addClassName("gms-toolbar");
        body.add(Ui.card(null, head, grid));
    }

    private Div pendingRow(FreezeRequest r) {
        var plan = subscriptions.findFirstByMemberOrderByEndDateDesc(r.getMember()).map(s -> s.getPlan().getName()).orElse("No plan");
        var planChip = new Span(plan);
        planChip.addClassName("gms-chip");
        var top = new Div(Ui.person(r.getMember().getFullName(), null), planChip, Ui.badge(r.getDays() + " days", "warn"));
        top.addClassName("gms-inline");
        var dates = new Div(r.getStartDate().format(DAY) + " → " + r.getStartDate().plusDays(r.getDays() - 1L).format(DAY));
        var reason = new Div("Reason: “" + r.getReason() + "”");
        reason.addClassName("gms-person__sub");
        var info = new Div(top, dates, reason);
        var row = new Div(info);
        row.addClassName("gms-row");
        if (isManager()) {
            var note = new TextField();
            note.setPlaceholder("Decision note (optional)");
            var approve = new Button("Approve", e -> act(() -> service.approve(r.getId(), current.email(), current.get(), note.getValue())));
            approve.addThemeVariants(ButtonVariant.LUMO_SUCCESS);
            var decline = new Button("Decline", e -> act(() -> service.reject(r.getId(), current.email(), current.get(), note.getValue())));
            decline.addThemeVariants(ButtonVariant.LUMO_ERROR);
            var decide = new Div(note, approve, decline);
            decide.addClassName("gms-inline");
            row.add(decide);
        }
        return row;
    }

    private void openRequest() {
        var dialog = new Dialog();
        dialog.setHeaderTitle("Request a freeze");
        var member = new Select<Member>();
        member.setLabel("Member");
        member.setItems(members.findAll());
        member.setItemLabelGenerator(Member::getFullName);
        var start = new DatePicker("Starts");
        start.setValue(LocalDate.now(NAIROBI));
        var days = new IntegerField("Days (7–30)");
        days.setValue(14);
        var reason = new TextField("Reason (travel, injury…)");
        var send = new Button("Submit request", e -> {
            if (member.getValue() == null || days.isEmpty()) {
                Notification.show("Choose a member and the number of days.");
                return;
            }
            try {
                service.request(member.getValue(), start.getValue(), days.getValue(), reason.getValue(), current.email());
                dialog.close();
                refresh();
            } catch (IllegalStateException ex) {
                Notification.show(ex.getMessage());
            }
        });
        send.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.add(member, start, days, reason);
        dialog.getFooter().add(new Button("Cancel", e -> dialog.close()), send);
        dialog.open();
    }
}
