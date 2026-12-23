package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.CheckboxGroup;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Route("schedule")
@Allowed({Role.OWNER, Role.MANAGER, Role.TRAINER})
public class ScheduleView extends VerticalLayout {
    private static final ZoneId NAIROBI = ZoneId.of("Africa/Nairobi");
    private final SessionRepository sessions;
    private final BookingRepository bookings;
    private final ScheduleService service;
    private final MemberRepository members;
    private final CurrentRole current;
    private final Map<String, String> names = new HashMap<>();
    private final List<String> trainers;
    private final Div body = new Div();
    private final Pills pills = new Pills(List.of("All", "Classes", "PT Sessions"), 0, i -> refresh());
    private final Select<String> trainerFilter = new Select<>();
    private LocalDate monday = LocalDate.now(NAIROBI).with(DayOfWeek.MONDAY);

    public ScheduleView(SessionRepository sessions, BookingRepository bookings, ScheduleService service,
            MemberRepository members, StaffAccountRepository staff, CurrentRole current) {
        this.sessions = sessions; this.bookings = bookings; this.service = service;
        this.members = members; this.current = current;
        staff.findAll().forEach(a -> names.put(a.getEmail(), a.getDisplayName()));
        trainers = staff.findAll().stream().filter(a -> a.isEnabled() && a.getRole() != Role.FRONT_DESK).map(a -> a.getEmail()).toList();
        var choices = new java.util.ArrayList<String>();
        choices.add("");
        if (trainers.contains(current.email())) choices.add(current.email());
        trainers.stream().filter(t -> !t.equalsIgnoreCase(current.email())).forEach(choices::add);
        trainerFilter.setItems(choices);
        trainerFilter.setItemLabelGenerator(v -> v.isEmpty() ? "All trainers" : v.equalsIgnoreCase(current.email()) ? "My sessions" : names.getOrDefault(v, v));
        trainerFilter.setValue("");
        trainerFilter.addValueChangeListener(e -> refresh());
        var add = new Button("Add Session", VaadinIcon.PLUS.create(), e -> openAdd(LocalDate.now(NAIROBI)));
        add.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        body.getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "1rem").set("width", "100%");
        add(Ui.pageHeader("Weekly Timetable", "Manage group classes, 1-on-1 Personal Training, room capacity, and trainer sessions.", add), body);
        refresh();
    }

    private void move(int days) { monday = monday.plusDays(days); refresh(); }

    private void refresh() {
        body.removeAll();
        var who = trainerFilter.getValue() == null ? "" : trainerFilter.getValue();
        var all = sessions.findByStartTimeBetweenOrderByStartTime(monday.atStartOfDay(), monday.plusDays(7).atStartOfDay()).stream()
                .filter(s -> who.isEmpty() || who.equalsIgnoreCase(s.getTrainerEmail())).toList();
        long classes = all.stream().filter(s -> s.getType() == TrainingSession.Type.CLASS).count();
        long booked = all.stream().filter(s -> s.getStatus() != Status.CANCELLED).mapToLong(service::booked).sum();
        body.add(Ui.grid(Ui.kpi("Sessions This Week", String.valueOf(all.size())),
                Ui.kpi("Group Classes", String.valueOf(classes), null, "gold"),
                Ui.kpi("Personal Training (PT)", String.valueOf(all.size() - classes), null, "info"),
                Ui.kpi("Total Bookings", String.valueOf(booked), null, "ok")));

        var f = DateTimeFormatter.ofPattern("d MMM");
        var prev = new Button("‹ Previous", e -> move(-7));
        var next = new Button("Next ›", e -> move(7));
        var label = new Span(monday.format(f) + " – " + monday.plusDays(6).format(f) + " " + monday.plusDays(6).getYear());
        label.addClassName("gms-person__name");
        var nav = new Div(prev, label, next);
        nav.addClassNames("gms-inline", "gms-weeknav");
        var tools = new Div(trainerFilter, pills);
        tools.addClassNames("gms-inline", "gms-weektools");
        var bar = new Div(nav, tools);
        bar.addClassName("gms-toolbar");
        body.add(Ui.card(null, bar));

        var week = new Div();
        week.addClassName("gms-week");
        int tab = pills.selected();
        var todayDate = LocalDate.now(NAIROBI);
        for (int d = 0; d < 7; d++) {
            var day = monday.plusDays(d);
            var col = new Div();
            col.addClassName("gms-day");
            if (day.equals(todayDate)) col.addClassName("gms-day--today");
            var dow = new Div(day.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH).toUpperCase());
            dow.addClassName("gms-day__dow");
            var date = new Div(day.format(f));
            date.addClassName("gms-person__name");
            var dayLabel = new Div(dow, date);
            if (day.equals(todayDate)) {
                var now = new Div("Today");
                now.addClassName("gms-today");
                dayLabel.add(now);
            }
            var plus = new Button("+", e -> openAdd(day));
            plus.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY);
            plus.addClassName("gms-plus");
            var head = new Div(dayLabel, plus);
            head.addClassName("gms-day__head");
            var items = new Div();
            items.addClassName("gms-day__items");
            boolean any = false;
            for (var s : all) {
                if (!s.getStartTime().toLocalDate().equals(day)) continue;
                if (tab == 1 && s.getType() != TrainingSession.Type.CLASS) continue;
                if (tab == 2 && s.getType() != TrainingSession.Type.PT) continue;
                items.add(card(s));
                any = true;
            }
            if (!any) {
                var none = new Div("No sessions");
                none.addClassName("gms-none");
                items.add(none);
            }
            col.add(head, items);
            week.add(col);
        }
        body.add(week);
    }

    private Div card(TrainingSession s) {
        boolean pt = s.getType() == TrainingSession.Type.PT;
        long booked = service.booked(s);
        var time = Ui.mono(s.getStartTime().format(DateTimeFormatter.ofPattern("HH:mm")));
        var top = new Div(time, Ui.badge(pt ? "PT" : "CLASS", pt ? "info" : "gold"));
        top.addClassName("gms-inline");
        var title = new Div(s.getTitle());
        title.addClassName("gms-person__name");
        var trainer = new Div(names.getOrDefault(s.getTrainerEmail(), s.getTrainerEmail()));
        trainer.addClassName("gms-person__sub");
        long minutes = Duration.between(s.getStartTime(), s.getEndTime()).toMinutes();
        var where = new Div((s.getRoom() == null || s.getRoom().isBlank() ? "" : s.getRoom() + " · ") + minutes + "m"
                + (s.getPriceKes() > 0 ? " · KES " + s.getPriceKes() : ""));
        where.addClassName("gms-person__sub");
        var foot = new Div(new Span("Booked"), Ui.mono(booked + "/" + s.getCapacity()));
        foot.addClassName("gms-inline");
        foot.getStyle().set("justify-content", "space-between").set("font-size", "0.8rem");
        var fill = new Div();
        fill.getStyle().set("width", Math.min(100, s.getCapacity() == 0 ? 0 : booked * 100 / s.getCapacity()) + "%");
        var bar = new Div(fill);
        bar.addClassName("gms-bar");
        var main = new Div(top, title, trainer, where);
        main.addClassName("gms-session__main");
        if (s.getStatus() != Status.SCHEDULED) main.add(Ui.badge(s.getStatus().name().replace('_', ' '), s.getStatus() == Status.COMPLETED ? "ok" : "bad"));
        var side = new Div(foot, bar);
        side.addClassName("gms-session__side");
        var card = new Div(main, side);
        card.addClassName("gms-session");
        if (pt) card.addClassName("gms-session--pt");
        card.addClickListener(e -> openSession(s));
        return card;
    }

    /** Trainers record outcomes only for their own sessions. Managers and owners can for any. */
    private boolean canFinish(TrainingSession s) {
        return current.get() != Role.TRAINER || s.getTrainerEmail().equalsIgnoreCase(current.email());
    }

    private void outcome(Dialog dialog, TrainingSession s, Status status) {
        try { service.setOutcome(s.getId(), status, current.get(), current.email()); dialog.close(); refresh(); }
        catch (IllegalStateException e) { Notification.show(e.getMessage()); }
    }

    /** The roster, and the buttons to finish or cancel the session. */
    private void openSession(TrainingSession s) {
        var dialog = new Dialog();
        dialog.setHeaderTitle(s.getTitle() + " · " + s.getStartTime().format(DateTimeFormatter.ofPattern("EEE d MMM HH:mm")));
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
                    refresh();
                    openSession(s);
                }));
                line.addClassName("gms-row");
                list.add(line);
            }
            if (list.getChildren().findAny().isEmpty()) list.add(new Span("Nobody booked yet."));
        };
        fill.run();
        dialog.add(new Div(new Span(service.booked(s) + " of " + s.getCapacity() + " places taken")), list, pick, new Button("Book", e -> {
            if (pick.getValue() == null) return;
            try { service.book(s.getId(), pick.getValue()); dialog.close(); refresh(); openSession(s); }
            catch (IllegalStateException ex) { Notification.show(ex.getMessage()); }
        }));
        if (s.getStatus() == Status.SCHEDULED && canFinish(s)) {
            var done = new Button("Completed", e -> outcome(dialog, s, Status.COMPLETED));
            done.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            dialog.getFooter().add(new Button("Cancel session", e -> outcome(dialog, s, Status.CANCELLED)),
                    new Button("No-show", e -> outcome(dialog, s, Status.CLIENT_NO_SHOW)), done);
            if (s.getSeriesId() != null) dialog.getFooter().add(new Button("Cancel series", e -> {
                try {
                    int n = service.cancelSeries(s.getSeriesId(), current.get(), current.email());
                    dialog.close();
                    Notification.show(n + " future sessions cancelled. Check the bookings for refunds.");
                    refresh();
                } catch (IllegalStateException ex) {
                    Notification.show(ex.getMessage());
                }
            }));
        }
        dialog.getFooter().add(new Button("Close", e -> dialog.close()));
        dialog.open();
    }

    private void openAdd(LocalDate day) {
        var dialog = new Dialog();
        dialog.setHeaderTitle("Add a session");
        var title = new TextField("Title");
        title.setPlaceholder("e.g. Spin Cycle, HIIT Burn, Leg Day PT");
        title.setWidthFull();
        var type = new Select<TrainingSession.Type>();
        type.setLabel("Type");
        type.setItems(TrainingSession.Type.values());
        type.setItemLabelGenerator(t -> t == TrainingSession.Type.PT ? "Personal Training" : "Group Class");
        type.setValue(TrainingSession.Type.CLASS);
        var trainer = new Select<String>();
        trainer.setLabel("Trainer");
        trainer.setItems(trainers);
        trainer.setItemLabelGenerator(e -> names.getOrDefault(e, e));
        if (trainers.contains(current.email())) trainer.setValue(current.email());
        trainer.setReadOnly(current.get() == Role.TRAINER && trainers.contains(current.email()));
        var date = new DatePicker("Day");
        date.setValue(day);
        var time = new TimePicker("Start time");
        var minutes = new IntegerField("Duration (min)");
        minutes.setValue(60);
        var capacity = new IntegerField("Capacity");
        capacity.setValue(20);
        var price = new IntegerField("Price (KES, 0 = included)");
        price.setValue(0);
        var room = new TextField("Room / Zone");
        var repeat = new Select<String>();
        repeat.setLabel("Repeat");
        repeat.setItems("Does not repeat", "Repeats weekly");
        repeat.setValue("Does not repeat");
        var days = new CheckboxGroup<DayOfWeek>();
        days.setLabel("On these days");
        days.setItems(DayOfWeek.values());
        days.setItemLabelGenerator(d -> d.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH));
        days.select(day.getDayOfWeek());
        var weeks = new IntegerField("For how many weeks (1–26)");
        weeks.setValue(8);
        days.setVisible(false);
        weeks.setVisible(false);
        repeat.addValueChangeListener(e -> {
            boolean on = "Repeats weekly".equals(e.getValue());
            days.setVisible(on);
            weeks.setVisible(on);
        });
        var form = new FlexLayout(type, trainer, date, time, minutes, capacity, price, room, repeat, weeks);
        form.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        form.getStyle().set("gap", "0.5rem");
        var save = new Button("Add to Timetable", e -> {
            if (title.getValue().isBlank() || trainer.isEmpty() || date.isEmpty() || time.isEmpty() || minutes.isEmpty()
                    || minutes.getValue() < 15 || minutes.getValue() > 240 || capacity.isEmpty() || capacity.getValue() < 1) {
                Notification.show("Fill in the title, trainer, day, start time, length (15–240 minutes) and capacity.");
                return;
            }
            try {
                boolean on = "Repeats weekly".equals(repeat.getValue());
                int made = service.schedule(title.getValue().trim(), type.getValue(), trainer.getValue(), date.getValue(), time.getValue(),
                        minutes.getValue(), capacity.getValue(), price.isEmpty() ? 0 : price.getValue(), room.getValue().trim(),
                        on ? days.getValue() : java.util.Set.of(), on && !weeks.isEmpty() ? weeks.getValue() : 1,
                        current.get(), current.email());
                dialog.close();
                Notification.show(made == 1 ? "Session added." : made + " sessions added.");
                refresh();
            } catch (IllegalStateException ex) {
                Notification.show(ex.getMessage());
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.add(title, form, days);
        dialog.getFooter().add(new Button("Cancel", e -> dialog.close()), save);
        dialog.open();
    }
}
