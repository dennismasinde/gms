package io.madden.domain;

import jakarta.persistence.*;
import java.time.*;

@Entity
public class Equipment {
    @Id @GeneratedValue
    private Long id;
    private String name;
    private String floorZone;
    @Column(unique = true)
    private String serialNo;
    private String status = "OPERATIONAL";
    private String faultNotes;

    private LocalDate purchaseDate;
    private LocalDate nextServiceDate;
    public Long getId() { return id; }
    public String getSerialNo() { return serialNo; }
    public LocalDate getNextServiceDate() { return nextServiceDate; }
    public void setPurchaseDate(LocalDate d) { purchaseDate = d; }
    public void setNextServiceDate(LocalDate d) { nextServiceDate = d; }
    public String getName() { return name; }
    public String getFloorZone() { return floorZone; }
    public String getStatus() { return status; }
    public String getFaultNotes() { return faultNotes; }
    public void report(String status, String notes) { this.status = status; this.faultNotes = notes; }

    protected Equipment() {}
    public Equipment(String name, String floorZone, String serialNo) {
        this.name = name; this.floorZone = floorZone; this.serialNo = serialNo;
    }
}
