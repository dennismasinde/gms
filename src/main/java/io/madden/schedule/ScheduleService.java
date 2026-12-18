package io.madden.schedule;

import io.madden.domain.*;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ScheduleService {
    private final SessionRepository sessions;
    private final BookingRepository bookings;
    private final SubscriptionRepository subscriptions;
    private final long cancelHours;

    ScheduleService(SessionRepository sessions, BookingRepository bookings, SubscriptionRepository subscriptions,
            @Value("${app.booking.cancel-hours:2}") long cancelHours) {
        this.sessions = sessions; this.bookings = bookings; this.subscriptions = subscriptions;
        this.cancelHours = cancelHours;
    }

    private static LocalDateTime now() { return LocalDateTime.now(ZoneId.of("Africa/Nairobi")); }

    public long booked(TrainingSession s) { return bookings.countBySessionAndStatus(s, Booking.Status.BOOKED); }

    /** The session row is locked, so two people cannot take the last place together. */
    @Transactional
    public void book(Long sessionId, Member member) {
        var s = sessions.lock(sessionId).orElseThrow();
        if (s.getStatus() != TrainingSession.Status.SCHEDULED || s.getStartTime().isBefore(now()))
            throw new IllegalStateException("This session is no longer open for booking.");
        if (bookings.findBySessionAndMemberAndStatus(s, member, Booking.Status.BOOKED).isPresent())
            throw new IllegalStateException(member.getFullName() + " is already booked.");
        if (booked(s) >= s.getCapacity()) throw new IllegalStateException("This session is full.");
        var day = s.getStartTime().toLocalDate();
        var covered = subscriptions.findFirstByMemberOrderByEndDateDesc(member).map(sub -> {
            var status = sub.statusOn(day);
            return status == SubscriptionStatus.ACTIVE || status == SubscriptionStatus.EXPIRING;
        }).orElse(false);
        if (!covered) throw new IllegalStateException(member.getFullName() + " has no membership covering " + day + ".");
        bookings.save(new Booking(s, member));
    }

    /** Members must cancel in time. Staff can always cancel. */
    @Transactional
    public void cancel(Long bookingId, boolean staff) {
        var b = bookings.findById(bookingId).orElseThrow();
        if (!staff && b.getSession().getStartTime().isBefore(now().plusHours(cancelHours)))
            throw new IllegalStateException("Bookings can only be cancelled " + cancelHours + " hours or more before the start.");
        b.cancel();
    }

    @Transactional
    public void setOutcome(Long sessionId, TrainingSession.Status status) {
        var s = sessions.lock(sessionId).orElseThrow();
        if (s.getStatus() != TrainingSession.Status.SCHEDULED) throw new IllegalStateException("Already recorded.");
        s.setStatus(status);
    }
}
