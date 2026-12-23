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

    public String getOverrideBy() { return overrideBy; }
    public String getOverrideNotes() { return overrideNotes; }

    /** A manager's one-visit pass for a member who would otherwise be blocked. */
    public static CheckInLog override(Member member, String by, String notes) {
        var log = new CheckInLog(member, true, "EXPIRED");
        log.overrideBy = by;
        log.overrideNotes = notes;
        return log;
    }

    protected CheckInLog() {}
    public CheckInLog(Member member, boolean granted, String denialReason) {
        this.member = member; this.granted = granted; this.denialReason = denialReason; this.checkInTime = Instant.now();
    }
}
