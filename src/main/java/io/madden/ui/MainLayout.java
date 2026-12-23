package io.madden.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Image;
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
import io.madden.notices.NoticeService;
import io.madden.reminders.ReminderService;
import io.madden.security.CurrentRole;
import io.madden.security.Role;
import java.util.HashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;

@Layout
public class MainLayout extends AppLayout implements BeforeEnterObserver, AfterNavigationObserver {
    private final CurrentRole current;
    private final H1 title = new H1();
    private final Span subtitle = new Span();
    private final Div heading = new Div();
    private final Map<Class<?>, String> titles = new HashMap<>();

    public MainLayout(CurrentRole current, @Value("${app.name:The Arena}") String brand,
            ReminderService reminders, NoticeService notices) {
        this.current = current;
        if (current.get() == null) return; // sign-in page: no menu or header
        setPrimarySection(Section.DRAWER);
        title.addClassName("gms-page-title");
        var bar = new Div();
        bar.addClassName("gms-topbar");
        bar.getStyle().set("display", "flex").set("align-items", "center").set("gap", "0.75rem")
                .set("width", "100%").set("padding", "0.5rem 1rem").set("box-sizing", "border-box");
        subtitle.addClassName("gms-chip");
        heading.add(title, subtitle);
        heading.getStyle().set("display", "flex").set("align-items", "center").set("gap", "0.6rem").set("flex", "1");
        heading.addClassName("gms-bar__heading");
        bar.add(new DrawerToggle(), heading);

        var role = current.get();
        if (role == Role.MEMBER) {
            long unread = reminders.unread(current.email());
            var bell = new Button(unread > 0 ? String.valueOf(unread) : "", VaadinIcon.BELL.create(),
                    e -> getUI().ifPresent(ui -> ui.navigate(NotificationsView.class)));
            bell.setAriaLabel("Notifications");
            bell.addClassName("gms-iconbtn");
            bar.add(bell);
        }
        if (role != null && role != Role.MEMBER) {
            long unread = notices.unread(current.email());
            var bell = new Button(unread > 0 ? String.valueOf(unread) : "", VaadinIcon.BELL.create(),
                    e -> getUI().ifPresent(ui -> ui.navigate(NoticesView.class)));
            bell.setAriaLabel("Notices");
            bell.addClassName("gms-iconbtn");
            bar.add(bell);
        }
        if (role != null) {
            if (current.isDemo()) bar.add(roleSwitcher());
            else {
                var rolePill = pill("Role: " + role);
                rolePill.addClassName("gms-hide-sm");
                bar.add(rolePill);
            }
            // On a phone the role pill and the footer user box are hidden, so the profile button holds them
            var profile = new Button(VaadinIcon.USER.create(), e -> openProfile());
            profile.setAriaLabel("Profile");
            profile.addClassNames("gms-iconbtn", "gms-show-sm");
            bar.add(profile);
        }
        addToNavbar(bar);

        var drawer = new Div();
        drawer.addClassName("gms-drawer");
        var mark = new Image("/icons/icon-192.png", "");
        mark.setWidth("2rem");
        mark.setHeight("2rem");
        mark.getStyle().set("border-radius", "8px");
        var name = new Div(mark, new Span(brand));
        name.addClassName("gms-brand");
        drawer.add(name);
        if (role != null) {
            var nav = new SideNav();
            nav.addClassName("gms-nav");
            entry(nav, "Dashboard", VaadinIcon.DASHBOARD, DashboardView.class);
            entry(nav, "Check-in", VaadinIcon.CHECK, CheckInView.class);
            entry(nav, "Members", VaadinIcon.USERS, MembersView.class);
            entry(nav, "Freezes", VaadinIcon.PAUSE, FreezesView.class);
            entry(nav, "Pause membership", VaadinIcon.PAUSE, FreezeMemberView.class);
            entry(nav, "Plans", VaadinIcon.TAGS, PlansView.class);
            entry(nav, "Products", VaadinIcon.CUBES, ProductsView.class);
            entry(nav, "Categories", VaadinIcon.LIST_UL, CategoriesView.class);
            entry(nav, "Inventory", VaadinIcon.PACKAGE, InventoryView.class);
            entry(nav, "Equipment", VaadinIcon.TOOLS, EquipmentView.class);
            entry(nav, "Point of sale", VaadinIcon.CART, PosView.class);
            entry(nav, "Operations", VaadinIcon.CLIPBOARD_CHECK, OperationsView.class);
            entry(nav, "Schedule", VaadinIcon.CALENDAR, ScheduleView.class);
            entry(nav, "Classes", VaadinIcon.CALENDAR_O, ClassesView.class);
            entry(nav, "My pass", VaadinIcon.TICKET, MemberPassView.class);
            entry(nav, "Notifications", VaadinIcon.BELL, NotificationsView.class);
            entry(nav, "Notices", VaadinIcon.BELL_O, NoticesView.class);
            entry(nav, "Audit log", VaadinIcon.RECORDS, AuditView.class);
            entry(nav, "Staff", VaadinIcon.USER_CARD, StaffView.class);
            drawer.add(nav, userFooter(role));
        }
        addToDrawer(drawer);
    }

    @Override
    protected void onAttach(com.vaadin.flow.component.AttachEvent event) {
        super.onAttach(event);
        event.getUI().getPage().executeJs(
                "if ('serviceWorker' in navigator) navigator.serviceWorker.register('/sw.js').catch(() => {});");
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

    private void openProfile() {
        var dialog = new com.vaadin.flow.component.dialog.Dialog();
        dialog.setHeaderTitle("Profile");
        var who = current.name() == null ? "?" : current.name();
        dialog.add(Ui.person(who, current.email()), new Div(Ui.badge(current.get().name().replace('_', ' '), "gold")));
        if (!current.isDemo()) {
            var out = new Button("Sign out", VaadinIcon.SIGN_OUT.create(), e -> {
                var page = e.getSource().getUI().orElseThrow().getPage();
                current.signOut();
                page.setLocation("/");
            });
            out.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            dialog.getFooter().add(out);
        }
        dialog.getFooter().add(new Button("Close", e -> dialog.close()));
        dialog.open();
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
        title.setText(titles.getOrDefault(view, view == JoinView.class ? "Join The Arena" : "Welcome"));
        subtitle.setText(switch (view.getSimpleName()) {
            case "DashboardView" -> "Overview";
            case "CheckInView" -> "Front desk";
            case "MembersView" -> "Directory";
            case "FreezesView", "FreezeMemberView" -> "Subscriptions";
            case "PlansView" -> "Pricing & Packages";
            case "ProductsView", "CategoriesView" -> "Catalogue";
            case "InventoryView" -> "Stock & Retail";
            case "EquipmentView" -> "Assets & Maintenance";
            case "PosView" -> "Counter & Day Passes";
            case "ScheduleView", "ClassesView" -> "Classes & PT";
            case "OperationsView" -> "Trainer hub";
            case "StaffView" -> "Team";
            case "AuditView" -> "Records";
            case "NoticesView", "NotificationsView" -> "Alerts";
            default -> "";
        });
        subtitle.setVisible(!subtitle.getText().isEmpty());
        heading.getClassNames().set("gms-bar__heading--center", subtitle.getText().isEmpty());
    }
}
