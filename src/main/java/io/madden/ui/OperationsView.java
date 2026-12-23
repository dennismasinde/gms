package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.Route;
import io.madden.domain.*;
import io.madden.notices.NoticeService;
import io.madden.schedule.*;
import io.madden.schedule.TrainingSession.Status;
import io.madden.security.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** The trainer's working page: today's sessions, quick progress logging and floor equipment faults. */
@Route("operations")
@Allowed({Role.OWNER, Role.MANAGER, Role.TRAINER})
public class OperationsView extends VerticalLayout {
    static final String[] METRICS = {"Weight (kg)", "Body fat (%)", "Waist (cm)",
            "Squat PR (kg)", "Bench PR (kg)", "Deadlift PR (kg)"};
    private static final ZoneId NAIROBI = ZoneId.of("Africa/Nairobi");
    private final SessionRepository sessions;
    private final BookingRepository bookings;
    private final ScheduleService service;
    private final MemberRepository members;
    private final ProgressRecordRepository progress;
    private final EquipmentRepository equipment;
    private final NoticeService notices;
    private final CurrentRole current;
    private final Div kpis = new Div();
    private final Div today = new Div();
    private final Div recent = new Div();
    private final Div faults = new Div();
    private final ComboBox<Member> member = new ComboBox<>("Member");
    private final List<NumberField> fields = new ArrayList<>();

    public OperationsView(SessionRepository sessions, BookingRepository bookings, ScheduleService service,
            MemberRepository members, ProgressRecordRepository progress, EquipmentRepository equipment,
            NoticeService notices, CurrentRole current) {
        this.sessions = sessions; this.bookings = bookings; this.service = service; this.members = members;
        this.progress = progress; this.equipment = equipment; this.notices = notices; this.current = current;
        var report = new Button("Report Equipment Fault", VaadinIcon.WARNING.create(), e -> openReport());
        report.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        report.addClassName("gms-wide");
        kpis.getStyle().set("width", "100%");

        member.setItems(members.findAll());
        member.setItemLabelGenerator(Member::getFullName);
        member.setPlaceholder("Search for a member");
        member.setWidthFull();
        member.addValueChangeListener(e -> showLast(e.getValue()));
        Stream.of(METRICS).forEach(label -> { var f = new NumberField(label); f.setMin(0); fields.add(f); });
        var form = new Div();
        form.addClassName("gms-form2");
        fields.forEach(f -> { f.setWidthFull(); form.add(f); });
        var save = new Button("Save Assessment", e -> saveAssessment());
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        save.setWidthFull();
        var title = new Div(new Span("Recent progress updates"));
        title.addClassName("gms-label");

        var left = Ui.card("Today's Schedule & Client Sessions", today);
        var right = new Div(Ui.card("Quick Member Progress Logging", member, form, save, title, recent), Ui.card("Floor Equipment Alert", faults));
        right.addClassName("gms-stack");
        var split = new Div(left, right);
        split.addClassName("gms-split");
        add(Ui.pageHeader("Trainer Operations", "Today's sessions, quick progress logging, and floor equipment reports.", report), kpis, split);
        refresh();
    }

    private boolean ownOnly() { return current.get() == Role.TRAINER; }

    private List<TrainingSession> sessionsBetween(java.time.LocalDateTime from, java.time.LocalDateTime to) {
        return sessions.findByStartTimeBetweenOrderByStartTime(from, to).stream()
                .filter(s -> !ownOnly() || s.getTrainerEmail().equalsIgnoreCase(current.email())).toList();
    }

