package io.madden.auth;

import io.madden.domain.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Starting prices from the SRS on an empty database. Owners change them on the Plans screen. */
@Component
@Profile("!demo")
class PlanBootstrap implements CommandLineRunner {
    private final MembershipPlanRepository plans;

    PlanBootstrap(MembershipPlanRepository plans) { this.plans = plans; }

    @Override
    public void run(String... args) {
        if (plans.count() > 0) return;
        plans.save(new MembershipPlan("Day Pass", 500, 1));
        plans.save(new MembershipPlan("Monthly", 4500, 30));
        plans.save(new MembershipPlan("Quarterly", 12000, 90));
        plans.save(new MembershipPlan("Annual", 42000, 365));
    }
}
