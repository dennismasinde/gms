package io.madden.reminders;

import io.madden.domain.Member;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReminderRepository extends JpaRepository<Reminder, Long> {
    boolean existsByDedupeKey(String dedupeKey);
    long countByMemberAndReadAtIsNull(Member member);
    List<Reminder> findByMemberOrderByCreatedAtDesc(Member member);
    List<Reminder> findByMemberAndReadAtIsNull(Member member);
    List<Reminder> findTop5ByOrderByCreatedAtDesc();
}
