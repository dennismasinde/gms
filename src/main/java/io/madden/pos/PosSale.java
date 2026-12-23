package io.madden.pos;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
public class PosSale {
    @Id @GeneratedValue private Long id;
    @ElementCollection(fetch = FetchType.EAGER)
    private List<SaleLine> lines = new ArrayList<>();
    private int totalKes;
    private String method;
    private boolean paid;
    private String cashier;
    private Instant createdAt = Instant.now();

    protected PosSale() {}
    PosSale(List<SaleLine> lines, String method, String cashier) {
        this.lines.addAll(lines); this.method = method; this.cashier = cashier;
        this.totalKes = lines.stream().mapToInt(l -> l.qty() * l.priceKes()).sum();
    }
    public Long getId() { return id; }
    public String getCashier() { return cashier; }
    public List<SaleLine> getLines() { return lines; }
    public int getTotalKes() { return totalKes; }
    public String getMethod() { return method; }
    public boolean isPaid() { return paid; }
    public Instant getCreatedAt() { return createdAt; }
    void markPaid() { paid = true; }
}
