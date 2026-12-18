package io.madden.domain;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberRepository extends JpaRepository<Member, Long> {
    java.util.Optional<Member> findByEmailIgnoreCase(String email);
    java.util.Optional<Member> findByPhone(String phone);
    java.util.Optional<Member> findByQrToken(String qrToken);
    java.util.List<Member> findTop10ByFullNameContainingIgnoreCaseOrPhoneContaining(String name, String phone);
}
