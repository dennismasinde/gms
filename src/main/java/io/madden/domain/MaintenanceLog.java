package io.madden.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
public class MaintenanceLog {
    @Id @GeneratedValue private Long id;
    @ManyToOne(optional = false) private Equipment equipment;
    private LocalDate visitDate;
    private String technician;
    private String parts;
    private int costKes;
    private String notes;
    private String recordedBy;
    private Instant createdAt = Instant.now();

    protected MaintenanceLog() {}
    public MaintenanceLog(Equipment equipment, LocalDate visitDate, String technician, String parts,
            int costKes, String notes, String recordedBy) {
        this.equipment = equipment; this.visitDate = visitDate; this.technician = technician;
        this.parts = parts; this.costKes = costKes; this.notes = notes; this.recordedBy = recordedBy;
    }
    public LocalDate getVisitDate() { return visitDate; }
    public String getTechnician() { return technician; }
    public String getParts() { return parts; }
    public int getCostKes() { return costKes; }
    public String getNotes() { return notes; }
}
