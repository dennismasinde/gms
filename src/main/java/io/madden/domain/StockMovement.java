package io.madden.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** One line in the stock audit trail. Lines are only ever added. */
@Entity
public class StockMovement {
    @Id @GeneratedValue private Long id;
    @ManyToOne(optional = false) private Product product;
    private int delta;
    private String reason;
    private String note;
    private String staff;
    private Instant createdAt = Instant.now();

    protected StockMovement() {}
    public StockMovement(Product product, int delta, String reason, String note, String staff) {
        this.product = product; this.delta = delta; this.reason = reason; this.note = note; this.staff = staff;
    }
    public Product getProduct() { return product; }
    public int getDelta() { return delta; }
    public String getReason() { return reason; }
    public String getNote() { return note; }
    public String getStaff() { return staff; }
    public Instant getCreatedAt() { return createdAt; }
}
