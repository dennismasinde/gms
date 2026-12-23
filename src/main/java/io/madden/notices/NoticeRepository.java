package io.madden.notices;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NoticeRepository extends JpaRepository<Notice, Long> {
    long countByRecipientAndReadAtIsNull(String recipient);
    List<Notice> findTop50ByRecipientOrderByCreatedAtDesc(String recipient);
    List<Notice> findByRecipientAndReadAtIsNull(String recipient);
}
