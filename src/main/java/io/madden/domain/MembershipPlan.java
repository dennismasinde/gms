package io.madden.domain;

import jakarta.persistence.*;
import java.time.*;

@Entity
public class MembershipPlan {
    @Id @GeneratedValue
    private Long id;
    private String name;
    private int priceKes;
    private int durationDays;

    protected MembershipPlan() {}
    public MembershipPlan(String name, int priceKes, int durationDays) {
        this.name = name; this.priceKes = priceKes; this.durationDays = durationDays;
    }
    private boolean active = true;
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public void setName(String name) { this.name = name; }
    public void setPriceKes(int priceKes) { this.priceKes = priceKes; }
    public void setDurationDays(int durationDays) { this.durationDays = durationDays; }
    public Long getId() { return id; }
    public String getName() { return name; }
    public int getPriceKes() { return priceKes; }
    public int getDurationDays() { return durationDays; }
}
