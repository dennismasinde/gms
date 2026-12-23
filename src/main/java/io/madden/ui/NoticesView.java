package io.madden.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.Route;
import io.madden.domain.*;
import io.madden.freeze.*;
import io.madden.notices.NoticeService;
import io.madden.security.*;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Messages sent to you, plus live alerts for stock, equipment, freezes and expiring memberships. */
@Route("notices")
@Allowed({Role.OWNER, Role.MANAGER, Role.TRAINER, Role.FRONT_DESK})
public class NoticesView extends VerticalLayout {
    private record Alert(String category, String kind, VaadinIcon icon, String title, String text, String when, boolean unread,
            String action, java.util.function.Consumer<com.vaadin.flow.component.UI> go, Long noticeId) {}

    private static final List<String> FILTERS = List.of("All", "Unread", "Low Stock", "Equipment", "Freezes", "Billing", "Bookings");
    private final NoticeService notices;
    private final CurrentRole current;
    private final List<Alert> alerts = new ArrayList<>();
    private final Div kpis = new Div();
    private final Div list = new Div();
    private final Span shown = new Span();
    private final Pills pills = new Pills(FILTERS, 0, i -> render());

    public NoticesView(NoticeService notices, CurrentRole current, ProductRepository products, EquipmentRepository equipment,
            FreezeRequestRepository freezes, MemberRepository members, SubscriptionRepository subscriptions) {
        this.notices = notices; this.current = current;
        var markAll = new Button("Mark all read", e -> { notices.markAllRead(current.email()); load(products, equipment, freezes, members, subscriptions); });
        add(Ui.pageHeader("Alerts & Notices", "Real-time alerts for low stock, equipment faults, freeze requests, and expiring memberships.", markAll), kpis);
        kpis.getStyle().set("width", "100%");
        var bar = new Div(pills, shown);
        bar.addClassName("gms-toolbar");
        add(Ui.card(null, bar, list));
        load(products, equipment, freezes, members, subscriptions);
        this.loader = () -> load(products, equipment, freezes, members, subscriptions);
    }

    private Runnable loader;

    private void load(ProductRepository products, EquipmentRepository equipment, FreezeRequestRepository freezes,
            MemberRepository members, SubscriptionRepository subscriptions) {
        alerts.clear();
        var role = current.get();
        if (role == Role.OWNER || role == Role.MANAGER) {
            for (var m : equipment.findAll()) if (!m.getStatus().equals("OPERATIONAL"))
                alerts.add(new Alert("Equipment", "bad", VaadinIcon.TOOLS, m.getName() + " flagged " + m.getStatus().replace('_', ' ').toLowerCase(),
                        m.getFaultNotes() == null ? "Check the machine." : m.getFaultNotes(), "Now", false, "Open Equipment",
                        ui -> ui.navigate(EquipmentView.class), null));
            for (var p : products.findAll()) if (p.isActive() && p.isLowStock())
                alerts.add(new Alert("Low Stock", "warn", VaadinIcon.PACKAGE, "Low Stock: " + p.getName() + " (" + p.getStockQty() + " left)",
                        "Stock is at or below the alert level of " + p.getLowStockThreshold() + " units.", "Now", false, "Restock Item",
                        ui -> ui.navigate(InventoryView.class, QueryParameters.simple(Map.of("restock", String.valueOf(p.getId())))), null));
            for (var r : freezes.findByStatusOrderByRequestedAt(FreezeRequest.Status.PENDING))
                alerts.add(new Alert("Freezes", "info", VaadinIcon.PAUSE, "New Freeze Request: " + r.getMember().getFullName(),
                        "Requested " + r.getDays() + " days from " + r.getStartDate() + " · " + r.getReason(), ago(r.getRequestedAt()), false,
                        "Review Request", ui -> ui.navigate(FreezesView.class), null));
            var today = LocalDate.now(ZoneId.of("Africa/Nairobi"));
            long expiring = members.findAll().stream().filter(m -> subscriptions.findFirstByMemberOrderByEndDateDesc(m)
                    .map(s -> s.statusOn(today) == SubscriptionStatus.EXPIRING).orElse(false)).count();
            if (expiring > 0)
                alerts.add(new Alert("Billing", "warn", VaadinIcon.WALLET, expiring + " membership" + (expiring == 1 ? "" : "s") + " expiring soon",
                        "Plans that end within 3 days.", "Now", false, "View Members", ui -> ui.navigate(MembersView.class), null));
        }
        for (var n : notices.recent(current.email()))
            alerts.add(new Alert("Bookings", "ok", VaadinIcon.CALENDAR, n.getMessage(), "", ago(n.getCreatedAt()), !n.isRead(), null, null, n.getId()));
        long stock = alerts.stream().filter(a -> a.category().equals("Low Stock")).count();
        long faults = alerts.stream().filter(a -> a.category().equals("Equipment")).count();
        long people = alerts.stream().filter(a -> a.category().equals("Freezes") || a.category().equals("Billing")).count();
        kpis.removeAll();
        kpis.add(Ui.grid(Ui.kpi("Unread Alerts", String.valueOf(alerts.stream().filter(Alert::unread).count()), null, "gold"),
                Ui.kpi("Inventory & Stock", String.valueOf(stock), null, "warn"),
                Ui.kpi("Equipment Faults", String.valueOf(faults), null, "bad"),
                Ui.kpi("Members & Freezes", String.valueOf(people), null, "info")));
        render();
    }

