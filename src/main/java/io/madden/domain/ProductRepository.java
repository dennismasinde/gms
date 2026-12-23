package io.madden.domain;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {
    java.util.Optional<Product> findBySkuIgnoreCase(String sku);
    long countByCategory(String category);
    /** Single UPDATE, so two tills cannot both sell the last unit. */
    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true)
    @org.springframework.data.jpa.repository.Query("update Product p set p.stockQty = p.stockQty - :qty where p.id = :id and p.stockQty >= :qty")
    int take(Long id, int qty);

    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true)
    @org.springframework.data.jpa.repository.Query("update Product p set p.stockQty = p.stockQty + :delta where p.id = :id and p.stockQty + :delta >= 0")
    int adjust(Long id, int delta);

    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true)
    @org.springframework.data.jpa.repository.Query("update Product p set p.stockQty = p.stockQty - :qty where p.id = :id")
    void forceTake(Long id, int qty);
}
