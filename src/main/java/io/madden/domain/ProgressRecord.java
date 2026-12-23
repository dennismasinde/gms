package io.madden.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
public class ProgressRecord {
    @Id @GeneratedValue private Long id;
    @ManyToOne(optional = false) private Member member;
    private Instant recordedAt = Instant.now();
    private Double weightKg, bodyFatPct, waistCm, squatKg, benchKg, deadliftKg;

    protected ProgressRecord() {}
    public ProgressRecord(Member member, Double weightKg, Double bodyFatPct, Double waistCm,
            Double squatKg, Double benchKg, Double deadliftKg) {
        this.member = member; this.weightKg = weightKg; this.bodyFatPct = bodyFatPct; this.waistCm = waistCm;
        this.squatKg = squatKg; this.benchKg = benchKg; this.deadliftKg = deadliftKg;
    }
    public Member getMember() { return member; }
    public Instant getRecordedAt() { return recordedAt; }
    /** Same order as the labels on screen. Entries may be null. */
    public Double[] values() { return new Double[] {weightKg, bodyFatPct, waistCm, squatKg, benchKg, deadliftKg}; }
}
