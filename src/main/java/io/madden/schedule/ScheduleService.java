package io.madden.schedule;

import io.madden.domain.*;
import io.madden.notices.NoticeService;
import io.madden.security.Role;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ScheduleService {
    /** A place held for someone who is paying stays theirs for this long. */
    private static final long HOLD_MINUTES = 15;
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE d MMM HH:mm");
    private final SessionRepository sessions;
    private final BookingRepository bookings;
    private final SubscriptionRepository subscriptions;
    private final NoticeService notices;
    private final long cancelHours;

    ScheduleService(SessionRepository sessions, BookingRepository bookings, SubscriptionRepository subscriptions,
            NoticeService notices, @Value("${app.booking.cancel-hours:2}") long cancelHours) {
        this.sessions = sessions; this.bookings = bookings; this.subscriptions = subscriptions;
        this.notices = notices; this.cancelHours = cancelHours;
    }

    private static LocalDateTime now() { return LocalDateTime.now(ZoneId.of("Africa/Nairobi")); }

    /** Confirmed places plus unexpired holds. */
    public long booked(TrainingSession s) {
        return bookings.countBySessionAndStatus(s, Booking.Status.BOOKED)
                + bookings.countBySessionAndStatusAndCreatedAtAfter(s, Booking.Status.PENDING,
                        Instant.now().minus(HOLD_MINUTES, ChronoUnit.MINUTES));
    }

    private TrainingSession open(Long sessionId, Member member) {
        // The session row is locked, so two people cannot take the last place together
        var s = sessions.lock(sessionId).orElseThrow();
        if (s.getStatus() != TrainingSession.Status.SCHEDULED || s.getStartTime().isBefore(now()))
            throw new IllegalStateException("This session is no longer open for booking.");
        if (bookings.findBySessionAndMemberAndStatus(s, member, Booking.Status.BOOKED).isPresent())
            throw new IllegalStateException(member.getFullName() + " is already booked.");
        return s;
    }

    private void requireCovered(TrainingSession s, Member member) {
        if (s.getPriceKes() > 0) return; // a paid session needs no membership: the fee covers it
        var day = s.getStartTime().toLocalDate();
        var covered = subscriptions.findFirstByMemberOrderByEndDateDesc(member).map(sub -> {
            var status = sub.statusOn(day);
            return status == SubscriptionStatus.ACTIVE || status == SubscriptionStatus.EXPIRING;
        }).orElse(false);
        if (!covered) throw new IllegalStateException(member.getFullName() + " has no membership covering " + day + ".");
    }

    private void tell(TrainingSession s, Member m, String what, String extra) {
        notices.notifyTrainerAndManagers(s.getTrainerEmail(), m.getFullName() + " " + what + " " + s.getTitle()
                + " (" + s.getStartTime().format(WHEN) + ")" + extra);
    }

    /** One session, or a weekly series on the chosen days for a number of weeks. Returns how many were created. */
    @Transactional
    public int schedule(String title, TrainingSession.Type type, String trainerEmail, java.time.LocalDate firstDay,
            java.time.LocalTime time, int minutes, int capacity, int priceKes, String room,
            java.util.Set<java.time.DayOfWeek> days, int weeks, Role role, String actorEmail) {
        if (role == Role.TRAINER && !trainerEmail.equalsIgnoreCase(actorEmail))
            throw new IllegalStateException("Trainers can only schedule their own sessions.");
        if (title == null || title.isBlank() || minutes < 15 || minutes > 240 || capacity < 1)
            throw new IllegalStateException("Check the title, the length (15–240 minutes) and the capacity.");
        if (weeks < 1 || weeks > 26) throw new IllegalStateException("Repeat for between 1 and 26 weeks.");
        var chosen = new java.util.TreeSet<>(days.isEmpty() ? java.util.Set.of(firstDay.getDayOfWeek()) : days);
        var monday = firstDay.with(java.time.DayOfWeek.MONDAY);
        var starts = new java.util.ArrayList<LocalDateTime>();
        for (int w = 0; w < weeks; w++) {
            for (var d : chosen) {
                var day = monday.plusWeeks(w).with(d);
                var start = LocalDateTime.of(day, time);
                if (!day.isBefore(firstDay) && start.isAfter(now())) starts.add(start);
            }
        }
        if (starts.isEmpty()) throw new IllegalStateException("Those dates are all in the past.");
        if (starts.size() > 60) throw new IllegalStateException("That would create more than 60 sessions. Use fewer days or weeks.");
        var series = starts.size() > 1 ? java.util.UUID.randomUUID().toString() : null;
        for (var start : starts) {
            var end = start.plusMinutes(minutes);
            if (sessions.existsByTrainerEmailAndStatusNotAndStartTimeBeforeAndEndTimeAfter(
                    trainerEmail.toLowerCase(), TrainingSession.Status.CANCELLED, end, start))
                throw new IllegalStateException("That trainer already has a session at " + start.format(WHEN) + ". Nothing was added.");
            var s = new TrainingSession(title.trim(), type, trainerEmail.toLowerCase(), start, end, capacity, room);
            s.setPriceKes(Math.max(0, priceKes));
            s.setSeriesId(series);
            sessions.save(s);
        }
        return starts.size();
    }

    /** Cancels every future session in a series. Bookings are left for staff to follow up, since paid ones may need refunds. */
    @Transactional
    public int cancelSeries(String seriesId, Role role, String email) {
        var future = sessions.findBySeriesIdAndStartTimeAfterAndStatus(seriesId, now(), TrainingSession.Status.SCHEDULED);
        if (future.isEmpty()) return 0;
        var owner = future.get(0).getTrainerEmail();
        boolean manager = role == Role.OWNER || role == Role.MANAGER;
        if (!manager && (email == null || !owner.equalsIgnoreCase(email)))
            throw new IllegalStateException("Only this series' trainer, or a manager, can cancel it.");
        long affected = 0;
        for (var s : future) {
            affected += bookings.countBySessionAndStatus(s, Booking.Status.BOOKED);
            s.setStatus(TrainingSession.Status.CANCELLED);
        }
        notices.notifyTrainerAndManagers(owner, future.get(0).getTitle() + " series cancelled: " + future.size() + " future sessions"
                + (affected > 0 ? ", " + affected + " booking(s) need follow-up (refunds for paid places)" : ""));
        return future.size();
    }

    /** Staff add a member to a session. */
    @Transactional
    public void book(Long sessionId, Member member) {
        var s = open(sessionId, member);
        requireCovered(s, member);
        if (booked(s) >= s.getCapacity()) throw new IllegalStateException("This session is full.");
        bookings.save(new Booking(s, member));
        tell(s, member, "was booked into", "");
    }

    /** Free sessions are booked at once. Paid ones return a held place, confirmed when the payment completes. */
    @Transactional
    public Booking hold(Long sessionId, Member member) {
        var s = open(sessionId, member);
        bookings.findAllBySessionAndMemberAndStatus(s, member, Booking.Status.PENDING).forEach(Booking::cancel);
        if (booked(s) >= s.getCapacity()) throw new IllegalStateException("This session is full.");
        requireCovered(s, member);
        var b = new Booking(s, member);
        if (s.getPriceKes() > 0) {
            b.hold();
            return bookings.save(b);
        }
        b = bookings.save(b);
        tell(s, member, "booked", "");
        return b;
    }

    /** Called when the payment for a held place completes. The money is taken, so the place is kept. */
    @Transactional
    public void confirmPaid(Long bookingId) {
        var b = bookings.findById(bookingId).orElseThrow();
        if (b.getStatus() == Booking.Status.BOOKED) return;
        b.confirm();
        var s = b.getSession();
        tell(s, b.getMember(), "booked and paid KES " + s.getPriceKes() + " for", booked(s) > s.getCapacity() ? " · now over capacity" : "");
    }

    /** Members must cancel in time, and paid places are cancelled by staff so the refund is handled. */
    @Transactional
    public void cancel(Long bookingId, boolean staff) {
        var b = bookings.findById(bookingId).orElseThrow();
        var s = b.getSession();
        if (!staff && s.getPriceKes() > 0 && b.getStatus() == Booking.Status.BOOKED)
            throw new IllegalStateException("Paid places are cancelled at the front desk so your refund can be arranged.");
        if (!staff && s.getStartTime().isBefore(now().plusHours(cancelHours)))
            throw new IllegalStateException("Bookings can only be cancelled " + cancelHours + " hours or more before the start.");
        b.cancel();
        tell(s, b.getMember(), staff ? "was removed from" : "cancelled", "");
    }

    @Transactional
    public void setOutcome(Long sessionId, TrainingSession.Status status, Role role, String email) {
        var s = sessions.lock(sessionId).orElseThrow();
        boolean manager = role == Role.OWNER || role == Role.MANAGER;
        if (!manager && (email == null || !s.getTrainerEmail().equalsIgnoreCase(email)))
            throw new IllegalStateException("Only this session's trainer, or a manager, can record the outcome.");
        if (s.getStatus() != TrainingSession.Status.SCHEDULED) throw new IllegalStateException("Already recorded.");
        s.setStatus(status);
    }
}
