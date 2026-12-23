package io.madden.domain;

public interface StockMovementRepository extends org.springframework.data.jpa.repository.JpaRepository<StockMovement, Long> {
    java.util.List<StockMovement> findTop50ByOrderByCreatedAtDesc();
    java.util.List<StockMovement> findTop10ByOrderByCreatedAtDesc();
}
