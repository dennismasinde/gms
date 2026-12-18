package io.madden.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.Route;
import io.madden.domain.*;
import io.madden.payment.*;
import io.madden.pos.PosSaleRepository;
import io.madden.retention.RetentionService;
import io.madden.security.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.*;
import java.util.stream.Collectors;

@Route("dashboard")
@Allowed({Role.OWNER, Role.MANAGER})
public class DashboardView extends VerticalLayout {
    private static final ZoneId NAIROBI = ZoneId.of("Africa/Nairobi");

    public DashboardView(MemberRepository members, SubscriptionRepository subscriptions,
            CheckInLogRepository checkIns, ProductRepository products, EquipmentRepository equipment,
            PaymentRepository payments, PosSaleRepository sales, RetentionService retention, CurrentRole current) {
        var today = LocalDate.now(NAIROBI);
        var midnight = today.atStartOfDay(NAIROBI).toInstant();

        // Money today: Pesapal payments (memberships and shop) plus cash from the till
        var channels = new TreeMap<String, Integer>();
        for (var p : payments.findByPaidAtAfter(midnight)) channels.merge(channel(p.getChannel()), p.getAmountKes(), Integer::sum);
        int retail = 0;
        // Revenue per month for the last six months
        var months = new TreeMap<YearMonth, Long>();
        for (int i = 5; i >= 0; i--) months.put(YearMonth.now(NAIROBI).minusMonths(i), 0L);
        var since = months.firstKey().atDay(1).atStartOfDay(NAIROBI).toInstant();
        for (var p : payments.findByPaidAtAfter(since))
            months.computeIfPresent(YearMonth.from(p.getPaidAt().atZone(NAIROBI)), (k, v) -> v + p.getAmountKes());
        for (var s : sales.findAll()) {
            if (!s.isPaid()) continue;
            if (!s.getCreatedAt().isBefore(midnight)) {
                retail += s.getTotalKes();
                if (s.getMethod().equals("CASH")) channels.merge("Cash", s.getTotalKes(), Integer::sum);
            }
            if (s.getMethod().equals("CASH") && !s.getCreatedAt().isBefore(since))
                months.computeIfPresent(YearMonth.from(s.getCreatedAt().atZone(NAIROBI)), (k, v) -> v + s.getTotalKes());
        }
        int collected = channels.values().stream().mapToInt(Integer::intValue).sum();
        var split = collected == 0 ? "Nothing collected yet" : channels.entrySet().stream()
                .map(e -> e.getKey() + " " + Math.round(e.getValue() * 100.0 / collected) + "%")
                .collect(Collectors.joining(" · "));

        var counts = new EnumMap<SubscriptionStatus, Integer>(SubscriptionStatus.class);
        double mrr = 0;
        for (var m : members.findAll()) {
            var sub = subscriptions.findFirstByMemberOrderByEndDateDesc(m).orElse(null);
            var status = sub == null ? SubscriptionStatus.EXPIRED : sub.statusOn(today);
            counts.merge(status, 1, Integer::sum);
            boolean paidUp = status == SubscriptionStatus.ACTIVE || status == SubscriptionStatus.EXPIRING;
            // Day passes are not recurring
            if (paidUp && sub.getPlan().getDurationDays() > 1)
                mrr += sub.getPlan().getPriceKes() * 30.0 / sub.getPlan().getDurationDays();
        }
        int active = counts.getOrDefault(SubscriptionStatus.ACTIVE, 0), expiring = counts.getOrDefault(SubscriptionStatus.EXPIRING, 0),
                expired = counts.getOrDefault(SubscriptionStatus.EXPIRED, 0), frozen = counts.getOrDefault(SubscriptionStatus.FROZEN, 0);

        var kpis = Ui.grid(
                Ui.kpi("Monthly recurring revenue", kes(Math.round(mrr)), "Paid-up plans, not day passes"),
                Ui.kpi("Collected today", kes(collected), split),
                Ui.kpi("Shop sales today", kes(retail), "Supplements, drinks and merch"),
                Ui.kpi("Active members", String.valueOf(active), checkIns.countByGrantedTrueAndCheckInTimeAfter(midnight) + " check-ins today"),
                Ui.kpi("Expiring members", String.valueOf(expiring), "Within 3 days"),
                Ui.kpi("Expired members", String.valueOf(expired), "Overdue"));

        var labels = months.keySet().stream().map(m -> m.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH)).toList();
        var revenue = Ui.card("Revenue, last six months", Charts.bars(labels, new ArrayList<>(months.values())));
        var donut = Ui.card("Membership status", Charts.donut(List.of("Active", "Expiring", "Expired", "Frozen"),
                List.of(active, expiring, expired, frozen), List.of("#34c77b", "#e3a53b", "#ec5d57", "#8d95a1")));
        var top = new Div(revenue, donut);
        top.addClassNames("gms-cols", "gms-cols--wide");