    private static String ago(Instant t) {
        var d = Duration.between(t, Instant.now());
        return d.toMinutes() < 1 ? "Just now" : d.toMinutes() < 60 ? d.toMinutes() + " mins ago"
                : d.toHours() < 24 ? d.toHours() + " hours ago" : d.toDays() + " days ago";
    }

    private void render() {
        list.removeAll();
        int f = pills.selected();
        var shownAlerts = alerts.stream().filter(a -> f == 0 || (f == 1 && a.unread())
                || (f > 1 && a.category().equals(FILTERS.get(f)))).toList();
        for (var a : shownAlerts) list.add(row(a));
        if (shownAlerts.isEmpty()) {
            var none = new Div("You are all caught up. New alerts will appear here.");
            none.addClassName("gms-empty");
            list.add(none);
        }
        shown.setText("Showing " + shownAlerts.size() + (shownAlerts.size() == 1 ? " alert" : " alerts"));
    }

    private Div row(Alert a) {
        var icon = a.icon().create();
        var tile = new Div(icon);
        tile.addClassNames("gms-tile", "gms-tile--" + (a.kind().equals("ok") ? "info" : a.kind()));
        var head = new Div(a.unread() ? Ui.badge("NEW", "warn") : new Span(), new Span(a.title()), Ui.badge(a.category(), a.kind()));
        head.addClassNames("gms-inline", "gms-person__name");
        var text = new Div(head);
        if (!a.text().isEmpty()) { var t = new Div(a.text()); text.add(t); }
        var when = new Div(a.when());
        when.addClassName("gms-person__sub");
        text.add(when);
        var left = new Div(tile, text);
        left.addClassName("gms-inline");
        var row = new Div(left);
        row.addClassName("gms-row");
        var actions = new Div();
        actions.addClassName("gms-inline");
        if (a.go() != null) {
            var open = new Button(a.action(), e -> e.getSource().getUI().ifPresent(a.go()));
            open.addThemeVariants(ButtonVariant.LUMO_SMALL);
            actions.add(open);
        }
        if (a.noticeId() != null && a.unread()) {
            var read = new Button("Mark read", e -> { notices.markRead(a.noticeId(), current.email()); reload(); });
            read.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY);
            actions.add(read);
        }
        row.add(actions);
        return row;
    }

    private void reload() { if (loader != null) loader.run(); }
}
