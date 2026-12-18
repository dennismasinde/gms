package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.Route;
import io.madden.domain.*;
import io.madden.schedule.*;
import io.madden.security.*;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Route("classes")
@Allowed({Role.MEMBER})
public class ClassesView extends VerticalLayout {
    private final SessionRepository sessions;
    private final BookingRepository bookings;
    private final ScheduleService service;
    private final Member member;
    private final Div list = new Div();

    public ClassesView(SessionRepository sessions, BookingRepository bookings, ScheduleService service,
            MemberRepository members, CurrentRole current) {
        this.sessions = sessions; this.bookings = bookings; this.service = service;
        member = members.findByEmailIgnoreCase(current.email()).orElse(null);
        if (member == null) {
            add(new Span("No membership is linked to this email. Ask at the front desk."));
            return;
        }
        add(list);
        refresh();
    }

    private void refresh() {
        list.removeAll();
        var now = LocalDateTime.now(ZoneId.of("Africa/Nairobi"));
        var f = DateTimeFormatter.ofPattern("EEE d MMM HH:mm");
        for (var s : sessions.findByStartTimeBetweenOrderByStartTime(now, now.plusDays(14))) {
            if (s.getStatus() != TrainingSession.Status.SCHEDULED) continue;
            var mine = bookings.findBySessionAndMemberAndStatus(s, member, Booking.Status.BOOKED);
            long free = s.getCapacity() - service.booked(s);
            if (mine.isEmpty() && free <= 0) continue;
            var button = mine.isPresent()
                    ? new Button("Cancel booking", e -> act(() -> service.cancel(mine.get().getId(), false)))
                    : new Button("Book", e -> act(() -> service.book(s.getId(), member)));
            var row = new Div(new Span(s.getStartTime().format(f) + " · " + s.getTitle() + " · " + s.getTrainerEmail()
                    + " · " + free + " places left"), button);
            row.addClassName("gms-line");
            list.add(Ui.card(null, row));
        }
        if (list.getChildren().findAny().isEmpty()) list.add(new Span("No upcoming sessions."));
    }

    private void act(Runnable action) {
        try { action.run(); refresh(); }
        catch (IllegalStateException e) { Notification.show(e.getMessage()); }
    }
}
