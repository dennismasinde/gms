package io.madden.domain;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {
    java.util.List<Subscription> findByFrozenUntilGreaterThanEqual(java.time.LocalDate day);
    java.util.Optional<Subscription> findFirstByMemberOrderByEndDateDesc(Member member);
}
