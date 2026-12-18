package io.madden.retention;

import io.madden.domain.Member;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OutreachRepository extends JpaRepository<Outreach, Long> {
    List<Outreach> findByMember(Member member);
    List<Outreach> findTop20ByOrderBySentAtDesc();
}
