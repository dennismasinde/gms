package io.madden.seed;

import io.madden.auth.StaffAccount;
import io.madden.auth.StaffAccountRepository;
import io.madden.domain.*;
import io.madden.freeze.FreezeRequestRepository;
import io.madden.freeze.FreezeService;
import io.madden.payment.Payment;
import io.madden.payment.PaymentRepository;
import io.madden.schedule.BookingRepository;
import io.madden.schedule.ScheduleService;
import io.madden.schedule.SessionRepository;
import io.madden.schedule.TrainingSession;
import io.madden.security.Role;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Loads people, memberships, stock, machines, a timetable, bookings and freezes so every screen has something to show.
 * Off by default. Set APP_SEED_ENABLED=true to run it once. To start again, stop the app and delete the ./data folder.
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
class TestDataSeeder implements CommandLineRunner {
    private static final ZoneId NAIROBI = ZoneId.of("Africa/Nairobi");
    private final MemberRepository members;
    private final MembershipPlanRepository plans;
    private final SubscriptionRepository subscriptions;
    private final ProductRepository products;
    private final EquipmentRepository equipment;
    private final StaffAccountRepository staff;
    private final SessionRepository sessions;
    private final ScheduleService schedule;
    private final FreezeService freezes;
    private final ProgressRecordRepository progress;
    private final CheckInLogRepository checkIns;
    private final PaymentRepository payments;
    private final BookingRepository bookingRecords;
    private final FreezeRequestRepository freezeRecords;
    private final boolean enabled;
    private final String realEmails;

    TestDataSeeder(MemberRepository members, MembershipPlanRepository plans, SubscriptionRepository subscriptions,
            ProductRepository products, EquipmentRepository equipment, StaffAccountRepository staff,
            SessionRepository sessions, ScheduleService schedule, FreezeService freezes, ProgressRecordRepository progress,
            CheckInLogRepository checkIns, PaymentRepository payments,
            BookingRepository bookingRecords, FreezeRequestRepository freezeRecords,
            @Value("${app.seed.enabled:false}") boolean enabled, @Value("${app.seed.member-emails:}") String realEmails) {
        this.members = members; this.plans = plans; this.subscriptions = subscriptions; this.products = products;
        this.equipment = equipment; this.staff = staff; this.sessions = sessions; this.schedule = schedule;
        this.bookingRecords = bookingRecords; this.freezeRecords = freezeRecords;
        this.freezes = freezes; this.progress = progress; this.checkIns = checkIns; this.payments = payments;
        this.enabled = enabled; this.realEmails = realEmails;
    }

    @Override
    public void run(String... args) {
        if (!enabled) return;
        // Each stage checks what is already there, so a run that stopped half way carries on where it left off
        if (members.findByPhone("0711000001").isEmpty()) loadPeopleStockAndTimetable();
        loadBookingsAndFreezes();
    }

