package io.madden.domain;

public interface ProgressRecordRepository extends org.springframework.data.jpa.repository.JpaRepository<ProgressRecord, Long> {
    java.util.List<ProgressRecord> findTop5ByOrderByRecordedAtDesc();
    java.util.List<ProgressRecord> findByMemberOrderByRecordedAt(Member member);
}