        var alerts = new Div();
        for (var p : products.findAll()) if (p.isActive() && p.isLowStock())
            alerts.add(alert("LOW STOCK", "bad", p.getName() + " · " + p.getStockQty() + " left", "Restock", InventoryView.class));
        for (var m : equipment.findAll()) if (!m.getStatus().equals("OPERATIONAL"))
            alerts.add(alert(m.getStatus().replace('_', ' '), m.getStatus().equals("OUT_OF_ORDER") ? "bad" : "warn",
                    m.getName() + (m.getFaultNotes() == null ? "" : " · " + m.getFaultNotes()), "View", EquipmentView.class));
        long review = payments.countByStatus(Payment.Status.REVIEW);
        if (review > 0) alerts.add(alert("CHECK PAYMENT", "warn", review + " payment(s) paid the wrong amount", null, null));
        if (expiring > 0) alerts.add(alert("EXPIRING", "warn", expiring + " member(s) expire within 3 days", "Members", MembersView.class));
        if (alerts.getChildren().findAny().isEmpty()) alerts.add(new Span("All clear."));
        var middle = new Div(Ui.card(null, new RetentionPanel(retention, current.email())), Ui.card("Operational alerts", alerts));
        middle.addClassNames("gms-cols", "gms-cols--even");

        var recent = new Grid<Payment>();
        var time = DateTimeFormatter.ofPattern("d MMM HH:mm").withZone(NAIROBI);
        recent.addColumn(p -> p.getMember() != null ? p.getMember().getFullName() : "Walk-in customer").setHeader("Name");
        recent.addColumn(p -> p.getSale() != null ? "Shop sale" : p.getPlan().getName()).setHeader("Type");
        recent.addColumn(p -> kes(p.getAmountKes())).setHeader("Amount");
        recent.addColumn(p -> channel(p.getChannel())).setHeader("Paid with");
        recent.addColumn(p -> time.format(p.getPaidAt())).setHeader("When");
        recent.setItems(payments.findTop8ByStatusOrderByPaidAtDesc(Payment.Status.COMPLETED));
        recent.setAllRowsVisible(true);

        add(kpis, top, middle, Ui.card("Recent payments", recent));
    }

    private static String channel(String raw) {
        var s = raw == null ? "" : raw.toLowerCase(Locale.ROOT);
        if (s.contains("mpesa") || s.contains("m-pesa")) return "M-Pesa";
        if (s.contains("cash")) return "Cash";
        if (s.contains("visa") || s.contains("master") || s.contains("card")) return "Card";
        return s.contains("simulated") ? "Simulated" : "Other";
    }

    private static String kes(long amount) { return String.format("KES %,d", amount); }

    private static Div alert(String badge, String kind, String text, String action, Class<? extends Component> target) {
        var row = new Div(Ui.badge(badge, kind), new Span(text));
        row.addClassName("gms-alert");
        row.getChildren().skip(1).findFirst().ifPresent(c -> c.getElement().getStyle().set("flex", "1"));
        if (action != null) row.add(new Button(action, e -> e.getSource().getUI().ifPresent(ui -> ui.navigate(target))));
        return row;
    }
}