    private void loadPeopleStockAndTimetable() {
        var today = LocalDate.now(NAIROBI);
        if (plans.count() == 0) {
            plans.save(new MembershipPlan("Day Pass", 500, 1));
            plans.save(new MembershipPlan("Monthly", 4500, 30));
            plans.save(new MembershipPlan("Quarterly", 12000, 90));
            plans.save(new MembershipPlan("Annual", 42000, 365));
        }
        var monthly = plan("Monthly");
        var quarterly = plan("Quarterly");
        var annual = plan("Annual");

        // Your own Google accounts, if given, become the first three members so you can sign in as them
        var real = realEmails.isBlank() ? new String[0] : realEmails.split("\\s*,\\s*");
        var trainers = seedStaff();

        // name, phone, days since last visit (-1 = never), workout streak
        var amina = member("Amina Otieno", "0711000001", real, 0, 5);
        var brian = member("Brian Kamau", "0711000002", real, 2, 2);
        var cynthia = member("Cynthia Wanjiru", "0711000003", real, 8, 0);
        var david = member("David Mutua", "0711000004", real, 14, 0);
        var esther = member("Esther Njeri", "0711000005", real, -1, 0);
        var faith = member("Faith Achieng", "0711000006", real, 1, 3);
        var grace = member("Grace Wambui", "0711000007", real, 1, 1);
        var hassan = member("Hassan Omar", "0711000008", real, 0, 9);
        var ian = member("Ian Kiprop", "0711000009", real, 1, 1);
        var janet = member("Janet Chebet", "0711000010", real, 0, 4);

        subscribe(amina, monthly, today.minusDays(10), "Mpesa");      // active, ends in 20 days
        subscribe(brian, monthly, today.minusDays(28), "Mpesa");      // expiring in 2 days
        subscribe(cynthia, monthly, today.minusDays(35), "Cash");     // expired 5 days ago
        subscribe(david, quarterly, today.minusDays(76), "Card");     // active, but away for 14 days
        subscribe(faith, monthly, today.minusDays(12), "Mpesa");      // will be frozen now
        subscribe(grace, monthly, today.minusDays(8), "Mpesa");       // freeze starts in 5 days
        subscribe(hassan, annual, today.minusDays(120), "Card");
        subscribe(ian, monthly, today.minusDays(9), "Mpesa");         // has a freeze request waiting
        subscribe(janet, monthly, today.minusDays(15), "Mpesa");
        // Esther has no plan at all

        for (var m : List.of(amina, hassan, janet, ian)) checkIns.save(new CheckInLog(m, true, null));
        checkIns.save(new CheckInLog(cynthia, false, "EXPIRED"));

        progress.save(new ProgressRecord(amina, 79.5, 24.0, 88.0, 90.0, 60.0, 110.0));
        progress.save(new ProgressRecord(amina, 77.8, 22.5, 85.0, 100.0, 65.0, 120.0));
        progress.save(new ProgressRecord(hassan, 92.0, 21.0, 96.0, 140.0, 100.0, 170.0));

        stock();
        machines(today);

        // A timetable: free classes, a paid yoga drop-in and paid personal training, repeating for four weeks
        var coachA = trainers.get(0);
        var coachB = trainers.get(trainers.size() > 1 ? 1 : 0);
        series("Morning HIIT", TrainingSession.Type.CLASS, coachA, today, LocalTime.of(6, 30), 20, 0, "Studio A", Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY));
        series("Spin Cycle", TrainingSession.Type.CLASS, coachB, today, LocalTime.of(18, 0), 18, 0, "Spin Room", Set.of(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY));
        series("Yoga Flow", TrainingSession.Type.CLASS, coachB, today, LocalTime.of(8, 0), 15, 500, "Studio B", Set.of(DayOfWeek.SATURDAY));
        series("Strength PT", TrainingSession.Type.PT, coachA, today, LocalTime.of(10, 0), 1, 2500, "Free Weights", Set.of(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY));
    }

    private Member byPhone(String phone) { return members.findByPhone(phone).orElseThrow(); }

    private void loadBookingsAndFreezes() {
        var today = LocalDate.now(NAIROBI);
        var amina = byPhone("0711000001");
        var hassan = byPhone("0711000008");
        var janet = byPhone("0711000010");
        var ian = byPhone("0711000009");
        var faith = byPhone("0711000006");
        var grace = byPhone("0711000007");
        if (bookingRecords.count() == 0) {
            var upcoming = sessions.findByStartTimeBetweenOrderByStartTime(today.atStartOfDay(), today.plusDays(14).atStartOfDay());
            book(upcoming, "Morning HIIT", amina, hassan, janet);
            book(upcoming, "Spin Cycle", amina, ian);
            book(upcoming, "Strength PT", janet);
        }
        if (freezeRecords.count() == 0) {
            // Freezes: one running, one scheduled, one waiting for a manager
            try {
                freezes.approve(freezes.request(faith, today, 14, "Work assignment abroad", "seed").getId(), "seed", Role.OWNER, "");
                freezes.approve(freezes.request(grace, today.plusDays(5), 7, "Minor shoulder recovery", "seed").getId(), "seed", Role.OWNER, "");
                freezes.request(ian, today.plusDays(3), 10, "Holiday travel to Mombasa", "seed");
            } catch (IllegalStateException ignored) {
                // A freeze that does not fit today's dates is simply left out of the sample data
            }
        }
    }

    private MembershipPlan plan(String name) {
        return plans.findAll().stream().filter(p -> p.getName().equalsIgnoreCase(name)).findFirst().orElseGet(() -> plans.findAll().get(0));
    }

    private Member member(String name, String phone, String[] real, int daysSinceVisit, int streak) {
        var index = List.of("0711000001", "0711000003", "0711000005").indexOf(phone);
        var email = index >= 0 && index < real.length ? real[index].toLowerCase() : name.toLowerCase().replace(' ', '.') + "@arena.test";
        var visit = daysSinceVisit < 0 ? null : LocalDate.now(NAIROBI).minusDays(daysSinceVisit);
        var m = new Member(name, phone, email, visit);
        m.setEmergencyContact("0722000000");
        m.setFitnessGoal("Stay active");
        m.setStreakDays(streak);
        return members.save(m);
    }

    private void subscribe(Member m, MembershipPlan plan, LocalDate start, String channel) {
        subscriptions.save(new Subscription(m, plan, start, start.plusDays(plan.getDurationDays() - 1L)));
        payments.save(Payment.completed(m, plan, channel, start.atStartOfDay(NAIROBI).plusHours(10).toInstant()));
    }

    private List<String> seedStaff() {
        var trainers = new ArrayList<String>();
        staff.findAll().stream().filter(a -> a.getRole() == Role.TRAINER && a.isEnabled()).forEach(a -> trainers.add(a.getEmail()));
        for (var t : List.of(new String[] {"coach.sarah@arena.test", "Coach Sarah", "Yoga, mobility and group classes"},
                new String[] {"coach.kevin@arena.test", "Coach Kevin", "Spin, conditioning and personal training"})) {
            var account = staff.findByEmailIgnoreCase(t[0]).orElseGet(() -> new StaffAccount(t[0], Role.TRAINER));
            account.setProfile(t[1], t[2]);
            staff.save(account);
            trainers.add(account.getEmail());
        }
        return trainers;
    }

    private void stock() {
        var have = products.findAll().stream().map(p -> p.getName().toLowerCase()).toList();
        record Item(String name, String category, int price, int qty) {}
        for (var i : List.of(new Item("Day Pass", "DAY_PASS", 500, 0), new Item("Water 500ml", "DRINK", 100, 99),
                new Item("Electrolyte 500ml", "DRINK", 200, 40), new Item("Gold Standard Whey 2kg", "SUPPLEMENT", 6500, 4),
                new Item("Pre-Workout Scoop", "SUPPLEMENT", 250, 28), new Item("Arena Gym Towel", "MERCH", 1200, 15),
                new Item("Protein Bar", "SUPPLEMENT", 250, 0))) {
            if (have.contains(i.name().toLowerCase())) continue;
            products.save(new Product(i.name(), i.category(), i.price(), i.qty()));
        }
    }

    private void machines(LocalDate today) {
        record Machine(String name, String zone, String serial, String status, String note, int serviceInDays) {}
        for (var m : List.of(new Machine("Treadmill #1", "Cardio", "AR-CRD-001", "OPERATIONAL", null, 60),
                new Machine("Treadmill #4", "Cardio", "AR-CRD-004", "OUT_OF_ORDER", "Motor belt slipping", -3),
                new Machine("Cable Cross #1", "Strength", "AR-STR-011", "NEEDS_SERVICE", "Frayed left cable", 2),
                new Machine("Smith Machine", "Free Weights", "AR-FW-003", "OPERATIONAL", null, 80),
                new Machine("Spin Bike #3", "Cardio", "AR-CRD-013", "OPERATIONAL", null, 45))) {
            if (equipment.existsBySerialNo(m.serial())) continue;
            var e = new Equipment(m.name(), m.zone(), m.serial());
            e.report(m.status(), m.note());
            e.setNextServiceDate(today.plusDays(m.serviceInDays()));
            equipment.save(e);
        }
    }

    private void series(String title, TrainingSession.Type type, String trainer, LocalDate from, LocalTime time,
            int capacity, int price, String room, Set<DayOfWeek> days) {
        try {
            schedule.schedule(title, type, trainer, from, time, 60, capacity, price, room, days, 4, Role.OWNER, "seed");
        } catch (IllegalStateException ignored) {
            // For example if the real trainer already has something at that time
        }
    }

    private void book(List<TrainingSession> upcoming, String title, Member... who) {
        upcoming.stream().filter(s -> s.getTitle().equals(title)).findFirst().ifPresent(s -> {
            for (var m : who) {
                try { schedule.book(s.getId(), m); } catch (IllegalStateException ignored) { /* already booked or not covered */ }
            }
        });
    }
}
