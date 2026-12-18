package io.madden.auth;

public interface StaffAccountRepository extends org.springframework.data.jpa.repository.JpaRepository<StaffAccount, Long> {
    java.util.Optional<StaffAccount> findByEmailIgnoreCase(String email);
}
