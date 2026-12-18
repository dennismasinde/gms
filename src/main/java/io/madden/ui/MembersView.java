package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.Route;
import io.madden.domain.*;
import io.madden.payment.*;
import io.madden.security.*;

@Route("members")
@Allowed({Role.OWNER, Role.MANAGER, Role.FRONT_DESK})
public class MembersView extends VerticalLayout {
    private final MemberRepository members;
    private final SubscriptionRepository subscriptions;
    private final MembershipPlanRepository plans;
    private final PaymentService payments;
    private final Grid<Member> grid = new Grid<>();
    private final TextField filter = new TextField("Search name or phone");
    private final TextField name = new TextField("Full name");
    private final TextField phone = new TextField("Phone");
    private final EmailField email = new EmailField("Email (links their Google sign-in)");
    private final TextField emergency = new TextField("Emergency contact");
    private final TextField goal = new TextField("Fitness goal");
    private final Select<MembershipPlan> plan = new Select<>();
    private Member editing;

    public MembersView(MemberRepository members, SubscriptionRepository subscriptions,
            MembershipPlanRepository plans, PaymentService payments) {
        this.members = members; this.subscriptions = subscriptions; this.plans = plans; this.payments = payments;
        var today = java.time.LocalDate.now(java.time.ZoneId.of("Africa/Nairobi"));
        grid.addColumn(Member::getFullName).setHeader("Name");
        grid.addColumn(Member::getPhone).setHeader("Phone");
        grid.addColumn(m -> subscriptions.findFirstByMemberOrderByEndDateDesc(m)
                .map(s -> s.getPlan().getName() + " until " + s.getEndDate()).orElse("No membership")).setHeader("Plan");
        grid.addColumn(m -> subscriptions.findFirstByMemberOrderByEndDateDesc(m)
                .map(s -> s.statusOn(today).name()).orElse("NONE")).setHeader("Status");
        grid.asSingleSelect().addValueChangeListener(e -> load(e.getValue()));
        filter.setValueChangeMode(ValueChangeMode.LAZY);
        filter.addValueChangeListener(e -> reload());
        plan.setLabel("Plan to pay for now (optional)");
        plan.setItemLabelGenerator(p -> p.getName() + " · KES " + p.getPriceKes());
        var form = new FlexLayout(name, phone, email, emergency, goal, plan);
        form.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        form.getStyle().set("gap", "0.5rem");
        add(filter, grid, form, new HorizontalLayout(
                new Button("Save member", e -> save()), new Button("New member", e -> load(null))));
        load(null);
    }

    private void reload() {
        var text = filter.getValue().trim().toLowerCase();
        grid.setItems(members.findAll().stream()
                .filter(m -> m.getFullName().toLowerCase().contains(text) || m.getPhone().contains(text)).toList());
    }

    private void load(Member m) {
        editing = m;
        name.setValue(m == null ? "" : m.getFullName());
        phone.setValue(m == null ? "" : m.getPhone());
        email.setValue(m == null || m.getEmail() == null ? "" : m.getEmail());
        emergency.setValue(m == null || m.getEmergencyContact() == null ? "" : m.getEmergencyContact());
        goal.setValue(m == null || m.getFitnessGoal() == null ? "" : m.getFitnessGoal());
        plan.setItems(plans.findByActiveTrueOrderByPriceKes());
        plan.clear();
        plan.setVisible(m == null);
        reload();
    }

    private void save() {
        var number = Phones.normalise(phone.getValue());
        if (name.getValue().isBlank() || number == null || email.isInvalid()) {
            Notification.show("Enter a name and a valid Kenyan mobile number (07… or 01…).");
            return;
        }
        var address = email.getValue().trim().toLowerCase();
        var samePhone = members.findByPhone(number).filter(o -> !o.getId().equals(idOf(editing)));
        var sameEmail = address.isEmpty() ? java.util.Optional.<Member>empty()
                : members.findByEmailIgnoreCase(address).filter(o -> !o.getId().equals(idOf(editing)));
        if (samePhone.isPresent() || sameEmail.isPresent()) {
            Notification.show("That phone or email already belongs to " + samePhone.or(() -> sameEmail).get().getFullName() + ".");
            return;
        }
        var chosen = plan.getValue();
        var m = editing != null ? editing : new Member(name.getValue().trim(), number, null, null);
        m.setFullName(name.getValue().trim());
        m.setPhone(number);
        m.setEmail(address.isEmpty() ? null : address);
        m.setEmergencyContact(emergency.getValue().trim());
        m.setFitnessGoal(goal.getValue().trim());
        m = members.save(m);
        Notification.show("Member saved");
        load(null);
        if (chosen != null) {
            try {
                PaymentDialog.open(payments, payments.start(m.getId(), chosen.getId()), chosen.getPriceKes(),
                        () -> { Notification.show("Membership active"); reload(); });
            } catch (PesapalException e) {
                Notification.show(e.getMessage());
            }
        }
    }

    private static Long idOf(Member m) { return m == null ? -1L : m.getId(); }
}
