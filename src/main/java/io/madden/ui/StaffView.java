package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.*;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.router.Route;
import io.madden.auth.*;
import io.madden.security.*;

@Route("staff")
@Allowed({Role.OWNER})
public class StaffView extends VerticalLayout {
    private final StaffAccountRepository staff;
    private final CurrentRole current;
    private final VerticalLayout list = new VerticalLayout();

    public StaffView(StaffAccountRepository staff, CurrentRole current) {
        this.staff = staff; this.current = current;
        var email = new EmailField("Google email");
        var role = new Select<Role>();
        role.setLabel("Role");
        role.setItems(Role.OWNER, Role.MANAGER, Role.TRAINER, Role.FRONT_DESK);
        add(new HorizontalLayout(email, role), new Button("Save", e -> {
            var address = email.getValue().trim();
            if (address.isEmpty() || email.isInvalid() || role.getValue() == null) {
                Notification.show("Enter a valid email and choose a role.");
                return;
            }
            if (address.equalsIgnoreCase(current.email())) {
                Notification.show("You cannot change your own role.");
                return;
            }
            var account = staff.findByEmailIgnoreCase(address)
                    .orElseGet(() -> new StaffAccount(address, role.getValue()));
            account.setRole(role.getValue());
            account.setEnabled(true);
            staff.save(account);
            email.clear();
            refresh();
        }), list);
        refresh();
    }

    private void refresh() {
        list.removeAll();
        for (var a : staff.findAll()) {
            var toggle = new Button(a.isEnabled() ? "Disable" : "Enable", e -> {
                a.setEnabled(!a.isEnabled());
                staff.save(a);
                refresh();
            });
            toggle.setEnabled(!a.getEmail().equalsIgnoreCase(current.email()));
            list.add(new HorizontalLayout(new Span(a.getEmail() + " · " + a.getRole()), toggle));
        }
    }
}
