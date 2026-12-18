package io.madden.domain;

import jakarta.persistence.*;
import java.time.*;

@Entity
public class Product {
    @Id @GeneratedValue
    private Long id;
    private String name;
    private String category;
    private int priceKes;
    private int stockQty;
    private int lowStockThreshold = 5;

    protected Product() {}
    public Product(String name, String category, int priceKes, int stockQty) {
        this.name = name; this.category = category; this.priceKes = priceKes; this.stockQty = stockQty;
    }
    private boolean active = true;
    public boolean isActive() { return active; }
    public void setActive(boolean v) { active = v; }
    public void setName(String v) { name = v; }
    public void setCategory(String v) { category = v; }
    public void setPriceKes(int v) { priceKes = v; }
    public int getLowStockThreshold() { return lowStockThreshold; }
    public void setLowStockThreshold(int v) { lowStockThreshold = v; }
    public Long getId() { return id; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public int getPriceKes() { return priceKes; }
    public int getStockQty() { return stockQty; }
    public boolean isStocked() { return !"DAY_PASS".equals(category); }
    public boolean isLowStock() { return !"DAY_PASS".equals(category) && stockQty < lowStockThreshold; }
}