    private void refresh() {
        var day = LocalDate.now(NAIROBI);
        var mine = sessionsBetween(day.atStartOfDay(), day.plusDays(1).atStartOfDay());
        long done = mine.stream().filter(s -> s.getStatus() == Status.COMPLETED).count();
        long remaining = mine.stream().filter(s -> s.getStatus() == Status.SCHEDULED).count();
        long bookedToday = mine.stream().filter(s -> s.getStatus() != Status.CANCELLED).mapToLong(service::booked).sum();
        var month = YearMonth.now(NAIROBI);
        long pt = sessionsBetween(month.atDay(1).atStartOfDay(), month.plusMonths(1).atDay(1).atStartOfDay()).stream()
                .filter(s -> s.getType() == TrainingSession.Type.PT && s.getStatus() == Status.COMPLETED).count();
        var broken = equipment.findAll().stream().filter(m -> !m.getStatus().equals("OPERATIONAL")).toList();
        kpis.removeAll();
        kpis.add(Ui.grid(Ui.kpi("Today's Sessions", String.valueOf(mine.size()), done + " completed · " + remaining + " remaining", "gold"),
                Ui.kpi("Bookings Today", String.valueOf(bookedToday), "Places taken across today's sessions", "ok"),
                Ui.kpi("Completed PT This Month", String.valueOf(pt), "Personal training sessions", "info"),
                Ui.kpi("Open Equipment Faults", String.valueOf(broken.size()), "Machines not fully working", "bad")));

        today.removeAll();
        for (var s : mine) today.add(sessionRow(s));
        if (mine.isEmpty()) today.add(new Span("No sessions today."));

        recent.removeAll();
        var when = DateTimeFormatter.ofPattern("d MMM").withZone(NAIROBI);
        for (var r : progress.findTop5ByOrderByRecordedAtDesc()) {
            var values = r.values();
            var parts = new ArrayList<String>();
            for (int i = 0; i < values.length && parts.size() < 3; i++)
                if (values[i] != null) parts.add(METRICS[i].replaceAll(" \\(.*\\)", "") + " " + values[i]);
            var row = new Div(new Span(r.getMember().getFullName() + " · " + String.join(", ", parts)), new Span(when.format(r.getRecordedAt())));
            row.addClassName("gms-row");
            recent.add(row);
        }
        if (recent.getChildren().findAny().isEmpty()) recent.add(new Span("No assessments yet."));

        faults.removeAll();
        for (var m : broken) {
            var kind = m.getStatus().equals("OUT_OF_ORDER") ? "bad" : "warn";
            var info = new Div(new Div(m.getName() + " · " + m.getFloorZone()),
                    new Div(m.getFaultNotes() == null ? "No details" : m.getFaultNotes()));
            info.getChildren().reduce((a, b) -> b).ifPresent(c -> c.getElement().getClassList().add("gms-person__sub"));
            var row = new Div(info, Ui.badge(m.getStatus().replace('_', ' ').toLowerCase(), kind));
            row.addClassName("gms-row");
            faults.add(row);
        }
        if (broken.isEmpty()) faults.add(new Span("All machines are working."));
    }

