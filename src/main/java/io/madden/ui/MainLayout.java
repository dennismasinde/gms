package io.madden.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.router.AfterNavigationEvent;
import com.vaadin.flow.router.AfterNavigationObserver;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.Layout;
import io.madden.security.CurrentRole;
import io.madden.security.Role;
import java.util.HashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;

@Layout
public class MainLayout extends AppLayout implements BeforeEnterObserver, AfterNavigationObserver {
    private final CurrentRole current;
    private final H1 title = new H1();
    private final Map<Class<?>, String> titles = new HashMap<>();

    public MainLayout(CurrentRole current, @Value("${app.name:The Arena}") String brand) {
        this.current = current;
        setPrimarySection(Section.DRAWER);
        title.addClassName("gms-page-title");
        var bar = new Div();
        bar.getStyle().set("display", "flex").set("align-items", "center").set("gap", "0.75rem")
                .set("width", "100%").set("padding", "0.5rem 1rem").set("box-sizing", "border-box");
        bar.add(new DrawerToggle(), title);

        var role = current.get();
        if (role != null) {
            if (current.isDemo()) bar.add(roleSwitcher());
            else bar.add(pill("Role: " + role));
        }
        addToNavbar(bar);

        var drawer = new Div();
        drawer.addClassName("gms-drawer");
        var name = new Div(brand);
        name.addClassName("gms-brand");
        drawer.add(name);
        if (role != null) {
            var nav = new SideNav();
            nav.addClassName("gms-nav");
            entry(nav, "Dashboard", VaadinIcon.DASHBOARD, DashboardView.class);
            entry(nav, "Check-in", VaadinIcon.CHECK, CheckInView.class);
            entry(nav, "Members", VaadinIcon.USERS, MembersView.class);
            entry(nav, "Plans", VaadinIcon.TAGS, PlansView.class);
            entry(nav, "Inventory", VaadinIcon.PACKAGE, InventoryView.class);
            entry(nav, "Equipment", VaadinIcon.TOOLS, EquipmentView.class);
            entry(nav, "Point of sale", VaadinIcon.CART, PosView.class);
            entry(nav, "Operations", VaadinIcon.CLIPBOARD_CHECK, OperationsView.class);
            entry(nav, "Schedule", VaadinIcon.CALENDAR, ScheduleView.class);
            entry(nav, "Classes", VaadinIcon.CALENDAR_O, ClassesView.class);
            entry(nav, "My pass", VaadinIcon.TICKET, MemberPassView.class);
            entry(nav, "Staff", VaadinIcon.USER_CARD, StaffView.class);
            drawer.add(nav, userFooter(role));
        }
        addToDrawer(drawer);
    }

    private void entry(SideNav nav, String label, VaadinIcon icon, Class<? extends Component> view) {
        titles.put(view, label);
        if (!current.canOpen(view)) return;
        var item = new SideNavItem(label, view);
        item.setPrefixComponent(icon.create());
        nav.addItem(item);
    }

    private Span pill(String text) {
        var pill = new Span(text);
        pill.addClassName("gms-pill");
        return pill;
    }

    private Select<Role> roleSwitcher() {
        var roles = new Select<Role>();
        roles.setAriaLabel("Demo role");
        roles.setItems(Role.values());
        roles.setValue(current.get());
        roles.addValueChangeListener(e -> {
            current.set(e.getValue());
            getUI().ifPresent(ui -> ui.getPage().setLocation(e.getValue().home()));
        });
        return roles;
    }

    private Div userFooter(Role role) {
        var who = current.name() == null ? "?" : current.name();
        var avatar = new Div(who.substring(0, 1).toUpperCase());
        avatar.addClassName("gms-avatar");
        var name = new Div(who);
        name.addClassName("gms-user__name");
        var roleText = new Div(role.name().replace('_', ' '));
        roleText.addClassName("gms-user__role");
        var text = new Div(name, roleText);
        text.addClassName("gms-user__text");
        var footer = new Div(avatar, text);
        footer.addClassName("gms-user");
        if (!current.isDemo()) {
            var out = new Button(VaadinIcon.SIGN_OUT.create(), e -> {
                var page = e.getSource().getUI().orElseThrow().getPage();
                current.signOut();
                page.setLocation("/");
            });
            out.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
            out.setAriaLabel("Sign out");
            footer.add(out);
        }
        return footer;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        var target = event.getNavigationTarget();
        if (target == HomeView.class || current.canOpen(target)) return;
        var role = current.get();
        event.forwardTo(role == null ? "" : role.home());
    }

    @Override
    public void afterNavigation(AfterNavigationEvent event) {
        var view = event.getActiveChain().get(0).getClass();
        title.setText(titles.getOrDefault(view, "Welcome"));
    }
}
