package io.madden.ui;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.qrcode.QRCodeWriter;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.textfield.TextFieldVariant;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.Route;
import io.madden.domain.*;
import io.madden.payment.*;
import io.madden.security.*;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;

@Route("members")
@Allowed({Role.OWNER, Role.MANAGER, Role.FRONT_DESK})
public class MembersView extends VerticalLayout {
    private record Row(Member member, Subscription sub, String status) {}

    private static final ZoneId NAIROBI = ZoneId.of("Africa/Nairobi");
    private static final List<String> FILTERS = List.of("All", "Active", "Expiring", "Expired", "No plan");
    private final MemberRepository members;
    private final SubscriptionRepository subscriptions;
    private final MembershipPlanRepository plans;
    private final PaymentService payments;
    private final CurrentRole current;
    private final Grid<Row> grid = new Grid<>();
    private final TextField search = new TextField();
    private final Div kpis = new Div();
    private final Pills pills;

    public MembersView(MemberRepository members, SubscriptionRepository subscriptions,
            MembershipPlanRepository plans, PaymentService payments, CurrentRole current) {
        this.members = members; this.subscriptions = subscriptions; this.plans = plans;
        this.payments = payments; this.current = current;
        search.setPlaceholder("Search name, phone, or email…");
        search.setPrefixComponent(VaadinIcon.SEARCH.create());
        search.setWidth("22rem");
        search.setValueChangeMode(ValueChangeMode.LAZY);
        search.addValueChangeListener(e -> refresh());
        pills = new Pills(FILTERS, 0, i -> refresh());
        var add = new Button("Add Member", VaadinIcon.PLUS.create(), e -> openMember(null));
        add.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        grid.addComponentColumn(r -> Ui.person(r.member().getFullName(), r.member().getEmail())).setHeader("Member").setFlexGrow(2);
        grid.addComponentColumn(r -> Ui.mono(r.member().getPhone())).setHeader("Phone");
        grid.addColumn(r -> r.sub() == null ? "No membership" : r.sub().getPlan().getName()).setHeader("Current plan");
        grid.addComponentColumn(r -> switch (r.status()) {
            case "ACTIVE" -> Ui.badge("Active", "ok");
            case "EXPIRING" -> Ui.badge("Expiring", "warn");
            case "EXPIRED" -> Ui.badge("Expired", "bad");
            case "FROZEN" -> Ui.badge("Frozen", "warn");
            default -> Ui.badge("No Plan", "muted");
        }).setHeader("Status");
        grid.addComponentColumn(this::expiryCell).setHeader("Expiry / last visit");
        grid.addComponentColumn(r -> {
            var pass = new Button("QR Pass", e -> openPass(r.member()));
            pass.addThemeVariants(ButtonVariant.LUMO_SMALL);
            boolean paid = r.status().equals("ACTIVE") || r.status().equals("FROZEN");
            var second = paid ? new Button("View", e -> openMember(r.member())) : new Button("Renew", e -> openRenew(r.member()));
            second.addThemeVariants(ButtonVariant.LUMO_SMALL);
            var actions = new Div(pass, second);
            actions.addClassName("gms-actions");
            return actions;
        }).setHeader("Actions").setAutoWidth(true).setFlexGrow(0);
        grid.addItemDoubleClickListener(e -> openMember(e.getItem().member()));
        grid.setAllRowsVisible(true);

        kpis.getStyle().set("width", "100%");
        var toolbar = new Div(search, pills);
        toolbar.addClassName("gms-toolbar");
        add(Ui.pageHeader("Member Directory", "Search, manage subscriptions, issue QR passes, and onboard walk-ins in under 60 seconds.", add),
                kpis, Ui.card(null, toolbar, grid));
        refresh();
    }

