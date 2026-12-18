package io.madden.domain;

import jakarta.persistence.*;
import java.time.*;

@Entity
public class CheckInLog {
    @Id @GeneratedValue
    private Long id;
    @ManyToOne(optional = false)
    private Member member;
    private Instant checkInTime;
    private boolean granted;
    private String denialReason;
    private String overrideBy;
    private String overrideNotes;

    public Member getMember() { return member; }
    public Instant getCheckInTime() { return checkInTime; }
    public boolean isGranted() { return granted; }

    protected CheckInLog() {}
    public CheckInLog(Member member, boolean granted, String denialReason) {
        this.member = member; this.granted = granted; this.denialReason = denialReason; this.checkInTime = Instant.now();
    }
}
