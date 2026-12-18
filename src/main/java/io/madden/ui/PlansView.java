package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.Route;
import io.madden.domain.*;
import io.madden.security.*;

@Route("plans")
@Allowed({Role.OWNER, Role.MANAGER})
public class PlansView extends VerticalLayout {
    private final MembershipPlanRepository plans;
    private final Grid<MembershipPlan> grid = new Grid<>();
    private final TextField name = new TextField("Plan name");
    private final IntegerField price = new IntegerField("Price (KES)");
    private final IntegerField days = new IntegerField("Length (days)");
    private MembershipPlan editing;

    public PlansView(MembershipPlanRepository plans) {
        this.plans = plans;
        grid.addColumn(MembershipPlan::getName).setHeader("Plan");
        grid.addColumn(MembershipPlan::getPriceKes).setHeader("KES");
        grid.addColumn(MembershipPlan::getDurationDays).setHeader("Days");
        grid.addColumn(p -> p.isActive() ? "On sale" : "Hidden").setHeader("Status");
        grid.asSingleSelect().addValueChangeListener(e -> load(e.getValue()));
        var toggle = new Button("Hide or show selected plan", e -> {
            if (editing == null) return;
            editing.setActive(!editing.isActive());
            plans.save(editing);
            load(null);
        });
        add(grid, new HorizontalLayout(name, price, days),
                new HorizontalLayout(new Button("Save", e -> save()), new Button("New", e -> load(null)), toggle));
        load(null);
    }

    private void load(MembershipPlan plan) {
        editing = plan;
        name.setValue(plan == null ? "" : plan.getName());
        price.setValue(plan == null ? null : plan.getPriceKes());
        days.setValue(plan == null ? null : plan.getDurationDays());
        grid.setItems(plans.findAll());
    }

    private void save() {
        if (name.isEmpty() || price.isEmpty() || days.isEmpty() || price.getValue() < 1 || days.getValue() < 1) {
            Notification.show("Enter a name, a price and a length in days.");
            return;
        }
        var plan = editing != null ? editing
                : new MembershipPlan(name.getValue().trim(), price.getValue(), days.getValue());
        plan.setName(name.getValue().trim());
        plan.setPriceKes(price.getValue());
        plan.setDurationDays(days.getValue());
        plans.save(plan);
        Notification.show("Plan saved. Past payments keep the price they were paid at.");
        load(null);
    }
}
