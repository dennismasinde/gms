package io.madden.payment;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    java.util.List<Payment> findByPaidAtAfter(java.time.Instant since);
    java.util.List<Payment> findTop8ByStatusOrderByPaidAtDesc(Payment.Status status);
    long countByStatus(Payment.Status status);
    boolean existsByMemberAndChannelAndPaidAtAfter(io.madden.domain.Member member, String channel, java.time.Instant since);
    java.util.List<Payment> findTop50ByChannelAndMemberIsNotNullOrderByPaidAtDesc(String channel);
    java.util.List<Payment> findTop5ByMemberAndStatusOrderByPaidAtDesc(io.madden.domain.Member member, Payment.Status status);
    Optional<Payment> findByTxRef(String txRef);
    Optional<Payment> findByOrderTrackingId(String orderTrackingId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Payment> findForUpdateByTxRef(String txRef);
}
