package io.madden.schedule;

import io.madden.domain.Member;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingRepository extends JpaRepository<Booking, Long> {
    List<Booking> findBySessionAndStatus(TrainingSession session, Booking.Status status);
    List<Booking> findByMemberAndStatus(Member member, Booking.Status status);
    long countBySessionAndStatus(TrainingSession session, Booking.Status status);
    long countBySessionAndStatusAndCreatedAtAfter(TrainingSession session, Booking.Status status, java.time.Instant since);
    List<Booking> findAllBySessionAndMemberAndStatus(TrainingSession session, Member member, Booking.Status status);
    Optional<Booking> findBySessionAndMemberAndStatus(TrainingSession session, Member member, Booking.Status status);
}