    private void refresh() {
        var today = LocalDate.now(NAIROBI);
        var rows = new ArrayList<Row>();
        for (var m : members.findAll()) {
            var sub = subscriptions.findFirstByMemberOrderByEndDateDesc(m).orElse(null);
            rows.add(new Row(m, sub, sub == null ? "NONE" : sub.statusOn(today).name()));
        }
        long active = rows.stream().filter(r -> r.status().equals("ACTIVE")).count();
        long expiring = rows.stream().filter(r -> r.status().equals("EXPIRING")).count();
        long lapsed = rows.stream().filter(r -> r.status().equals("EXPIRED") || r.status().equals("NONE")).count();
        kpis.removeAll();
        kpis.add(Ui.grid(Ui.kpi("Total Members", String.valueOf(rows.size())),
                Ui.kpi("Active Plans", String.valueOf(active), null, "ok"),
                Ui.kpi("Expiring Soon", String.valueOf(expiring), null, "warn"),
                Ui.kpi("Expired / No Plan", String.valueOf(lapsed), null, "bad")));
        var text = search.getValue().trim().toLowerCase();
        int filter = pills.selected();
        grid.setItems(rows.stream()
                .filter(r -> text.isEmpty() || (r.member().getFullName() + " " + r.member().getPhone() + " "
                        + (r.member().getEmail() == null ? "" : r.member().getEmail())).toLowerCase().contains(text))
                .filter(r -> switch (filter) {
                    case 1 -> r.status().equals("ACTIVE");
                    case 2 -> r.status().equals("EXPIRING");
                    case 3 -> r.status().equals("EXPIRED");
                    case 4 -> r.status().equals("NONE");
                    default -> true;
                })
                .sorted(Comparator.comparing(r -> r.member().getFullName())).toList());
    }

    private Div expiryCell(Row r) {
        var today = LocalDate.now(NAIROBI);
        String main = "—";
        if (r.sub() != null) {
            long days = ChronoUnit.DAYS.between(today, r.sub().getEndDate());
            main = switch (r.status()) {
                case "EXPIRED" -> -days + " days ago";
                case "EXPIRING" -> days == 0 ? "Today" : "In " + days + " days";
                default -> r.sub().getEndDate().format(DateTimeFormatter.ofPattern("d MMM yyyy"));
            };
        }
        var seen = r.member().getLastVisit();
        var last = seen == null ? "Never" : seen.equals(today) ? "Today" : seen.equals(today.minusDays(1)) ? "Yesterday"
                : seen.format(DateTimeFormatter.ofPattern("d MMM"));
        var top = new Div(main);
        top.addClassName("gms-person__name");
        var bottom = new Div("Last visit: " + last);
        bottom.addClassName("gms-person__sub");
        return new Div(top, bottom);
    }

    private void openPass(Member m) {
        var dialog = new Dialog();
        dialog.setHeaderTitle("QR pass · " + m.getFullName());
        var qr = new Image("data:image/png;base64," + qr(m.getQrToken()), "Entry QR code");
        qr.setWidth("240px");
        dialog.add(qr, new Div(new Span("Scan this at the front desk to check in.")));
        dialog.getFooter().add(new Button("Close", e -> dialog.close()));
        dialog.open();
    }

