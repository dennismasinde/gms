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
    private String brand;
    private String sku;
    @Column(nullable = false, columnDefinition = "boolean default true")
    private boolean trackStock = true;
    public String getBrand() { return brand == null ? "" : brand; }
    public void setBrand(String v) { brand = v; }
    public String getSku() { return sku == null ? "" : sku; }
    public void setSku(String v) { sku = v == null || v.isBlank() ? null : v; }
    public boolean isTrackStock() { return trackStock; }
    public void setTrackStock(boolean v) { trackStock = v; }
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
    public boolean isStocked() { return trackStock && !"DAY_PASS".equals(category); }
    public boolean isLowStock() { return isStocked() && stockQty < lowStockThreshold; }
}
