package io.madden.freeze;

import io.madden.domain.Member;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.time.LocalDate;

@Entity
public class FreezeRequest {
    public enum Status { PENDING, APPROVED, REJECTED }
    @Id @GeneratedValue private Long id;
    @ManyToOne(optional = false) private Member member;
    private LocalDate startDate;
    private int days;
    private String reason;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR) private Status status = Status.PENDING;
    private String requestedBy;
    private Instant requestedAt = Instant.now();
    private String decidedBy;
    private Instant decidedAt;
    private String decisionNote;

    protected FreezeRequest() {}
    FreezeRequest(Member member, LocalDate startDate, int days, String reason, String requestedBy) {
        this.member = member; this.startDate = startDate; this.days = days; this.reason = reason; this.requestedBy = requestedBy;
    }
    void decide(Status status, String by, String note) {
        this.status = status; decidedBy = by; decisionNote = note; decidedAt = Instant.now();
    }
    public Long getId() { return id; }
    public Member getMember() { return member; }
    public LocalDate getStartDate() { return startDate; }
    public int getDays() { return days; }
    public String getReason() { return reason; }
    public Status getStatus() { return status; }
    public Instant getRequestedAt() { return requestedAt; }
    public String getDecidedBy() { return decidedBy; }
    public String getDecisionNote() { return decisionNote; }
}
