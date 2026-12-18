package io.madden;

import io.madden.domain.*;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("demo")
class DemoData implements CommandLineRunner {
    private final MemberRepository members;
    private final MembershipPlanRepository plans;
    private final SubscriptionRepository subscriptions;
    private final ProductRepository products;
    private final EquipmentRepository equipment;

    DemoData(MemberRepository m, MembershipPlanRepository p, SubscriptionRepository s,
             ProductRepository pr, EquipmentRepository e) {
        members = m; plans = p; subscriptions = s; products = pr; equipment = e;
    }

    @Override
    public void run(String... args) {
        plans.save(new MembershipPlan("Day Pass", 500, 1));
        var monthly = plans.save(new MembershipPlan("Monthly", 4500, 30));
        plans.save(new MembershipPlan("Quarterly", 12000, 90));
        plans.save(new MembershipPlan("Annual", 42000, 365));
        // name, days until expiry, days since last visit
        member(monthly, "Amina Otieno", 20, 1);
        member(monthly, "Brian Kamau", 2, 2);
        member(monthly, "Cynthia Wanjiru", -5, 8);
        member(monthly, "David Mutua", 15, 14);

        products.save(new Product("Whey Protein 1kg", "SUPPLEMENT", 4800, 6));
        products.save(new Product("Bottled Water", "DRINK", 100, 40));
        products.save(new Product("Gym Towel", "MERCH", 700, 12));
        products.save(new Product("Day Pass", "DAY_PASS", 500, 0));

        equipment.save(new Equipment("Treadmill #1", "Cardio", "TM-001"));
        equipment.save(new Equipment("Treadmill #2", "Cardio", "TM-002"));
        equipment.save(new Equipment("Squat Rack", "Free Weights", "SR-001"));
    }

    private void member(MembershipPlan plan, String name, int expiresIn, int lastSeen) {
        var today = LocalDate.now(ZoneId.of("Africa/Nairobi"));
        var m = members.save(new Member(name, "07" + String.format("%08d", Math.abs(name.hashCode() % 100000000)),
                name.split(" ")[0].toLowerCase() + "@example.com", today.minusDays(lastSeen)));
        subscriptions.save(new Subscription(m, plan, today.plusDays(expiresIn - 30), today.plusDays(expiresIn)));
    }
}
