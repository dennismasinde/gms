package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.Route;
import io.madden.auth.*;
import io.madden.security.*;
import java.util.List;

@Route("staff")
@Allowed({Role.OWNER})
public class StaffView extends VerticalLayout {
    private static final List<String> FILTERS = List.of("All", "Owner", "Manager", "Front Desk", "Trainer");
    private static final List<Role> ROLES = List.of(Role.OWNER, Role.MANAGER, Role.FRONT_DESK, Role.TRAINER);
    private final StaffAccountRepository staff;
    private final CurrentRole current;
    private final Grid<StaffAccount> grid = new Grid<>();
    private final Div kpis = new Div();
    private final TextField search = new TextField();
    private final Pills pills = new Pills(FILTERS, 0, i -> refresh());

    public StaffView(StaffAccountRepository staff, CurrentRole current) {
        this.staff = staff; this.current = current;
        search.setPlaceholder("Search name or Google email…");
        search.setPrefixComponent(VaadinIcon.SEARCH.create());
        search.setWidth("22rem");
        search.setValueChangeMode(ValueChangeMode.LAZY);
        search.addValueChangeListener(e -> refresh());
        var add = new Button("Add Staff Member", VaadinIcon.PLUS.create(), e -> openForm(null));
        add.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        grid.addComponentColumn(a -> Ui.person(a.getDisplayName(), null)).setHeader("Team member").setFlexGrow(2);
        grid.addComponentColumn(a -> Ui.mono(a.getEmail())).setHeader("Google email").setFlexGrow(2);
        grid.addComponentColumn(a -> switch (a.getRole()) {
            case OWNER -> Ui.badge("Owner", "gold");
            case MANAGER -> Ui.badge("Manager", "gold");
            case TRAINER -> Ui.badge("Trainer", "info");
            default -> Ui.badge("Front Desk", "ok");
        }).setHeader("Role");
        grid.addColumn(StaffAccount::getBio).setHeader("Short bio").setFlexGrow(2);
        grid.addComponentColumn(a -> a.isEnabled() ? Ui.badge("Active", "ok") : Ui.badge("Disabled", "muted")).setHeader("Status");
        grid.addComponentColumn(a -> {
            var edit = new Button("Edit", e -> openForm(a));
            edit.addThemeVariants(ButtonVariant.LUMO_SMALL);
            var toggle = new Button(a.isEnabled() ? "Disable" : "Enable", e -> {
                a.setEnabled(!a.isEnabled());
                staff.save(a);
                refresh();
            });
            toggle.addThemeVariants(ButtonVariant.LUMO_SMALL);
            if (a.isEnabled()) toggle.addThemeVariants(ButtonVariant.LUMO_ERROR);
            toggle.setEnabled(!isSelf(a.getEmail()));
            var row = new Div(edit, toggle);
            row.addClassName("gms-actions");
            return row;
        }).setHeader("Actions").setAutoWidth(true).setFlexGrow(0);
        grid.setAllRowsVisible(true);
        kpis.getStyle().set("width", "100%");
        var toolbar = new Div(search, pills);
        toolbar.addClassName("gms-toolbar");
        add(Ui.pageHeader("Team & Access Whitelist", "Manage Google One Tap role access for owners, managers, trainers, and front desk staff.", add),
                kpis, Ui.card(null, toolbar, grid));
        refresh();
    }

    private boolean isSelf(String address) { return address.equalsIgnoreCase(current.email()); }

    private void refresh() {
        var all = staff.findAll();
        long leaders = all.stream().filter(a -> a.getRole() == Role.OWNER || a.getRole() == Role.MANAGER).count();
        kpis.removeAll();
        kpis.add(Ui.grid(Ui.kpi("Total Team", String.valueOf(all.size())),
                Ui.kpi("Owners & Managers", String.valueOf(leaders), null, "gold"),
                Ui.kpi("Trainers", String.valueOf(all.stream().filter(a -> a.getRole() == Role.TRAINER).count()), null, "info"),
                Ui.kpi("Front Desk", String.valueOf(all.stream().filter(a -> a.getRole() == Role.FRONT_DESK).count()), null, "ok")));
        var text = search.getValue().trim().toLowerCase();
        int f = pills.selected();
        var wanted = f == 0 ? null : List.of(Role.OWNER, Role.MANAGER, Role.FRONT_DESK, Role.TRAINER).get(f - 1);
        grid.setItems(all.stream().filter(a -> wanted == null || a.getRole() == wanted)
                .filter(a -> text.isEmpty() || (a.getDisplayName() + " " + a.getEmail()).toLowerCase().contains(text)).toList());
    }

    /** Add a person (a is null) or edit one. Your own role is locked, but your own profile can change. */
    private void openForm(StaffAccount a) {
        var dialog = new Dialog();
        dialog.setHeaderTitle(a == null ? "Add staff member" : "Edit · " + a.getDisplayName());
        var email = new EmailField("Google email");
        var name = new TextField("Display name (members see this)");
        var bio = new TextField("Short bio");
        var role = new Select<Role>();
        role.setLabel("Role");
        role.setItems(ROLES);
        if (a != null) {
            email.setValue(a.getEmail());
            email.setReadOnly(true);
            role.setValue(a.getRole());
            role.setReadOnly(isSelf(a.getEmail()));
            // Show a name only if one was set, not the one made up from the email
            var fallback = a.getEmail().substring(0, a.getEmail().indexOf('@'));
            name.setValue(a.getDisplayName().equals(fallback) ? "" : a.getDisplayName());
            bio.setValue(a.getBio());
        }
        var save = new Button("Save", e -> {
            var address = email.getValue().trim();
            if (address.isEmpty() || email.isInvalid()) { Notification.show("Enter a valid email."); return; }
            var self = isSelf(address);
            var account = a != null ? a : staff.findByEmailIgnoreCase(address).orElse(null);
            if (account == null) {
                if (role.getValue() == null || self) { Notification.show("Choose a role for the new person."); return; }
                account = new StaffAccount(address, role.getValue());
            } else if (self) {
                if (role.getValue() != null && role.getValue() != account.getRole()) {
                    Notification.show("You cannot change your own role.");
                    return;
                }
            } else if (role.getValue() != null) {
                account.setRole(role.getValue());
            }
            // Adding an email that already exists turns the account back on. Editing leaves it as it is.
            if (a == null && !self) account.setEnabled(true);
            var n = name.getValue().trim();
            var b = bio.getValue().trim();
            if (a != null || !n.isEmpty() || !b.isEmpty()) account.setProfile(n, b);
            staff.save(account);
            dialog.close();
            refresh();
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.add(email, name, role, bio);
        dialog.getFooter().add(new Button("Cancel", e -> dialog.close()), save);
        dialog.open();
    }
}
