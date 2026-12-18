package io.madden.pos;

import io.madden.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {
    private final ProductRepository products;
    private final StockMovementRepository movements;

    InventoryService(ProductRepository products, StockMovementRepository movements) {
        this.products = products; this.movements = movements;
    }

    /** Positive for a restock, negative for a write-off. Stock can never go below zero. */
    @Transactional
    public void adjust(Long productId, int delta, String reason, String note, String staff) {
        if (products.adjust(productId, delta) == 0) throw new IllegalStateException("Not enough stock for that write-off.");
        movements.save(new StockMovement(products.getReferenceById(productId), delta, reason, note, staff));
    }
}
