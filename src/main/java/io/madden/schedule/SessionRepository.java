package io.madden.schedule;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;

public interface SessionRepository extends JpaRepository<TrainingSession, Long> {
    List<TrainingSession> findByStartTimeBetweenOrderByStartTime(LocalDateTime from, LocalDateTime to);

    long countByTrainerEmailAndTypeAndStatusAndStartTimeBetween(String trainer, TrainingSession.Type type,
            TrainingSession.Status status, LocalDateTime from, LocalDateTime to);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from TrainingSession s where s.id = :id")
    Optional<TrainingSession> lock(Long id);
}
