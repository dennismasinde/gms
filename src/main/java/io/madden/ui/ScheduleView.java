package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.timepicker.TimePicker;
import com.vaadin.flow.router.Route;
import io.madden.auth.StaffAccountRepository;
import io.madden.domain.*;
import io.madden.schedule.*;
import io.madden.schedule.TrainingSession.Status;
import io.madden.security.*;
import java.time.*;
import java.time.format.DateTimeFormatter;

@Route("schedule")
@Allowed({Role.OWNER, Role.MANAGER, Role.TRAINER})
public class ScheduleView extends VerticalLayout {
    private static final ZoneId NAIROBI = ZoneId.of("Africa/Nairobi");
    private final SessionRepository sessions;
    private final BookingRepository bookings;
    private final ScheduleService service;
    private final MemberRepository members;
    private final CurrentRole current;
    private final Div week = new Div();
    private final Span weekLabel = new Span();
    private final Div stats = new Div();
    private final TextField title = new TextField("Title (e.g. Spin Cycle)");
    private final Select<TrainingSession.Type> type = new Select<>();
    private final Select<String> trainer = new Select<>();
    private final DatePicker date = new DatePicker("Date");
    private final TimePicker time = new TimePicker("Start");
    private final IntegerField minutes = new IntegerField("Minutes");
    private final IntegerField capacity = new IntegerField("Capacity");
    private final TextField room = new TextField("Room");
    private LocalDate monday = LocalDate.now(NAIROBI).with(DayOfWeek.MONDAY);

    public ScheduleView(SessionRepository sessions, BookingRepository bookings, ScheduleService service,
            MemberRepository members, StaffAccountRepository staff, CurrentRole current) {
        this.sessions = sessions; this.bookings = bookings; this.service = service;
        this.members = members; this.current = current;
        type.setLabel("Type");
        type.setItems(TrainingSession.Type.values());
        type.setValue(TrainingSession.Type.CLASS);
        trainer.setLabel("Trainer");
        trainer.setItems(staff.findAll().stream().filter(a -> a.isEnabled() && a.getRole() != Role.FRONT_DESK)
                .map(a -> a.getEmail()).toList());
        trainer.setValue(current.email());
        minutes.setValue(60);
        capacity.setValue(20);
        var nav = new Div(new Button("‹ Previous", e -> move(-7)), weekLabel, new Button("Next ›", e -> move(7)));
        nav.getStyle().set("display", "flex").set("align-items", "center").set("gap", "1rem");
        var form = new FlexLayout(title, type, trainer, date, time, minutes, capacity, room);
        form.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        form.getStyle().set("gap", "0.5rem");
        add(stats, nav, week, Ui.card("Add a session", form, new Button("Add to timetable", e -> create())));
        refresh();
    }

    private void move(int days) { monday = monday.plusDays(days); refresh(); }

    private void refresh() {
        weekLabel.setText(monday.format(DateTimeFormatter.ofPattern("d MMM")) + " – "
                + monday.plusDays(6).format(DateTimeFormatter.ofPattern("d MMM yyyy")));
        var month = YearMonth.now(NAIROBI);
        stats.removeAll();
        stats.add(Ui.kpi("PT sessions completed this month", String.valueOf(
                sessions.countByTrainerEmailAndTypeAndStatusAndStartTimeBetween(current.email(),
                        TrainingSession.Type.PT, Status.COMPLETED, month.atDay(1).atStartOfDay(),
                        month.plusMonths(1).atDay(1).atStartOfDay())), "Yours. Commission rates are not set up yet"));
        week.removeAll();
        var all = sessions.findByStartTimeBetweenOrderByStartTime(monday.atStartOfDay(), monday.plusDays(7).atStartOfDay());
        for (int d = 0; d < 7; d++) {
            var day = monday.plusDays(d);
            var card = Ui.card(day.format(DateTimeFormatter.ofPattern("EEEE d MMM")));
            card.getStyle().set("margin-bottom", "0.5rem");
            var empty = true;
            for (var s : all) {
                if (!s.getStartTime().toLocalDate().equals(day)) continue;
                empty = false;
                card.add(row(s));
            }
            if (empty) card.add(new Span("Nothing scheduled."));
            week.add(card);
        }
    }

    private Div row(TrainingSession s) {
        var f = DateTimeFormatter.ofPattern("HH:mm");
        var info = new Span(s.getStartTime().format(f) + "–" + s.getEndTime().format(f) + " · " + s.getType() + " · "
                + s.getTitle() + " · " + s.getTrainerEmail() + " · " + service.booked(s) + "/" + s.getCapacity());
        var row = new Div(info);
        row.addClassName("gms-line");
        var actions = new Div();
        actions.getStyle().set("display", "flex").set("gap", "0.4rem").set("flex-wrap", "wrap");
        if (s.getStatus() == Status.SCHEDULED) {
            actions.add(new Button("Roster", e -> roster(s)),
                    new Button("Completed", e -> outcome(s, Status.COMPLETED)),
                    new Button("No-show", e -> outcome(s, Status.CLIENT_NO_SHOW)),
                    new Button("Cancel", e -> outcome(s, Status.CANCELLED)));
        } else {
            actions.add(Ui.badge(s.getStatus().name(), s.getStatus() == Status.COMPLETED ? "ok" : "bad"));
        }
        row.add(actions);
        return row;
    }

    private void outcome(TrainingSession s, Status status) {
        try { service.setOutcome(s.getId(), status); refresh(); }
        catch (IllegalStateException e) { Notification.show(e.getMessage()); }
    }

    private void roster(TrainingSession s) {
        var dialog = new Dialog();
        dialog.setHeaderTitle(s.getTitle());
        var list = new Div();
        var pick = new Select<Member>();
        pick.setLabel("Add a member");
        pick.setItems(members.findAll());
        pick.setItemLabelGenerator(Member::getFullName);
        Runnable fill = () -> {
            list.removeAll();
            for (var b : bookings.findBySessionAndStatus(s, Booking.Status.BOOKED)) {
                var line = new Div(new Span(b.getMember().getFullName()), new Button("Remove", e -> {
                    service.cancel(b.getId(), true);
                    dialog.close();
                    roster(s);
                }));
                line.addClassName("gms-line");
                list.add(line);
            }
            if (list.getChildren().findAny().isEmpty()) list.add(new Span("Nobody booked yet."));
        };
        fill.run();
        dialog.add(list, pick, new Button("Book", e -> {
            if (pick.getValue() == null) return;
            try { service.book(s.getId(), pick.getValue()); fill.run(); refresh(); }
            catch (IllegalStateException ex) { Notification.show(ex.getMessage()); }
        }));
        dialog.getFooter().add(new Button("Close", e -> dialog.close()));
        dialog.open();
    }

    private void create() {
        if (title.getValue().isBlank() || date.isEmpty() || time.isEmpty() || trainer.isEmpty() || minutes.isEmpty()
                || minutes.getValue() < 15 || minutes.getValue() > 240 || capacity.isEmpty() || capacity.getValue() < 1) {
            Notification.show("Fill in the title, trainer, date, start time, length (15–240 minutes) and capacity.");
            return;
        }
        var start = LocalDateTime.of(date.getValue(), time.getValue());
        sessions.save(new TrainingSession(title.getValue().trim(), type.getValue(), trainer.getValue(), start,
                start.plusMinutes(minutes.getValue()), capacity.getValue(), room.getValue().trim()));
        title.clear();
        Notification.show("Added. Personal training sessions always hold one person.");
        refresh();
    }
}
