package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.Route;
import io.madden.domain.*;
import io.madden.security.*;

/** Self-registration for someone who has signed in with Google but is not yet a member. */
@Route("join")
@Allowed({Role.MEMBER})
public class JoinView extends VerticalLayout {
    public JoinView(MemberRepository members, CurrentRole current) {
        if (members.findByEmailIgnoreCase(current.email()).isPresent()) {
            add(Ui.card(null, new Span("You are already a member."),
                    new Button("Open my pass", e -> e.getSource().getUI().ifPresent(ui -> ui.navigate(MemberPassView.class)))));
            return;
        }
        var name = new TextField("Full name");
        name.setValue(current.name() == null ? "" : current.name());
        var phone = new TextField("Mobile number (07… or 01…)");
        var emergency = new TextField("Emergency contact (name and phone)");
        var goal = new Select<String>();
        goal.setLabel("Main goal");
        goal.setItems("Lose weight", "Build muscle", "Improve fitness", "Stay active", "Something else");
        var consent = new Checkbox("I am fit to exercise, and I accept the gym rules.");
        var form = new FlexLayout(name, phone, emergency, goal);
        form.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        form.getStyle().set("gap", "0.5rem");
        var join = new Button("Join", e -> {
            var number = Phones.normalise(phone.getValue());
            if (name.getValue().isBlank() || number == null || emergency.getValue().isBlank()) {
                Notification.show("Enter your name, a valid Kenyan mobile number and an emergency contact.");
                return;
            }
            if (!consent.getValue()) {
                Notification.show("Please accept the declaration to join.");
                return;
            }
            if (members.findByPhone(number).isPresent()) {
                Notification.show("That number is already registered. Ask at the front desk to link your Google account.");
                return;
            }
            // The email comes from the verified Google sign-in, never from the form
            var member = new Member(name.getValue().trim(), number, current.email(), null);
            member.setEmergencyContact(emergency.getValue().trim());
            member.setFitnessGoal(goal.getValue());
            member.consent();
            members.save(member);
            Notification.show("Welcome! Choose a plan to activate your pass.");
            e.getSource().getUI().ifPresent(ui -> ui.navigate(MemberPassView.class));
        });
        join.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        join.setWidthFull();
        add(Ui.pageHeader("Join The Arena", "Tell us a little about you to get your digital pass."),
                Ui.card(null, new Paragraph("Signed in as " + current.email()), form, consent, join));
    }
}