    private static String qr(String token) {
        try (var out = new ByteArrayOutputStream()) {
            MatrixToImageWriter.writeToStream(new QRCodeWriter().encode(token, BarcodeFormat.QR_CODE, 320, 320), "PNG", out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (com.google.zxing.WriterException | java.io.IOException e) {
            throw new IllegalStateException("Could not draw the QR code", e);
        }
    }

    /** Add a member (m is null) or change one. */
    private void openMember(Member m) {
        var dialog = new Dialog();
        dialog.setHeaderTitle(m == null ? "Add member" : m.getFullName());
        var name = new TextField("Full name");
        var phone = new TextField("Phone (07… or 01…)");
        var email = new EmailField("Email (links their Google sign-in)");
        var emergency = new TextField("Emergency contact");
        var goal = new TextField("Fitness goal");
        var plan = new Select<MembershipPlan>();
        plan.setLabel("Plan to pay for now (optional)");
        plan.setItems(plans.findByActiveTrueOrderByPriceKes());
        plan.setItemLabelGenerator(p -> p.getName() + " · KES " + p.getPriceKes());
        if (m != null) {
            name.setValue(m.getFullName());
            phone.setValue(m.getPhone());
            email.setValue(m.getEmail() == null ? "" : m.getEmail());
            emergency.setValue(m.getEmergencyContact() == null ? "" : m.getEmergencyContact());
            goal.setValue(m.getFitnessGoal() == null ? "" : m.getFitnessGoal());
        }
        var save = new Button("Save member", e -> {
            var number = Phones.normalise(phone.getValue());
            if (name.getValue().isBlank() || number == null || email.isInvalid()) {
                Notification.show("Enter a name and a valid Kenyan mobile number (07… or 01…).");
                return;
            }
            var address = email.getValue().trim().toLowerCase();
            Long self = m == null ? -1L : m.getId();
            var samePhone = members.findByPhone(number).filter(o -> !o.getId().equals(self));
            var sameEmail = address.isEmpty() ? java.util.Optional.<Member>empty()
                    : members.findByEmailIgnoreCase(address).filter(o -> !o.getId().equals(self));
            if (samePhone.isPresent() || sameEmail.isPresent()) {
                Notification.show("That phone or email already belongs to " + samePhone.or(() -> sameEmail).get().getFullName() + ".");
                return;
            }
            var member = m != null ? m : new Member(name.getValue().trim(), number, null, null);
            member.setFullName(name.getValue().trim());
            member.setPhone(number);
            member.setEmail(address.isEmpty() ? null : address);
            member.setEmergencyContact(emergency.getValue().trim());
            member.setFitnessGoal(goal.getValue().trim());
            member = members.save(member);
            dialog.close();
            Notification.show("Member saved");
            refresh();
            var chosen = plan.getValue();
            if (m == null && chosen != null) startPayment(member, chosen);
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.add(name, phone, email, emergency, goal);
        if (m == null) dialog.add(plan);
        dialog.getFooter().add(new Button("Cancel", e -> dialog.close()), save);
        dialog.open();
    }

    private void startPayment(Member member, MembershipPlan plan) {
        try {
            PaymentDialog.open(payments, payments.start(member.getId(), plan.getId()), plan.getPriceKes(), () -> {
                Notification.show("Membership active");
                refresh();
            });
        } catch (PesapalException ex) {
            Notification.show(ex.getMessage());
        }
    }

    /** Renew by M-Pesa or card, or, for owners and managers, by recording cash with a receipt number. */
    private void openRenew(Member m) {
        var dialog = new Dialog();
        dialog.setHeaderTitle("Renew · " + m.getFullName());
        var plan = new Select<MembershipPlan>();
        plan.setLabel("Plan");
        plan.setItems(plans.findByActiveTrueOrderByPriceKes());
        plan.setItemLabelGenerator(p -> p.getName() + " · KES " + p.getPriceKes());
        var online = new Button("Pay with M-Pesa / Card", e -> {
            if (plan.isEmpty()) { Notification.show("Choose a plan first."); return; }
            dialog.close();
            startPayment(m, plan.getValue());
        });
        online.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.add(plan, online);
        if (current.get() == Role.OWNER || current.get() == Role.MANAGER) {
            var receipt = new TextField("Receipt number (for cash)");
            var cash = new Button("Record cash payment", e -> {
                if (plan.isEmpty() || receipt.getValue().isBlank()) {
                    Notification.show("Choose the plan and enter the receipt number.");
                    return;
                }
                confirmCash(m, plan.getValue(), receipt.getValue().trim(), dialog);
            });
            dialog.add(receipt, cash);
        }
        dialog.getFooter().add(new Button("Close", e -> dialog.close()));
        dialog.open();
    }

    private void confirmCash(Member m, MembershipPlan plan, String receipt, Dialog parent) {
        var dialog = new Dialog();
        dialog.setHeaderTitle("Confirm cash payment");
        dialog.add(new Span("Record KES " + plan.getPriceKes() + " in cash from " + m.getFullName() + " for "
                + plan.getName() + "? This is kept permanently in the audit log."));
        var yes = new Button("Yes, record it", e -> {
            try {
                payments.recordCash(m.getId(), plan.getId(), current.email(), current.get(), receipt);
                dialog.close();
                parent.close();
                Notification.show("Cash recorded and membership activated");
                refresh();
            } catch (IllegalStateException ex) {
                Notification.show(ex.getMessage());
            }
        });
        yes.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.getFooter().add(new Button("Cancel", e -> dialog.close()), yes);
        dialog.open();
    }
}
