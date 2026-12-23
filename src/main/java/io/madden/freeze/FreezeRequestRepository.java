package io.madden.freeze;

import io.madden.domain.Member;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FreezeRequestRepository extends JpaRepository<FreezeRequest, Long> {
    boolean existsByMemberAndStatus(Member member, FreezeRequest.Status status);
    List<FreezeRequest> findByStatusOrderByRequestedAt(FreezeRequest.Status status);
    List<FreezeRequest> findByMemberOrderByRequestedAtDesc(Member member);
    List<FreezeRequest> findTop50ByOrderByRequestedAtDesc();
    java.util.Optional<FreezeRequest> findFirstByMemberAndStatusAndStartDateOrderByRequestedAtDesc(Member member, FreezeRequest.Status status, java.time.LocalDate startDate);
}