    private Div sessionRow(TrainingSession s) {
        var f = DateTimeFormatter.ofPattern("HH:mm");
        boolean pt = s.getType() == TrainingSession.Type.PT;
        var name = new Div(s.getTitle());
        name.addClassName("gms-person__name");
        var sub = new Div((pt ? "Personal training" : "Group class") + (s.getRoom() == null || s.getRoom().isBlank() ? "" : " · " + s.getRoom())
                + " · " + service.booked(s) + "/" + s.getCapacity() + " booked");
        sub.addClassName("gms-person__sub");
        var left = new Div(Ui.mono(s.getStartTime().format(f) + " – " + s.getEndTime().format(f)), new Div(name, sub));
        left.addClassName("gms-inline");
        var actions = new Div();
        actions.addClassName("gms-inline");
        switch (s.getStatus()) {
            case SCHEDULED -> {
                var roster = new Button("Roster", e -> openRoster(s));
                var complete = new Button("Complete", e -> outcome(s, Status.COMPLETED));
                var noShow = new Button("No-show", e -> outcome(s, Status.CLIENT_NO_SHOW));
                roster.addThemeVariants(ButtonVariant.LUMO_SMALL);
                complete.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_PRIMARY);
                noShow.addThemeVariants(ButtonVariant.LUMO_SMALL);
                actions.add(Ui.badge("Upcoming", "warn"), roster, complete, noShow);
            }
            case COMPLETED -> actions.add(Ui.badge("Completed", "ok"));
            case CLIENT_NO_SHOW -> actions.add(Ui.badge("No-show", "bad"));
            default -> actions.add(Ui.badge("Cancelled", "muted"));
        }
        var row = new Div(left, actions);
        row.addClassName("gms-row");
        return row;
    }

    private void outcome(TrainingSession s, Status status) {
        try { service.setOutcome(s.getId(), status, current.get(), current.email()); refresh(); }
        catch (IllegalStateException e) { Notification.show(e.getMessage()); }
    }

    /** Who is booked, with a shortcut to log their progress. */
    private void openRoster(TrainingSession s) {
        var dialog = new Dialog();
        dialog.setHeaderTitle(s.getTitle() + " · roster");
        var list = new Div();
        for (var b : bookings.findBySessionAndStatus(s, Booking.Status.BOOKED)) {
            var log = new Button("Log progress", e -> { member.setValue(b.getMember()); dialog.close(); });
            log.addThemeVariants(ButtonVariant.LUMO_SMALL);
            var line = new Div(new Span(b.getMember().getFullName()), log);
            line.addClassName("gms-row");
            list.add(line);
        }
        if (list.getChildren().findAny().isEmpty()) list.add(new Span("Nobody is booked yet."));
        dialog.add(list);
        dialog.getFooter().add(new Button("Close", e -> dialog.close()));
        dialog.open();
    }

    private void showLast(Member m) {
        Double[] last = new Double[METRICS.length];
        if (m != null) {
            var all = progress.findByMemberOrderByRecordedAt(m);
            if (!all.isEmpty()) last = all.get(all.size() - 1).values();
        }
        for (int i = 0; i < fields.size(); i++) fields.get(i).setHelperText(last[i] == null ? "" : "Last: " + last[i]);
    }

    private void saveAssessment() {
        var m = member.getValue();
        if (m == null || fields.get(0).isEmpty() || fields.stream().anyMatch(NumberField::isInvalid)) {
            Notification.show("Choose a member and enter a valid weight.");
            return;
        }
        var before = progress.findByMemberOrderByRecordedAt(m);
        var previous = before.isEmpty() ? null : before.get(before.size() - 1).values();
        progress.save(new ProgressRecord(m, fields.get(0).getValue(), fields.get(1).getValue(), fields.get(2).getValue(),
                fields.get(3).getValue(), fields.get(4).getValue(), fields.get(5).getValue()));
        var change = previous == null || previous[0] == null ? "" : String.format(" · weight %+.1f kg", fields.get(0).getValue() - previous[0]);
        fields.forEach(NumberField::clear);
        showLast(m);
        refresh();
        Notification.show("Progress saved for " + m.getFullName() + change);
    }

    private void openReport() {
        var dialog = new Dialog();
        dialog.setHeaderTitle("Report an equipment fault");
        var machine = new Select<Equipment>();
        machine.setLabel("Machine");
        machine.setItems(equipment.findAll());
        machine.setItemLabelGenerator(m -> m.getName() + " · " + m.getFloorZone());
        var status = new Select<String>();
        status.setLabel("How bad is it?");
        status.setItems("NEEDS_SERVICE", "OUT_OF_ORDER");
        status.setItemLabelGenerator(v -> v.equals("OUT_OF_ORDER") ? "Out of order" : "Needs service");
        status.setValue("NEEDS_SERVICE");
        var what = new TextField("What is wrong?");
        what.setPlaceholder("e.g. Treadmill #2 belt slipping");
        what.setWidthFull();
        var send = new Button("Report fault", e -> {
            if (machine.isEmpty() || what.getValue().isBlank()) {
                Notification.show("Choose the machine and describe the fault.");
                return;
            }
            var m = machine.getValue();
            m.report(status.getValue(), what.getValue().trim());
            equipment.save(m);
            // Managers and owners are told straight away
            notices.notifyTrainerAndManagers(null, m.getName() + " flagged " + status.getValue().replace('_', ' ').toLowerCase()
                    + ": " + what.getValue().trim() + " (reported by " + current.email() + ")");
            dialog.close();
            Notification.show("Fault reported. The managers have been told.");
            refresh();
        });
        send.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.add(machine, status, what);
        dialog.getFooter().add(new Button("Cancel", e -> dialog.close()), send);
        dialog.open();
    }
}
