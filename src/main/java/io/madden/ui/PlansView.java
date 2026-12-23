package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.Route;
import io.madden.domain.*;
import io.madden.security.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

@Route("plans")
@Allowed({Role.OWNER, Role.MANAGER})
public class PlansView extends VerticalLayout {
    private final MembershipPlanRepository plans;
    private final SubscriptionRepository subscriptions;
    private final Div body = new Div();

    public PlansView(MembershipPlanRepository plans, SubscriptionRepository subscriptions) {
        this.plans = plans; this.subscriptions = subscriptions;
        var add = new Button("Add Plan", VaadinIcon.PLUS.create(), e -> openForm(null));
        add.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        body.getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "1rem").set("width", "100%");
        add(Ui.pageHeader("Membership Plans", "Manage pricing tiers available for walk-in registration, renewals, and online Pesapal checkout.", add), body);
        refresh();
    }

    private void refresh() {
        body.removeAll();
        var all = plans.findAll().stream().sorted(Comparator.comparingInt(MembershipPlan::getPriceKes)).toList();
        // "Most popular" is the plan most members started in the last 90 days
        var since = LocalDate.now(ZoneId.of("Africa/Nairobi")).minusDays(90);
        Map<Long, Integer> starts = new HashMap<>();
        for (var s : subscriptions.findAll())
            if (!s.getStartDate().isBefore(since)) starts.merge(s.getPlan().getId(), 1, Integer::sum);
        var popular = all.stream().filter(p -> starts.getOrDefault(p.getId(), 0) > 0)
                .max(Comparator.comparingInt(p -> starts.get(p.getId()))).orElse(null);
        long onSale = all.stream().filter(MembershipPlan::isActive).count();
        body.add(Ui.grid(Ui.kpi("Total Plans", String.valueOf(all.size())),
                Ui.kpi("On Sale", String.valueOf(onSale), null, "ok"),
                Ui.kpi("Hidden", String.valueOf(all.size() - onSale)),
                Ui.kpi("Most Popular", popular == null ? "—" : popular.getName(), null, "gold")));

        var cards = new Div();
        cards.addClassName("gms-plan-grid");
        for (var p : all) cards.add(card(p, p == popular));
        body.add(cards);

        var grid = new Grid<MembershipPlan>();
        grid.addColumn(MembershipPlan::getName).setHeader("Plan");
        grid.addComponentColumn(p -> Ui.mono("KES " + String.format("%,d", p.getPriceKes()))).setHeader("Price (KES)");
        grid.addColumn(p -> days(p)).setHeader("Duration");
        grid.addColumn(p -> "KES " + perDay(p)).setHeader("Effective / day");
        grid.addComponentColumn(p -> p.isActive() ? Ui.badge("On sale", "ok") : Ui.badge("Hidden", "muted")).setHeader("Status");
        grid.addComponentColumn(p -> actions(p)).setHeader("Actions").setAutoWidth(true).setFlexGrow(0);
        grid.setItems(all);
        grid.setAllRowsVisible(true);
        var heading = new Div(new Span("All Packages"), new Span("Changes reflect immediately at the front desk and member portal"));
        heading.addClassName("gms-toolbar");
        body.add(Ui.card(null, heading, grid));
    }

    private static String days(MembershipPlan p) { return p.getDurationDays() + (p.getDurationDays() == 1 ? " day" : " days"); }

    private static long perDay(MembershipPlan p) { return Math.round((double) p.getPriceKes() / p.getDurationDays()); }

    private Div card(MembershipPlan p, boolean popular) {
        var top = new Div(new Span(p.getName()), p.isActive() ? Ui.badge("On sale", "ok") : Ui.badge("Hidden", "muted"));
        top.addClassName("gms-plan__top");
        var price = new Div("KES " + String.format("%,d", p.getPriceKes()));
        price.addClassName("gms-price");
        var note = new Div(days(p) + " validity · ~KES " + perDay(p) + "/day");
        note.addClassName("gms-person__sub");
        var card = new Div(top, price, note, actions(p));
        card.addClassName("gms-plan");
        if (popular) {
            card.addClassName("gms-plan--popular");
            var tag = new Span("POPULAR");
            tag.addClassName("gms-plan__tag");
            card.add(tag);
        }
        return card;
    }

    private Div actions(MembershipPlan p) {
        var edit = new Button("Edit", e -> openForm(p));
        var toggle = new Button(p.isActive() ? "Hide" : "Show", e -> {
            p.setActive(!p.isActive());
            plans.save(p);
            refresh();
        });
        edit.addThemeVariants(ButtonVariant.LUMO_SMALL);
        toggle.addThemeVariants(ButtonVariant.LUMO_SMALL);
        var row = new Div(edit, toggle);
        row.addClassName("gms-actions");
        return row;
    }

    private void openForm(MembershipPlan p) {
        var dialog = new Dialog();
        dialog.setHeaderTitle(p == null ? "Add plan" : "Edit · " + p.getName());
        var name = new TextField("Plan name");
        var price = new IntegerField("Price (KES)");
        var days = new IntegerField("Length (days)");
        if (p != null) {
            name.setValue(p.getName());
            price.setValue(p.getPriceKes());
            days.setValue(p.getDurationDays());
        }
        var save = new Button("Save", e -> {
            if (name.getValue().isBlank() || price.isEmpty() || days.isEmpty() || price.getValue() < 1 || days.getValue() < 1) {
                Notification.show("Enter a name, a price and a length in days.");
                return;
            }
            var plan = p != null ? p : new MembershipPlan(name.getValue().trim(), price.getValue(), days.getValue());
            plan.setName(name.getValue().trim());
            plan.setPriceKes(price.getValue());
            plan.setDurationDays(days.getValue());
            plans.save(plan);
            dialog.close();
            Notification.show("Plan saved. Past payments keep the price they were paid at.");
            refresh();
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.add(name, price, days);
        dialog.getFooter().add(new Button("Cancel", e -> dialog.close()), save);
        dialog.open();
    }
}
