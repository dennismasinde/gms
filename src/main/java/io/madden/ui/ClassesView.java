package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.router.Route;
import io.madden.auth.StaffAccount;
import io.madden.auth.StaffAccountRepository;
import io.madden.domain.*;
import io.madden.payment.*;
import io.madden.schedule.*;
import io.madden.security.*;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Route("classes")
@Allowed({Role.MEMBER})
public class ClassesView extends VerticalLayout {
    private final SessionRepository sessions;
    private final BookingRepository bookings;
    private final ScheduleService service;
    private final PaymentService payments;
    private final Member member;
    private final Map<String, String> names = new HashMap<>();
    private final Div list = new Div();
    private final Select<String> trainer = new Select<>();
    private final Pills pills = new Pills(List.of("All", "Classes", "Personal training"), 0, i -> refresh());

    public ClassesView(SessionRepository sessions, BookingRepository bookings, ScheduleService service,
            MemberRepository members, CurrentRole current, PaymentService payments, StaffAccountRepository staff) {
        this.sessions = sessions; this.bookings = bookings; this.service = service; this.payments = payments;
        member = members.findByEmailIgnoreCase(current.email()).orElse(null);
        var header = Ui.pageHeader("Classes & PT", "Book group classes and personal training. Places are first come, first served.");
        if (member == null) {
            add(header, new Span("Open My pass to join first."));
            return;
        }
        var team = new Div();
        List<StaffAccount> trainers = staff.findAll().stream().filter(a -> a.isEnabled() && a.getRole() == Role.TRAINER).toList();
        staff.findAll().forEach(a -> names.put(a.getEmail(), a.getDisplayName()));
        for (var t : trainers) {
            var row = new Div(Ui.person(t.getDisplayName(), t.getBio()));
            row.addClassName("gms-row");
            team.add(row);
        }
        if (trainers.isEmpty()) team.add(new Span("Trainers will be listed here soon."));
        trainer.setLabel("Trainer");
        trainer.setItems(java.util.stream.Stream.concat(java.util.stream.Stream.of(""),
                trainers.stream().map(StaffAccount::getEmail)).toList());
        trainer.setItemLabelGenerator(email -> email.isEmpty() ? "All trainers" : names.getOrDefault(email, email));
        trainer.setValue("");
        trainer.addValueChangeListener(e -> refresh());
        var filters = new Div(pills, trainer);
        filters.addClassName("gms-toolbar");
        add(header, Ui.card("Our trainers", team), Ui.card(null, filters, list));
        refresh();
    }

    private void refresh() {
        list.removeAll();
        var now = LocalDateTime.now(ZoneId.of("Africa/Nairobi"));
        var when = DateTimeFormatter.ofPattern("EEE d MMM · HH:mm");
        int type = pills.selected();
        for (var s : sessions.findByStartTimeBetweenOrderByStartTime(now, now.plusDays(14))) {
            if (s.getStatus() != TrainingSession.Status.SCHEDULED) continue;
            if (!trainer.getValue().isEmpty() && !trainer.getValue().equalsIgnoreCase(s.getTrainerEmail())) continue;
            if (type == 1 && s.getType() != TrainingSession.Type.CLASS) continue;
            if (type == 2 && s.getType() != TrainingSession.Type.PT) continue;
            var mine = bookings.findBySessionAndMemberAndStatus(s, member, Booking.Status.BOOKED);
            long free = s.getCapacity() - service.booked(s);
            if (mine.isEmpty() && free <= 0) continue;
            var time = Ui.mono(s.getStartTime().format(when));
            time.addClassName("gms-gold");
            var title = new Div(s.getTitle());
            title.addClassName("gms-person__name");
            var sub = new Div(names.getOrDefault(s.getTrainerEmail(), s.getTrainerEmail())
                    + (s.getRoom() == null || s.getRoom().isBlank() ? "" : " · " + s.getRoom()) + " · " + free + " places left");
            sub.addClassName("gms-person__sub");
            var info = new Div(time, title, sub);
            info.addClassName("gms-info");
            var price = s.getPriceKes() > 0 ? Ui.badge("KES " + String.format("%,d", s.getPriceKes()), "gold") : Ui.badge("Included", "ok");
            var actions = new Div(price);
            actions.addClassName("gms-inline");
            if (mine.isPresent()) {
                if (s.getPriceKes() > 0) actions.add(Ui.badge("Booked", "ok"));
                else {
                    var cancel = new Button("Cancel booking", e -> act(() -> service.cancel(mine.get().getId(), false)));
                    cancel.addThemeVariants(ButtonVariant.LUMO_SMALL);
                    actions.add(cancel);
                }
            } else {
                var book = new Button(s.getPriceKes() > 0 ? "Book and pay" : "Book", e -> enrol(s));
                book.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL);
                actions.add(book);
            }
            var row = new Div(info, actions);
            row.addClassName("gms-row");
            list.add(row);
        }
        if (list.getChildren().findAny().isEmpty()) list.add(new Span("No sessions match."));
    }

    private void enrol(TrainingSession s) {
        try {
            var booking = service.hold(s.getId(), member);
            if (s.getPriceKes() > 0) {
                PaymentDialog.open(payments, payments.startBooking(booking), s.getPriceKes(), () -> {
                    Notification.show("You are booked in");
                    refresh();
                });
            } else {
                Notification.show("You are booked in");
                refresh();
            }
        } catch (IllegalStateException | PesapalException e) {
            Notification.show(e.getMessage());
            refresh();
        }
    }

    private void act(Runnable action) {
        try { action.run(); refresh(); }
        catch (IllegalStateException e) { Notification.show(e.getMessage()); }
    }
}
