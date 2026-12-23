package io.madden.domain;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CheckInLogRepository extends JpaRepository<CheckInLog, Long> {
    long countByMemberAndGrantedTrue(Member member);
    java.util.List<CheckInLog> findTop50ByOverrideByIsNotNullOrderByCheckInTimeDesc();
    java.util.List<CheckInLog> findTop8ByOrderByCheckInTimeDesc();
    long countByGrantedTrueAndCheckInTimeAfter(java.time.Instant since);
}
