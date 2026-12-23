package io.madden.reminders;

import io.madden.domain.Member;
import io.madden.domain.MembershipPlan;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.time.LocalDate;

@Entity
public class Reminder {
    public enum Kind { EXPIRY_7, EXPIRY_1, EXPIRY_0 }

    @Id @GeneratedValue private Long id;
    @ManyToOne(optional = false) private Member member;
    @ManyToOne private MembershipPlan plan;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR) private Kind kind;
    @Column(length = 400) private String message;
    private LocalDate endDate;
    /** One reminder of each kind per membership period, however often the check runs. */
    @Column(unique = true, nullable = false) private String dedupeKey;
    private Instant createdAt = Instant.now();
    private Instant readAt;

    protected Reminder() {}
    Reminder(Member member, MembershipPlan plan, Kind kind, String message, LocalDate endDate, String dedupeKey) {
        this.member = member; this.plan = plan; this.kind = kind; this.message = message;
        this.endDate = endDate; this.dedupeKey = dedupeKey;
    }
    public Long getId() { return id; }
    public Member getMember() { return member; }
    public MembershipPlan getPlan() { return plan; }
    public Kind getKind() { return kind; }
    public String getMessage() { return message; }
    public Instant getCreatedAt() { return createdAt; }
    public boolean isRead() { return readAt != null; }
    void markRead() { if (readAt == null) readAt = Instant.now(); }
}
