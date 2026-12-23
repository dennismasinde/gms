package io.madden.pos;

public interface PosSaleRepository extends org.springframework.data.jpa.repository.JpaRepository<PosSale, Long> {
    java.util.List<PosSale> findTop50ByMethodOrderByCreatedAtDesc(String method);
    java.util.List<PosSale> findByCashierAndCreatedAtAfter(String cashier, java.time.Instant since);
}
